package io.github.kiwiwhale.kiwi.discord.variable

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.di.Handler
import io.github.kiwiwhale.kiwi.discord.annotation.Options
import io.github.kiwiwhale.kiwi.discord.annotation.Variable
import io.github.kiwiwhale.kiwi.discord.cache.Cache
import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.log.Log
import kotlinx.coroutines.*
import kotlin.time.TimeMark

private val NAME = Regex("\\{(\\w+)}")
private val BUILT_IN = setOf("name", "username", "id", "server")

/** Who a text is being written for. */
internal class Viewer(
    val user: User?, val member: Member?, val guildId: String?,
    /** When set, a function that hasn't returned by then is given up on. A form has to open in time. */
    val deadline: TimeMark? = null,
)

/**
 * The `@Variable` and `@Options` functions. Inject it into a component to fill texts of your own.
 * Only fill texts that you wrote: what users typed would be able to read your variables.
 */
class Variables internal constructor(private val cache: Cache) {
    private val log = Log("kiwi.discord")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val variables = HashMap<String, Handler>()
    private val options = HashMap<String, Handler>()

    internal fun register(handler: Handler) {
        val (name, into) = when (val annotation = handler.annotation) {
            is Variable -> annotation.name to variables
            else -> (annotation as Options).name to options
        }
        val kind = "@${handler.annotation.annotationClass.simpleName}"
        if (!name.matches(Regex("\\w+"))) throw KiwiException("${handler.name}: a $kind name is letters, digits or _")
        if (into === variables && name in BUILT_IN) throw KiwiException("${handler.name}: {$name} is built in")
        if (handler.parameters.any { it.type.classifier != User::class && it.type.classifier != Member::class }) {
            throw KiwiException("${handler.name}: $kind can only take a User and a Member?")
        }
        if (into.put(name, handler) != null) throw KiwiException("Two $kind functions named '$name'")
    }

    /** [text] with each `{name}` filled in for [user]. A name nothing answers to is left as it is. */
    suspend fun fill(text: String, user: User? = null, member: Member? = null, guildId: String? = null): String =
        fill(text, Viewer(user, member, guildId), emptyMap())

    /** One pass, so whatever a value contains is never filled in again. [given] wins over variables. */
    internal suspend fun fill(text: String, viewer: Viewer, given: Map<String, Any?>): String {
        val matches = NAME.findAll(text).toList()
        if (matches.isEmpty()) return text
        val known = HashMap<String, String?>()
        for (match in matches) {
            val name = match.groupValues[1]
            if (name !in known) known[name] = if (name in given) given[name].toString() else value(name, viewer)
        }
        return NAME.replace(text) { known[it.groupValues[1]] ?: it.value }
    }

    private suspend fun value(name: String, viewer: Viewer): String? = when (name) {
        "name" -> viewer.member?.displayName ?: viewer.user?.displayName
        "username" -> viewer.user?.username
        "id" -> viewer.user?.id
        "server" -> viewer.guildId?.let { cache.guild(it)?.name }
        else -> variables[name]?.let { call(it, viewer) }?.toString()
    }

    /** The first `{name}` in [text] that is neither built in nor a `@Variable`. */
    internal fun unknownIn(text: String): String? =
        NAME.findAll(text).map { it.groupValues[1] }.firstOrNull { it !in BUILT_IN && it !in variables }

    internal fun hasOptions(name: String) = name in options

    internal suspend fun choices(name: String, viewer: Viewer): List<String> {
        val handler = options[name] ?: throw KiwiException("No @Options function named '$name'")
        val result = call(handler, viewer) ?: return emptyList()
        if (result == "") return emptyList()
        if (result !is Iterable<*>) throw KiwiException("${handler.name}: @Options returns a list")
        return result.map { it.toString() }.filter { it.isNotEmpty() && it.length <= 100 }.distinct().take(25)
    }

    // null when the function needs someone and there is nobody, as in a panel.
    private suspend fun call(handler: Handler, viewer: Viewer): Any? {
        val arguments = handler.parameters.associateWith {
            val value: Any? = if (it.type.classifier == User::class) viewer.user else viewer.member
            if (value == null && !it.type.isMarkedNullable) return null
            value
        }
        val deadline = viewer.deadline ?: return handler.call(arguments)
        // Waited for from outside, so that even a function that blocks can be left behind.
        val running = scope.async(currentCoroutineContext().minusKey(Job)) { handler.call(arguments) }
        if (withTimeoutOrNull(-deadline.elapsedNow()) { running.join() } != null) return running.await()
        log.warn("${handler.name} was too slow for a form, which has to open within 3 seconds. Cache what it reads.")
        return ""
    }
}
