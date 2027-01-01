package io.github.kiwiwhale.kiwi.test

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.discord.bot.Discord
import io.github.kiwiwhale.kiwi.discord.bot.DiscordBot
import io.github.kiwiwhale.kiwi.discord.channel.TypedChannel
import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.entity.Role
import io.github.kiwiwhale.kiwi.discord.event.DiscordEvent
import io.github.kiwiwhale.kiwi.discord.message.Color
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

class KiwiTestBot(val application: Application, val discord: FakeDiscord) {
    private val ids = AtomicInteger()
    private var seen = 0

    /** What Discord reports the bot may do. Narrow it to test `@RequireBotPermission`. */
    var botPermissions: Set<Permission> = Permission.entries.toSet()

    /** Waits until the bot sends a message with components, for `confirm`, `paginate` and `awaitComponent`. */
    suspend fun awaitComponents(): List<String> = withTimeout(5000.milliseconds) {
        var found = emptyList<String>()
        while (found.isEmpty()) {
            if (seen < discord.calls.size) found = Response(listOf(discord.calls[seen++])).componentIds
            else delay(5.milliseconds)
        }
        found
    }
    val bot: DiscordBot = application.plugin(Discord)

    /** The clock of the bot under test. It stands still until [advance]. */
    val time: ManualTime get() = application.time as? ManualTime ?: error("Start the test with kiwiTimeTest")

    /** Runs whatever falls due in [duration]: `@Every`, `@Task`, cooldowns and `@Timeout`. */
    suspend fun advance(duration: Duration) = time.advance(duration)

    inline fun <reified T : Any> component(): T = application.container.get<T>()

    suspend fun slash(command: String, vararg options: Pair<String, Any>, user: TestUser = TestUser()): Response =
        interact(2, user) { commandData(command, options.toList()) }

    suspend fun autocomplete(command: String, option: String, input: String, user: TestUser = TestUser()): Response =
        interact(4, user) { commandData(command, listOf(option to input), focused = option) }

    suspend fun userCommand(name: String, target: TestUser, user: TestUser = TestUser()): Response =
        interact(2, user) {
            put("type", 2)
            put("name", name)
            put("target_id", target.id)
            putJsonObject("resolved") { putJsonObject("users") { putJsonObject(target.id) { user(target) } } }
        }

    suspend fun messageCommand(name: String, content: String, user: TestUser = TestUser()): Response =
        interact(2, user) {
            put("type", 3)
            put("name", name)
            put("target_id", "900")
            putJsonObject("resolved") {
                putJsonObject("messages") {
                    putJsonObject("900") {
                        put("id", "900")
                        put("channel_id", "300")
                        put("content", content)
                    }
                }
            }
        }

    /** [invoker] is whoever ran the command that produced the message. */
    suspend fun click(customId: String, user: TestUser = TestUser(), invoker: TestUser = user): Response =
        interact(3, user, invoker) {
            put("custom_id", customId)
            put("component_type", 2)
        }

    /** Clicks an item of an overflow menu. */
    suspend fun pick(customId: String, user: TestUser = TestUser(), invoker: TestUser = user): Response =
        interact(3, user, invoker) {
            put("custom_id", customId)
            put("component_type", 26)
        }

    suspend fun select(
        customId: String, vararg values: String, user: TestUser = TestUser(), invoker: TestUser = user,
    ): Response = interact(3, user, invoker) {
        put("custom_id", customId)
        put("component_type", 3)
        putJsonArray("values") { values.forEach { add(JsonPrimitive(it)) } }
    }

    /**
     * Submits a modal. A String answers a text field or radio group, a Boolean a checkbox,
     * a Color a color picker, and a List a select menu, checkbox group, file upload (file names) or picker (TestUser, Role, Channel).
     */
    suspend fun submit(customId: String, vararg fields: Pair<String, Any>, user: TestUser = TestUser()): Response =
        interact(5, user) {
            put("custom_id", customId)
            putJsonArray("components") {
                fields.forEach { [id, value] ->
                    addJsonObject {
                        put("type", 18)
                        putJsonObject("component") {
                            put("custom_id", id)
                            when (value) {
                                is List<*> -> putJsonArray("values") { value.forEach { add(JsonPrimitive(idOf(it!!))) } }
                                is Boolean -> put("value", value)
                                is Color -> put("value", value.rgb)
                                else -> put("value", value.toString())
                            }
                        }
                    }
                }
            }
            putJsonObject("resolved") {
                val picked = fields.map { it.second }.filterIsInstance<List<*>>().flatten()
                putJsonObject("users") {
                    picked.filterIsInstance<TestUser>().forEach { putJsonObject(it.id) { user(it) } }
                }
                putJsonObject("roles") {
                    picked.filterIsInstance<Role>().forEach { putJsonObject(it.id) { role(it.id, it.name, it.permissions) } }
                }
                putJsonObject("channels") {
                    picked.filterIsInstance<Channel>().forEach {
                        putJsonObject(it.id) {
                            put("id", it.id)
                            put("name", it.name)
                            put("type", it.type)
                        }
                    }
                }
                putJsonObject("attachments") {
                    picked.filterIsInstance<String>().forEach { name ->
                        putJsonObject(name) {
                            put("id", name)
                            put("filename", name)
                            put("url", "https://cdn.example/$name")
                        }
                    }
                }
            }
        }

    /**
     * Sends a chat message, such as `!ping`, and returns the bot's first answer to it,
     * or null when it stays silent. Mention someone with `<@id>` and list them in [mentions].
     * With `TestUser(guildId = null)` it is a direct message.
     */
    suspend fun say(text: String, user: TestUser = TestUser(), mentions: List<TestUser> = emptyList()): String? {
        remember(user)
        val channel = if (user.guildId == null) "dm-${user.id}" else "300"
        val before = discord.calls.size
        bot.publish("MESSAGE_CREATE", buildJsonObject {
            put("id", ids.incrementAndGet().toString())
            put("channel_id", channel)
            put("content", text)
            putJsonObject("author") { user(user) }
            user.guildId?.let { guild ->
                put("guild_id", guild)
                putJsonObject("member") { putJsonArray("roles") { roleIds(user).forEach { add(JsonPrimitive(it)) } } }
            }
            putJsonArray("mentions") { mentions.forEach { addJsonObject { user(it) } } }
        })
        val answer = discord.calls.drop(before)
            .firstOrNull { it.method == "POST" && it.path == "/channels/$channel/messages" }
        return answer?.let { Response(listOf(it)).content }
    }

    /** Puts [user] in a voice channel, or takes them out with null, as Discord would report it. */
    suspend fun joinVoice(channelId: String?, user: TestUser = TestUser()) {
        remember(user)
        bot.publish("VOICE_STATE_UPDATE", buildJsonObject {
            put("guild_id", user.guildId)
            put("user_id", user.id)
            put("channel_id", channelId)
            put("session_id", "test-voice")
        })
    }

    /** What the bot sent this user in direct messages, oldest first. */
    fun directMessages(userId: String): List<String> = discord.calls
        .filter { it.method == "POST" && it.path == "/channels/dm-$userId/messages" }
        .mapNotNull { Response(listOf(it)).content }

    /** Waits until the bot has sent this user [count] direct messages and returns the last one. */
    suspend fun awaitDirectMessage(userId: String, count: Int = 1): String = withTimeout(5000.milliseconds) {
        while (directMessages(userId).size < count) delay(5.milliseconds)
        directMessages(userId)[count - 1]
    }

    /** Puts the user's server, channel and roles in the cache, where permission checks look. */
    private fun remember(user: TestUser) {
        val guild = user.guildId ?: return
        if (bot.cache.guild(guild) == null) {
            bot.seedCache("GUILD_CREATE", buildJsonObject {
                put("id", guild)
                put("name", "Test server")
                put("owner_id", "0")
                putJsonArray("roles") { addJsonObject { role(guild, "@everyone", 0) } }
            })
        }
        if (bot.cache.channel("300") == null) {
            bot.seedCache("CHANNEL_CREATE", buildJsonObject {
                put("id", "300")
                put("guild_id", guild)
                put("name", "test")
                put("type", 0)
            })
        }
        val allowed = Permission.VIEW_CHANNEL.bit or bitsOf(user.permissions)
        val own = Role(grantId(user), "test permissions", allowed)
        (user.roles + own).forEach { role ->
            bot.seedCache("GUILD_ROLE_CREATE", buildJsonObject {
                put("guild_id", guild)
                putJsonObject("role") { role(role.id, role.name, role.permissions) }
            })
        }
    }

    private fun grantId(user: TestUser) = "test-${user.id}"

    private fun roleIds(user: TestUser) = user.roles.map { it.id } + grantId(user)

    private fun JsonObjectBuilder.role(id: String, name: String, permissions: Long) {
        put("id", id)
        put("name", name)
        put("permissions", permissions.toString())
    }

    /** Feeds a raw gateway event, which also updates `bot.cache`. [data] is the event's JSON. */
    suspend fun dispatch(name: String, data: String) =
        bot.publish(name, Json.parseToJsonElement(data) as JsonObject)

    suspend fun emit(event: DiscordEvent) = bot.publish(event)

    private fun JsonObjectBuilder.user(user: TestUser) {
        put("id", user.id)
        put("username", user.username)
    }

    private fun JsonObjectBuilder.commandData(
        command: String, options: List<Pair<String, Any>>, focused: String? = null,
    ) {
        val path = command.split(' ')
        var level = JsonArray(options.map { [name, value] ->
            buildJsonObject {
                put("name", name)
                put("type", typeOf(value))
                put("value", rawValue(value))
                if (name == focused) put("focused", true)
            }
        })
        for (index in path.size - 1 downTo 1) {
            val inner = level
            level = JsonArray(listOf(buildJsonObject {
                put("name", path[index])
                put("type", if (index == path.size - 1) 1 else 2)
                put("options", inner)
            }))
        }
        put("type", 1)
        put("name", path.first())
        put("options", level)
        putJsonObject("resolved") {
            val values = options.map { it.second }
            putJsonObject("users") {
                values.filterIsInstance<TestUser>().forEach { putJsonObject(it.id) { user(it) } }
            }
            putJsonObject("members") {
                values.filterIsInstance<TestUser>().forEach { putJsonObject(it.id) { put("permissions", bits(it)) } }
            }
            putJsonObject("roles") {
                values.filterIsInstance<Role>().forEach {
                    putJsonObject(it.id) {
                        put("id", it.id)
                        put("name", it.name)
                    }
                }
            }
            putJsonObject("channels") {
                values.mapNotNull { (it as? TypedChannel)?.channel ?: it as? Channel }.forEach {
                    putJsonObject(it.id) {
                        put("id", it.id)
                        put("name", it.name)
                        put("type", it.type)
                    }
                }
            }
        }
    }

    private fun idOf(value: Any): String = when (value) {
        is TestUser -> value.id
        is Role -> value.id
        is Channel -> value.id
        else -> value.toString()
    }

    private fun typeOf(value: Any) = when (value) {
        is Int, is Long -> 4
        is Boolean -> 5
        is TestUser -> 6
        is Channel, is TypedChannel -> 7
        is Role -> 8
        is Double -> 10
        else -> 3
    }

    private fun rawValue(value: Any): JsonPrimitive = when (value) {
        is TestUser -> JsonPrimitive(value.id)
        is Channel -> JsonPrimitive(value.id)
        is TypedChannel -> JsonPrimitive(value.id)
        is Role -> JsonPrimitive(value.id)
        is Number -> JsonPrimitive(value)
        is Boolean -> JsonPrimitive(value)
        else -> JsonPrimitive(value.toString())
    }

    private fun bits(user: TestUser) = bitsOf(user.permissions).toString()

    private fun bitsOf(permissions: Set<Permission>) = permissions.fold(0L) { all, p -> all or p.bit }

    private suspend fun interact(
        type: Int, user: TestUser, invoker: TestUser? = null,
        data: JsonObjectBuilder.() -> Unit,
    ): Response {
        if (user.roles.isNotEmpty()) remember(user)
        val token = "token-${ids.incrementAndGet()}-end"
        bot.handleInteraction(buildJsonObject {
            put("id", ids.get().toString())
            put("token", token)
            put("type", type)
            put("data", buildJsonObject(data))
            put("channel_id", "300")
            put("locale", user.locale)
            put("app_permissions", botPermissions.fold(0L) { all, p -> all or p.bit }.toString())
            if (invoker != null) putJsonObject("message") {
                put("id", "900")
                put("channel_id", "300")
                putJsonObject("interaction_metadata") { putJsonObject("user") { user(invoker) } }
            }
            if (user.guildId == null) putJsonObject("user") { user(user) }
            else {
                put("guild_id", user.guildId)
                putJsonObject("member") {
                    putJsonObject("user") { user(user) }
                    put("permissions", bits(user))
                    putJsonArray("roles") { user.roles.forEach { add(JsonPrimitive(it.id)) } }
                }
            }
        })
        return Response(discord.calls.filter { "/$token" in it.path })
    }
}
