package app.memo.android.ui

import app.memo.android.data.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ActionProofTest {
    private val url = "https://chatgpt.com/"
    private val runtime = "runtime.browser"
    private val capability = "browser.open_proposed_destination"

    private fun fixture(): Pair<AppSnapshot, ActionApprovalRecord> {
        val proposal = ActionApprovalLedger.propose(AppSnapshot(), "conversation", "agent-run:run:call",
            runtime, capability, url, "Open", url, now = 1000)
        val a = requireNotNull(proposal.action)
        val approved = ActionApprovalLedger.approve(proposal.snapshot, a.id, a.contentHash, now = 1100)
        val started = ActionApprovalLedger.beginExecution(approved.snapshot, a.id, runtime, capability, url, url, now = 1200)
        val meta = JSONObject().put("actionId", a.id).put("approvalHash", a.contentHash)
            .put("destination", url).put("runtimeId", runtime).put("capabilityId", capability)
            .put("sourceConversationId", "conversation").put("sourceMessageId", "message").put("runId", "run").put("callId", "call")
            .put("observedUrl", url).put("observedTitle", "ChatGPT").put("observedAt", 1300)
        val evidence = EvidenceRecord(id = "proof", taskId = "conversation", title = "Navigation",
            sourceUrl = url, kind = "BROWSER_APPROVED_NAVIGATION", content = url, summary = "", capturedAt = 1300, metadata = meta.toString())
        val saved = started.snapshot.copy(evidence = listOf(evidence))
        val completed = ActionApprovalLedger.completeVerified(saved, a.id, "evidence:proof", now = 1400)
        return completed.snapshot to requireNotNull(completed.action)
    }

    @Test fun matchingVerifiedEvidenceAllowsDone() {
        val (s, a) = fixture()
        assertNotNull(verifiedActionProof(a, s))
    }

    @Test fun finishedWithoutEvidenceIsNotDone() {
        val (s, a) = fixture()
        assertNull(verifiedActionProof(a, s.copy(evidence = emptyList())))
        assertNull(verifiedActionProof(a.copy(status = "APPROVED"), s))
    }

    @Test fun wrongDestinationEvidenceIsRejected() {
        val (s, a) = fixture()
        val e = s.evidence.single()
        assertNull(verifiedActionProof(a, s.copy(evidence = listOf(e.copy(sourceUrl = "https://example.org/")))))
    }

    @Test fun futureObservationIsRejected() {
        val (s, a) = fixture()
        val e = s.evidence.single()
        val meta = JSONObject(e.metadata).put("observedAt", e.capturedAt + 1)
        assertNull(verifiedActionProof(a, s.copy(evidence = listOf(e.copy(metadata = meta.toString())))))
    }

    @Test fun wrongRunEvidenceIsRejected() {
        val (s, a) = fixture()
        val e = s.evidence.single()
        val meta = JSONObject(e.metadata).put("runId", "different-run")
        assertNull(verifiedActionProof(a, s.copy(evidence = listOf(e.copy(metadata = meta.toString())))))
    }

    @Test fun approvalWithoutExecutionIsNotDone() {
        val (s, a) = fixture()
        assertNull(verifiedActionProof(a.copy(status = "APPROVED"), s))
        assertNull(verifiedActionProof(a.copy(status = "IN_PROGRESS"), s))
    }

    @Test fun uncertainOutcomeDoesNotRetry() {
        val proposal = ActionApprovalLedger.propose(AppSnapshot(), "conversation", "agent-run:run:call",
            runtime, capability, url, "Open", url, now = 1000)
        val a = requireNotNull(proposal.action)
        val approved = ActionApprovalLedger.approve(proposal.snapshot, a.id, a.contentHash, now = 1100)
        val started = ActionApprovalLedger.beginExecution(approved.snapshot, a.id, runtime, capability, url, url, now = 1200)
        assertTrue(started.accepted)
        val review = ActionApprovalLedger.markNeedsReview(started.snapshot, a.id, "Outcome unknown", now = 1300)
        assertTrue(review.accepted)
        assertEquals("NEEDS_REVIEW", review.action?.status)
        assertNull(verifiedActionProof(requireNotNull(review.action), review.snapshot))
        assertFalse(ActionApprovalLedger.beginExecution(review.snapshot, a.id, runtime, capability, url, url, now = 1400).accepted)
    }

    @Test fun rejectedPromptIsNeverSent() {
        val prompt = "Private prompt"
        val proposal = ActionApprovalLedger.propose(AppSnapshot(), "conversation", "agent-run:run:call",
            runtime, "browser.submit_prompt", url, "Send", prompt, now = 1000)
        val a = requireNotNull(proposal.action)
        val rejected = ActionApprovalLedger.reject(proposal.snapshot, a.id, now = 1100)
        assertTrue(rejected.accepted)
        assertFalse(ActionApprovalLedger.beginExecution(rejected.snapshot, a.id, runtime, "browser.submit_prompt", url, prompt, now = 1200).accepted)
    }

    @Test fun explicitGrantValidationRemainsRequired() {
        val proposal = ActionApprovalLedger.propose(AppSnapshot(), "conversation", "agent-run:run:call",
            runtime, capability, url, "Open", url, now = 1000)
        val a = requireNotNull(proposal.action)
        assertFalse(ActionApprovalLedger.beginExecution(proposal.snapshot, a.id, runtime, capability, url, url, now = 1100).accepted)
        val approved = ActionApprovalLedger.approve(proposal.snapshot, a.id, a.contentHash, now = 1100)
        assertFalse(ActionApprovalLedger.beginExecution(approved.snapshot, a.id, runtime, capability, "https://example.org/", url, now = 1200).accepted)
    }
}
