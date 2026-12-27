package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.command.CommandDefinition
import io.github.kiwiwhale.kiwi.discord.command.registrationPayload
import io.github.kiwiwhale.kiwi.discord.http.DiscordHttpException
import io.github.kiwiwhale.kiwi.discord.http.RestClient
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.log.Log
import io.github.kiwiwhale.kiwi.store.Store
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import java.security.MessageDigest

/** Tells Discord which commands the bot has. */
internal class CommandRegistrar(
    private val application: Application,
    private val config: DiscordConfig,
    private val rest: RestClient,
    private val log: Log,
) {
    suspend fun register(applicationId: String, commands: List<CommandDefinition>) {
        // Discord replaces the whole list, so an empty one would delete commands registered elsewhere.
        if (commands.isEmpty()) return
        val guild = config.devGuild
        val path = if (guild == null) "/applications/$applicationId/commands"
        else "/applications/$applicationId/guilds/$guild/commands"
        val payload = JsonArray(registrationPayload(commands, global = guild == null))
        val store = application.container.get<Store>()
        val key = "kiwi.commands.$applicationId" + if (guild == null) "" else ".$guild"
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toString().toByteArray()).joinToString("") { "%02x".format(it) }
        // A server's commands go when the bot is removed from it, so there Discord is asked what it still has.
        if (config.registerOnlyChanges && store[key] == digest && (guild == null || stillThere(path, payload))) {
            log.info("Commands are unchanged, not registering them again")
            return
        }
        try {
            rest.request("PUT", path, payload)
            store[key] = digest
        } catch (e: DiscordHttpException) {
            if (guild == null || e.status != 403) throw e
            throw KiwiException("Cannot register commands in server $guild. Invite the bot with the link above, then start it again", e)
        }
        log.info("Registered ${commands.size} command(s)" + if (guild == null) " globally" else " to guild $guild")
    }

    private suspend fun stillThere(path: String, payload: JsonArray): Boolean {
        fun names(commands: JsonArray) = commands.map {
            val command = it as JsonObject
            "${command.int("type") ?: 1} ${command.stringOrNull("name")}"
        }.sorted()
        val found = try {
            rest.request("GET", path) as? JsonArray
        } catch (_: DiscordHttpException) {
            // Not invited, for one: registering says so in words.
            null
        }
        return found != null && names(found) == names(payload)
    }
}
