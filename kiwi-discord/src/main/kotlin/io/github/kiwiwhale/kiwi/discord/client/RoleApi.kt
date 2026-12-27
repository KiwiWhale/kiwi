package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.entity.Role
import io.github.kiwiwhale.kiwi.discord.entity.parseRole
import io.github.kiwiwhale.kiwi.discord.internal.int
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Roles. */
sealed interface RoleApi : DiscordApi {
    suspend fun editRole(
        guildId: String, roleId: String, name: String? = null, permissions: Set<Permission>? = null,
        color: Int? = null, hoist: Boolean? = null, mentionable: Boolean? = null, reason: String? = null,
    ) {
        call("PATCH", "/guilds/$guildId/roles/$roleId", buildJsonObject {
            name?.let { put("name", it) }
            permissions?.let { put("permissions", bits(it).toString()) }
            color?.let { put("color", it) }
            hoist?.let { put("hoist", it) }
            mentionable?.let { put("mentionable", it) }
        }, reason)
    }

    /** A higher [position] is a higher rank. */
    suspend fun moveRole(guildId: String, roleId: String, position: Int, reason: String? = null) {
        call("PATCH", "/guilds/$guildId/roles", positions(roleId, position), reason)
    }

    suspend fun role(guildId: String, roleId: String): Role = parseRole(get("/guilds/$guildId/roles/$roleId"))

    /** How many members have each role, by role id. */
    suspend fun roleMemberCounts(guildId: String): Map<String, Int> =
        get("/guilds/$guildId/roles/member-counts").let { json ->
            json.keys.associateWith { json.int(it) ?: 0 }
        }

    suspend fun roles(guildId: String): List<Role> = list("/guilds/$guildId/roles").map(::parseRole)

    suspend fun createRole(
        guildId: String, name: String, permissions: Set<Permission> = emptySet(), reason: String? = null,
    ): Role = parseRole(
        rest.request("POST", "/guilds/$guildId/roles", buildJsonObject {
            put("name", name)
            put("permissions", permissions.fold(0L) { all, p -> all or p.bit }.toString())
        }, reason = reason) as JsonObject,
    )

    suspend fun deleteRole(guildId: String, roleId: String, reason: String? = null) {
        rest.request("DELETE", "/guilds/$guildId/roles/$roleId", reason = reason)
    }

    suspend fun addRole(guildId: String, userId: String, roleId: String, reason: String? = null) {
        rest.request("PUT", "/guilds/$guildId/members/$userId/roles/$roleId", reason = reason)
    }

    suspend fun removeRole(guildId: String, userId: String, roleId: String, reason: String? = null) {
        rest.request("DELETE", "/guilds/$guildId/members/$userId/roles/$roleId", reason = reason)
    }
}
