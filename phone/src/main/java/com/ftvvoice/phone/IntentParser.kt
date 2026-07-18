package com.ftvvoice.phone

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.models.messages.MessageCreateParams
import org.json.JSONObject

data class TvCommand(val action: String, val app: String, val query: String)

/**
 * Turns a raw transcript ("play stranger things on netflix") into a structured
 * command via Claude. Falls back to a rule-based parser when no API key is set.
 */
class IntentParser(private val anthropicKey: String?) {

    private val client: AnthropicClient? by lazy {
        anthropicKey?.takeIf { it.isNotBlank() }?.let {
            AnthropicOkHttpClient.builder().apiKey(it).build()
        }
    }

    fun parse(transcript: String): TvCommand {
        val c = client ?: return ruleBasedParse(transcript)
        return try {
            val params = MessageCreateParams.builder()
                .model("claude-opus-4-8")
                .maxTokens(256L)
                .system(SYSTEM_PROMPT)
                .addUserMessage(transcript)
                .build()

            val response = c.messages().create(params)
            val text = response.content().stream()
                .flatMap { block -> block.text().stream() }
                .map { it.text() }
                .findFirst().orElse("")

            val json = JSONObject(extractJson(text))
            TvCommand(
                action = json.optString("action", "search"),
                app = json.optString("app", ""),
                query = json.optString("query", transcript),
            )
        } catch (e: Exception) {
            ruleBasedParse(transcript)
        }
    }

    /** Claude sometimes wraps JSON in prose/code fences — pull out the object. */
    private fun extractJson(text: String): String {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        return if (start >= 0 && end > start) text.substring(start, end + 1) else "{}"
    }

    /** Offline fallback: "open netflix", "search cat videos on youtube". */
    private fun ruleBasedParse(t: String): TvCommand {
        val text = t.lowercase().trim()
        val knownApps = listOf(
            "youtube", "netflix", "prime video", "prime", "spotify", "plex",
            "hotstar", "sonyliv", "zee5", "mx player", "vlc", "kodi"
        )
        val app = knownApps.firstOrNull { text.contains(it) } ?: ""

        val openWords = listOf("open ", "launch ", "start ", "go to ")
        if (openWords.any { text.startsWith(it) } && app.isNotEmpty()) {
            return TvCommand("open", app, "")
        }

        var query = text
        for (w in listOf("search for ", "search ", "play ", "find ", "watch ")) {
            if (query.startsWith(w)) { query = query.removePrefix(w); break }
        }
        if (app.isNotEmpty()) {
            query = query.replace(Regex("\\s*(on|in)\\s+$app\\s*$"), "").replace(app, "").trim()
        }
        return TvCommand(if (query.isEmpty()) "open" else "search", app, query)
    }

    companion object {
        private val SYSTEM_PROMPT = """
            You convert voice commands for a Fire TV into JSON. Respond with ONLY a JSON object,
            no prose, in this shape:
            {"action": "open" | "search", "app": "<app name or empty string>", "query": "<search text or empty string>"}

            Rules:
            - "play X on netflix" -> {"action":"search","app":"netflix","query":"X"}
            - "open youtube" -> {"action":"open","app":"youtube","query":""}
            - "search for X" (no app named) -> {"action":"search","app":"","query":"X"}
            - Normalize app names to lowercase: youtube, netflix, prime video, spotify, plex,
              hotstar, sonyliv, zee5, mx player, vlc, kodi.
            - Fix obvious speech-to-text errors in titles (e.g. "strange or things" -> "stranger things").
        """.trimIndent()
    }
}
