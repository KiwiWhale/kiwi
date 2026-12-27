package io.github.kiwiwhale.kiwi.test

import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.entity.Role
import kotlinx.serialization.json.*

data class TestUser(
    val id: String = "100",
    val username: String = "tester",
    val permissions: Set<Permission> = emptySet(),
    /** null simulates a direct message. */
    val guildId: String? = "200",
    /** The language of the user's Discord app. */
    val locale: String = "en-US",
    /** The server roles the user has, for `@RequireRole`. */
    val roles: List<Role> = emptyList(),
)
