package app.memo.android.ai

import app.memo.android.browser.BrowserModelProviders
import app.memo.android.orchestration.AgentPreModelRoute
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserActionRequestRouterTest {
    @Test
    fun exactYusufRequestRoutesBeforeModelWithExactTopicPrompt() {
        val route = BrowserActionRequestRouter.resolve(
            "Can you chat with ChatGPT about the meaning of life?",
            BrowserModelProviders.all
        ) as AgentPreModelRoute.ToolCalls

        assertEquals(2, route.calls.size)
        assertEquals("browser.open_proposed_destination", route.calls[0].capabilityId)
        assertEquals("https://chatgpt.com/", JSONObject(route.calls[0].argumentsJson).getString("url"))
        assertEquals("browser.submit_prompt", route.calls[1].capabilityId)
        assertEquals("Let's discuss the meaning of life.", JSONObject(route.calls[1].argumentsJson).getString("prompt"))
    }

    @Test
    fun chatAskVisitOpenAndOtherRegisteredProvidersResolveFromRegistry() {
        val requests = listOf(
            "Chat with ChatGPT about history" to "chatgpt",
            "Ask Claude about the causes of inflation" to "claude",
            "Visit Gemini" to "gemini",
            "Open Grok" to "grok",
            "Talk to DeepSeek about Kotlin" to "deepseek",
            "Message Perplexity about this source" to "perplexity",
            "Use Mistral" to "mistral",
            "Go to Copilot" to "copilot"
        )
        requests.forEach { (request, providerId) ->
            val route = BrowserActionRequestRouter.resolve(request, BrowserModelProviders.all)
                as AgentPreModelRoute.ToolCalls
            val url = JSONObject(route.calls.first().argumentsJson).getString("url")
            assertEquals(providerId, BrowserModelProviders.all.single { it.id == providerId }.id)
            assertEquals(BrowserModelProviders.get(providerId)!!.startUrl, url)
        }

        val directAsk = BrowserActionRequestRouter.resolve(
            "Ask ChatGPT what is the meaning of life?",
            BrowserModelProviders.all
        ) as AgentPreModelRoute.ToolCalls
        assertEquals("what is the meaning of life?", JSONObject(directAsk.calls[1].argumentsJson).getString("prompt"))
    }

    @Test
    fun turkishAndPolishActionFormsResolve() {
        val turkish = BrowserActionRequestRouter.resolve(
            "ChatGPT ile konuş, hayatın anlamı hakkında",
            BrowserModelProviders.all
        ) as AgentPreModelRoute.ToolCalls
        assertEquals("Let's discuss hayatın anlamı.", JSONObject(turkish.calls[1].argumentsJson).getString("prompt"))

        val turkishAsk = BrowserActionRequestRouter.resolve(
            "ChatGPT'ye hayatın anlamını sor",
            BrowserModelProviders.all
        ) as AgentPreModelRoute.ToolCalls
        assertEquals("Let's discuss hayatın anlamını.", JSONObject(turkishAsk.calls[1].argumentsJson).getString("prompt"))

        val polish = BrowserActionRequestRouter.resolve(
            "Porozmawiaj z Claude o sensie życia",
            BrowserModelProviders.all
        ) as AgentPreModelRoute.ToolCalls
        assertEquals("Let's discuss sensie życia.", JSONObject(polish.calls[1].argumentsJson).getString("prompt"))
    }

    @Test
    fun discussionAndOrdinaryQuestionDoNotRoute() {
        assertTrue(BrowserActionRequestRouter.resolve("What do you think about ChatGPT?", BrowserModelProviders.all) is AgentPreModelRoute.Blocked)
        assertNull(BrowserActionRequestRouter.resolve("Explain the meaning of life", BrowserModelProviders.all))
    }

    @Test
    fun providerQuestionsCannotReachToolCapableModel() {
        listOf("What is ChatGPT?", "Co to jest ChatGPT?", "ChatGPT nedir?").forEach {
            assertTrue(it, BrowserActionRequestRouter.resolve(it, BrowserModelProviders.all) is AgentPreModelRoute.Blocked)
        }
    }

    @Test
    fun negatedVisitDoesNotNavigate() {
        assertTrue(BrowserActionRequestRouter.resolve("Don't visit ChatGPT", BrowserModelProviders.all) is AgentPreModelRoute.Blocked)
    }

    @Test
    fun pastVisitDoesNotNavigate() {
        assertTrue(BrowserActionRequestRouter.resolve("I visited ChatGPT yesterday", BrowserModelProviders.all) is AgentPreModelRoute.Blocked)
    }

    @Test
    fun quotedActionDoesNotNavigate() {
        assertTrue(BrowserActionRequestRouter.resolve("What does \"visit ChatGPT\" mean?", BrowserModelProviders.all) is AgentPreModelRoute.Blocked)
    }

    @Test
    fun multilingualNonInstructionsNeverReachModel() {
        listOf(
            "Nie otwórz ChatGPT", "Nie otwieraj ChatGPT",
            "Otworzyłem ChatGPT wczoraj", "Co znaczy \"otwórz ChatGPT\"?",
            "ChatGPT'yi açma", "ChatGPT'yi açtım", "ChatGPT ile konuşmadım",
            "What does visit ChatGPT mean?", "I asked ChatGPT yesterday"
        ).forEach { request ->
            assertTrue(request, BrowserActionRequestRouter.resolve(request, BrowserModelProviders.all) is AgentPreModelRoute.Blocked)
        }
    }

    @Test
    fun unknownDestinationRequiresAddress() {
        val route = BrowserActionRequestRouter.resolve("Visit an unknown service", BrowserModelProviders.all)
        assertTrue(route is AgentPreModelRoute.Blocked)
    }

    @Test
    fun affirmativeVisitRequiresExactApproval() {
        val route = BrowserActionRequestRouter.resolve("Can you visit ChatGPT?", BrowserModelProviders.all)
        assertTrue(route is AgentPreModelRoute.ToolCalls)
        val calls = (route as AgentPreModelRoute.ToolCalls).calls
        assertEquals(1, calls.size)
        assertEquals("browser.open_proposed_destination", calls.single().capabilityId)
        assertEquals("https://chatgpt.com/", JSONObject(calls.single().argumentsJson).getString("url"))
    }

    @Test
    fun explicitHttpsUrlRoutesButNonHttpsUrlIsBlocked() {
        val route = BrowserActionRequestRouter.resolve(
            "Open https://example.org/research",
            BrowserModelProviders.all
        ) as AgentPreModelRoute.ToolCalls
        assertEquals("https://example.org/research", JSONObject(route.calls.first().argumentsJson).getString("url"))

        val bareDomain = BrowserActionRequestRouter.resolve(
            "Visit example.org/research",
            BrowserModelProviders.all
        ) as AgentPreModelRoute.ToolCalls
        assertEquals("https://example.org/research", JSONObject(bareDomain.calls.first().argumentsJson).getString("url"))

        val blocked = BrowserActionRequestRouter.resolve(
            "Open http://example.org",
            BrowserModelProviders.all
        )
        assertTrue(blocked is AgentPreModelRoute.Blocked)
        assertFalse(blocked is AgentPreModelRoute.ToolCalls)
        assertTrue(
            BrowserActionRequestRouter.resolve("Open ftp://example.org", BrowserModelProviders.all)
                is AgentPreModelRoute.Blocked
        )

        val ambiguous = BrowserActionRequestRouter.resolve(
            "Open https://example.org and https://example.net",
            BrowserModelProviders.all
        )
        assertTrue(ambiguous is AgentPreModelRoute.Blocked)
    }

    @Test fun ambiguousDestinationBlocks() {
        val route = BrowserActionRequestRouter.resolve("Visit ChatGPT and Claude", BrowserModelProviders.all)
        assertTrue(route is AgentPreModelRoute.Blocked)
    }

    @Test fun invalidUrlBlocksBeforeInference() {
        listOf("Open http://example.org", "Open https://127.0.0.1/").forEach {
            assertTrue(it, BrowserActionRequestRouter.resolve(it, BrowserModelProviders.all) is AgentPreModelRoute.Blocked)
        }
    }
}
