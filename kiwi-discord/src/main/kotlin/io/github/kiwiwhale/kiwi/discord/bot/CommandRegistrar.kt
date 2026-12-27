package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.command.CommandDefinition
import io.github.kiwiwhale.kiwi.discord.command.registrationPayload
import io.github.kiwiwhale.kiwi.discord.entity.Invite
import io.github.kiwiwhale.kiwi.discord.http.DiscordHttpException
import io.github.kiwiwhale.kiwi.discord.http.RestClient
import io.github.kiwiwhale.kiwi.log.Log
import io.github.kiwiwhale.kiwi.start
import io.github.kiwiwhale.kiwi.store.Store
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import java.security.MessageDigest
import java.util.*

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
        // A server's commands go when the bot is removed from it, so only global ones are left alone.
        val store = application.container.get<Store>()
        val key = "kiwi.commands.$applicationId"
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toString().toByteArray()).joinToString("") { "%02x".format(it) }
        if (guild == null && config.registerOnlyChanges && store[key] == digest) {
            log.info("Commands are unchanged, not registering them again")
            return
        }
        try {
            rest.request("PUT", path, payload)
            if (guild == null) store[key] = digest
        } catch (e: DiscordHttpException) {
            if (guild == null || e.status != 403) throw e
            throw KiwiException("Cannot register commands in server $guild. Invite the bot with the link above, then start it again", e)
        }
        log.info("Registered ${commands.size} command(s)" + if (guild == null) " globally" else " to guild $guild")
    }
}
