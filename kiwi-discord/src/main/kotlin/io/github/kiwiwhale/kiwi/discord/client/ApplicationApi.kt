package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.discord.bot.Discord
import io.github.kiwiwhale.kiwi.discord.entity.ApplicationInfo
import io.github.kiwiwhale.kiwi.discord.entity.RegisteredCommand
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.entity.parseCommand
import io.github.kiwiwhale.kiwi.discord.entity.parseUser
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*

/** The bot user, the application and its commands. */
sealed interface ApplicationApi : DiscordApi {
    suspend fun me(): User = parseUser(get("/users/@me"))

    /** Discord allows only a few username or avatar changes per hour. */
    suspend fun editMe(username: String? = null, avatar: ByteArray? = null) {
        call("PATCH", "/users/@me", buildJsonObject {
            username?.let { put("username", it) }
            avatar?.let { put("avatar", imageData(it)) }
        })
    }

    suspend fun application(): ApplicationInfo = get("/applications/@me").let {
        ApplicationInfo(
            it.string("id"), it.string("name"), it.string("description"), it.obj("owner")?.stringOrNull("id"),
        )
    }

    suspend fun roleConnectionMetadata(): List<JsonObject> =
        list("/applications/$applicationId/role-connections/metadata")

    suspend fun setRoleConnectionMetadata(records: List<JsonObject>) =
        call("PUT", "/applications/$applicationId/role-connections/metadata", JsonArray(records))

    suspend fun editApplication(description: String) {
        call("PATCH", "/applications/@me", buildJsonObject { put("description", description) })
    }

    /** The registered commands, global ones or those of one server. */
    suspend fun applicationCommands(guildId: String? = null): List<RegisteredCommand> =
        list(commandsPath(guildId)).map(::parseCommand)

    suspend fun deleteApplicationCommand(commandId: String, guildId: String? = null) {
        call("DELETE", "${commandsPath(guildId)}/$commandId")
    }

    /** Who a server's admins let use each command. */
    suspend fun commandPermissions(guildId: String): List<JsonObject> =
        list("/applications/$applicationId/guilds/$guildId/commands/permissions")

    private fun commandsPath(guildId: String?) =
        if (guildId == null) "/applications/$applicationId/commands"
        else "/applications/$applicationId/guilds/$guildId/commands"
}
