package app.memo.android.ai

import app.memo.android.context.ContextCandidate
import app.memo.android.orchestration.AgentPreModelRoute
import org.junit.Assert.*
import org.junit.Test

class BrowserContextIsolationTest {
    @Test fun navigationDoesNotIncludePrivateContext() {
        val secret = "PRIVATE_SENTINEL_7d2c"
        val request = MemoExecutionRequest(
            runId = "run", conversationId = "conversation", sourceMessageId = "message",
            goal = "Can you visit ChatGPT?", conversationContext = secret, sourceExcerpt = secret,
            selectedModelId = "local:test", allowRemote = false, language = "EN",
            contextCandidates = listOf(ContextCandidate("id", "NOTE", "private", secret, 1L, secret)),
            profile = MemoExecutionProfile.Talk(true, true)
        )
        val (isolated, route) = isolateBrowserRequest(request)
        assertTrue(route is AgentPreModelRoute.ToolCalls)
        assertEquals("", isolated.conversationContext)
        assertTrue(isolated.contextCandidates.isEmpty())
        assertEquals(request.goal, isolated.sourceExcerpt)
        val profile = isolated.profile as MemoExecutionProfile.Talk
        assertFalse(profile.includeWorkspaceSearch)
        assertFalse(profile.includeBrowserPageContent)
        assertFalse(isolated.toString().contains(secret))
    }
}
