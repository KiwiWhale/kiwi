package io.github.kiwiwhale.kiwi.test

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.Configuration
import io.github.kiwiwhale.kiwi.Store
import io.github.kiwiwhale.kiwi.discord.Channel
import io.github.kiwiwhale.kiwi.discord.Discord
import io.github.kiwiwhale.kiwi.discord.DiscordBackend
import io.github.kiwiwhale.kiwi.discord.DiscordBot
import io.github.kiwiwhale.kiwi.discord.DiscordConfig
import io.github.kiwiwhale.kiwi.discord.DiscordEvent
import io.github.kiwiwhale.kiwi.discord.Permission
import io.github.kiwiwhale.kiwi.discord.Role
import io.github.kiwiwhale.kiwi.discord.TypedChannel
import io.github.kiwiwhale.kiwi.discord.http.HttpCall
import io.github.kiwiwhale.kiwi.discord.http.HttpReply
import io.github.kiwiwhale.kiwi.discord.http.HttpTransport
import io.github.kiwiwhale.kiwi.setupKiwi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.reflect.KClass

/** Records REST calls instead of sending them. */
class FakeDiscord : HttpTransport {
    val calls = CopyOnWriteArrayList<HttpCall>()
    private val stubs = CopyOnWriteArrayList<Triple<String, String, HttpReply>>()

    /** Answers [method] calls whose path ends with [path], for REST reads such as `client.history`. */
    fun stub(method: String, path: String, body: String, status: Int = 200) {
        stubs.add(0, Triple(method, path, HttpReply(status, body)))
    }

    override suspend fun send(call: HttpCall): HttpReply {
        calls.add(call)
        stubs.firstOrNull { (method, path) -> call.method == method && call.path.substringBefore('?').endsWith(path) }
            ?.let { return it.third }
        return when {
            call.method == "POST" && call.path.substringBefore('?').count { it == '/' } == 3 && call.path.startsWith("/webhooks/") ->
                HttpReply(200, """{"id":"901","channel_id":"300","content":""}""")
            call.path == "/applications/@me" -> HttpReply(200, """{"id":"1"}""")
            call.method == "POST" && call.path.endsWith("/messages") ->
                HttpReply(200, """{"id":"900","channel_id":"300","content":""}""")
            call.path == "/users/@me/channels" -> {
                val to = (Json.parseToJsonElement(call.body!!) as JsonObject)["recipient_id"] as JsonPrimitive
                HttpReply(200, """{"id":"dm-${to.content}"}""")
            }
            else -> HttpReply(204)
        }
    }
}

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

/** What the user would see after one interaction. */
class Response(val calls: List<HttpCall>) {
    private var message: JsonObject? = null
    private var modal: JsonObject? = null
    private var choiceList: List<String> = emptyList()

    var deferred: Boolean = false
        private set
    var ephemeral: Boolean = false
        private set

    init {
        for (call in calls) {
            val body = call.body?.let { Json.parseToJsonElement(it) as? JsonObject } ?: continue
            if (!call.path.endsWith("/callback")) {
                message = body
                if (call.method == "POST") ephemeral = body.isEphemeral()
                continue
            }
            val data = body["data"] as? JsonObject
            when (body.text("type")) {
                "4", "7" -> {
                    message = data
                    ephemeral = data?.isEphemeral() == true
                }
                "5" -> {
                    deferred = true
                    ephemeral = data?.isEphemeral() == true
                }
                "6" -> deferred = true
                "8" -> choiceList = data?.array("choices").orEmpty().map { it.text("value")!! }
                "9" -> modal = data
            }
        }
    }

    val content: String? get() = message?.text("content")
    val files: List<String> get() = message?.array("attachments").orEmpty().mapNotNull { it.text("filename") }
    val embeds: List<JsonObject> get() = message?.array("embeds").orEmpty()
    val componentIds: List<String> get() = components().mapNotNull { it.text("custom_id") }

    /** The text blocks of a Components V2 message. */
    val texts: List<String>
        get() = components().filter { it.text("type") == "10" }.mapNotNull { it.text("content") }
    val modalId: String? get() = modal?.text("custom_id")
    val choices: List<String> get() = choiceList

    private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.isEphemeral() = (text("flags")?.toInt() ?: 0) and 64 != 0

    private fun components(): List<JsonObject> {
        fun walk(component: JsonObject): List<JsonObject> = listOf(component) +
            component.array("components").flatMap(::walk) + listOfNotNull(component["accessory"] as? JsonObject)
        return message?.array("components").orEmpty().flatMap(::walk)
    }
    private fun JsonObject.array(key: String) = (this[key] as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()
}

class KiwiTestBot(val application: Application, val discord: FakeDiscord) {
    private val ids = AtomicInteger()
    private var seen = 0

    /** What Discord reports the bot may do. Narrow it to test `@RequireBotPermission`. */
    var botPermissions: Set<Permission> = Permission.entries.toSet()

    /** Waits until the bot sends a message with components, for `confirm`, `paginate` and `awaitComponent`. */
    suspend fun awaitComponents(): List<String> = withTimeout(5000) {
        while (true) {
            while (seen < discord.calls.size) {
                val ids = Response(listOf(discord.calls[seen++])).componentIds
                if (ids.isNotEmpty()) return@withTimeout ids
            }
            delay(5)
        }
        error("unreachable")
    }
    val bot: DiscordBot = application.plugin(Discord)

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

    suspend fun select(
        customId: String, vararg values: String, user: TestUser = TestUser(), invoker: TestUser = user,
    ): Response = interact(3, user, invoker) {
            put("custom_id", customId)
            put("component_type", 3)
            putJsonArray("values") { values.forEach { add(JsonPrimitive(it)) } }
        }

    /**
     * Submits a modal. A String answers a text field or radio group, a Boolean a checkbox,
     * and a List a select menu, checkbox group or file upload (file names).
     */
    suspend fun submit(customId: String, vararg fields: Pair<String, Any>, user: TestUser = TestUser()): Response =
        interact(5, user) {
            put("custom_id", customId)
            putJsonArray("components") {
                fields.forEach { (id, value) ->
                    addJsonObject {
                        put("type", 18)
                        putJsonObject("component") {
                            put("custom_id", id)
                            when (value) {
                                is List<*> -> putJsonArray("values") { value.forEach { add(JsonPrimitive(it.toString())) } }
                                is Boolean -> put("value", value)
                                else -> put("value", value.toString())
                            }
                        }
                    }
                }
            }
            putJsonObject("resolved") {
                putJsonObject("attachments") {
                    fields.map { it.second }.filterIsInstance<List<*>>().flatten().forEach { name ->
                        putJsonObject(name.toString()) {
                            put("id", name.toString())
                            put("filename", name.toString())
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
    suspend fun awaitDirectMessage(userId: String, count: Int = 1): String = withTimeout(5000) {
        while (directMessages(userId).size < count) delay(5)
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

    private fun kotlinx.serialization.json.JsonObjectBuilder.role(id: String, name: String, permissions: Long) {
        put("id", id)
        put("name", name)
        put("permissions", permissions.toString())
    }

    /** Feeds a raw gateway event, which also updates `bot.cache`. [data] is the event's JSON. */
    suspend fun dispatch(name: String, data: String) =
        bot.publish(name, Json.parseToJsonElement(data) as JsonObject)

    suspend fun emit(event: DiscordEvent) = bot.publish(event)

    private fun kotlinx.serialization.json.JsonObjectBuilder.user(user: TestUser) {
        put("id", user.id)
        put("username", user.username)
    }

    private fun kotlinx.serialization.json.JsonObjectBuilder.commandData(
        command: String, options: List<Pair<String, Any>>, focused: String? = null,
    ) {
        val path = command.split(' ')
        var level: JsonArray = JsonArray(options.map { (name, value) ->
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
        data: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit,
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

/** Starts the bot without a network and runs [block] against it. */
fun kiwiTest(
    root: KClass<*>,
    configuration: Map<String, String> = emptyMap(),
    setup: DiscordConfig.() -> Unit = {},
    block: suspend KiwiTestBot.() -> Unit,
) = runBlocking {
    val application = Application(root, Configuration(configuration))
    val discord = FakeDiscord()
    application.provide(DiscordBackend(discord, connectGateway = false))
    application.provide(Store.inMemory())
    try {
        application.setupKiwi(setup)
        application.startSuspending()
        KiwiTestBot(application, discord).block()
    } finally {
        application.stopSuspending()
    }
}

inline fun <reified T : Any> kiwiTest(
    configuration: Map<String, String> = emptyMap(),
    noinline setup: DiscordConfig.() -> Unit = {},
    noinline block: suspend KiwiTestBot.() -> Unit,
) = kiwiTest(T::class, configuration, setup, block)
