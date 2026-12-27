package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import kotlinx.serialization.json.JsonObject

data class Integration(val id: String, val name: String, val type: String, val enabled: Boolean = true)

data class ApplicationInfo(val id: String, val name: String, val description: String, val ownerId: String?)

internal fun parseIntegration(json: JsonObject) =
    Integration(json.string("id"), json.string("name"), json.string("type"), json.stringOrNull("enabled") != "false")
