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
    fun workGrantsFollowRegisteredPolicyNotAnArtifactAllowlist() {
        assertTrue(MemoWorkspaceAgentTools.supportsWorkStepTools(emptyList()))
        assertTrue(MemoWorkspaceAgentTools.supportsWorkStepTools(listOf(
            WorkflowCapabilityRef("runtime.browser", "browser.open_proposed_destination")
        )))
        assertTrue(MemoWorkspaceAgentTools.supportsWorkStepTools(listOf(
            WorkflowCapabilityRef("runtime.browser", "browser.submit_prompt")
        )))
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkStepTools(listOf(
            WorkflowCapabilityRef("app.workspace", "workspace.unregistered")
        )))
        val ref = WorkflowCapabilityRef("app.workspace", "workspace.save_note")
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkStepTools(listOf(ref, ref)))
    }

    @Test
    fun workNodeDoesNotRequireAnArtifactOrBrowserPair() {
        val note = WorkflowCapabilityRef("app.workspace", "workspace.save_note")
        assertTrue(MemoWorkspaceAgentTools.supportsWorkStepNode(artifactNode(
            toolCapabilities = listOf(note), requiredToolCapabilities = listOf(note)
        )))
        assertTrue(!MemoWorkspaceAgentTools.supportsWorkStepNode(artifactNode(
            toolCapabilities = emptyList(), requiredToolCapabilities = listOf(note)
        )))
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
