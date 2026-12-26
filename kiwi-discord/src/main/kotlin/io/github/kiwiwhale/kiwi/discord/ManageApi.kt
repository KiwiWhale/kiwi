package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.http.DiscordHttpException
import io.github.kiwiwhale.kiwi.discord.http.RestClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.time.Instant

private const val INDEX_NOT_READY = "110000"

/** Search, long lists and the less common resources. Used through [DiscordClient]. */
abstract class ManageApi internal constructor(rest: RestClient) : ServerApi(rest) {

    // Search

    /**
     * Searches a server's messages. Needs READ_MESSAGE_HISTORY, and the MESSAGE_CONTENT intent
     * enabled for the application. Waits while Discord builds its index.
     */
    suspend fun searchMessages(
        guildId: String, limit: Int = 25, offset: Int = 0, block: MessageSearch.() -> Unit,
    ): SearchResult {
        if (limit !in 1..25) throw KiwiException("A search page is 1-25 messages")
        if (offset !in 0..9975) throw KiwiException("Search can skip 9975 messages at most")
        val parameters = MessageSearch().apply(block).parameters() + ("limit" to limit) + ("offset" to offset)
        val path = "/guilds/$guildId/messages/search" + query(*parameters.toTypedArray())
        repeat(5) {
            val reply = get(path)
            if (reply.stringOrNull("code") != INDEX_NOT_READY) {
                val found = (reply["messages"] as? kotlinx.serialization.json.JsonArray).orEmpty()
                    .mapNotNull { (it as? kotlinx.serialization.json.JsonArray)?.firstOrNull() as? JsonObject }
                    .map { parseMessage(JsonObject(it + ("guild_id" to JsonPrimitive(guildId)))) }
                return SearchResult(
                    reply.int("total_results") ?: found.size, found, reply.flag("doing_deep_historical_index"),
                )
            }
            val wait = (reply["retry_after"] as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull() ?: 0.0
            delay((wait.coerceIn(1.0, 30.0) * 1000).toLong())
        }
        throw KiwiException("Discord is still indexing this server, try the search again later")
    }

    /** Every match, page by page, up to the 10,000 Discord can reach. */
    fun searchMessagesFlow(guildId: String, block: MessageSearch.() -> Unit): Flow<Message> = paged("0") { cursor ->
        val offset = cursor!!.toInt()
        val page = searchMessages(guildId, 25, offset, block)
        // A page can be a little short, so the total decides whether to go on.
        val next = offset + 25
        page.messages to next.toString().takeIf { next < page.total && next <= 9975 }
    }

    /** Threads of a forum or text channel whose name matches. */
    suspend fun searchThreads(
        channelId: String, name: String? = null, archived: Boolean? = null, limit: Int = 25,
    ): List<Channel> {
        val path = "/channels/$channelId/threads/search" +
            query("name" to name, "archived" to archived, "limit" to limit)
        return get(path).objects("threads").map { parseChannel(it) }
    }

    // Long lists

    /** Every member. Needs the GUILD_MEMBERS intent enabled for the application. */
    fun membersFlow(guildId: String): Flow<Member> = paged(null) { after ->
        val page = members(guildId, 1000, after)
        page to page.lastOrNull()?.user?.id.takeIf { page.size == 1000 }
    }

    fun bansFlow(guildId: String): Flow<Ban> = paged(null) { after ->
        val page = bans(guildId, 1000, after)
        page to page.lastOrNull()?.user?.id.takeIf { page.size == 1000 }
    }

    /** Newest first. */
    fun auditLogFlow(guildId: String, userId: String? = null, action: Int? = null): Flow<AuditLogEntry> =
        paged(null) { before ->
            val page = auditLog(guildId, userId, action, 100, before)
            page to page.lastOrNull()?.id.takeIf { page.size == 100 }
        }

    fun eventUsersFlow(guildId: String, eventId: String): Flow<User> = paged(null) { after ->
        val page = list("/guilds/$guildId/scheduled-events/$eventId/users" + query("limit" to 100, "after" to after))
            .mapNotNull { it.obj("user")?.let(::parseUser) }
        page to page.lastOrNull()?.id.takeIf { page.size == 100 }
    }

    /** Most recently archived first. */
    fun archivedThreadsFlow(channelId: String, private: Boolean = false): Flow<Channel> = paged(null) { before ->
        val kind = if (private) "private" else "public"
        val reply = get("/channels/$channelId/threads/archived/$kind" + query("limit" to 100, "before" to before))
        val threads = reply.objects("threads")
        val oldest = threads.lastOrNull()?.obj("thread_metadata")?.stringOrNull("archive_timestamp")
        threads.map { parseChannel(it) } to oldest.takeIf { reply.flag("has_more") }
    }

    // Application and commands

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

    // Single resources

    suspend fun role(guildId: String, roleId: String): Role = parseRole(get("/guilds/$guildId/roles/$roleId"))

    /** How many members have each role, by role id. */
    suspend fun roleMemberCounts(guildId: String): Map<String, Int> =
        get("/guilds/$guildId/roles/member-counts").let { json ->
            json.keys.associateWith { json.int(it) ?: 0 }
        }

    suspend fun emoji(guildId: String, emojiId: String): Emoji = parseEmoji(get("/guilds/$guildId/emojis/$emojiId"))

    suspend fun applicationEmoji(emojiId: String): Emoji =
        parseEmoji(get("/applications/$applicationId/emojis/$emojiId"))

    suspend fun renameApplicationEmoji(emojiId: String, name: String) {
        call("PATCH", "/applications/$applicationId/emojis/$emojiId", buildJsonObject { put("name", name) })
    }

    suspend fun sticker(stickerId: String): Sticker = parseSticker(get("/stickers/$stickerId"))

    suspend fun stickerPacks(): List<StickerPack> =
        get("/sticker-packs").objects("sticker_packs").map(::parseStickerPack)

    suspend fun sound(guildId: String, soundId: String): SoundboardSound =
        parseSound(get("/guilds/$guildId/soundboard-sounds/$soundId"))

    suspend fun entitlement(entitlementId: String): Entitlement =
        parseEntitlement(get("/applications/$applicationId/entitlements/$entitlementId"))

    suspend fun subscriptions(skuId: String, userId: String): List<SkuSubscription> =
        list("/skus/$skuId/subscriptions" + query("user_id" to userId)).map(::parseSubscription)

    // AutoMod

    suspend fun autoModRule(guildId: String, ruleId: String): AutoModRule =
        parseAutoModRule(get("/guilds/$guildId/auto-moderation/rules/$ruleId"))

    suspend fun editKeywordRule(
        guildId: String, ruleId: String, name: String? = null, keywords: List<String>? = null, reason: String? = null,
    ) {
        call("PATCH", "/guilds/$guildId/auto-moderation/rules/$ruleId", buildJsonObject {
            name?.let { put("name", it) }
            keywords?.let { words ->
                putJsonObject("trigger_metadata") { putJsonArray("keyword_filter") { words.forEach { add(it) } } }
            }
        }, reason)
    }

    // Invites, webhooks and templates

    suspend fun channelInvites(channelId: String): List<Invite> =
        list("/channels/$channelId/invites").map(::parseInvite)

    suspend fun guildWebhooks(guildId: String): List<WebhookInfo> =
        list("/guilds/$guildId/webhooks").map(::parseWebhookInfo)

    suspend fun webhookInfo(webhookId: String): WebhookInfo = parseWebhookInfo(get("/webhooks/$webhookId"))

    suspend fun editWebhook(webhookId: String, name: String? = null, channelId: String? = null, reason: String? = null) {
        call("PATCH", "/webhooks/$webhookId", buildJsonObject {
            name?.let { put("name", it) }
            channelId?.let { put("channel_id", it) }
        }, reason)
    }

    suspend fun editTemplate(guildId: String, code: String, name: String? = null, description: String? = null) {
        call("PATCH", "/guilds/$guildId/templates/$code", buildJsonObject {
            name?.let { put("name", it) }
            description?.let { put("description", it) }
        })
    }

    // Voice states and server safety

    /** null when the user isn't in a voice channel of the server. */
    suspend fun voiceState(guildId: String, userId: String = "@me"): VoiceState? = try {
        parseVoiceState(get("/guilds/$guildId/voice-states/$userId"), guildId)
    } catch (e: DiscordHttpException) {
        if (e.status != 404) throw e
        null
    }

    /** Pauses invites or direct messages between members for up to a day. null lifts the pause. */
    suspend fun setIncidentActions(guildId: String, invitesPausedUntil: Instant?, dmsPausedUntil: Instant?) {
        call("PUT", "/guilds/$guildId/incident-actions", buildJsonObject {
            put("invites_disabled_until", invitesPausedUntil?.let { JsonPrimitive(it.toString()) } ?: JsonNull)
            put("dms_disabled_until", dmsPausedUntil?.let { JsonPrimitive(it.toString()) } ?: JsonNull)
        })
    }

    suspend fun newMemberWelcome(guildId: String): JsonObject = get("/guilds/$guildId/new-member-welcome")
}
