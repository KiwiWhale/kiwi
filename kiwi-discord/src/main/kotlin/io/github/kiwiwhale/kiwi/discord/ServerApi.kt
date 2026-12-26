package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.http.RestClient
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.URLEncoder
import java.time.Instant
import java.util.Base64
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/** Server settings and everything that isn't a message or a channel. Used through [DiscordClient]. */
abstract class ServerApi internal constructor(internal val rest: RestClient) {
    @Volatile
    internal var applicationId = ""

    // Bot and application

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

    suspend fun myGuildIds(): List<String> = list("/users/@me/guilds").map { it.string("id") }

    // Server

    suspend fun editGuild(guildId: String, name: String? = null, description: String? = null, reason: String? = null) {
        call("PATCH", "/guilds/$guildId", buildJsonObject {
            name?.let { put("name", it) }
            description?.let { put("description", it) }
        }, reason)
    }

    suspend fun leaveGuild(guildId: String) {
        call("DELETE", "/users/@me/guilds/$guildId")
    }

    /** The custom invite code of a boosted server, or null. */
    suspend fun vanityCode(guildId: String): String? = get("/guilds/$guildId/vanity-url").stringOrNull("code")

    suspend fun integrations(guildId: String): List<Integration> =
        list("/guilds/$guildId/integrations").map(::parseIntegration)

    suspend fun deleteIntegration(guildId: String, integrationId: String, reason: String? = null) {
        call("DELETE", "/guilds/$guildId/integrations/$integrationId", reason = reason)
    }

    /** Newest first. */
    suspend fun auditLog(
        guildId: String, userId: String? = null, action: Int? = null, limit: Int = 50, before: String? = null,
    ): List<AuditLogEntry> {
        val query = query("limit" to limit, "user_id" to userId, "action_type" to action, "before" to before)
        return get("/guilds/$guildId/audit-logs$query").objects("audit_log_entries").map(::parseAuditLogEntry)
    }

    // Members

    /** Pages through members by id. Needs the GUILD_MEMBERS intent enabled for the application. */
    suspend fun members(guildId: String, limit: Int = 100, after: String? = null): List<Member> =
        list("/guilds/$guildId/members${query("limit" to limit, "after" to after)}")
            .map { parseMember(it, guildId = guildId) }

    /** Members whose name starts with [query]. */
    suspend fun searchMembers(guildId: String, query: String, limit: Int = 25): List<Member> =
        list("/guilds/$guildId/members/search${query("query" to query, "limit" to limit)}")
            .map { parseMember(it, guildId = guildId) }

    suspend fun setRoles(guildId: String, userId: String, roleIds: List<String>, reason: String? = null) {
        editMember(guildId, userId, "roles", buildJsonArray { roleIds.forEach { add(it) } }, reason)
    }

    /** Moves a member between voice channels. null disconnects them. */
    suspend fun moveMember(guildId: String, userId: String, channelId: String?, reason: String? = null) {
        editMember(guildId, userId, "channel_id", channelId?.let(::JsonPrimitive) ?: JsonNull, reason)
    }

    suspend fun serverMute(guildId: String, userId: String, muted: Boolean, reason: String? = null) {
        editMember(guildId, userId, "mute", JsonPrimitive(muted), reason)
    }

    suspend fun serverDeafen(guildId: String, userId: String, deafened: Boolean, reason: String? = null) {
        editMember(guildId, userId, "deaf", JsonPrimitive(deafened), reason)
    }

    /** The bot's own nickname in one server. */
    suspend fun setMyNickname(guildId: String, nick: String?, reason: String? = null) {
        editMember(guildId, "@me", "nick", nick?.let(::JsonPrimitive) ?: JsonNull, reason)
    }

    // Bans and pruning

    suspend fun bans(guildId: String, limit: Int = 100, after: String? = null): List<Ban> =
        list("/guilds/$guildId/bans${query("limit" to limit, "after" to after)}").map(::parseBan)

    suspend fun banOf(guildId: String, userId: String): Ban? =
        try {
            parseBan(get("/guilds/$guildId/bans/$userId"))
        } catch (e: io.github.kiwiwhale.kiwi.discord.http.DiscordHttpException) {
            if (e.status != 404) throw e
            null
        }

    /** Bans up to 200 users at once. */
    suspend fun bulkBan(
        guildId: String, userIds: List<String>, reason: String? = null, deleteMessages: Duration = Duration.ZERO,
    ) {
        if (userIds.size !in 1..200) throw KiwiException("bulkBan takes 1 to 200 users")
        call("POST", "/guilds/$guildId/bulk-ban", buildJsonObject {
            putJsonArray("user_ids") { userIds.forEach { add(it) } }
            put("delete_message_seconds", deleteMessages.inWholeSeconds)
        }, reason)
    }

    /** How many members [prune] would remove. */
    suspend fun pruneCount(guildId: String, days: Int = 7): Int =
        get("/guilds/$guildId/prune?days=$days").int("pruned") ?: 0

    /** Kicks members who have been inactive for [days] and have no roles. */
    suspend fun prune(guildId: String, days: Int = 7, reason: String? = null) {
        call("POST", "/guilds/$guildId/prune", buildJsonObject {
            put("days", days)
            put("compute_prune_count", false)
        }, reason)
    }

    // Roles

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

    // Emojis and stickers

    suspend fun emojis(guildId: String): List<Emoji> = list("/guilds/$guildId/emojis").map(::parseEmoji)

    /** [image] is PNG, JPEG, GIF or WebP, at most 256 KiB. */
    suspend fun createEmoji(guildId: String, name: String, image: ByteArray, reason: String? = null): Emoji =
        parseEmoji(obj("POST", "/guilds/$guildId/emojis", emojiBody(name, image), reason))

    suspend fun renameEmoji(guildId: String, emojiId: String, name: String, reason: String? = null) {
        call("PATCH", "/guilds/$guildId/emojis/$emojiId", buildJsonObject { put("name", name) }, reason)
    }

    suspend fun deleteEmoji(guildId: String, emojiId: String, reason: String? = null) {
        call("DELETE", "/guilds/$guildId/emojis/$emojiId", reason = reason)
    }

    /** Emojis that belong to the bot and work in every server. */
    suspend fun applicationEmojis(): List<Emoji> =
        get("/applications/$applicationId/emojis").objects("items").map(::parseEmoji)

    suspend fun createApplicationEmoji(name: String, image: ByteArray): Emoji =
        parseEmoji(obj("POST", "/applications/$applicationId/emojis", emojiBody(name, image)))

    suspend fun deleteApplicationEmoji(emojiId: String) {
        call("DELETE", "/applications/$applicationId/emojis/$emojiId")
    }

    suspend fun stickers(guildId: String): List<Sticker> = list("/guilds/$guildId/stickers").map(::parseSticker)

    suspend fun editSticker(
        guildId: String, stickerId: String, name: String? = null, description: String? = null, tags: String? = null,
        reason: String? = null,
    ) {
        call("PATCH", "/guilds/$guildId/stickers/$stickerId", buildJsonObject {
            name?.let { put("name", it) }
            description?.let { put("description", it) }
            tags?.let { put("tags", it) }
        }, reason)
    }

    suspend fun deleteSticker(guildId: String, stickerId: String, reason: String? = null) {
        call("DELETE", "/guilds/$guildId/stickers/$stickerId", reason = reason)
    }

    /** [file] is PNG, APNG, GIF or Lottie JSON, at most 512 KiB. [tags] is the emoji it is filed under. */
    suspend fun createSticker(
        guildId: String, name: String, tags: String, file: Upload, description: String = "", reason: String? = null,
    ): Sticker {
        val form = mapOf("name" to name, "description" to description, "tags" to tags)
        val reply = rest.request("POST", "/guilds/$guildId/stickers", files = listOf(file), reason = reason, form = form)
        return parseSticker(reply as? JsonObject ?: throw KiwiException("Discord returned no sticker"))
    }

    // Soundboard

    suspend fun defaultSounds(): List<SoundboardSound> = list("/soundboard-default-sounds").map(::parseSound)

    suspend fun sounds(guildId: String): List<SoundboardSound> =
        get("/guilds/$guildId/soundboard-sounds").objects("items").map(::parseSound)

    /** [audio] is MP3 or Ogg, at most 512 KiB and 5.2 seconds. */
    suspend fun createSound(
        guildId: String, name: String, audio: ByteArray, volume: Double = 1.0, emoji: String? = null,
        reason: String? = null,
    ): SoundboardSound = parseSound(obj("POST", "/guilds/$guildId/soundboard-sounds", buildJsonObject {
        put("name", name)
        put("sound", audioData(audio))
        put("volume", volume)
        emoji?.let { put("emoji_name", it) }
    }, reason))

    suspend fun editSound(
        guildId: String, soundId: String, name: String? = null, volume: Double? = null, reason: String? = null,
    ) {
        call("PATCH", "/guilds/$guildId/soundboard-sounds/$soundId", buildJsonObject {
            name?.let { put("name", it) }
            volume?.let { put("volume", it) }
        }, reason)
    }

    suspend fun deleteSound(guildId: String, soundId: String, reason: String? = null) {
        call("DELETE", "/guilds/$guildId/soundboard-sounds/$soundId", reason = reason)
    }

    /** Plays a sound in a voice channel the bot is connected to. */
    suspend fun playSound(channelId: String, sound: SoundboardSound) {
        call("POST", "/channels/$channelId/send-soundboard-sound", buildJsonObject {
            put("sound_id", sound.id)
            sound.guildId?.let { put("source_guild_id", it) }
        })
    }

    // Templates

    suspend fun templates(guildId: String): List<Template> = list("/guilds/$guildId/templates").map(::parseTemplate)

    suspend fun template(code: String): Template = parseTemplate(get("/guilds/templates/$code"))

    suspend fun createTemplate(guildId: String, name: String, description: String? = null): Template =
        parseTemplate(obj("POST", "/guilds/$guildId/templates", buildJsonObject {
            put("name", name)
            description?.let { put("description", it) }
        }))

    suspend fun syncTemplate(guildId: String, code: String) = call("PUT", "/guilds/$guildId/templates/$code")

    suspend fun deleteTemplate(guildId: String, code: String) = call("DELETE", "/guilds/$guildId/templates/$code")

    // Welcome screen, widget, onboarding. These return Discord's JSON as it is.

    suspend fun welcomeScreen(guildId: String): JsonObject = get("/guilds/$guildId/welcome-screen")

    suspend fun editWelcomeScreen(guildId: String, settings: JsonObject, reason: String? = null) =
        call("PATCH", "/guilds/$guildId/welcome-screen", settings, reason)

    suspend fun widget(guildId: String): JsonObject = get("/guilds/$guildId/widget")

    suspend fun editWidget(guildId: String, enabled: Boolean, channelId: String? = null, reason: String? = null) {
        call("PATCH", "/guilds/$guildId/widget", buildJsonObject {
            put("enabled", enabled)
            channelId?.let { put("channel_id", it) }
        }, reason)
    }

    suspend fun onboarding(guildId: String): JsonObject = get("/guilds/$guildId/onboarding")

    suspend fun editOnboarding(guildId: String, settings: JsonObject, reason: String? = null) =
        call("PUT", "/guilds/$guildId/onboarding", settings, reason)

    suspend fun guildPreview(guildId: String): JsonObject = get("/guilds/$guildId/preview")

    suspend fun roleConnectionMetadata(): List<JsonObject> =
        list("/applications/$applicationId/role-connections/metadata")

    suspend fun setRoleConnectionMetadata(records: List<JsonObject>) =
        call("PUT", "/applications/$applicationId/role-connections/metadata", JsonArray(records))

    // Users and voice channels

    suspend fun voiceRegions(): List<VoiceRegion> = list("/voice/regions").map {
        VoiceRegion(it.string("id"), it.string("name"), it.flag("optimal"))
    }

    /** The line shown under a voice channel's name. An empty text removes it. */
    suspend fun setVoiceStatus(channelId: String, status: String) =
        call("PUT", "/channels/$channelId/voice-status", buildJsonObject { put("status", status) })

    /** Lets the bot, or [userId], speak in a stage channel or sends them back to the audience. */
    suspend fun setStageSpeaker(guildId: String, channelId: String, speaker: Boolean, userId: String = "@me") {
        call("PATCH", "/guilds/$guildId/voice-states/$userId", buildJsonObject {
            put("channel_id", channelId)
            put("suppress", !speaker)
        })
    }

    // Scheduled events

    suspend fun scheduledEvents(guildId: String): List<ScheduledEvent> =
        list("/guilds/$guildId/scheduled-events?with_user_count=true").map(::parseScheduledEvent)

    suspend fun scheduledEvent(guildId: String, eventId: String): ScheduledEvent =
        parseScheduledEvent(get("/guilds/$guildId/scheduled-events/$eventId?with_user_count=true"))

    /** An event somewhere outside Discord. */
    suspend fun createExternalEvent(
        guildId: String, name: String, location: String, startsAt: Instant, endsAt: Instant,
        description: String? = null, reason: String? = null,
    ): ScheduledEvent = createEvent(guildId, name, 3, startsAt, description, reason) {
        put("scheduled_end_time", endsAt.toString())
        putJsonObject("entity_metadata") { put("location", location) }
    }

    /** An event in a voice channel, or a stage channel when [stage] is true. */
    suspend fun createVoiceEvent(
        guildId: String, name: String, channelId: String, startsAt: Instant,
        description: String? = null, stage: Boolean = false, reason: String? = null,
    ): ScheduledEvent = createEvent(guildId, name, if (stage) 1 else 2, startsAt, description, reason) {
        put("channel_id", channelId)
    }

    suspend fun editEvent(
        guildId: String, eventId: String, name: String? = null, description: String? = null,
        startsAt: Instant? = null, status: EventStatus? = null, reason: String? = null,
    ) {
        call("PATCH", "/guilds/$guildId/scheduled-events/$eventId", buildJsonObject {
            name?.let { put("name", it) }
            description?.let { put("description", it) }
            startsAt?.let { put("scheduled_start_time", it.toString()) }
            status?.let { put("status", it.code) }
        }, reason)
    }

    suspend fun deleteEvent(guildId: String, eventId: String) {
        call("DELETE", "/guilds/$guildId/scheduled-events/$eventId")
    }

    /** People who marked themselves interested. */
    suspend fun eventUsers(guildId: String, eventId: String, limit: Int = 100): List<User> =
        list("/guilds/$guildId/scheduled-events/$eventId/users?limit=$limit")
            .mapNotNull { it.obj("user")?.let(::parseUser) }

    // AutoMod

    suspend fun autoModRules(guildId: String): List<AutoModRule> =
        list("/guilds/$guildId/auto-moderation/rules").map(::parseAutoModRule)

    /** Blocks messages containing any of [keywords], and optionally reports them to [alertChannelId]. */
    suspend fun createKeywordRule(
        guildId: String, name: String, keywords: List<String>, alertChannelId: String? = null,
        reason: String? = null,
    ): AutoModRule = parseAutoModRule(
        obj("POST", "/guilds/$guildId/auto-moderation/rules", buildJsonObject {
            put("name", name)
            put("event_type", 1)
            put("trigger_type", 1)
            putJsonObject("trigger_metadata") { putJsonArray("keyword_filter") { keywords.forEach { add(it) } } }
            putJsonArray("actions") {
                addJsonObject { put("type", 1) }
                if (alertChannelId != null) addJsonObject {
                    put("type", 2)
                    putJsonObject("metadata") { put("channel_id", alertChannelId) }
                }
            }
            put("enabled", true)
        }, reason),
    )

    suspend fun setRuleEnabled(guildId: String, ruleId: String, enabled: Boolean, reason: String? = null) {
        val body = buildJsonObject { put("enabled", enabled) }
        call("PATCH", "/guilds/$guildId/auto-moderation/rules/$ruleId", body, reason)
    }

    suspend fun deleteRule(guildId: String, ruleId: String, reason: String? = null) {
        call("DELETE", "/guilds/$guildId/auto-moderation/rules/$ruleId", reason = reason)
    }

    // Invites

    suspend fun invites(guildId: String): List<Invite> = list("/guilds/$guildId/invites").map(::parseInvite)

    suspend fun invite(code: String): Invite = parseInvite(get("/invites/$code"))

    /** [maxAge] of zero never expires, and [maxUses] of zero is unlimited. */
    suspend fun createInvite(
        channelId: String, maxAge: Duration = 24.hours, maxUses: Int = 0, temporary: Boolean = false,
        reason: String? = null,
    ): Invite {
        if (maxAge > 7.days) throw KiwiException("An invite lasts 7 days at most, or forever with zero")
        return parseInvite(
            obj("POST", "/channels/$channelId/invites", buildJsonObject {
                put("max_age", maxAge.inWholeSeconds)
                put("max_uses", maxUses)
                put("temporary", temporary)
            }, reason),
        )
    }

    suspend fun deleteInvite(code: String, reason: String? = null) {
        call("DELETE", "/invites/$code", reason = reason)
    }

    // Stages

    suspend fun stage(channelId: String): StageInstance = parseStage(get("/stage-instances/$channelId"))

    suspend fun startStage(channelId: String, topic: String, reason: String? = null): StageInstance = parseStage(
        obj("POST", "/stage-instances", buildJsonObject {
            put("channel_id", channelId)
            put("topic", topic)
        }, reason),
    )

    suspend fun setStageTopic(channelId: String, topic: String, reason: String? = null) {
        call("PATCH", "/stage-instances/$channelId", buildJsonObject { put("topic", topic) }, reason)
    }

    suspend fun endStage(channelId: String, reason: String? = null) {
        call("DELETE", "/stage-instances/$channelId", reason = reason)
    }

    // Paid features

    suspend fun skus(): List<Sku> = list("/applications/$applicationId/skus").map(::parseSku)

    suspend fun entitlements(userId: String? = null, guildId: String? = null): List<Entitlement> =
        list("/applications/$applicationId/entitlements${query("user_id" to userId, "guild_id" to guildId)}")
            .map(::parseEntitlement)

    /** Marks a one-time purchase as used. */
    suspend fun consumeEntitlement(entitlementId: String) {
        call("POST", "/applications/$applicationId/entitlements/$entitlementId/consume")
    }

    /** A free entitlement for trying out a paid feature. */
    suspend fun createTestEntitlement(skuId: String, ownerId: String, ownerIsGuild: Boolean = false): Entitlement =
        parseEntitlement(
            obj("POST", "/applications/$applicationId/entitlements", buildJsonObject {
                put("sku_id", skuId)
                put("owner_id", ownerId)
                put("owner_type", if (ownerIsGuild) 1 else 2)
            }),
        )

    suspend fun deleteTestEntitlement(entitlementId: String) {
        call("DELETE", "/applications/$applicationId/entitlements/$entitlementId")
    }

    // Plumbing

    internal suspend fun call(method: String, path: String, body: JsonElement? = null, reason: String? = null) {
        rest.request(method, path, body, reason = reason)
    }

    internal suspend fun obj(
        method: String, path: String, body: JsonElement? = null, reason: String? = null,
    ): JsonObject = rest.request(method, path, body, reason = reason) as? JsonObject
        ?: throw KiwiException("Discord returned nothing for $method $path")

    internal suspend fun get(path: String): JsonObject = obj("GET", path)

    internal suspend fun list(path: String): List<JsonObject> =
        (rest.request("GET", path) as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

    internal suspend fun editMember(
        guildId: String, userId: String, key: String, value: JsonElement, reason: String?,
    ) = call("PATCH", "/guilds/$guildId/members/$userId", JsonObject(mapOf(key to value)), reason)

    internal fun bits(permissions: Set<Permission>): Long = permissions.fold(0L) { all, p -> all or p.bit }

    internal fun positions(id: String, position: Int) = buildJsonArray {
        addJsonObject {
            put("id", id)
            put("position", position)
        }
    }

    internal fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8).replace("+", "%20")

    /** A query string from the parameters that have a value. */
    internal fun query(vararg parameters: Pair<String, Any?>): String {
        val present = parameters.filter { it.second != null }
        if (present.isEmpty()) return ""
        return present.joinToString("&", "?") { "${it.first}=${encode(it.second.toString())}" }
    }

    private suspend fun createEvent(
        guildId: String, name: String, type: Int, startsAt: Instant, description: String?, reason: String?,
        extra: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit,
    ) = parseScheduledEvent(
        obj("POST", "/guilds/$guildId/scheduled-events", buildJsonObject {
            put("name", name)
            put("privacy_level", 2)
            put("entity_type", type)
            put("scheduled_start_time", startsAt.toString())
            description?.let { put("description", it) }
            extra()
        }, reason),
    )

    private fun parseBan(json: JsonObject) = Ban(parseUser(json.obj("user")!!), json.stringOrNull("reason"))

    private fun emojiBody(name: String, image: ByteArray) = buildJsonObject {
        put("name", name)
        put("image", imageData(image))
    }

    private fun audioData(bytes: ByteArray): String {
        val ogg = bytes.size >= 4 && String(bytes, 0, 4, Charsets.US_ASCII) == "OggS"
        return "data:audio/${if (ogg) "ogg" else "mpeg"};base64," + Base64.getEncoder().encodeToString(bytes)
    }

    private fun imageData(bytes: ByteArray): String {
        fun startsWith(vararg head: Int) =
            bytes.size >= head.size && head.indices.all { bytes[it] == head[it].toByte() }
        val type = when {
            startsWith(0x89, 0x50, 0x4E, 0x47) -> "png"
            startsWith(0xFF, 0xD8) -> "jpeg"
            startsWith(0x47, 0x49, 0x46) -> "gif"
            startsWith(0x52, 0x49, 0x46, 0x46) -> "webp"
            else -> throw KiwiException("The image must be PNG, JPEG, GIF or WebP")
        }
        return "data:image/$type;base64," + Base64.getEncoder().encodeToString(bytes)
    }
}
