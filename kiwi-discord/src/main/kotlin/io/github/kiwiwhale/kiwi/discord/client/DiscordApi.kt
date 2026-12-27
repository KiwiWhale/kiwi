package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.bot.Discord
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.string
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*
import java.net.URLEncoder
import java.util.*

/** What every area of [DiscordClient] shares. */
sealed interface DiscordApi

private val DiscordApi.self: DiscordClient
    get() = when (this) {
        is DiscordClient -> this
        else -> error("Only DiscordClient implements DiscordApi")
    }

internal val DiscordApi.rest get() = self.rest

internal val DiscordApi.applicationId get() = self.applicationId

internal val DiscordApi.cache get() = self.cache

internal val DiscordApi.translations get() = self.translations

internal val DiscordApi.directReplies get() = self.directReplies

internal suspend fun DiscordApi.call(method: String, path: String, body: JsonElement? = null, reason: String? = null) {
    rest.request(method, path, body, reason = reason)
}

internal suspend fun DiscordApi.obj(
    method: String, path: String, body: JsonElement? = null, reason: String? = null,
): JsonObject = rest.request(method, path, body, reason = reason) as? JsonObject
    ?: throw KiwiException("Discord returned nothing for $method $path")

internal suspend fun DiscordApi.get(path: String): JsonObject = obj("GET", path)

internal suspend fun DiscordApi.list(path: String): List<JsonObject> =
    (rest.request("GET", path) as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

internal suspend fun DiscordApi.editMember(
    guildId: String, userId: String, key: String, value: JsonElement, reason: String?,
) = call("PATCH", "/guilds/$guildId/members/$userId", JsonObject(mapOf(key to value)), reason)

internal fun DiscordApi.bits(permissions: Set<Permission>): Long = permissions.fold(0L) { all, p -> all or p.bit }

internal fun DiscordApi.positions(id: String, position: Int) = buildJsonArray {
    addJsonObject {
        put("id", id)
        put("position", position)
    }
}

internal fun DiscordApi.encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8).replace("+", "%20")

/** A query string from the parameters that have a value. */
internal fun DiscordApi.query(vararg parameters: Pair<String, Any?>): String {
    val present = parameters.filter { it.second != null }
    if (present.isEmpty()) return ""
    return present.joinToString("&", "?") { "${it.first}=${encode(it.second.toString())}" }
}

internal fun DiscordApi.imageData(bytes: ByteArray): String {
    fun startsWith(vararg head: Int) =
        bytes.size >= head.size && head.indices.all { bytes[it] == head[it].toByte() }
    val type = when {
        startsWith(0x89, 0x50, 0x4E, 0x47) -> "png"
        startsWith(0xFF, 0xD8) -> "jpeg"
        startsWith(0x47, 0x49, 0x46) -> "gif"
        startsWith(0x52, 0x49, 0x46, 0x46) -> "webp"
        else -> throw KiwiException("The image must be PNG, JPEG, GIF or WebP")
    }
    return "data:image/$type;base64," + Base64.getEncoder().encodeToString(bytes)
}
