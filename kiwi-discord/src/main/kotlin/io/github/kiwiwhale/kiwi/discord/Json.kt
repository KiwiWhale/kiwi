package io.github.kiwiwhale.kiwi.discord

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.Instant
import java.time.OffsetDateTime

internal fun JsonObject.stringOrNull(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

internal fun JsonObject.string(key: String): String = stringOrNull(key).orEmpty()

internal fun JsonObject.int(key: String): Int? = stringOrNull(key)?.toIntOrNull()

internal fun JsonObject.flag(key: String): Boolean = stringOrNull(key) == "true"

internal fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

internal fun JsonObject.objects(key: String): List<JsonObject> =
    (this[key] as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

internal fun JsonObject.strings(key: String): List<String> =
    (this[key] as? JsonArray)?.filter { it !is JsonNull }?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()

internal fun JsonObject.long(key: String): Long = stringOrNull(key)?.toLongOrNull() ?: 0

internal fun JsonObject.instant(key: String): Instant? =
    stringOrNull(key)?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
