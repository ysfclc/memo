package app.memo.android.ui

import app.memo.android.data.AgentRunRecord
import app.memo.android.data.ChatMessageRecord

/**
 * Avoids duplicating a Talk user message when retrying a request that failed before producing
 * an assistant response. Cancellation, review pauses and partial execution remain distinct turns.
 */
internal fun shouldAppendTalkUserMessage(
    messages: List<ChatMessageRecord>,
    userText: String,
    conversationId: String = "",
    agentRuns: List<AgentRunRecord> = emptyList()
): Boolean {
    val normalizedText = userText.trim()
    if (normalizedText.isBlank()) return false

    val lastUserIndex = messages.indexOfLast { it.role == "USER" }
    if (lastUserIndex < 0) return true

    val lastUser = messages[lastUserIndex]
    if (lastUser.content.trim() != normalizedText) return true

    val matchingRun = agentRuns
        .asSequence()
        .filter {
            (conversationId.isBlank() || it.conversationId == conversationId) &&
                it.goal.trim() == normalizedText &&
                it.createdAt >= lastUser.createdAt
        }
        .maxByOrNull { it.createdAt }
    if (matchingRun != null) {
        val safePreResponseFailure = matchingRun.status == "FAILED" &&
            matchingRun.toolCalls == 0 &&
            matchingRun.pendingApprovalCallId.isBlank()
        if (!safePreResponseFailure) return true
    }

    val trailingMessages = messages.drop(lastUserIndex + 1)
    val retryableFailure = trailingMessages.isEmpty() || trailingMessages.all { message ->
        message.role == "SYSTEM" && message.sourceType in RETRYABLE_TALK_FAILURE_TYPES
    }
    return !retryableFailure
}

private val RETRYABLE_TALK_FAILURE_TYPES = setOf(
    "ERROR",
    "AGENT_ERROR",
    "AGENT_FAILED"
)
