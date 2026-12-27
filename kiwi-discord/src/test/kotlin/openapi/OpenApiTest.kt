package openapi

import io.github.kiwiwhale.kiwi.discord.action.message
import io.github.kiwiwhale.kiwi.discord.action.send
import io.github.kiwiwhale.kiwi.discord.channel.typed
import io.github.kiwiwhale.kiwi.discord.client.ChannelMove
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.client.MessageSearch
import io.github.kiwiwhale.kiwi.discord.client.SearchAuthor
import io.github.kiwiwhale.kiwi.discord.client.SearchHas
import io.github.kiwiwhale.kiwi.discord.entity.ChannelType
import io.github.kiwiwhale.kiwi.discord.entity.Emoji
import io.github.kiwiwhale.kiwi.discord.entity.EventStatus
import io.github.kiwiwhale.kiwi.discord.entity.ForumTag
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.entity.PermissionOverwrite
import io.github.kiwiwhale.kiwi.discord.entity.SoundboardSound
import io.github.kiwiwhale.kiwi.discord.entity.Webhook
import io.github.kiwiwhale.kiwi.discord.http.HttpCall
import io.github.kiwiwhale.kiwi.discord.http.HttpReply
import io.github.kiwiwhale.kiwi.discord.http.HttpTransport
import io.github.kiwiwhale.kiwi.discord.http.RestClient
import io.github.kiwiwhale.kiwi.discord.internal.objects
import io.github.kiwiwhale.kiwi.discord.message.MessageBuilder
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import io.github.kiwiwhale.kiwi.discord.message.Upload
import io.github.kiwiwhale.kiwi.discord.message.message
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.*
import java.io.File
import java.net.URLDecoder
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.reflect.KFunction
import kotlin.reflect.KParameter
import kotlin.reflect.KVisibility
import kotlin.reflect.full.callSuspendBy
import kotlin.reflect.full.instanceParameter
import kotlin.reflect.full.memberFunctions
import kotlin.reflect.jvm.jvmErasure
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

private const val ID = "1234567890123456789"

/**
 * Calls every REST function of [DiscordClient] and checks the requests against Discord's OpenAPI
 * description. Set KIWI_OPENAPI to its path to run it:
 * https://github.com/discord/discord-api-spec/blob/main/specs/openapi.json
 */
class OpenApiTest {
    private class Recorder : HttpTransport {
        val calls = CopyOnWriteArrayList<HttpCall>()

        override suspend fun send(call: HttpCall): HttpReply {
            calls += call
            return HttpReply(200, """{"id":"$ID","name":"x","channel_id":"$ID","token":"t"}""")
        }
    }

    @Test
    fun requestsMatchDiscordsDescription() {
        val path = System.getenv("KIWI_OPENAPI")?.takeIf { File(it).isFile } ?: return
        val spec = Spec(Json.parseToJsonElement(File(path).readText()) as JsonObject)
        val problems = sortedSetOf<String>()
        val unsent = sortedSetOf<String>()
        var checked = 0
        for (function in functions()) {
            val recorder = Recorder()
            val client = client(recorder)
            call(client, function)
            if (recorder.calls.isEmpty()) unsent += function.name
            recorder.calls.forEach { call ->
                checked++
                if ("${call.method} ${call.path.substringBefore('?')}" in UNDESCRIBED) return@forEach
                spec.check(call).filterNot { it in DOCUMENTED }.forEach { problems += "${function.name}: ${call.method} ${call.path.substringBefore('?')}: $it" }
            }
        }
        println("Checked $checked requests; no request from: $unsent")
        assertTrue(problems.isEmpty(), "\n" + problems.joinToString("\n"))
        assertTrue(checked > 150, "only $checked requests were checked")
    }

    private fun client(transport: HttpTransport): DiscordClient {
        val constructor = DiscordClient::class.java.declaredConstructors.first { it.parameterCount == 1 }
        constructor.isAccessible = true
        val client = constructor.newInstance(RestClient(transport)) as DiscordClient
        generateSequence<Class<*>>(client.javaClass) { it.superclass }
            .flatMap { it.declaredFields.asSequence() }.first { it.name == "applicationId" }
            .apply { isAccessible = true }.set(client, ID)
        return client
    }

    private fun functions(): List<KFunction<*>> {
        // Waiting for a person, or a way around the typed functions.
        val skip = setOf("awaitDirectMessage", "request", "equals", "hashCode", "toString")
        return DiscordClient::class.memberFunctions.filter {
            it.visibility == KVisibility.PUBLIC && it.name !in skip
        }.sortedBy { it.toString() }
    }

    private fun call(client: DiscordClient, function: KFunction<*>) = runBlocking {
        val arguments = HashMap<KParameter, Any?>()
        for (parameter in function.parameters) {
            arguments[parameter] = if (parameter == function.instanceParameter) client else value(parameter)
        }
        runCatching {
            withTimeoutOrNull(2_000) {
                val result = if (function.isSuspend) function.callSuspendBy(arguments) else function.callBy(arguments)
                if (result is Flow<*>) result.take(1).toList()
            }
        }
    }

    private fun value(parameter: KParameter): Any? {
        val name = parameter.name!!
        val type = parameter.type.jvmErasure
        return when {
            name == "action" && type == Int::class -> 1
            type == String::class -> when (name) {
                "emoji" -> "🎉"
                "name", "username", "query", "nick", "tags" -> "kiwi"
                "path" -> "/x"
                "code" -> "abc"
                "location", "topic", "status", "description", "text", "question" -> "hello"
                else -> ID
            }
            type == Int::class -> if (name in setOf("position", "offset", "maxUses", "color")) 0 else 2
            type == Boolean::class -> true
            type == Double::class -> 1.0
            type == Duration::class -> 1.hours
            type == Instant::class -> Instant.now().plusSeconds(3600)
            type == ByteArray::class -> byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0, 0)
            type == Set::class -> setOf(Permission.VIEW_CHANNEL)
            type == Upload::class -> Upload("kiwi.png", byteArrayOf(1), null)
            type == OutgoingMessage::class -> message { content = "hello" }
            type == Message::class -> Message(ID, ID, ID, null, "hi")
            type == Webhook::class -> Webhook(ID, "token")
            type == SoundboardSound::class -> SoundboardSound(ID, "kiwi", 1.0, ID, null)
            type == ChannelType::class -> ChannelType.TEXT
            type == EventStatus::class -> EventStatus.CANCELED
            type == Emoji::class -> Emoji("kiwi", ID)
            type == JsonObject::class -> JsonObject(emptyMap())
            type == List::class -> when (name) {
                "overwrites" -> listOf(PermissionOverwrite(ID, false, 1, 2))
                "records" -> emptyList<JsonObject>()
                "moves" -> listOf(ChannelMove(ID, position = 1, parentId = ID, syncPermissions = true))
                "tags" -> listOf(ForumTag(ID, "kiwi", emojiId = ID), ForumTag("", "new", emoji = "🎉"))
                else -> listOf(ID, "1234567890123456788")
            }
            name == "matching" -> { _: Message -> true }
            name == "block" && "MessageSearch" in parameter.type.toString() -> { search: MessageSearch ->
                search.content = "kiwi"
                search.authors += ID
                search.authorTypes += SearchAuthor.USER
                search.channels += ID
                search.mentions += ID
                search.mentionedRoles += ID
                search.mentionsEveryone = false
                search.has += SearchHas.entries
                search.linkHosts += "example.com"
                search.fileNames += "a"
                search.fileExtensions += "png"
                search.pinned = true
                search.before = Instant.now()
                search.after = Instant.now()
                search.includeAgeRestricted = true
            }
            name == "block" -> { builder: MessageBuilder -> builder.content = "hello" }
            else -> error("No test value for $name: ${parameter.type}")
        }
    }

    private companion object {
        val PERMISSION_FIELDS = setOf("allow", "deny", "permissions")

        // Where Discord's documentation and its description disagree, kiwi follows the documentation.
        val UNDESCRIBED = setOf("GET /applications/$ID/skus")
        val DOCUMENTED = setOf(
            "body.message_reference.type must be 0, not 1", // Forwarding.
            "body.description is string, not object|null", // Editing the application.
        )
    }

    /** The parts of JSON Schema that Discord's description uses. */
    private class Spec(private val root: JsonObject) {
        private val paths = (root["paths"] as JsonObject).entries.sortedBy { it.key.count { c -> c == '{' } }.map {
            Regex(it.key.replace(Regex("\\{[^}]+}"), "[^/]+")) to it.value as JsonObject
        }

        fun check(call: HttpCall): List<String> {
            val path = call.path.substringBefore('?')
            val method = call.method.lowercase()
            val item = paths.firstOrNull { (pattern, item) -> pattern.matches(path) && method in item }?.second
                ?: return listOf("no such endpoint")
            val operation = item[method] as JsonObject
            val problems = ArrayList<String>()
            val parameters = (item.objects("parameters") + operation.objects("parameters"))
                .filter { it.text("in") == "query" }.associateBy { it.text("name")!! }
            call.path.substringAfter('?', "").split('&').filter { it.isNotEmpty() }
                .map { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") }
                .groupBy({ it.first }, { it.second })
                .forEach { (name, values) ->
                    val parameter = parameters[name]
                    if (parameter == null) problems += "unknown query parameter $name"
                    else {
                        val schema = resolve(parameter["schema"] as JsonObject)
                        val items = if ("items" in schema) resolve(schema["items"] as JsonObject) else schema
                        values.forEach { text -> problems += validate(typed(text, items), items, name) }
                    }
                }
            val content = (operation["requestBody"] as? JsonObject)?.get("content") as? JsonObject
            val schema = (content?.get("application/json") as? JsonObject)?.get("schema") as? JsonObject
            if (call.body != null && call.form.isEmpty()) {
                if (schema == null) problems += "takes no JSON body"
                else problems += validate(Json.parseToJsonElement(call.body!!), schema, "body")
            }
            return problems
        }

        // Query values arrive as text, so they are read as the type the schema asks for.
        private fun typed(text: String, schema: JsonObject): JsonElement = when {
            "integer" in types(schema) -> text.toLongOrNull()?.let(::JsonPrimitive) ?: JsonPrimitive(text)
            "boolean" in types(schema) -> text.toBooleanStrictOrNull()?.let(::JsonPrimitive) ?: JsonPrimitive(text)
            else -> JsonPrimitive(text)
        }

        private fun resolve(schema: JsonObject): JsonObject {
            val reference = schema.text("\$ref") ?: return schema
            return resolve(reference.removePrefix("#/").split('/').fold(root) { at, key -> at[key] as JsonObject })
        }

        private fun types(schema: JsonObject): List<String> = when (val type = schema["type"]) {
            is JsonPrimitive -> listOf(type.content)
            is JsonArray -> type.map { (it as JsonPrimitive).content }
            else -> emptyList()
        }

        private fun validate(value: JsonElement, raw: JsonObject, at: String): List<String> {
            val schema = resolve(raw)
            for (key in listOf("oneOf", "anyOf")) {
                val options = schema.objects(key)
                if (options.isEmpty()) continue
                val results = options.map { validate(value, it, at) }
                if (results.any { it.isEmpty() }) return emptyList()
                // The closest option explains the failure best, and "is not null" never does.
                return results.filterIndexed { index, _ -> types(resolve(options[index])) != listOf("null") }
                    .ifEmpty { results }.minBy { it.size }
            }
            val problems = ArrayList<String>()
            schema.objects("allOf").forEach { problems += validate(value, it, at) }
            val allowed = types(schema)
            // Permission sets go as decimal strings, though the description calls them integers.
            if (at.substringAfterLast('.') in PERMISSION_FIELDS && value is JsonPrimitive && value.isString &&
                value.content.toLongOrNull() != null
            ) return problems
            val actual = when {
                value is JsonNull -> "null"
                value is JsonObject -> "object"
                value is JsonArray -> "array"
                (value as JsonPrimitive).isString -> "string"
                value.content == "true" || value.content == "false" -> "boolean"
                value.content.toLongOrNull() != null -> "integer"
                else -> "number"
            }
            if (allowed.isNotEmpty() && actual !in allowed && !(actual == "integer" && "number" in allowed)) {
                return problems + "$at is $actual, not ${allowed.joinToString("|")}"
            }
            (schema["const"] as? JsonPrimitive)?.let { if (it != value) problems += "$at must be $it, not $value" }
            (schema["enum"] as? JsonArray)?.let { if (value !in it) problems += "$at: $value is not one of $it" }
            if (value is JsonObject && "properties" in schema) {
                val properties = schema["properties"] as JsonObject
                value.forEach { (key, child) ->
                    val property = properties[key] as? JsonObject
                    if (property == null) problems += "$at has unknown field $key"
                    else problems += validate(child, property, "$at.$key")
                }
                (schema["required"] as? JsonArray)?.map { (it as JsonPrimitive).content }
                    ?.filter { it !in value }?.forEach { problems += "$at is missing $it" }
            }
            if (value is JsonArray) (schema["items"] as? JsonObject)?.let { items ->
                value.forEachIndexed { index, child -> problems += validate(child, items, "$at[$index]") }
            }
            return problems
        }

        private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.content

        private fun JsonObject.objects(key: String) = (this[key] as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()
    }
}
