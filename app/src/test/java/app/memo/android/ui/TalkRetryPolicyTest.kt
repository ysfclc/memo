package app.memo.android.ui

import app.memo.android.data.ChatMessageRecord
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TalkRetryPolicyTest {
    private fun message(role: String, content: String, sourceType: String = "NATIVE") =
        ChatMessageRecord(role = role, content = content, sourceType = sourceType)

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
    fun samePromptAfterRecordedFailureReusesTheExistingUserMessage() {
        val messages = listOf(
            message("USER", "Find the supplier"),
            message("SYSTEM", "The model request failed before a response.", "AGENT_FAILED")
        )
        assertFalse(shouldAppendTalkUserMessage(messages, "Find the supplier"))
        assertFalse(shouldAppendTalkUserMessage(messages, "  Find the supplier  "))
    }

    @Test
    fun samePromptAfterErrorWithoutRunRecordCanBeRetriedWithoutDuplication() {
        val messages = listOf(
            message("USER", "Find the supplier"),
            message("SYSTEM", "Network error", "AGENT_ERROR")
        )
        assertFalse(shouldAppendTalkUserMessage(messages, "Find the supplier"))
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
    fun blankPromptNeverCreatesAUserMessage() {
        assertFalse(shouldAppendTalkUserMessage(emptyList(), "   "))
    }
}
