package io.github.kiwiwhale.kiwi.discord.event

import io.github.kiwiwhale.kiwi.discord.entity.Entitlement
import io.github.kiwiwhale.kiwi.discord.entity.Presence
import io.github.kiwiwhale.kiwi.discord.entity.SoundboardSound
import io.github.kiwiwhale.kiwi.discord.entity.User
import kotlinx.serialization.json.JsonObject

data class Ready(val user: User, val guildIds: List<String>) : DiscordEvent

/** The connection was picked up where it left off. */
data object Resumed : DiscordEvent

/** The account of the bot changed. */
data class UserUpdate(val user: User) : DiscordEvent

data class SoundCreate(val sound: SoundboardSound) : DiscordEvent

data class SoundUpdate(val sound: SoundboardSound) : DiscordEvent

data class SoundDelete(val soundId: String, val guildId: String) : DiscordEvent

data class PresenceUpdate(val guildId: String, val presence: Presence, val old: Presence? = null) : DiscordEvent

data class EntitlementCreate(val entitlement: Entitlement) : DiscordEvent

data class EntitlementUpdate(val entitlement: Entitlement) : DiscordEvent

data class EntitlementDelete(val entitlement: Entitlement) : DiscordEvent

/** Every dispatch, including ones without a typed class. */
data class RawEvent(val name: String, val data: JsonObject) : DiscordEvent
