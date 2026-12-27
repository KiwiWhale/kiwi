package io.github.kiwiwhale.kiwi.test

import io.github.kiwiwhale.kiwi.discord.http.HttpCall
import kotlinx.serialization.json.*

/** What the user would see after one interaction. */
class Response(val calls: List<HttpCall>) {
    private var message: JsonObject? = null
    private var modal: JsonObject? = null
    private var choiceList: List<String> = emptyList()

    var deferred: Boolean = false
        private set
    var ephemeral: Boolean = false
        private set

    init {
        for (call in calls) {
            val body = call.body?.let { Json.parseToJsonElement(it) as? JsonObject } ?: continue
            if (!call.path.endsWith("/callback")) {
                message = body
                if (call.method == "POST") ephemeral = body.isEphemeral()
                continue
            }
            val data = body["data"] as? JsonObject
            when (body.text("type")) {
                "4", "7" -> {
                    message = data
                    ephemeral = data?.isEphemeral() == true
                }
                "5" -> {
                    deferred = true
                    ephemeral = data?.isEphemeral() == true
                }
                "6" -> deferred = true
                "8" -> choiceList = data?.array("choices").orEmpty().map { it.text("value")!! }
                "9" -> modal = data
            }
        }
    }

    val content: String? get() = message?.text("content")
    val files: List<String> get() = message?.array("attachments").orEmpty().mapNotNull { it.text("filename") }
    val embeds: List<JsonObject> get() = message?.array("embeds").orEmpty()
    val componentIds: List<String> get() = components().mapNotNull { it.text("custom_id") }

    /** The text blocks of a Components V2 message. */
    val texts: List<String>
        get() = components().filter { it.text("type") == "10" }.mapNotNull { it.text("content") }
    val modalId: String? get() = modal?.text("custom_id")
    val choices: List<String> get() = choiceList

    private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.isEphemeral() = (text("flags")?.toInt() ?: 0) and 64 != 0

    private fun components(): List<JsonObject> {
        fun walk(component: JsonObject): List<JsonObject> = buildList {
            add(component)
            component.array("components").forEach { addAll(walk(it)) }
            (component["accessory"] as? JsonObject)?.let { add(it) }
        }
        return message?.array("components").orEmpty().flatMap(::walk)
    }

    private fun JsonObject.array(key: String) = (this[key] as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()
}
