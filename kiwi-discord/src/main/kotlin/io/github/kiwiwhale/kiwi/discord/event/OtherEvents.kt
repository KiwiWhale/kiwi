package io.github.kiwiwhale.kiwi.discord.event

import io.github.kiwiwhale.kiwi.discord.entity.SkuSubscription
import io.github.kiwiwhale.kiwi.discord.entity.Integration
import io.github.kiwiwhale.kiwi.discord.entity.Channel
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

data class IntegrationCreate(val guildId: String, val integration: Integration) : DiscordEvent

data class IntegrationUpdate(val guildId: String, val integration: Integration) : DiscordEvent

data class IntegrationDelete(val guildId: String, val integrationId: String) : DiscordEvent

/** The bot's own membership of a thread changed. */
data class ThreadMemberUpdate(val guildId: String, val threadId: String, val userId: String) : DiscordEvent

/** The active threads of channels the bot just got access to. */
data class ThreadListSync(val guildId: String, val threads: List<Channel>) : DiscordEvent

data class SubscriptionCreate(val subscription: SkuSubscription) : DiscordEvent

data class SubscriptionUpdate(val subscription: SkuSubscription) : DiscordEvent

data class SubscriptionDelete(val subscription: SkuSubscription) : DiscordEvent

/** A server changed who may use a command. */
data class CommandPermissionsUpdate(val guildId: String, val commandId: String, val permissions: List<JsonObject>) : DiscordEvent

data class SoundsUpdate(val guildId: String, val sounds: List<SoundboardSound>) : DiscordEvent

data class VoiceStatusUpdate(val guildId: String, val channelId: String, val status: String?) : DiscordEvent
