package io.github.kiwiwhale.kiwi.discord.event

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.di.Handler
import io.github.kiwiwhale.kiwi.discord.action.CurrentClient
import io.github.kiwiwhale.kiwi.discord.cache.Cache
import io.github.kiwiwhale.kiwi.discord.channel.ForumChannel
import io.github.kiwiwhale.kiwi.discord.channel.ThreadChannel
import io.github.kiwiwhale.kiwi.discord.channel.lookUp
import io.github.kiwiwhale.kiwi.discord.channel.typed
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.interaction.Waiters
import io.github.kiwiwhale.kiwi.log.Log
import io.github.kiwiwhale.kiwi.time.KiwiTime
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.reflect.KClass
import kotlin.reflect.full.isSubclassOf
import kotlin.time.Duration
import kotlinx.coroutines.channels.Channel as Queue

/** Hands events to subscribers, open flows and whoever is waiting for one. */
internal class EventHub(
    private val client: DiscordClient,
    private val cache: Cache,
    private val log: Log,
    time: () -> KiwiTime,
) {
    private class Subscription(val type: KClass<*>, val name: String, val block: suspend (DiscordEvent) -> Unit)

    private val subscriptions = ArrayList<Subscription>()
    private val streams = CopyOnWriteArrayList<SendChannel<DiscordEvent>>()
    private val waiters = Waiters<DiscordEvent>(time)

    val types: List<KClass<*>> get() = subscriptions.map { it.type }

    @Suppress("UNCHECKED_CAST")
    fun <E : DiscordEvent> subscribe(type: KClass<E>, block: suspend (E) -> Unit) {
        subscriptions += Subscription(type, "subscribe<${type.simpleName}>") { block(it as E) }
    }

    /** A `@Subscribe` function. */
    fun subscribe(handler: Handler) {
        val parameter = handler.parameters.singleOrNull()
        val type = parameter?.type?.classifier as? KClass<*>
        if (parameter == null || type == null || !type.isSubclassOf(DiscordEvent::class)) {
            throw KiwiException("${handler.name}: @Subscribe needs one DiscordEvent parameter")
        }
        subscriptions += Subscription(type, handler.name) { handler.call(mapOf(parameter to it)) }
    }

    /** A `@Post` function. */
    fun subscribePosts(handler: Handler, forums: List<String>) {
        val parameter = handler.parameters.singleOrNull()
        if (parameter == null || parameter.type.classifier != ThreadChannel::class) {
            throw KiwiException("${handler.name}: @Post needs one ThreadChannel parameter")
        }
        subscriptions += Subscription(ThreadCreate::class, handler.name) { event ->
            val thread = (event as ThreadCreate).thread
            val parent = thread.parentId
            if (!event.newlyCreated || parent == null || thread.ownerId == cache.self?.id) return@Subscription
            val forum = lookUp(parent)
            if (forum.typed !is ForumChannel) return@Subscription
            if (forums.isEmpty() || forum.id in forums || forum.name in forums) {
                handler.call(mapOf(parameter to ThreadChannel(thread)))
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun <E : DiscordEvent> await(type: KClass<E>, timeout: Duration, predicate: (E) -> Boolean): E? =
        waiters.expect { type.isInstance(it) && predicate(it as E) }.await(timeout) as E?

    fun <E : DiscordEvent> flow(type: KClass<E>): Flow<E> = kotlinx.coroutines.flow.flow {
        val channel = Queue<DiscordEvent>(Queue.UNLIMITED)
        streams.add(channel)
        try {
            @Suppress("UNCHECKED_CAST")
            for (event in channel) if (type.isInstance(event)) emit(event as E)
        } finally {
            streams.remove(channel)
        }
    }

    suspend fun publish(event: DiscordEvent): Unit = coroutineScope {
        waiters.offerAll(event)
        streams.forEach { it.trySend(event) }
        subscriptions.filter { it.type.isInstance(event) }.forEach { subscription ->
            launch(CurrentClient(client)) {
                try {
                    subscription.block(event)
                } catch (e: Exception) {
                    currentCoroutineContext().ensureActive()
                    log.error("${subscription.name} failed", e)
                }
            }
        }
    }
}
