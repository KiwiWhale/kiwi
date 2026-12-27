package io.github.kiwiwhale.kiwi.test

import io.github.kiwiwhale.kiwi.discord.http.HttpCall
import io.github.kiwiwhale.kiwi.discord.http.HttpReply
import io.github.kiwiwhale.kiwi.discord.http.HttpTransport
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.concurrent.CopyOnWriteArrayList

/** Records REST calls instead of sending them. */
class FakeDiscord : HttpTransport {
    val calls = CopyOnWriteArrayList<HttpCall>()
    private val stubs = CopyOnWriteArrayList<Triple<String, String, HttpReply>>()

    /** Answers [method] calls whose path ends with [path], for REST reads such as `client.history`. */
    fun stub(method: String, path: String, body: String, status: Int = 200) {
        stubs.add(0, Triple(method, path, HttpReply(status, body)))
    }

    override suspend fun send(call: HttpCall): HttpReply {
        calls.add(call)
        stubs.firstOrNull { (method, path) -> call.method == method && call.path.substringBefore('?').endsWith(path) }
            ?.let { return it.third }
        return when {
            call.method == "POST" && call.path.substringBefore('?').count { it == '/' } == 3 && call.path.startsWith("/webhooks/") ->
                HttpReply(200, """{"id":"901","channel_id":"300","content":""}""")
            call.path == "/applications/@me" -> HttpReply(200, """{"id":"1"}""")
            call.method == "POST" && call.path.endsWith("/messages") ->
                HttpReply(200, """{"id":"900","channel_id":"300","content":""}""")
            call.path == "/users/@me/channels" -> {
                val to = (Json.parseToJsonElement(call.body!!) as JsonObject)["recipient_id"] as JsonPrimitive
                HttpReply(200, """{"id":"dm-${to.content}"}""")
            }
            else -> HttpReply(204)
        }
    }
}
