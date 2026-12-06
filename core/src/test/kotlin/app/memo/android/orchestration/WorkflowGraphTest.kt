package app.memo.android.orchestration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test

class WorkflowGraphTest {
    @Test fun graphHasParallelContextAndScopeBranchesThenJoinsBeforeDomainWork() {
        val plan = IntentPlanner.plan("Research local AI models and compare evidence")
        val manifest = CapabilityCompiler.compile(plan, app.memo.android.runtime.RuntimeRegistry().listRuntimes())
        val graph = WorkflowGraphCompiler.compile(plan, manifest)
        val ordered = WorkflowGraphValidator.topologicalOrder(graph)
        assertEquals(setOf("scope", "context"), graph.nodes.first { it.id == "domain" }.dependsOn.toSet())
        assertTrue(ordered.indexOfFirst { it.id == "scope" } < ordered.indexOfFirst { it.id == "domain" })
        assertTrue(ordered.indexOfFirst { it.id == "context" } < ordered.indexOfFirst { it.id == "domain" })
        assertTrue(graph.nodes.any { it.kind == WorkflowNodeKind.VERIFICATION && it.postcondition.isNotBlank() })
    }

    @Test fun jobSearchDomainUsesRegisteredBrowserRuntimeAndEvidenceCapabilities() {
        val plan = IntentPlanner.plan("Find current job offers in Krakow")
        val runtimes = app.memo.android.runtime.RuntimeRegistry().listRuntimes()
        val manifest = CapabilityCompiler.compile(plan, runtimes)
        val graph = WorkflowGraphCompiler.compile(plan, manifest)
        val domain = graph.nodes.single { it.id == "domain" }

        assertEquals(IntentDomain.RESEARCH, plan.domain)
        assertEquals(WorkflowParticipant.BROWSER, domain.participant)
        assertEquals("runtime.browser", domain.runtimeId)
        assertTrue(manifest.capabilities.any { it.capabilityId == "browser.navigate_https" })
        assertTrue(manifest.capabilities.any { it.capabilityId == "browser.inspect_page" })
        assertTrue(manifest.capabilities.any { it.capabilityId == "browser.capture_evidence" })
        assertFalse(plan.requiresExternalApproval)
    }

    @Test fun externalWriteIsAnIsolatedApprovalCheckpoint() {
        val plan = IntentPlanner.plan("Publish this post to LinkedIn")
        val manifest = CapabilityCompiler.compile(plan, app.memo.android.runtime.RuntimeRegistry().listRuntimes())
        val graph = WorkflowGraphCompiler.compile(plan, manifest)
        val approval = graph.nodes.single { it.externalWrite }
        assertEquals(WorkflowNodeKind.APPROVAL, approval.kind)
        assertTrue(approval.requiresApproval)
        assertEquals(0, approval.maxRetries)
        assertTrue(approval.requiredCapabilities.isEmpty())
        assertEquals(listOf("verify"), approval.dependsOn)
        assertEquals(listOf("approval"), graph.nodes.single { it.id == "review" }.dependsOn)
    }

    @Test fun graphRoundTripsWithItsContractsAndStableIds() {
        val plan = IntentPlanner.plan("Add a new CRM contact from this business card")
        val manifest = CapabilityCompiler.compile(plan, app.memo.android.runtime.RuntimeRegistry().listRuntimes())
        val graph = WorkflowGraphCompiler.compile(plan, manifest)
        val restored = WorkflowGraph.fromJson(graph.toJson())
        assertEquals(graph, restored)
    }

    private fun task(
        id: String,
        kind: WorkflowNodeKind,
        participant: WorkflowParticipant,
        runtimeId: String,
        capabilities: List<String> = emptyList(),
        dependsOn: List<String> = emptyList(),
        externalWrite: Boolean = false,
        requiresApproval: Boolean = false,
        timeoutMs: Long = 120_000
    ) = TaskSpec(
        id = id,
        title = "Task $id",
        kind = kind,
        participant = participant,
        runtimeId = runtimeId,
        requiredCapabilities = capabilities,
        dependsOn = dependsOn,
        inputContract = "Typed input for $id",
        outputContract = "Typed output for $id",
        postcondition = "Observable result for $id",
        requiresApproval = requiresApproval,
        externalWrite = externalWrite,
        timeoutMs = timeoutMs,
        maxRetries = 0,
        idempotencyKey = "a".repeat(64)
    )

    @Test fun dynamicTaskSpecsCompileIntoAValidatedFanOutAndJoinDag() {
        val registry = app.memo.android.runtime.RuntimeRegistry()
        val tasks = listOf(
            task("scope", WorkflowNodeKind.SCOPE, WorkflowParticipant.DETERMINISTIC, "app.jobs", listOf("job.create")),
            task("context", WorkflowNodeKind.CONTEXT, WorkflowParticipant.DETERMINISTIC, "app.entities", listOf("entity.propose"), listOf("scope")),
            task("research", WorkflowNodeKind.DOMAIN_WORK, WorkflowParticipant.BROWSER, "runtime.browser", listOf("browser.navigate_https", "browser.inspect_page", "browser.capture_evidence"), listOf("scope")),
            task("draft", WorkflowNodeKind.ARTIFACT, WorkflowParticipant.LOCAL_MODEL, "app.models", listOf("model.generate"), listOf("context", "research")),
            task("review", WorkflowNodeKind.REVIEW, WorkflowParticipant.USER, "app.jobs", dependsOn = listOf("draft"))
        )
        val firstManifest = CapabilityCompiler.compileForTasks("Research, compare and draft a sourced report", tasks, registry.listRuntimes())
        val secondManifest = CapabilityCompiler.compileForTasks("Research, compare and draft a sourced report", tasks, registry.listRuntimes())

        assertTrue(firstManifest.unresolvedRequirements.isEmpty())
        assertEquals(firstManifest.manifestSha256, secondManifest.manifestSha256)
        assertEquals(tasks.flatMap { task -> task.requiredCapabilities.map { task.runtimeId to it } }.toSet(),
            firstManifest.capabilities.map { it.runtimeId to it.capabilityId }.toSet())

        val graph = WorkflowGraphCompiler.compile("Research, compare and draft a sourced report", tasks, firstManifest)
        val ordered = WorkflowGraphValidator.topologicalOrder(graph)
        assertEquals(setOf("context", "research"), graph.nodes.single { it.id == "draft" }.dependsOn.toSet())
        assertTrue(ordered.indexOfFirst { it.id == "scope" } < ordered.indexOfFirst { it.id == "context" })
        assertTrue(ordered.indexOfFirst { it.id == "scope" } < ordered.indexOfFirst { it.id == "research" })
        assertTrue(ordered.indexOfFirst { it.id == "context" } < ordered.indexOfFirst { it.id == "draft" })
        assertTrue(ordered.indexOfFirst { it.id == "research" } < ordered.indexOfFirst { it.id == "draft" })
        assertEquals(graph, WorkflowGraph.fromJson(graph.toJson()))
    }

    @Test fun dynamicCapabilityAssemblyNeverBorrowsAnIdenticallyNamedCapabilityFromAnotherRuntime() {
        val registry = app.memo.android.runtime.RuntimeRegistry()
        val wrongRuntimeTask = task(
            "inspect", WorkflowNodeKind.DOMAIN_WORK, WorkflowParticipant.BROWSER,
            "runtime.browser", listOf("entity.propose")
        )
        val manifest = CapabilityCompiler.compileForTasks("Inspect the page", listOf(wrongRuntimeTask), registry.listRuntimes())
        assertTrue(manifest.capabilities.isEmpty())
        assertEquals(listOf("runtime.browser:entity.propose"), manifest.unresolvedRequirements)
        assertTrue(runCatching {
            WorkflowGraphCompiler.compile("Inspect the page", listOf(wrongRuntimeTask), manifest)
        }.isFailure)
    }

    @Test fun dynamicGraphRejectsModelAndDurationBudgetOverruns() {
        val registry = app.memo.android.runtime.RuntimeRegistry()
        val modelTask = task("draft", WorkflowNodeKind.ARTIFACT, WorkflowParticipant.LOCAL_MODEL, "app.models", listOf("model.generate"))
        val manifest = CapabilityCompiler.compileForTasks("Draft a report", listOf(modelTask), registry.listRuntimes())
        assertTrue(runCatching {
            WorkflowGraphCompiler.compile("Draft a report", listOf(modelTask), manifest, WorkflowBudget(maxModelCalls = 0))
        }.isFailure)
        assertTrue(runCatching {
            WorkflowGraphCompiler.compile("Draft a report", listOf(modelTask), manifest, WorkflowBudget(maxDurationMs = 60_000))
        }.isFailure)
    }

    @Test fun requiredToolContractsRoundTripRejectUngrantableAndLoadLegacyGraphs() {
        val saveArtifact = WorkflowCapabilityRef("app.workspace", "workspace.save_artifact")
        val node = task(
            "draft",
            WorkflowNodeKind.ARTIFACT,
            WorkflowParticipant.LOCAL_MODEL,
            "app.models",
            listOf("model.generate")
        ).copy(
            toolCapabilities = listOf(saveArtifact),
            requiredToolCapabilities = listOf(saveArtifact)
        )
        val graph = WorkflowGraph(goal = "Prepare a source-backed artifact", nodes = listOf(node))
        assertEquals(graph, WorkflowGraph.fromJson(graph.toJson()))

        val ungranted = graph.copy(nodes = listOf(node.copy(
            requiredToolCapabilities = listOf(WorkflowCapabilityRef("app.workspace", "workspace.search"))
        )))
        assertTrue(runCatching { WorkflowGraphValidator.validate(ungranted) }.isFailure)

        val legacyJson = org.json.JSONObject(graph.toJson()).apply {
            val rows = getJSONArray("nodes")
            rows.getJSONObject(0).remove("requiredToolCapabilities")
        }.toString()
        assertTrue(WorkflowGraph.fromJson(legacyJson).nodes.single().requiredToolCapabilities.isEmpty())
    }

    @Test fun requiredToolPolicyRejectsStartedFailedAndEvidenceFreeEvents() {
        val saveArtifact = WorkflowCapabilityRef("app.workspace", "workspace.save_artifact")
        val node = task(
            "draft",
            WorkflowNodeKind.ARTIFACT,
            WorkflowParticipant.LOCAL_MODEL,
            "app.models",
            listOf("model.generate")
        ).copy(
            toolCapabilities = listOf(saveArtifact),
            requiredToolCapabilities = listOf(saveArtifact)
        )
        val success = AgentExecutionEvent(
            runId = "run-1",
            type = AgentExecutionEventType.TOOL_FINISHED,
            summary = "Artifact verified",
            toolId = "workspace.save_artifact",
            status = "SUCCEEDED",
            evidenceReference = "evidence-1"
        )
        assertTrue(WorkflowRequiredToolPolicy.missingRequiredTools(node, listOf(success)).isEmpty())
        assertEquals(listOf(saveArtifact), WorkflowRequiredToolPolicy.missingRequiredTools(
            node, listOf(success.copy(type = AgentExecutionEventType.TOOL_STARTED))
        ))
        assertEquals(listOf(saveArtifact), WorkflowRequiredToolPolicy.missingRequiredTools(
            node, listOf(success.copy(status = "FAILED"))
        ))
        assertEquals(listOf(saveArtifact), WorkflowRequiredToolPolicy.missingRequiredTools(
            node, listOf(success.copy(evidenceReference = ""))
        ))
    }

    @Test fun cyclesUnknownDependenciesAndUnapprovedWritesFailClosed() {
        val base = WorkflowGraphCompiler.compile(
            IntentPlanner.plan("Organize these notes"),
            CapabilityCompiler.compile(IntentPlanner.plan("Organize these notes"), app.memo.android.runtime.RuntimeRegistry().listRuntimes())
        )
        val cycle = base.copy(nodes = base.nodes.map { if (it.id == "scope") it.copy(dependsOn = listOf("review")) else it })
        assertTrue(runCatching { WorkflowGraphValidator.validate(cycle) }.isFailure)
        val missing = base.copy(nodes = base.nodes.map { if (it.id == "domain") it.copy(dependsOn = listOf("missing")) else it })
        assertTrue(runCatching { WorkflowGraphValidator.validate(missing) }.isFailure)
        val unapproved = base.copy(nodes = base.nodes + base.nodes.first().copy(id = "write", externalWrite = true))
        assertTrue(runCatching { WorkflowGraphValidator.validate(unapproved) }.isFailure)
    }
    private fun approvedExternalGraph(): WorkflowGraph {
        val proposal = JSONObject().apply {
            put("schemaVersion", 1)
            put("goal", "Prepare and submit a reviewed deliverable")
            put("tasks", JSONArray(listOf(
                task("draft", WorkflowNodeKind.ARTIFACT, WorkflowParticipant.LOCAL_MODEL, "app.models", listOf("model.generate")),
                task("approval", WorkflowNodeKind.APPROVAL, WorkflowParticipant.USER, "app.approvals",
                    dependsOn = listOf("draft"), externalWrite = true, requiresApproval = true),
                task("submit", WorkflowNodeKind.DOMAIN_WORK, WorkflowParticipant.BROWSER, "runtime.browser",
                    listOf("browser.submit_prompt"), listOf("approval"), requiresApproval = true),
                task("review", WorkflowNodeKind.REVIEW, WorkflowParticipant.USER, "app.jobs", dependsOn = listOf("submit"))
            )))
        }.toString()
        return WorkflowTaskProposalParser.parse(
            proposal, "Prepare and submit a reviewed deliverable",
            app.memo.android.runtime.RuntimeRegistry().listRuntimes()
        )
    }

    @Test fun persistedGraphDecoderRejectsOverlongFieldsInsteadOfSilentlyTruncating() {
        val json = JSONObject(approvedExternalGraph().toJson())
        json.getJSONArray("nodes").getJSONObject(0).put("title", "x".repeat(241))
        assertTrue(runCatching { WorkflowGraph.fromJson(json.toString()) }.isFailure)
    }

    @Test fun persistedGraphDecoderRejectsMixedSideEffectClassificationAndNonStringCapabilities() {
        val graph = approvedExternalGraph()
        val missingClassification = JSONObject(graph.toJson())
        val rows = missingClassification.getJSONArray("nodes")
        val sideEffectNode = (0 until rows.length()).map { rows.getJSONObject(it) }
            .single { it.optBoolean("externalSideEffect") }
        val approvalCheckpoint = (0 until rows.length()).map { rows.getJSONObject(it) }
            .single { it.optString("kind") == WorkflowNodeKind.APPROVAL.name && it.optBoolean("externalWrite") }
        approvalCheckpoint.put("externalWrite", false)
        sideEffectNode.remove("externalSideEffect")
        assertTrue(runCatching { WorkflowGraph.fromJson(missingClassification.toString()) }.isFailure)

        val wrongBooleanType = JSONObject(graph.toJson())
        val safeNodeRows = wrongBooleanType.getJSONArray("nodes")
        val safeNode = (0 until safeNodeRows.length()).map { safeNodeRows.getJSONObject(it) }
            .single { it.optString("kind") == WorkflowNodeKind.REVIEW.name }
        safeNode.put("requiresApproval", 0)
        assertTrue(runCatching { WorkflowGraph.fromJson(wrongBooleanType.toString()) }.isFailure)

        val wrongCapabilityType = JSONObject(graph.toJson())
        val capabilityRows = wrongCapabilityType.getJSONArray("nodes")
        val capabilityNode = (0 until capabilityRows.length()).map { capabilityRows.getJSONObject(it) }
            .first { it.getJSONArray("requiredCapabilities").length() > 0 }
        capabilityNode.getJSONArray("requiredCapabilities").put(0, 123)
        assertTrue(runCatching { WorkflowGraph.fromJson(wrongCapabilityType.toString()) }.isFailure)
    }

    @Test fun persistedGraphDecoderRejectsFractionalLimitsAndMissingBudget() {
        val fractionalTimeout = JSONObject(approvedExternalGraph().toJson())
        fractionalTimeout.getJSONArray("nodes").getJSONObject(0).put("timeoutMs", 90_000.5)
        assertTrue(runCatching { WorkflowGraph.fromJson(fractionalTimeout.toString()) }.isFailure)

        val missingBudget = JSONObject(approvedExternalGraph().toJson())
        missingBudget.remove("budget")
        assertTrue(runCatching { WorkflowGraph.fromJson(missingBudget.toString()) }.isFailure)
    }

    private fun legacySchemaOneGraphJson(): String {
        fun node(
            id: String,
            kind: WorkflowNodeKind,
            participant: WorkflowParticipant,
            runtimeId: String,
            capabilities: List<String> = emptyList(),
            dependsOn: List<String> = emptyList(),
            requiresApproval: Boolean = false,
            externalWrite: Boolean = false
        ) = JSONObject().apply {
            put("id", id)
            put("title", "Legacy $id")
            put("kind", kind.name)
            put("participant", participant.name)
            put("runtimeId", runtimeId)
            put("requiredCapabilities", JSONArray(capabilities))
            put("dependsOn", JSONArray(dependsOn))
            put("inputContract", "Legacy input for $id")
            put("outputContract", "Legacy output for $id")
            put("postcondition", "Legacy observable result for $id")
            put("requiresApproval", requiresApproval)
            put("externalWrite", externalWrite)
            put("timeoutMs", 120_000)
            put("maxRetries", 0)
            put("idempotencyKey", "a".repeat(64))
        }
        return JSONObject().apply {
            put("schemaVersion", 1)
            put("goal", "Restore an existing schema-v1 Work plan")
            put("budget", JSONObject().apply {
                put("maxNodes", 40)
                put("maxDurationMs", 900_000)
                put("maxModelCalls", 12)
                put("maxExternalWrites", 1)
            })
            put("nodes", JSONArray(listOf(
                node("draft", WorkflowNodeKind.ARTIFACT, WorkflowParticipant.LOCAL_MODEL, "app.models", listOf("model.generate")),
                node("verify", WorkflowNodeKind.VERIFICATION, WorkflowParticipant.DETERMINISTIC, "app.jobs", listOf("job.verify"), listOf("draft")),
                node("approval", WorkflowNodeKind.APPROVAL, WorkflowParticipant.USER, "app.approvals",
                    dependsOn = listOf("verify"), requiresApproval = true, externalWrite = true),
                node("submit", WorkflowNodeKind.DOMAIN_WORK, WorkflowParticipant.BROWSER, "runtime.browser",
                    capabilities = listOf("browser.submit_prompt"), dependsOn = listOf("approval"), requiresApproval = true),
                node("remote-consent", WorkflowNodeKind.APPROVAL, WorkflowParticipant.USER, "app.approvals",
                    dependsOn = listOf("submit"), requiresApproval = true),
                node("remote-model", WorkflowNodeKind.DOMAIN_WORK, WorkflowParticipant.LOCAL_MODEL, "app.models",
                    capabilities = listOf("model.generate_remote"), dependsOn = listOf("remote-consent"), requiresApproval = true),
                node("review", WorkflowNodeKind.REVIEW, WorkflowParticipant.USER, "app.jobs", dependsOn = listOf("remote-model"))
            )))
        }.toString()
    }

    @Test fun persistedGraphDecoderPreservesLegacyApprovalAndConsentSemanticsWithoutSideEffectField() {
        val restored = WorkflowGraph.fromJson(legacySchemaOneGraphJson())
        assertEquals("approval", restored.nodes.single { it.externalWrite }.id)
        assertTrue(restored.nodes.single { it.id == "submit" }.externalSideEffect)
        assertFalse(restored.nodes.single { it.id == "remote-model" }.externalSideEffect)
        assertEquals(restored, WorkflowGraph.fromJson(restored.toJson()))
    }

    @Test fun persistedGraphDecoderRejectsIntegerOverflow() {
        val raw = approvedExternalGraph().toJson().replace(
            "\"maxDurationMs\":900000",
            "\"maxDurationMs\":9223372036854775808"
        )
        assertTrue("The overflow fixture must change the serialized budget.", raw.contains("9223372036854775808"))
        assertTrue(runCatching { WorkflowGraph.fromJson(raw) }.isFailure)
    }

}
