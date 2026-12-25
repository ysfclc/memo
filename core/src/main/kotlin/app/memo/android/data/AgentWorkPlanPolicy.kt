package app.memo.android.data

import app.memo.android.orchestration.WorkflowGraph
import app.memo.android.orchestration.WorkflowGraphValidator

/**
 * Converts a validated dynamic workflow proposal into a durable, reviewable Work item.
 * This is a persistence boundary only: it never executes graph nodes or external actions.
 */
object AgentWorkPlanPolicy {
    /**
     * Upgrade checkpoint projections written before workflowNodeId existed. Migration is allowed
     * only when every stored checkpoint still aligns with the validated graph's deterministic
     * topological projection and its full descriptive contract. Ambiguous or edited plans remain
     * untouched and therefore fail closed at execution time.
     */
    fun matchesCheckpoint(step: JobStepRecord, node: app.memo.android.orchestration.TaskSpec): Boolean {
        val expectedCapabilities = node.requiredCapabilities.ifEmpty { listOf("none") }.joinToString(", ")
        val expectedToolCapabilities = node.toolCapabilities.map { "${it.runtimeId}:${it.capabilityId}" }.sorted().joinToString(", ")
        val expectedRequiredToolCapabilities = node.requiredToolCapabilities.map { "${it.runtimeId}:${it.capabilityId}" }.sorted().joinToString(", ")
        val expectedDependencies = node.dependsOn.ifEmpty { listOf("none") }.joinToString(", ")
        val isLocalModelArtifact = node.kind == app.memo.android.orchestration.WorkflowNodeKind.ARTIFACT &&
            node.participant == app.memo.android.orchestration.WorkflowParticipant.LOCAL_MODEL &&
            node.runtimeId == "app.models" &&
            node.requiredCapabilities == listOf("model.generate")
        val hasArtifactGrant = app.memo.android.orchestration.WorkflowCapabilityRef(
            "app.workspace", "workspace.save_artifact"
        ) in node.toolCapabilities
        val legacyLocalModelProjection = isLocalModelArtifact &&
            node.toolCapabilities.isEmpty() && step.checkpointKind == "LOCAL_MODEL"
        val isDeterministicWorkspaceNote =
            node.participant == app.memo.android.orchestration.WorkflowParticipant.DETERMINISTIC &&
                node.runtimeId == "app.workspace" &&
                node.requiredCapabilities == listOf("workspace.save_note")
        val expectedKind = when {
            node.externalSideEffect -> "EXTERNAL_ACTION"
            node.requiresApproval -> "HUMAN_REVIEW"
            isLocalModelArtifact && (hasArtifactGrant || legacyLocalModelProjection) -> "LOCAL_MODEL"
            isDeterministicWorkspaceNote -> "DETERMINISTIC"
            else -> "USER_CHECKPOINT"
        }
        return step.title == node.title &&
            step.checkpointKind == expectedKind &&
            step.requiresApproval == (node.requiresApproval || node.externalSideEffect) &&
            step.detail.contains("Participant: ${node.participant.name}") &&
            step.detail.contains("\nRuntime: ${node.runtimeId}") &&
            step.detail.contains("\nCapabilities: ${expectedCapabilities}") &&
            (node.toolCapabilities.isEmpty() || step.detail.contains("\nTool capabilities: ${expectedToolCapabilities}")) &&
            (node.requiredToolCapabilities.isEmpty() || step.detail.contains("\nRequired tool invocations: ${expectedRequiredToolCapabilities}")) &&
            step.detail.contains("\nDepends on: ${expectedDependencies}") &&
            step.detail.contains("\nInput: ${node.inputContract}") &&
            step.detail.contains("\nExpected output: ${node.outputContract}") &&
            step.detail.contains("\nDone when: ${node.postcondition}")
    }

    /** Validate the complete human-facing projection without relying on its list order. */
    fun hasValidCheckpointProjection(job: WorkJobRecord): Boolean {
        if (job.workflowGraphJson.isBlank()) return false
        val graph = runCatching { WorkflowGraph.fromJson(job.workflowGraphJson) }.getOrNull() ?: return false
        val nodes = runCatching { WorkflowGraphValidator.topologicalOrder(graph) }.getOrNull() ?: return false
        if (nodes.size != job.steps.size) return false
        val stepsByNode = job.steps.groupBy { it.workflowNodeId }
        if (stepsByNode.size != nodes.size || stepsByNode.values.any { it.size != 1 }) return false
        return nodes.all { node ->
            val step = stepsByNode[node.id]?.singleOrNull() ?: return@all false
            matchesCheckpoint(step, node)
        }
    }

    fun bindLegacyCheckpointIdentities(job: WorkJobRecord): WorkJobRecord {
        if (job.workflowGraphJson.isBlank()) return job
        val graph = runCatching { WorkflowGraph.fromJson(job.workflowGraphJson) }.getOrNull() ?: return job
        val nodes = runCatching { WorkflowGraphValidator.topologicalOrder(graph) }.getOrNull() ?: return job
        if (nodes.size != job.steps.size) return job
        val aligned = job.steps.zip(nodes).all { (step, node) ->
            (step.workflowNodeId.isBlank() || step.workflowNodeId == node.id) &&
                matchesCheckpoint(step, node)
        }
        if (!aligned) return job
        return job.copy(steps = job.steps.zip(nodes).map { (step, node) ->
            step.copy(workflowNodeId = node.id)
        })
    }

    fun prepare(
        title: String,
        graph: WorkflowGraph,
        sourceConversationId: String,
        sourceMessageId: String
    ): WorkJobRecord {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotBlank() && cleanTitle.length <= 240) {
            "A work plan title must contain 1–240 characters."
        }
        require(sourceConversationId.isNotBlank() && sourceConversationId.length <= 128) {
            "A source conversation is required for a Talk-created work plan."
        }
        require(sourceMessageId.isNotBlank() && sourceMessageId.length <= 128) {
            "A source message is required for a Talk-created work plan."
        }
        WorkflowGraphValidator.validate(graph)
        val now = nowMillis()
        val steps = WorkflowGraphValidator.topologicalOrder(graph).map { node ->
            val detail = buildString {
                append("Participant: ").append(node.participant.name)
                append("\nRuntime: ").append(node.runtimeId)
                append("\nCapabilities: ").append(node.requiredCapabilities.ifEmpty { listOf("none") }.joinToString(", "))
                if (node.toolCapabilities.isNotEmpty()) {
                    append("\nTool capabilities: ").append(node.toolCapabilities.map { "${it.runtimeId}:${it.capabilityId}" }.sorted().joinToString(", "))
                }
                if (node.requiredToolCapabilities.isNotEmpty()) {
                    append("\nRequired tool invocations: ").append(node.requiredToolCapabilities.map { "${it.runtimeId}:${it.capabilityId}" }.sorted().joinToString(", "))
                }
                append("\nDepends on: ").append(node.dependsOn.ifEmpty { listOf("none") }.joinToString(", "))
                append("\nInput: ").append(node.inputContract)
                append("\nExpected output: ").append(node.outputContract)
                append("\nDone when: ").append(node.postcondition)
                if (node.requiresApproval) append("\nHuman approval required before this step.")
                if (node.externalSideEffect) append("\nExternal side effect: do not execute from this draft.")
            }.take(2_000)
            JobStepRecord(
                title = node.title,
                detail = detail,
                status = "PENDING",
                updatedAt = now,
                checkpointKind = when {
                    node.externalSideEffect -> "EXTERNAL_ACTION"
                    node.requiresApproval -> "HUMAN_REVIEW"
                    node.kind == app.memo.android.orchestration.WorkflowNodeKind.ARTIFACT &&
                        node.participant == app.memo.android.orchestration.WorkflowParticipant.LOCAL_MODEL &&
                        node.runtimeId == "app.models" &&
                        node.requiredCapabilities == listOf("model.generate") &&
                        app.memo.android.orchestration.WorkflowCapabilityRef("app.workspace", "workspace.save_artifact") in node.toolCapabilities -> "LOCAL_MODEL"
                    node.participant == app.memo.android.orchestration.WorkflowParticipant.DETERMINISTIC &&
                        node.runtimeId == "app.workspace" &&
                        node.requiredCapabilities == listOf("workspace.save_note") -> "DETERMINISTIC"
                    else -> "USER_CHECKPOINT"
                },
                requiresApproval = node.requiresApproval || node.externalSideEffect,
                workflowNodeId = node.id
            )
        }
        return WorkJobRecord(
            title = cleanTitle,
            goal = graph.goal,
            status = "DRAFT",
            runtimeId = "app.jobs",
            sourceConversationId = sourceConversationId,
            sourceMessageId = sourceMessageId,
            steps = steps,
            resultSummary = "Dynamic workflow proposal saved for review. No step has run and no external action has been executed.",
            createdAt = now,
            updatedAt = now,
            workflowGraphJson = graph.toJson()
        )
    }
}
