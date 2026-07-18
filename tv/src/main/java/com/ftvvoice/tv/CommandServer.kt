package com.ftvvoice.tv

import fi.iki.elonen.NanoHTTPD
import org.json.JSONObject

/**
 * Tiny HTTP server the phone app talks to.
 *
 *   GET  /            -> {"status":"ok"}                (used by the phone to verify the IP)
 *   POST /command     -> body: {"action":"open"|"search","app":"netflix","query":"stranger things"}
 */
class CommandServer(
    port: Int,
    private val executor: CommandExecutor,
    private val onCommand: (String) -> Unit,
) : NanoHTTPD(port) {

    override fun serve(session: IHTTPSession): Response {
        return try {
            when {
                session.method == Method.GET ->
                    json("""{"status":"ok","device":"firetv"}""")

                session.method == Method.POST && session.uri == "/command" -> {
                    val body = HashMap<String, String>()
                    session.parseBody(body)
                    val json = JSONObject(body["postData"] ?: "{}")
                    val action = json.optString("action", "open")
                    val app = json.optString("app", "")
                    val query = json.optString("query", "")

                    onCommand("$action ${if (app.isNotEmpty()) "[$app]" else ""} $query".trim())
                    val result = executor.execute(action, app, query)
                    json("""{"status":"${if (result) "executed" else "failed"}"}""")
                }

                else -> newFixedLengthResponse(Response.Status.NOT_FOUND, "application/json", """{"error":"not found"}""")
            }
        } catch (e: Exception) {
            newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "application/json", """{"error":"${e.message}"}""")
        }
    }

    private fun json(body: String) = newFixedLengthResponse(Response.Status.OK, "application/json", body)
}
