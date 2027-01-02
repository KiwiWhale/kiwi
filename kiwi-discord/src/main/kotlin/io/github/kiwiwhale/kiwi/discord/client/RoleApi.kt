package io.github.kiwiwhale.kiwi.discord.client

import kotlinx.serialization.json.putJsonObject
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

    /** What a role may do in the server, together with @everyone. */
    suspend fun rolePermissions(guildId: String, roleId: String): Set<Permission> =
        permissionSet("/guilds/$guildId/permissions/role/$roleId")

    suspend fun rolePermissionsIn(channelId: String, roleId: String, implicit: Boolean = true): Set<Permission> =
        permissionSet("/channels/$channelId/permissions/role/$roleId" + query("implicit" to implicit.takeUnless { it }))

    /**
     * A gradient from [primary] to [secondary]. The server needs the ENHANCED_ROLE_COLORS feature.
     * Discord accepts [tertiary] only with its own three holographic values.
     */
    suspend fun setRoleColors(
        guildId: String, roleId: String, primary: Int, secondary: Int? = null, tertiary: Int? = null,
        reason: String? = null,
    ): Role = parseRole(
        obj("PATCH", "/guilds/$guildId/roles/$roleId", buildJsonObject {
            putJsonObject("colors") {
                put("primary_color", primary)
                put("secondary_color", secondary)
                put("tertiary_color", tertiary)
            }
        }, reason),
    )
}
