package app.memo.android.ai

import app.memo.android.browser.BrowserModelProvider
import app.memo.android.orchestration.AgentPreModelRoute
import app.memo.android.orchestration.AgentPreModelToolCall
import app.memo.android.runtime.BrowserUrlPolicy
import java.net.URI
import java.util.Locale

/**
 * Deterministic Talk-only resolver for explicit browser interaction requests.
 * The provider catalogue is injected from BrowserModelProviders; this class owns no provider list.
 */
internal object BrowserActionRequestRouter {
    private val actionVerb = Regex(
        """(?i)(?:\b(?:visit|open|go\s+to|chat\s+with|talk\s+to|ask|message|use)\b|\bile\s+(?:konuş|sohbet\s+et)\b|(?:'ye|'ya|'e|'a)\s+.+?\s+sor\b|(?:'yi|'ı|'i|'u|'ü)\s*aç\b|\b(?:otwórz|porozmawiaj\s+z|zapytaj)\b)"""
    )

    fun resolve(goal: String, providers: List<BrowserModelProvider>): AgentPreModelRoute? {
        val request = goal.trim()
        if (request.isBlank()) return null
        val providerMention = providers.any { provider ->
            (provider.hosts + provider.id + provider.label).any { alias ->
                Regex("""(?<![\p{L}\p{N}])${Regex.escape(alias)}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE).containsMatchIn(request)
            }
        }
        val actionMention = actionVerb.containsMatchIn(request) || Regex(
            """(?i)\b(?:visited|opened|asked|messaged|used|talked|chatted|visiting|opening|odwiedziłem|odwiedziłam|otworzyłem|otworzyłam|otwieraj|zapytałem|zapytałam|rozmawiałem|rozmawiałam|açtım|açmadım|açma|açmayın|ziyaret|konuştum|konuşmadım|sordum|açmak|otworzyć|otwierać)\b"""
        ).containsMatchIn(request)
        fun noAction() = AgentPreModelRoute.Blocked(
            "browser.open_proposed_destination",
            "This is not a clear instruction to open a website. No action was taken.",
            "If you want to open a website, give its address or name in a new request."
        )

        // A provider mention is never handed to a tool-capable model as an implicit action.
        // Ordinary unrelated conversation still uses the model.
        if (!actionMention) return if (providerMention) noAction() else null
        if (!providerMention && !request.contains("://") && !actionVerb.containsMatchIn(request)) return null

        // Mentions and past events are not instructions to act.
        val affirmative = Regex(
            """(?i)^(?:(?:can|could|would|will)\s+you\s+|please\s+)?(?:visit|open|go\s+to|chat\s+with|talk\s+to|ask|message|use|otwórz|porozmawiaj\s+z|zapytaj)\b|^[\p{L}\p{N}]+(?:'ye|'ya|'e|'a)\s+.+?\s+sor\b|^[\p{L}\p{N}]+\s+ile\s+(?:konuş|sohbet\s+et)\b"""
        ).containsMatchIn(request)
        val negativeOrQuoted = Regex(
            """(?i)(?:\b(?:not|never|don't|do not|didn't|did not|no|nie|nigdy|niech|sakın|asla)\b|[“”"«»]|\b(?:açma|açmayın|konuşma|sorma|gitme)\b)"""
        ).containsMatchIn(request)
        if (!affirmative || negativeOrQuoted) return noAction()

        val suppliedUrls = Regex("""[a-z][a-z0-9+.-]*://[^\s<>"']+""", RegexOption.IGNORE_CASE)
            .findAll(request).map { it.value.trimEnd('.', ',', ';', ':', '!', '?', ')', ']') }.toList()
        if (suppliedUrls.size > 1) {
            return AgentPreModelRoute.Blocked(
                "browser.open_proposed_destination",
                "The request contains multiple possible web destinations.",
                "Provide one exact public HTTPS destination and retry."
            )
        }
        val bareDomain = Regex("""(?i)\b(?:[a-z0-9-]+\.)+[a-z]{2,}(?:/[^\s<>"']*)?""")
            .find(request)?.value?.trimEnd('.', ',', ';', ':', '!', '?', ')', ']')
        val anyUrl = suppliedUrls.firstOrNull() ?: bareDomain?.let { "https://$it" }
        if (anyUrl != null && suppliedUrls.firstOrNull()?.startsWith("https://", ignoreCase = true) == false) {
            return AgentPreModelRoute.Blocked(
                "browser.open_proposed_destination",
                "Only explicit public HTTPS destinations are supported.",
                "Provide the same destination using HTTPS and retry."
            )
        }
        val explicitUrl = anyUrl
        val providerMatches = providers.filter { provider ->
            val candidates = provider.hosts + provider.id + provider.label
            candidates.any { candidate ->
                val token = Regex.escape(candidate.lowercase(Locale.ROOT))
                Regex("""(?<![\p{L}\p{N}])$token(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
                    .containsMatchIn(request)
            }
        }.distinctBy { it.id }

        val destination = when {
            explicitUrl != null -> {
                val normalized = BrowserUrlPolicy.normalizeHttpsUrl(explicitUrl)
                if (normalized == null) return AgentPreModelRoute.Blocked(
                    "browser.open_proposed_destination",
                    "The supplied HTTPS destination is invalid or not permitted.",
                    "Provide one valid public HTTPS URL and retry."
                )
                normalized
            }
            providerMatches.size == 1 -> providerMatches.single().startUrl
            providerMatches.size > 1 -> return AgentPreModelRoute.Blocked(
                "browser.open_proposed_destination",
                "The request names more than one supported browser service, so the destination is ambiguous.",
                "Name one destination and retry."
            )
            else -> return AgentPreModelRoute.Blocked(
                "browser.open_proposed_destination",
                "I don't know which website you mean.",
                "Paste its address and I'll open it."
            )
        }

        val prompt = extractPrompt(request, providerMatches.singleOrNull())
        val calls = buildList {
            add(AgentPreModelToolCall(
                "browser.open_proposed_destination",
                org.json.JSONObject().put("url", destination).toString()
            ))
            if (!prompt.isNullOrBlank()) {
                add(AgentPreModelToolCall(
                    "browser.submit_prompt",
                    org.json.JSONObject().put("prompt", prompt).toString()
                ))
            }
        }
        val host = runCatching { URI(destination).host.orEmpty() }.getOrDefault(destination)
        val success = if (prompt.isNullOrBlank()) {
            "Opened $host in Memo's visible browser after exact destination approval."
        } else {
            "Opened $host and sent the exact prompt after separate destination and prompt approvals."
        }
        return AgentPreModelRoute.ToolCalls(calls, success)
    }

    private fun extractPrompt(request: String, provider: BrowserModelProvider?): String? {
        val patterns = listOf(
            Regex("""(?i)\b(?:about|regarding|on the topic of|to discuss)\s+(.+?)[?.!]*$"""),
            Regex("""(?i)\bile\s+(?:konuş|sohbet\s+et)[, ]+(.+?)\s+(?:hakkında|konusunda)[?.!]*$"""),
            Regex("""(?i)\b(?:hakkında|konusunda)\s+(.+?)[?.!]*$"""),
            Regex("""(?i)(?:'ye|'ya|'e|'a)\s+(.+?)\s+sor[?.!]*$"""),
            Regex("""(?i)\b(?:o|na temat)\s+(.+?)[?.!]*$"""),
            Regex("""(?i)\b(?:ask|zapytaj)\b[^:]{0,100}:\s*(.+?)[?.!]*$""")
        )
        val raw = patterns.firstNotNullOfOrNull { it.find(request)?.groupValues?.getOrNull(1) }
            ?: provider?.let { known ->
                (known.hosts + known.id + known.label).sortedByDescending { it.length }
                    .firstNotNullOfOrNull { alias ->
                        Regex(
                            """(?i)\b(?:ask|message|use|chat\s+with|talk\s+to|porozmawiaj\s+z|zapytaj)\s+${Regex.escape(alias)}\s+(.+?)[?.!]*$"""
                        ).find(request)?.groupValues?.getOrNull(1)
                    }
            }
            ?: return null
        val topic = raw.trim().trim('"', '\'', '“', '”').trimEnd('?', '!', '.', ' ', ',')
        if (topic.isBlank() || topic.length > 11_970) return null
        return if (Regex("""(?i)^(what|who|where|when|why|how|is|are|can|could|would|ne|nasıl|neden|niçin|co|jak|dlaczego)\b""").containsMatchIn(topic)) {
            topic.trimEnd('?') + "?"
        } else {
            "Let's discuss $topic."
        }
    }
}
