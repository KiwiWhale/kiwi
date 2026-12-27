package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.discord.entity.Template
import io.github.kiwiwhale.kiwi.discord.entity.parseTemplate
import io.github.kiwiwhale.kiwi.discord.internal.obj
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*

/** Server templates. */
sealed interface TemplateApi : DiscordApi {
    suspend fun templates(guildId: String): List<Template> = list("/guilds/$guildId/templates").map(::parseTemplate)

    suspend fun template(code: String): Template = parseTemplate(get("/guilds/templates/$code"))

    suspend fun createTemplate(guildId: String, name: String, description: String? = null): Template =
        parseTemplate(obj("POST", "/guilds/$guildId/templates", buildJsonObject {
            put("name", name)
            description?.let { put("description", it) }
        }))

    suspend fun syncTemplate(guildId: String, code: String) = call("PUT", "/guilds/$guildId/templates/$code")

    suspend fun deleteTemplate(guildId: String, code: String) = call("DELETE", "/guilds/$guildId/templates/$code")

    suspend fun editTemplate(guildId: String, code: String, name: String? = null, description: String? = null) {
        call("PATCH", "/guilds/$guildId/templates/$code", buildJsonObject {
            name?.let { put("name", it) }
            description?.let { put("description", it) }
        })
    }
}
