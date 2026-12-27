package io.github.kiwiwhale.kiwi.discord.action

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import kotlinx.coroutines.currentCoroutineContext
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/** Which bot the current coroutine works for. kiwi puts it on everything it starts. */
internal class CurrentClient(val client: DiscordClient) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<CurrentClient>
}

/** The clients of the running main bots, for coroutines kiwi didn't start, such as scheduled tasks. */
internal val runningClients = CopyOnWriteArrayList<DiscordClient>()

@PublishedApi
internal suspend fun currentClient(): DiscordClient = currentCoroutineContext()[CurrentClient]?.client
    ?: runningClients.singleOrNull()
    ?: throw KiwiException(
        if (runningClients.isEmpty()) "No bot is running" else "Several bots are running here: use a DiscordClient",
    )

// Messages
