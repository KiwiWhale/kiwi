package io.github.kiwiwhale.kiwi.scheduling

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.annotation.Task
import io.github.kiwiwhale.kiwi.di.Handler
import io.github.kiwiwhale.kiwi.log.Log
import io.github.kiwiwhale.kiwi.store.Store
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.net.URLDecoder
import java.net.URLEncoder
import java.time.Instant
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.time.Duration
import kotlin.time.toJavaDuration
import kotlin.time.toKotlinDuration

/** A task that is waiting to run. */
data class ScheduledTask(val id: String, val name: String, val at: Instant, val arguments: List<String>)

private val TYPES = setOf<KClass<*>>(String::class, Int::class, Long::class, Double::class, Boolean::class)

/**
 * Runs `@Task` functions later. Inject it into any component.
 * A task that was waiting or running when the bot stopped runs again at the next start.
 */
class Tasks internal constructor(private val application: Application) {
    private val log = Log("kiwi.scheduling")
    private val handlers = HashMap<String, Handler>()
    private val jobs = ConcurrentHashMap<String, Job>()
    private val running = ConcurrentHashMap.newKeySet<String>()
    private val store: Store get() = application.container.get<Store>()
    private val prefix get() = application.instance.let { if (it.isEmpty()) "kiwi.task." else "kiwi.task@$it." }

    /** Runs the task once [delay] has passed, and returns an id that [cancel] takes. */
    fun after(delay: Duration, name: String, vararg arguments: Any): String =
        add(application.time.now().plus(delay.toJavaDuration()), name, arguments.toList())

    /** `tasks.after(3.days, ::unmute, userId)` */
    fun after(delay: Duration, task: KFunction<*>, vararg arguments: Any): String =
        add(application.time.now().plus(delay.toJavaDuration()), nameOf(task), arguments.toList())

    fun at(time: Instant, name: String, vararg arguments: Any): String = add(time, name, arguments.toList())

    fun at(time: Instant, task: KFunction<*>, vararg arguments: Any): String = add(time, nameOf(task), arguments.toList())

    /** False when the task has already run, is running or never existed. */
    @Synchronized
    fun cancel(id: String): Boolean {
        if (id in running || store[prefix + id] == null) return false
        jobs.remove(id)?.cancel()
        store.remove(prefix + id)
        return true
    }

    /** What is waiting, soonest first. */
    fun scheduled(name: String? = null): List<ScheduledTask> =
        store.keys(prefix).mapNotNull { read(it.removePrefix(prefix)) }
            .filter { name == null || it.name == name }
            .sortedBy { it.at }

    internal fun start(tasks: List<Handler>) {
        for (handler in tasks) {
            val name = (handler.annotation as Task).name.ifEmpty { handler.function.name }
            if (handler.parameters.any { it.type.classifier !in TYPES }) {
                throw KiwiException("${handler.name}: @Task takes String, Int, Long, Double or Boolean parameters")
            }
            handlers.put(name, handler)?.let {
                throw KiwiException("Two @Task functions named '$name': ${it.name}, ${handler.name}")
            }
        }
        scheduled().forEach(::launch)
    }

    internal fun stop() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
    }

    private fun nameOf(task: KFunction<*>): String {
        val named = handlers.filterValues { it.function.name == task.name }
        return named.keys.singleOrNull()
            ?: throw KiwiException(if (named.isEmpty()) "${task.name} is not a @Task" else "Several tasks are called ${task.name}, use the name")
    }

    private fun add(at: Instant, name: String, arguments: List<Any>): String {
        val handler = handlers[name] ?: throw KiwiException("No @Task named '$name'. Tasks can be added once the application has started")
        val parameters = handler.parameters
        if (arguments.size != parameters.size) {
            throw KiwiException("Task '$name' takes ${parameters.size} argument(s), got ${arguments.size}")
        }
        parameters.zip(arguments).forEach { [parameter, argument] ->
            val type = parameter.type.classifier as KClass<*>
            if (!type.isInstance(argument)) {
                throw KiwiException("Task '$name': ${parameter.name} must be ${type.simpleName}")
            }
        }
        val task = ScheduledTask(UUID.randomUUID().toString().take(13), name, at, arguments.map { it.toString() })
        synchronized(this) {
            val parts = listOf(name, at.toEpochMilli().toString()) + task.arguments
            store[prefix + task.id] = parts.joinToString("|") { URLEncoder.encode(it, Charsets.UTF_8) }
            launch(task)
        }
        return task.id
    }

    private fun read(id: String): ScheduledTask? {
        val parts = store[prefix + id]?.split('|')?.map { URLDecoder.decode(it, Charsets.UTF_8) } ?: return null
        val millis = parts.getOrNull(1)?.toLongOrNull() ?: return null
        return ScheduledTask(id, parts[0], Instant.ofEpochMilli(millis), parts.drop(2))
    }

    private fun launch(task: ScheduledTask) {
        val handler = handlers[task.name]
        if (handler == null) {
            log.warn("No @Task named '${task.name}', leaving it in the store")
            return
        }
        val job = application.scope.launch(start = CoroutineStart.LAZY) {
            val wait = java.time.Duration.between(application.time.now(), task.at).toKotlinDuration()
            if (wait.isPositive()) application.time.sleep(wait)
            // Not before every plugin is up, so that an overdue task can already use them.
            application.ready.await()
            run(task, handler)
        }
        jobs[task.id] = job
        job.start()
    }

    private suspend fun run(task: ScheduledTask, handler: Handler) {
        synchronized(this) {
            if (store[prefix + task.id] == null) return
            running.add(task.id)
        }
        try {
            val arguments = handler.parameters.zip(task.arguments).associate { [parameter, text] ->
                parameter to when (parameter.type.classifier) {
                    Int::class -> text.toInt()
                    Long::class -> text.toLong()
                    Double::class -> text.toDouble()
                    Boolean::class -> text.toBoolean()
                    else -> text
                }
            }
            handler.call(arguments)
        } catch (e: CancellationException) {
            // Stopped halfway: it stays in the store and runs again.
            running.remove(task.id)
            throw e
        } catch (e: Exception) {
            log.error("${handler.name} failed", e)
        }
        synchronized(this) {
            store.remove(prefix + task.id)
            running.remove(task.id)
            jobs.remove(task.id)
        }
    }
}
