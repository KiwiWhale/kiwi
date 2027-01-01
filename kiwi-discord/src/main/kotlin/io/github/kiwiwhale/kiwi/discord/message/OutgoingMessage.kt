package io.github.kiwiwhale.kiwi.discord.message

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** A file to send with a message. */
class Upload internal constructor(val name: String, val content: ByteArray, val description: String?) {
    internal var contentType = "application/octet-stream"
}

internal const val MAX_FILES = 10

internal const val VOICE_MESSAGE_FLAG = 1 shl 13

internal const val MAX_UPLOAD_BYTES = 25 * 1024 * 1024

class OutgoingMessage internal constructor(
    internal val json: JsonObject,
    val ephemeral: Boolean,
    internal val files: List<Upload> = emptyList(),
) {
    internal val isVoiceMessage: Boolean
        get() = (json["flags"] as? JsonPrimitive)?.intOrNull?.let { it and VOICE_MESSAGE_FLAG != 0 } == true

    // Turning an existing message into a layout message means clearing what layouts don't allow.
    internal val editJson: JsonObject
        get() = if ("flags" !in json) json
        else JsonObject(json + ("content" to JsonNull) + ("embeds" to JsonArray(emptyList())))
}
