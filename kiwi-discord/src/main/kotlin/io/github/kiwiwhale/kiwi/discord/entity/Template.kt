package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import kotlinx.serialization.json.JsonObject

data class Template(val code: String, val name: String, val description: String?, val usageCount: Int)

data class VoiceRegion(val id: String, val name: String, val optimal: Boolean)

internal fun parseTemplate(json: JsonObject) = Template(
    json.string("code"), json.string("name"), json.stringOrNull("description"), json.int("usage_count") ?: 0,
)
