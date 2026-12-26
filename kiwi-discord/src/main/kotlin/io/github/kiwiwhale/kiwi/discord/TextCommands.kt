package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.Handler
import io.github.kiwiwhale.kiwi.HandlerAnnotation
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.Translations
import io.github.kiwiwhale.kiwi.convertValue
import kotlin.reflect.KClass
import kotlin.reflect.KParameter
import kotlin.time.Duration

/**
 * A chat command such as `!ping`. Words after the name fill the parameters in order, and a last
 * String parameter takes the rest of the message. Needs the MESSAGE_CONTENT intent.
 */
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class TextCommand(val name: String)

class TextContext internal constructor(
    val message: Message,
    override val member: Member?,
    override val client: DiscordClient,
    private val translations: Translations,
) : CallContext {
    override val user: User get() = message.author!!
    override val guildId: String? get() = message.guildId
    override val channelId: String get() = message.channelId

    suspend fun reply(text: String): Message = client.reply(message, text)

    suspend fun reply(message: OutgoingMessage): Message = client.reply(this.message, message)

    override fun t(key: String, vararg values: Pair<String, Any?>): String = translations.get(key, null, *values)
}

private class Word(val text: String, val start: Int)

private val WORD = Regex("\"([^\"]*)\"|(\\S+)")

private fun words(text: String) = WORD.findAll(text).map {
    Word(it.groups[1]?.value ?: it.value, it.range.first)
}.toList()

private val MENTION = Regex("<@!?(\\d+)>|(\\d+)")

internal class TextDefinition(
    val handler: Handler,
    val name: List<String>,
    val guards: Guards,
    private val parameters: List<KParameter>,
) {
    val usage: String
        get() = name.joinToString(" ") + parameters.filterNot { it.isContext() }.joinToString("") {
            if (it.isOptional || it.type.isMarkedNullable) " [${it.name}]" else " <${it.name}>"
        }

    fun matches(words: List<String>) =
        words.size >= name.size && name.indices.all { words[it].equals(name[it], ignoreCase = true) }

    /** null when [body], the text after the prefix, doesn't fit the parameters. */
    fun arguments(body: String, context: TextContext, cache: Cache): Map<KParameter, Any?>? {
        val words = words(body).drop(name.size)
        val arguments = HashMap<KParameter, Any?>()
        val values = parameters.filterNot { it.isContext() }
        var next = 0
        for (parameter in parameters) {
            if (parameter.isContext()) {
                arguments[parameter] = if (parameter.type.classifier == Message::class) context.message else context
                continue
            }
            val word = words.getOrNull(next)
            if (word == null) {
                when {
                    parameter.isOptional -> Unit
                    parameter.type.isMarkedNullable -> arguments[parameter] = null
                    else -> return null
                }
                continue
            }
            val rest = parameter == values.last() && parameter.type.classifier == String::class
            arguments[parameter] = when {
                rest -> body.substring(words(body)[name.size + next].start).trim()
                parameter.type.classifier == User::class -> user(word.text, context.message, cache) ?: return null
                else -> try {
                    convertValue(word.text, parameter.type)
                } catch (e: KiwiException) {
                    return null
                }
            }
            next = if (rest) words.size else next + 1
        }
        return if (next < words.size) null else arguments
    }

    private fun user(text: String, message: Message, cache: Cache): User? {
        val match = MENTION.matchEntire(text) ?: return null
        val id = match.groupValues[1].ifEmpty { match.groupValues[2] }
        return message.mentions.firstOrNull { it.id == id } ?: cache.user(id)
    }
}

private fun KParameter.isContext() =
    type.classifier in setOf(TextContext::class, CallContext::class, Message::class)

private val SIMPLE = setOf<KClass<*>>(
    String::class, Int::class, Long::class, Double::class, Boolean::class, Duration::class, User::class,
)

internal fun textCommand(handler: Handler, name: String): TextDefinition {
    handler.checkReturnType()
    handler.function.annotations.firstOrNull { it is Ephemeral || it is InvokerOnly }?.let {
        throw KiwiException("${handler.name}: @${it.annotationClass.simpleName} doesn't work on @TextCommand")
    }
    handler.parameters.forEach {
        val type = it.type.classifier as KClass<*>
        if (!it.isContext() && type !in SIMPLE && !type.java.isEnum) {
            throw KiwiException("${handler.name}: unsupported parameter type ${it.type}")
        }
    }
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) throw KiwiException("${handler.name}: the command needs a name")
    return TextDefinition(handler, words, handler.guards(), handler.parameters)
}
