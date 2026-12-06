package app.memo.android.ui

import app.memo.android.data.AgentRunRecord
import app.memo.android.data.ChatMessageRecord
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TalkRetryPolicyTest {
    private fun message(role: String, content: String, sourceType: String = "NATIVE", createdAt: Long = 100L) =
        ChatMessageRecord(role = role, content = content, sourceType = sourceType, createdAt = createdAt)

    private fun run(
        status: String,
        toolCalls: Int = 0,
        createdAt: Long = 200L,
        pendingApprovalCallId: String = ""
    ) = AgentRunRecord(
        conversationId = "conversation-1",
        goal = "Find the supplier",
        status = status,
        toolCalls = toolCalls,
        pendingApprovalCallId = pendingApprovalCallId,
        createdAt = createdAt
    )

    @Test
    fun firstMessageAndDifferentPromptAppendNewUserTurn() {
        assertTrue(shouldAppendTalkUserMessage(emptyList(), "Find the supplier"))
        assertTrue(
            shouldAppendTalkUserMessage(
                listOf(message("USER", "Find the supplier"), message("SYSTEM", "Failed", "AGENT_FAILED")),
                "Find another supplier"
            )
        )
    }

    @Test
    fun samePromptAfterRecordedPreResponseFailureReusesTheExistingUserMessage() {
        val messages = listOf(
            message("USER", "Find the supplier"),
            message("SYSTEM", "The model request failed before a response.", "AGENT_FAILED")
        )
        val safeFailure = run(status = "FAILED", toolCalls = 0)
        assertFalse(shouldAppendTalkUserMessage(messages, "Find the supplier", "conversation-1", listOf(safeFailure)))
        assertFalse(shouldAppendTalkUserMessage(messages, "  Find the supplier  ", "conversation-1", listOf(safeFailure)))
    }

    @Test
    fun unmatchedErrorWithoutDurableRunRecordStartsANewTurn() {
        val messages = listOf(
            message("USER", "Find the supplier"),
            message("SYSTEM", "Network error", "AGENT_ERROR")
        )
        assertTrue(shouldAppendTalkUserMessage(messages, "Find the supplier"))
    }

    @Test
    fun samePromptAfterSuccessfulAssistantResponseIsANewTurn() {
        val messages = listOf(
            message("USER", "Find the supplier"),
            message("ASSISTANT", "Here are the results.", "LOCAL")
        )
        assertTrue(shouldAppendTalkUserMessage(messages, "Find the supplier"))
    }

    @Test
    fun cancellationReviewAndPartialExecutionAreNeverTreatedAsSafeRetry() {
        for (status in listOf("AGENT_CANCELLED", "AGENT_NEEDS_REVIEW", "AGENT_ITERATION_LIMIT")) {
            val messages = listOf(
                message("USER", "Update the account"),
                message("SYSTEM", "Execution stopped.", status)
            )
            assertTrue("Expected a distinct turn after $status", shouldAppendTalkUserMessage(messages, "Update the account"))
        }
    }

    @Test
    fun runStatePreventsRetryWhenAnyToolMayHaveStarted() {
        val messages = listOf(message("USER", "Find the supplier"))
        assertTrue(
            shouldAppendTalkUserMessage(
                messages,
                "Find the supplier",
                "conversation-1",
                listOf(run(status = "NEEDS_REVIEW", toolCalls = 1))
            )
        )
    }

    @Test
    fun onlyFailedRunWithNoStartedToolCanBeRetriedInPlace() {
        val messages = listOf(message("USER", "Find the supplier"))
        assertFalse(
            shouldAppendTalkUserMessage(
                messages,
                "Find the supplier",
                "conversation-1",
                listOf(run(status = "FAILED", toolCalls = 0))
            )
        )
        assertTrue(
            shouldAppendTalkUserMessage(
                messages,
                "Find the supplier",
                "conversation-1",
                listOf(run(status = "FAILED", toolCalls = 1))
            )
        )
    }

    @Test
    fun successfulOrInterruptedRunIsNeverReplayedAsTheSameTurn() {
        val messages = listOf(message("USER", "Find the supplier"))
        for (status in listOf("COMPLETED", "LIMIT_REACHED", "CANCELLED", "RUNNING", "WAITING_FOR_APPROVAL")) {
            assertTrue(
                "Expected a new turn for $status",
                shouldAppendTalkUserMessage(
                    messages,
                    "Find the supplier",
                    "conversation-1",
                    listOf(run(status = status))
                )
            )
        }
    }

    @Test
    fun runFromAnotherConversationDoesNotChangeRetryDecision() {
        val messages = listOf(message("USER", "Find the supplier"))
        val unrelated = run(status = "NEEDS_REVIEW", toolCalls = 2).copy(conversationId = "other")
        assertFalse(
            shouldAppendTalkUserMessage(messages, "Find the supplier", "conversation-1", listOf(unrelated))
        )
    }

    @Test
    fun blankPromptNeverCreatesAUserMessage() {
        assertFalse(shouldAppendTalkUserMessage(emptyList(), "   "))
    }
}
