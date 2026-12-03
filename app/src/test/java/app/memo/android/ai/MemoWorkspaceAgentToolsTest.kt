package app.memo.android.ai

import app.memo.android.orchestration.AgentExecutionEvent
import app.memo.android.orchestration.AgentExecutionEventType
import app.memo.android.orchestration.WorkflowCapabilityRef
import app.memo.android.orchestration.TaskSpec
import app.memo.android.orchestration.WorkflowGraph
import app.memo.android.orchestration.WorkflowNodeKind
import app.memo.android.orchestration.WorkflowParticipant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoWorkspaceAgentToolsTest {
    @Test
    fun workToolPreflightAcceptsOnlyRegisteredWorkspaceAdapterGrants() {
        assertTrue(MemoWorkspaceAgentTools.supportsWorkStepTools(listOf(
            WorkflowCapabilityRef("app.workspace", "workspace.search"),
            WorkflowCapabilityRef("app.workspace", "workspace.save_artifact")
        )))
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkStepTools(emptyList()))
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkStepTools(listOf(
            WorkflowCapabilityRef("runtime.browser", "browser.navigate_https"),
            WorkflowCapabilityRef("app.workspace", "workspace.save_artifact")
        )))
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkStepTools(listOf(
            WorkflowCapabilityRef("app.workspace", "workspace.unregistered")
        )))
    }

    @Test
    fun workToolPreflightAcceptsOnlyTheBoundedReadOnlyBrowserSubset() {
        assertTrue(MemoWorkspaceAgentTools.supportsWorkStepTools(listOf(
            WorkflowCapabilityRef("app.workspace", "workspace.save_artifact"),
            WorkflowCapabilityRef("runtime.browser", "browser.navigate_https"),
            WorkflowCapabilityRef("runtime.browser", "browser.capture_evidence"),
            WorkflowCapabilityRef("runtime.browser", "browser.open_observed_link")
        )))
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkStepTools(listOf(
            WorkflowCapabilityRef("app.workspace", "workspace.save_artifact"),
            WorkflowCapabilityRef("runtime.browser", "browser.navigate_https")
        )))
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkStepTools(listOf(
            WorkflowCapabilityRef("app.workspace", "workspace.save_artifact"),
            WorkflowCapabilityRef("runtime.browser", "browser.submit_prompt")
        )))
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkStepTools(listOf(
            WorkflowCapabilityRef("app.workspace", "workspace.save_artifact"),
            WorkflowCapabilityRef("runtime.browser", "browser.capture_response")
        )))
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkStepTools(listOf(
            WorkflowCapabilityRef("app.workspace", "workspace.save_artifact"),
            WorkflowCapabilityRef("app.workspace", "workspace.create_work_plan")
        )))
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkStepTools(listOf(
            WorkflowCapabilityRef("app.workspace", "workspace.save_artifact"),
            WorkflowCapabilityRef("runtime.android.accessibility", "android.tap_exact_text")
        )))
    }

    @Test
    fun workStepNodeRequiresTheExactLocalArtifactContract() {
        assertTrue(MemoWorkspaceAgentTools.supportsWorkStepNode(artifactNode()))
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkStepNode(artifactNode(
            participant = WorkflowParticipant.BROWSER,
            runtimeId = "runtime.browser",
            requiredCapabilities = listOf("browser.navigate_https")
        )))
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkStepNode(artifactNode(
            requiresApproval = true,
            externalSideEffect = true
        )))
        val saveArtifact = WorkflowCapabilityRef("app.workspace", "workspace.save_artifact")
        val navigate = WorkflowCapabilityRef("runtime.browser", "browser.navigate_https")
        val capture = WorkflowCapabilityRef("runtime.browser", "browser.capture_evidence")
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkStepNode(artifactNode(
            requiredToolCapabilities = listOf(saveArtifact)
        )))
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkStepNode(artifactNode(
            requiredToolCapabilities = listOf(saveArtifact, navigate)
        )))
        assertTrue(MemoWorkspaceAgentTools.supportsWorkStepNode(artifactNode(
            toolCapabilities = listOf(saveArtifact),
            requiredToolCapabilities = listOf(saveArtifact)
        )))
        assertTrue(MemoWorkspaceAgentTools.supportsWorkStepNode(artifactNode(
            toolCapabilities = listOf(saveArtifact, navigate, capture),
            requiredToolCapabilities = listOf(saveArtifact, navigate, capture)
        )))
    }

    @Test
    fun workPlanAllowsManualUserStepsAndExecutableBrowserBackedArtifactNodes() {
        val graph = WorkflowGraph(
            goal = "Research a user-supplied page and prepare a private report.",
            nodes = listOf(
                artifactNode(),
                TaskSpec(
                    id = "human-review",
                    title = "Review the report",
                    kind = WorkflowNodeKind.REVIEW,
                    participant = WorkflowParticipant.USER,
                    runtimeId = "app.jobs",
                    requiredCapabilities = emptyList(),
                    dependsOn = listOf("artifact"),
                    inputContract = "The saved private report.",
                    outputContract = "A human-reviewed report.",
                    postcondition = "The user has inspected the report.",
                    idempotencyKey = "b".repeat(64)
                )
            )
        )
        val rejection = MemoWorkspaceAgentTools.workPlanGraphRejectionReason(
            graph,
            "Research https://example.com and prepare a private report."
        )
        assertTrue("Unexpected Work plan rejection: $rejection", rejection == null)
    }

    @Test
    fun workPlanRejectsBrowserNavigationWithoutAnExactUserSuppliedHttpsUrl() {
        val graph = WorkflowGraph(
            goal = "Research the supplied page and prepare a private report.",
            nodes = listOf(artifactNode())
        )
        val missingUrlReason = MemoWorkspaceAgentTools.workPlanGraphRejectionReason(
            graph,
            "Research this subject and prepare a report."
        )
        val insecureUrlReason = MemoWorkspaceAgentTools.workPlanGraphRejectionReason(
            graph,
            "Research http://example.com and prepare a report."
        )
        assertTrue(missingUrlReason?.contains("exact public HTTPS URL") == true)
        assertTrue(insecureUrlReason?.contains("exact public HTTPS URL") == true)
    }

    @Test
    fun workPlanRejectsUnexecutablePrimaryRuntimesAndUnsupportedToolGrants() {
        val browserPrimary = WorkflowGraph(
            goal = "Research a page.",
            nodes = listOf(artifactNode(
                participant = WorkflowParticipant.BROWSER,
                runtimeId = "runtime.browser",
                requiredCapabilities = listOf("browser.navigate_https"),
                toolCapabilities = emptyList()
            ))
        )
        val externalBrowserWrite = WorkflowGraph(
            goal = "Submit a prompt.",
            nodes = listOf(artifactNode(
                toolCapabilities = listOf(
                    WorkflowCapabilityRef("app.workspace", "workspace.save_artifact"),
                    WorkflowCapabilityRef("runtime.browser", "browser.submit_prompt")
                ),
                requiresApproval = true,
                externalSideEffect = true
            ))
        )
        val androidPrimary = WorkflowGraph(
            goal = "Automate an Android app.",
            nodes = listOf(artifactNode(
                participant = WorkflowParticipant.ANDROID_APP,
                runtimeId = "runtime.android.accessibility",
                requiredCapabilities = listOf("android.launch_app"),
                toolCapabilities = emptyList()
            ))
        )
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkPlanGraph(browserPrimary))
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkPlanGraph(externalBrowserWrite))
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkPlanGraph(androidPrimary))
        val unsupportedApproval = WorkflowGraph(
            goal = "Approve an external action.",
            nodes = listOf(
                TaskSpec(
                    id = "approval",
                    title = "Approve action",
                    kind = WorkflowNodeKind.APPROVAL,
                    participant = WorkflowParticipant.USER,
                    runtimeId = "app.jobs",
                    requiredCapabilities = emptyList(),
                    dependsOn = emptyList(),
                    inputContract = "The exact action proposal.",
                    outputContract = "A human decision.",
                    postcondition = "The decision is recorded.",
                    idempotencyKey = "c".repeat(64)
                )
            )
        )
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkPlanGraph(unsupportedApproval))
    }

    private fun artifactNode(
        participant: WorkflowParticipant = WorkflowParticipant.LOCAL_MODEL,
        runtimeId: String = "app.models",
        requiredCapabilities: List<String> = listOf("model.generate"),
        toolCapabilities: List<WorkflowCapabilityRef> = listOf(
            WorkflowCapabilityRef("app.workspace", "workspace.save_artifact"),
            WorkflowCapabilityRef("runtime.browser", "browser.navigate_https"),
            WorkflowCapabilityRef("runtime.browser", "browser.capture_evidence")
        ),
        requiredToolCapabilities: List<WorkflowCapabilityRef> = listOf(
            WorkflowCapabilityRef("app.workspace", "workspace.save_artifact"),
            WorkflowCapabilityRef("runtime.browser", "browser.navigate_https"),
            WorkflowCapabilityRef("runtime.browser", "browser.capture_evidence")
        ),
        requiresApproval: Boolean = false,
        externalSideEffect: Boolean = false
    ) = TaskSpec(
        id = "artifact",
        title = "Prepare sourced report",
        kind = WorkflowNodeKind.ARTIFACT,
        participant = participant,
        runtimeId = runtimeId,
        requiredCapabilities = requiredCapabilities,
        dependsOn = emptyList(),
        inputContract = "Original request and observed source page.",
        outputContract = "Private report with source references.",
        postcondition = "The report is saved and its source references are reviewable.",
        requiresApproval = requiresApproval,
        externalSideEffect = externalSideEffect,
        idempotencyKey = "a".repeat(64),
        toolCapabilities = toolCapabilities,
        requiredToolCapabilities = requiredToolCapabilities
    )

    @Test
    fun requiredToolPolicyAcceptsOnlySuccessfulToolFinishedEventsWithEvidence() {
        val node = artifactNode()
        val required = node.requiredToolCapabilities
        val completed = required.map { capability ->
            AgentExecutionEvent(
                runId = "run-1",
                type = AgentExecutionEventType.TOOL_FINISHED,
                summary = "Verified ${capability.capabilityId}",
                toolId = capability.capabilityId,
                status = "SUCCEEDED",
                evidenceReference = "evidence-${capability.capabilityId}"
            )
        }
        assertTrue(app.memo.android.orchestration.WorkflowRequiredToolPolicy
            .missingRequiredTools(node, completed).isEmpty())

        val withoutCapture = completed.filterNot { it.toolId == "browser.capture_evidence" }
        assertTrue(app.memo.android.orchestration.WorkflowRequiredToolPolicy
            .missingRequiredTools(node, withoutCapture).contains(
                WorkflowCapabilityRef("runtime.browser", "browser.capture_evidence")
            ))
        val startedOnly = completed.map { it.copy(type = AgentExecutionEventType.TOOL_STARTED) }
        assertEquals(required, app.memo.android.orchestration.WorkflowRequiredToolPolicy
            .missingRequiredTools(node, startedOnly))
        val evidenceFree = completed.map { it.copy(evidenceReference = "") }
        assertEquals(required, app.memo.android.orchestration.WorkflowRequiredToolPolicy
            .missingRequiredTools(node, evidenceFree))
    }

    @Test
    fun transcriptExplainsAllApprovalLifecycleEvents() {
        val cases = listOf(
            AgentExecutionEventType.TOOL_APPROVAL_REQUESTED to "Waiting for approval",
            AgentExecutionEventType.TOOL_APPROVAL_GRANTED to "Approval recorded",
            AgentExecutionEventType.TOOL_APPROVAL_REJECTED to "Action not approved"
        )
        cases.forEach { (type, expected) ->
            val transcript = agentEventTranscriptMessage(
                AgentExecutionEvent(
                    runId = "run-1",
                    type = type,
                    summary = "Approval lifecycle",
                    toolId = "browser.submit"
                ),
                "en"
            )
            assertTrue("Missing transcript text for $type: $transcript", transcript.contains(expected))
            assertTrue(transcript.contains("Run ID: run-1"))
            assertTrue(transcript.contains("browser.submit"))
        }
    }
}
