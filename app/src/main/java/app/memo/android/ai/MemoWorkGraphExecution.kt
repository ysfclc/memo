package app.memo.android.ai

import app.memo.android.context.ContextCandidate
import app.memo.android.data.MemoWorkspaceViewModel
import app.memo.android.data.VerifiedWorkOutput
import app.memo.android.data.WorkGraphExecutionRecord
import app.memo.android.data.WorkJobRecord
import app.memo.android.orchestration.AgentRunStatus
import app.memo.android.orchestration.AgentToolInvocation
import app.memo.android.orchestration.AgentToolStatus
import app.memo.android.orchestration.WorkGraphBudgetPolicy
import app.memo.android.orchestration.WorkGraphCoordinator
import app.memo.android.orchestration.WorkGraphExecutionStore
import app.memo.android.orchestration.WorkGraphExecutorKey
import app.memo.android.orchestration.WorkGraphExecutorRegistry
import app.memo.android.orchestration.WorkGraphNodeContext
import app.memo.android.orchestration.WorkGraphNodeExecutor
import app.memo.android.orchestration.WorkGraphNodeOutcome
import app.memo.android.orchestration.WorkGraphNodeResult
import app.memo.android.orchestration.WorkflowParticipant
import app.memo.android.orchestration.WorkflowRequiredToolPolicy
import org.json.JSONObject
import java.security.MessageDigest

/**
 * First application-owned registrations for the generic Work coordinator.
 *
 * The local-model registration reuses MemoExecutionHost and the existing verified Studio artifact
 * read-back. The deterministic registration reuses the trusted workspace.save_note adapter and
 * accepts only an explicit JSON argument object. No goal/title keyword selects an executor.
 */
class MemoWorkGraphExecution(
    private val viewModel: MemoWorkspaceViewModel,
    private val executionHost: MemoExecutionHost,
    private val selectedModelId: String,
    private val language: String,
    private val contextCandidates: List<ContextCandidate>,
    inputFor: (WorkJobRecord, app.memo.android.orchestration.TaskSpec) -> String
) {
    private val store = MemoWorkGraphExecutionStore(viewModel)
    private val registry = WorkGraphExecutorRegistry(
        listOf(
            LocalModelArtifactExecutor(viewModel, executionHost, selectedModelId, language, contextCandidates),
            DeterministicWorkspaceExecutor(viewModel)
        )
    )
    private val coordinator = WorkGraphCoordinator(store, registry, inputFor)

    suspend fun run(jobId: String) = coordinator.run(jobId)

    fun registeredExecutors(): Set<WorkGraphExecutorKey> = registry.keys()
}

private class MemoWorkGraphExecutionStore(
    private val viewModel: MemoWorkspaceViewModel
) : WorkGraphExecutionStore {
    override suspend fun load(jobId: String): Pair<WorkJobRecord, WorkGraphExecutionRecord> {
        val job = viewModel.snapshot.value.jobs.firstOrNull { it.id == jobId }
            ?: throw IllegalArgumentException("Work item no longer exists.")
        require(job.executionJournalJson.isNotBlank()) { "Initialize the source-linked execution journal before running the coordinator." }
        val journal = WorkGraphExecutionRecord.fromJson(job.executionJournalJson)
        journal.validateFor(job)
        val decision = viewModel.nextWorkGraphDecision(jobId).getOrThrow()
        if (decision is app.memo.android.orchestration.WorkGraphScheduler.Decision.Stopped) {
            throw IllegalStateException(decision.reason)
        }
        return job to journal
    }

    override suspend fun markReady(jobId: String, executionId: String, nodeId: String) {
        viewModel.markWorkGraphNodeReadyDurably(jobId, executionId, nodeId).getOrThrow()
    }

    override suspend fun prepare(jobId: String, executionId: String, nodeId: String, exactInput: String) {
        viewModel.prepareWorkGraphNodeDurably(jobId, executionId, nodeId, exactInput).getOrThrow()
    }

    override suspend fun start(jobId: String, executionId: String, nodeId: String) {
        viewModel.startWorkGraphNodeDurably(jobId, executionId, nodeId).getOrThrow()
        val job = viewModel.snapshot.value.jobs.firstOrNull { it.id == jobId } ?: return
        val step = job.steps.firstOrNull { it.workflowNodeId == nodeId } ?: return
        if (step.status == "PENDING") {
            viewModel.updateJobStep(jobId, step.id, "RUNNING", step.detail, step.evidence)
        }
    }

    override suspend fun allowance(
        job: WorkJobRecord,
        journal: WorkGraphExecutionRecord,
        nodeId: String
    ): WorkGraphBudgetPolicy.Allowance =
        WorkGraphBudgetPolicy.allowance(job, journal, viewModel.snapshot.value.agentRuns, nodeId)

    override suspend fun finish(
        jobId: String,
        executionId: String,
        nodeId: String,
        outcome: String,
        verifiedOutput: VerifiedWorkOutput?,
        error: String
    ) {
        viewModel.finishWorkGraphNodeDurably(jobId, executionId, nodeId, outcome, verifiedOutput, error).getOrThrow()
        val freshJob = viewModel.snapshot.value.jobs.firstOrNull { it.id == jobId } ?: return
        val step = freshJob.steps.firstOrNull { it.workflowNodeId == nodeId } ?: return
        when (outcome) {
            app.memo.android.data.WorkNodeInvocationRecord.STATUS_SUCCEEDED ->
                viewModel.updateJobStep(jobId, step.id, "COMPLETED", step.detail, verifiedOutput?.reference?.removePrefix("evidence:").orEmpty())
            app.memo.android.data.WorkNodeInvocationRecord.STATUS_NEEDS_REVIEW ->
                viewModel.updateJobStep(jobId, step.id, "NEEDS_REVIEW", step.detail, step.evidence)
            app.memo.android.data.WorkNodeInvocationRecord.STATUS_FAILED ->
                viewModel.updateJobStep(jobId, step.id, "FAILED", step.detail, step.evidence)
            app.memo.android.data.WorkNodeInvocationRecord.STATUS_CANCELLED ->
                viewModel.updateJobStep(jobId, step.id, "SKIPPED", step.detail, step.evidence)
        }
    }
}

private class LocalModelArtifactExecutor(
    private val viewModel: MemoWorkspaceViewModel,
    private val executionHost: MemoExecutionHost,
    private val selectedModelId: String,
    private val language: String,
    private val contextCandidates: List<ContextCandidate>
) : WorkGraphNodeExecutor {
    override val key = WorkGraphExecutorKey(WorkflowParticipant.LOCAL_MODEL, "app.models")

    override fun isAvailable(context: WorkGraphNodeContext): Boolean =
        selectedModelId.isNotBlank() &&
            context.budget != null &&
            MemoWorkspaceAgentTools.supportsWorkStepNode(context.node) &&
            !context.node.requiresApproval &&
            !context.node.externalWrite &&
            !context.node.externalSideEffect

    override suspend fun execute(context: WorkGraphNodeContext): WorkGraphNodeResult {
        val source = viewModel.snapshot.value.conversations.firstOrNull { it.id == context.job.sourceConversationId }
            ?: return WorkGraphNodeResult(WorkGraphNodeOutcome.BLOCKED, detail = "The exact source conversation is unavailable.")
        val message = source.messages.firstOrNull { it.id == context.job.sourceMessageId && it.role in setOf("USER", "ASSISTANT") }
            ?: return WorkGraphNodeResult(WorkGraphNodeOutcome.BLOCKED, detail = "The exact source message is unavailable.")
        val goal = buildString {
            append("Execute one validated Work graph node.\n")
            append("WORK ITEM: ").append(context.job.title).append("\n")
            append("OVERALL GOAL: ").append(context.job.goal).append("\n")
            append("NODE: ").append(context.node.id).append(" / ").append(context.node.title).append("\n")
            append("INPUT CONTRACT: ").append(context.node.inputContract).append("\n")
            append("OUTPUT CONTRACT: ").append(context.node.outputContract).append("\n")
            append("POSTCONDITION: ").append(context.node.postcondition).append("\n")
            append("Produce the private deliverable and invoke every required tool. Never claim completion without verified evidence.")
        }.take(6_000)
        val runId = context.invocation.invocationId
        val localModelId = if (selectedModelId.startsWith("local:")) selectedModelId else "local:" + selectedModelId
        val createdRun = viewModel.ensureWorkGraphAgentRunDurably(
            runId, source.id, goal, localModelId
        ).getOrElse {
            return WorkGraphNodeResult(WorkGraphNodeOutcome.BLOCKED, detail = it.message ?: "The durable node run could not be created.")
        }
        var artifactId = ""
        val events = mutableListOf<app.memo.android.orchestration.AgentExecutionEvent>()
        val latestSnapshot = viewModel.snapshot.value
        val knownContextIds = contextCandidates.map { it.id }.toSet()
        val liveContextCandidates = contextCandidates + latestSnapshot.evidence.filterNot { it.id in knownContextIds }.map { evidence ->
            ContextCandidate(
                evidence.id, evidence.kind, evidence.title,
                evidence.summary + "\n" + evidence.content.take(2_000),
                evidence.capturedAt, evidence.sourceUrl.ifBlank { "Memo saved evidence" }
            )
        }
        val result = try {
            executionHost.execute(
                MemoExecutionRequest(
                    runId = runId,
                    conversationId = source.id,
                    sourceMessageId = message.id,
                    goal = goal,
                    conversationContext = context.exactInput,
                    sourceExcerpt = message.content.take(2_000),
                    selectedModelId = localModelId,
                    allowRemote = false,
                    language = language,
                    contextCandidates = liveContextCandidates,
                    profile = MemoExecutionProfile.WorkStep(
                        toolCapabilities = context.node.toolCapabilities,
                        budget = requireNotNull(context.budget)
                    )
                ),
                onEvent = { event ->
                    events += event
                    if (event.toolId == "workspace.save_artifact" &&
                        event.type == app.memo.android.orchestration.AgentExecutionEventType.TOOL_FINISHED &&
                        event.status == "SUCCEEDED"
                    ) artifactId = event.evidenceReference
                }
            )
        } catch (error: Throwable) {
            if (createdRun) viewModel.closeWorkGraphAgentRunDurably(runId)
            throw error
        }
        val finishError = viewModel.finishAgentRunDurably(
            runId = runId,
            result = result,
            messageRole = if (result.status == AgentRunStatus.FINISHED) "ASSISTANT" else "SYSTEM",
            modelId = localModelId,
            sourceType = if (result.status == AgentRunStatus.FINISHED) "LOCAL" else "AGENT_" + result.status.name
        )
        if (finishError != null) {
            return WorkGraphNodeResult(WorkGraphNodeOutcome.NEEDS_REVIEW, detail = "The model run completed but its durable transcript could not be finalized: " + finishError)
        }
        if (result.status != AgentRunStatus.FINISHED) {
            val outcome = when (result.status) {
                AgentRunStatus.BLOCKED -> WorkGraphNodeOutcome.BLOCKED
                AgentRunStatus.NEEDS_REVIEW -> WorkGraphNodeOutcome.NEEDS_REVIEW
                AgentRunStatus.CANCELLED -> WorkGraphNodeOutcome.CANCELLED
                else -> WorkGraphNodeOutcome.FAILED
            }
            return WorkGraphNodeResult(outcome, detail = result.finalMessage)
        }
        val missing = WorkflowRequiredToolPolicy.missingRequiredTools(context.node, events)
        if (missing.isNotEmpty()) {
            return WorkGraphNodeResult(
                WorkGraphNodeOutcome.NEEDS_REVIEW,
                detail = "Required capability evidence is missing: " + missing.joinToString { it.runtimeId + ":" + it.capabilityId }
            )
        }
        if (artifactId.isBlank()) {
            return WorkGraphNodeResult(WorkGraphNodeOutcome.NEEDS_REVIEW, detail = "The model run finished without a saved Studio artifact.")
        }
        val verified = viewModel.verifyWorkArtifactOutputDurably(artifactId, runId, source.id, message.id)
            .getOrElse { return WorkGraphNodeResult(WorkGraphNodeOutcome.NEEDS_REVIEW, detail = it.message ?: "Studio artifact read-back failed.") }
        return WorkGraphNodeResult(
            WorkGraphNodeOutcome.SUCCEEDED,
            outputReference = verified.reference,
            expectedOutputSha256 = verified.sha256,
            observedOutputSha256 = verified.sha256,
            detail = "The exact source-linked Studio artifact was reopened and its content digest verified."
        )
    }
}

private class DeterministicWorkspaceExecutor(
    private val viewModel: MemoWorkspaceViewModel
) : WorkGraphNodeExecutor {
    override val key = WorkGraphExecutorKey(WorkflowParticipant.DETERMINISTIC, "app.workspace")

    override fun isAvailable(context: WorkGraphNodeContext): Boolean {
        if (context.node.requiredCapabilities != listOf("workspace.save_note") ||
            context.node.toolCapabilities.isNotEmpty() ||
            context.node.requiredToolCapabilities.isNotEmpty() ||
            context.node.requiresApproval ||
            context.node.externalWrite ||
            context.node.externalSideEffect ||
            !viewModel.vaultReady.value ||
            viewModel.vaultError.value != null
        ) return false
        val adapter = MemoWorkspaceAgentTools.buildDeterministicWorkAdapter(
            viewModel, "app.workspace", "workspace.save_note",
            context.job.sourceConversationId, context.job.sourceMessageId
        ) ?: return false
        val arguments = runCatching { JSONObject(context.exactInput) }.getOrNull() ?: return false
        return app.memo.android.orchestration.AgentToolSchemaValidator.validate(
            adapter.definition.inputSchemaJson, arguments
        ) == null
    }

    override suspend fun execute(context: WorkGraphNodeContext): WorkGraphNodeResult {
        val arguments = runCatching { JSONObject(context.exactInput) }.getOrElse {
            return WorkGraphNodeResult(WorkGraphNodeOutcome.BLOCKED, detail = "Deterministic workspace input must be an explicit JSON object.")
        }
        val adapter = MemoWorkspaceAgentTools.buildDeterministicWorkAdapter(
            viewModel, "app.workspace", "workspace.save_note",
            context.job.sourceConversationId, context.job.sourceMessageId
        )
            ?: return WorkGraphNodeResult(WorkGraphNodeOutcome.BLOCKED, detail = "The deterministic workspace adapter is not registered.")
        val schemaError = app.memo.android.orchestration.AgentToolSchemaValidator.validate(adapter.definition.inputSchemaJson, arguments)
        if (schemaError != null) return WorkGraphNodeResult(WorkGraphNodeOutcome.BLOCKED, detail = schemaError)
        val invocation = AgentToolInvocation(context.invocation.invocationId, context.node.id, context.node.idempotencyKey)
        val toolResult = adapter.invoke(arguments, invocation)
        when (toolResult.status) {
            AgentToolStatus.BLOCKED -> return WorkGraphNodeResult(WorkGraphNodeOutcome.BLOCKED, detail = toolResult.output)
            AgentToolStatus.FAILED -> return WorkGraphNodeResult(WorkGraphNodeOutcome.FAILED, detail = toolResult.output)
            AgentToolStatus.NEEDS_REVIEW -> return WorkGraphNodeResult(WorkGraphNodeOutcome.NEEDS_REVIEW, detail = toolResult.output)
            AgentToolStatus.SUCCEEDED -> Unit
        }
        val verification = adapter.verifyPostcondition(arguments, invocation, toolResult)
            ?: return WorkGraphNodeResult(WorkGraphNodeOutcome.NEEDS_REVIEW, detail = "The workspace adapter returned no postcondition verifier.")
        if (!verification.verified || verification.evidenceReference != toolResult.evidenceReference) {
            return WorkGraphNodeResult(WorkGraphNodeOutcome.NEEDS_REVIEW, detail = verification.description)
        }
        val record = viewModel.snapshot.value.evidence.firstOrNull {
            it.id == verification.evidenceReference && it.kind == "AGENT_NOTE"
        } ?: return WorkGraphNodeResult(WorkGraphNodeOutcome.NEEDS_REVIEW, detail = "The saved note is missing from the workspace snapshot.")
        val metadata = runCatching { JSONObject(record.metadata) }.getOrNull()
            ?: return WorkGraphNodeResult(WorkGraphNodeOutcome.NEEDS_REVIEW, detail = "The saved note provenance metadata is invalid.")
        val expected = metadata.optString("contentDigest")
        val observed = sha256(record.title + "\n" + record.content)
        if (expected.isBlank() || expected != observed) {
            return WorkGraphNodeResult(WorkGraphNodeOutcome.NEEDS_REVIEW, detail = "The saved note content digest does not match its encrypted record.")
        }
        return WorkGraphNodeResult(
            WorkGraphNodeOutcome.SUCCEEDED,
            outputReference = "evidence:" + record.id,
            expectedOutputSha256 = expected,
            observedOutputSha256 = observed,
            detail = "The exact note content and provenance digest were verified after encrypted persistence."
        )
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
}
