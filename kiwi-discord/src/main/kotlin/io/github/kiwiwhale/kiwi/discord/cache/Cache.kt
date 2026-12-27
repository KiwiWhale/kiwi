package io.github.kiwiwhale.kiwi.discord.cache

import io.github.kiwiwhale.kiwi.discord.action.canModerate
import io.github.kiwiwhale.kiwi.discord.action.message
import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.Emoji
import io.github.kiwiwhale.kiwi.discord.entity.Guild
import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.entity.Presence
import io.github.kiwiwhale.kiwi.discord.entity.Role
import io.github.kiwiwhale.kiwi.discord.entity.Sticker
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.entity.VoiceState
import io.github.kiwiwhale.kiwi.discord.entity.parseChannel
import io.github.kiwiwhale.kiwi.discord.entity.parseEmoji
import io.github.kiwiwhale.kiwi.discord.entity.parseGuild
import io.github.kiwiwhale.kiwi.discord.entity.parseMember
import io.github.kiwiwhale.kiwi.discord.entity.parseMessage
import io.github.kiwiwhale.kiwi.discord.entity.parsePresence
import io.github.kiwiwhale.kiwi.discord.entity.parseRole
import io.github.kiwiwhale.kiwi.discord.entity.parseSticker
import io.github.kiwiwhale.kiwi.discord.entity.parseUser
import io.github.kiwiwhale.kiwi.discord.entity.parseVoiceState
import io.github.kiwiwhale.kiwi.discord.internal.flag
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.objects
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.discord.internal.strings
import io.github.kiwiwhale.kiwi.discord.message.message
import kotlinx.serialization.json.JsonObject
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/**
 * What the gateway has told the bot, kept up to date as events arrive. It never calls Discord.
 *
 * Without the GUILD_MEMBERS intent only a few members are known; `bot.loadMembers` fetches them all.
 * Voice states need GUILD_VOICE_STATES, presences GUILD_PRESENCES.
 */
class Cache internal constructor(private val config: CacheConfig, private val messageLimit: Int = config.messages) {
    private class Server(@Volatile var guild: Guild) {
        val channels = ConcurrentHashMap<String, Channel>()
        val roles = ConcurrentHashMap<String, Role>()
        val members = ConcurrentHashMap<String, Member>()
        val voice = ConcurrentHashMap<String, VoiceState>()
        val presences = ConcurrentHashMap<String, Presence>()

        @Volatile
        var emojis: List<Emoji> = emptyList()

        @Volatile
        var stickers: List<Sticker> = emptyList()
    }

    private val servers = ConcurrentHashMap<String, Server>()
    private val channelServers = ConcurrentHashMap<String, String>()

    // Oldest first, so the one to drop is always at the head.
    private val recent = LinkedHashMap<String, Message>()

    /** A recently seen message. Its text is empty without the MESSAGE_CONTENT intent. */
    fun message(messageId: String): Message? = synchronized(recent) { recent[messageId] }

    /** The bot itself, once connected. */
    @Volatile
    var self: User? = null
        private set

    val guilds: List<Guild> get() = servers.values.map { it.guild }

    fun guild(guildId: String): Guild? = servers[guildId]?.guild

    /** null for a channel the bot can't see, as over REST. */
    fun channel(channelId: String): Channel? =
        channelServers[channelId]?.let { servers[it]?.channels?.get(channelId) }?.takeUnless { it.isHidden }

    /** Channels and active threads the bot can see, in the order Discord shows them. */
    fun channels(guildId: String): List<Channel> = sorted(guildId) { !it.isHidden }

    /** Channels the bot knows exist but can't see. Their names are not real. */
    fun hiddenChannels(guildId: String): List<Channel> = sorted(guildId) { it.isHidden }

    private fun sorted(guildId: String, include: (Channel) -> Boolean): List<Channel> =
        servers[guildId]?.channels?.values?.filter(include)?.sortedWith(compareBy({ it.position }, { it.id })).orEmpty()

    fun role(guildId: String, roleId: String): Role? = servers[guildId]?.roles?.get(roleId)

    /** Highest first. */
    fun roles(guildId: String): List<Role> =
        servers[guildId]?.roles?.values?.sortedByDescending { it.position }.orEmpty()

    fun member(guildId: String, userId: String): Member? = servers[guildId]?.members?.get(userId)

    fun members(guildId: String): List<Member> = servers[guildId]?.members?.values?.toList().orEmpty()

    fun user(userId: String): User? = servers.values.firstNotNullOfOrNull { it.members[userId]?.user }

    fun emojis(guildId: String): List<Emoji> = servers[guildId]?.emojis.orEmpty()

    fun stickers(guildId: String): List<Sticker> = servers[guildId]?.stickers.orEmpty()

    fun voiceState(guildId: String, userId: String): VoiceState? = servers[guildId]?.voice?.get(userId)

    /** Who is in a voice channel. */
    fun voiceMembers(channelId: String): List<Member> {
        val server = channelServers[channelId]?.let { servers[it] } ?: return emptyList()
        return server.voice.values.filter { it.channelId == channelId }.mapNotNull { server.members[it.userId] }
    }

    fun presence(guildId: String, userId: String): Presence? = servers[guildId]?.presences?.get(userId)

    /**
     * What a member may do in the server, or in one channel of it.
     * null when the server, member or channel isn't cached.
     */
    fun permissions(guildId: String, userId: String, channelId: String? = null): Set<Permission>? =
        servers[guildId]?.members?.get(userId)?.let { permissions(guildId, it, channelId) }

    /** The same for a member that came with an event and may not be cached. */
    fun permissions(guildId: String, member: Member, channelId: String? = null): Set<Permission>? {
        val server = servers[guildId] ?: return null
        val userId = member.user.id
        if (server.guild.ownerId == userId) return Permission.ALL
        val everyone = server.roles[guildId]?.permissions ?: 0
        var bits = member.roleIds.fold(everyone) { all, id -> all or (server.roles[id]?.permissions ?: 0) }
        if (bits and Permission.ADMINISTRATOR.bit != 0L) return Permission.ALL

        if (channelId != null) {
            var channel = server.channels[channelId] ?: return null
            // Threads follow the channel they are in.
            if (channel.isThread) channel = server.channels[channel.parentId] ?: return null
            // A hidden channel's overwrites are placeholders, so nobody else's permissions can be told.
            if (channel.isHidden) return if (userId == self?.id) emptySet() else null
            val overwrites = channel.overwrites
            overwrites.firstOrNull { it.id == guildId }?.let { bits = bits and it.deny.inv() or it.allow }
            val roles = overwrites.filter { !it.member && it.id in member.roleIds }
            bits = bits and roles.fold(0L) { all, o -> all or o.deny }.inv() or roles.fold(0L) { all, o -> all or o.allow }
            overwrites.firstOrNull { it.member && it.id == userId }?.let { bits = bits and it.deny.inv() or it.allow }
            if (bits and Permission.VIEW_CHANNEL.bit == 0L) return emptySet()
        }
        if (member.timedOutUntil?.isAfter(Instant.now()) == true) {
            bits = bits and (Permission.VIEW_CHANNEL.bit or Permission.READ_MESSAGE_HISTORY.bit)
        }
        return Permission.of(bits)
    }

    /** Whether the role order lets [actorId] kick, ban or time out [targetId]. false when either isn't cached. */
    fun canModerate(guildId: String, actorId: String, targetId: String): Boolean {
        val server = servers[guildId] ?: return false
        val owner = server.guild.ownerId
        if (targetId == owner || actorId == targetId) return false
        if (actorId == owner) return true
        fun rank(userId: String): Int? = server.members[userId]?.let { member ->
            member.roleIds.maxOfOrNull { server.roles[it]?.position ?: 0 } ?: 0
        }
        return (rank(actorId) ?: return false) > (rank(targetId) ?: return false)
    }

    /** Applies one dispatch and returns what it replaced or removed. */
    internal fun apply(name: String, data: JsonObject): Any? {
        val guildId = data.stringOrNull("guild_id")
        val server = guildId?.let { servers[it] }
        when (name) {
            "READY", "USER_UPDATE" -> {
                val previous = self
                self = parseUser(data.obj("user") ?: data)
                return previous
            }
            "MESSAGE_CREATE" -> remember(parseMessage(data))
            "MESSAGE_UPDATE" -> synchronized(recent) {
                val previous = recent[data.string("id")]
                // Some updates only add an embed and leave the rest of the message out.
                if (data.obj("author") != null) remember(parseMessage(data))
                return previous
            }
            "MESSAGE_DELETE" -> return synchronized(recent) { recent.remove(data.string("id")) }
            "MESSAGE_DELETE_BULK" -> return synchronized(recent) { data.strings("ids").mapNotNull(recent::remove) }
            "GUILD_CREATE" -> create(data)
            "GUILD_UPDATE" -> {
                val target = servers[data.string("id")] ?: return null
                val previous = target.guild
                val next = parseGuild(data)
                target.guild = next.copy(memberCount = previous.memberCount)
                return previous
            }
            "GUILD_DELETE" -> if (!data.flag("unavailable")) {
                val removed = servers.remove(data.string("id")) ?: return null
                removed.channels.keys.forEach(channelServers::remove)
                return removed.guild
            }
            "CHANNEL_CREATE", "CHANNEL_UPDATE", "THREAD_CREATE", "THREAD_UPDATE" ->
                return server?.let { put(it, parseChannel(data)) }
            "CHANNEL_DELETE", "THREAD_DELETE" -> {
                channelServers.remove(data.string("id"))
                return server?.channels?.remove(data.string("id"))
            }
            "THREAD_LIST_SYNC" -> server?.let { s -> data.objects("threads").forEach { put(s, parseChannel(it, guildId)) } }
            "GUILD_ROLE_CREATE", "GUILD_ROLE_UPDATE" -> {
                val role = parseRole(data.obj("role") ?: return null)
                return server?.roles?.put(role.id, role)
            }
            "GUILD_ROLE_DELETE" -> return server?.roles?.remove(data.string("role_id"))
            "GUILD_MEMBER_ADD" -> server?.let {
                it.add(parseMember(data))
                it.guild = it.guild.copy(memberCount = it.guild.memberCount + 1)
            }
            "GUILD_MEMBER_UPDATE" -> return server?.add(parseMember(data))
            "GUILD_MEMBER_REMOVE" -> return server?.let {
                it.guild = it.guild.copy(memberCount = it.guild.memberCount - 1)
                it.members.remove(data.obj("user")?.string("id").orEmpty())
            }
            "GUILD_MEMBERS_CHUNK" -> server?.let { s -> data.objects("members").forEach { s.add(parseMember(it, guildId = guildId)) } }
            "GUILD_EMOJIS_UPDATE" -> {
                val previous = server?.emojis
                if (config.emojis) server?.emojis = data.objects("emojis").map(::parseEmoji)
                return previous
            }
            "GUILD_STICKERS_UPDATE" -> {
                val previous = server?.stickers
                if (config.stickers) server?.stickers = data.objects("stickers").map(::parseSticker)
                return previous
            }
            "VOICE_STATE_UPDATE" -> return server?.let {
                val state = parseVoiceState(data)
                data.obj("member")?.let { member -> it.add(parseMember(member, guildId = guildId)) }
                val old = if (state.channelId == null) it.voice.remove(state.userId) else it.voice.put(state.userId, state)
                // Leaving voice can end the reason a member was kept.
                if (state.channelId == null) it.members[state.userId]?.let { member -> it.add(member) }
                old
            }
            "PRESENCE_UPDATE" -> return server?.takeIf { config.presences }?.let {
                val presence = parsePresence(data)
                it.presences.put(presence.userId, presence)
            }
        }
        return null
    }

    private fun remember(message: Message) {
        if (messageLimit <= 0) return
        synchronized(recent) {
            recent[message.id] = message
            while (recent.size > messageLimit) recent.remove(recent.keys.first())
        }
    }

    /** Stores or drops the member as the policy says, and returns what was there. */
    private fun Server.add(member: Member): Member? {
        val id = member.user.id
        return if (id == self?.id || config.members.keep(member, guild, voice.containsKey(id))) members.put(id, member)
        else members.remove(id)
    }

    private fun put(server: Server, channel: Channel): Channel? {
        channelServers[channel.id] = server.guild.id
        return server.channels.put(channel.id, channel)
    }

    private fun create(data: JsonObject) {
        val id = data.string("id")
        val server = Server(parseGuild(data))
        data.objects("roles").map(::parseRole).forEach { server.roles[it.id] = it }
        (data.objects("channels") + data.objects("threads")).forEach { put(server, parseChannel(it, id)) }
        // Voice states first: the member policy may ask who is in voice.
        data.objects("voice_states").map { parseVoiceState(it, id) }.forEach { server.voice[it.userId] = it }
        data.objects("members").forEach { server.add(parseMember(it, guildId = id)) }
        if (config.presences) {
            data.objects("presences").map(::parsePresence).forEach { server.presences[it.userId] = it }
        }
        if (config.emojis) server.emojis = data.objects("emojis").map(::parseEmoji)
        if (config.stickers) server.stickers = data.objects("stickers").map(::parseSticker)
        servers[id] = server
    }
}
