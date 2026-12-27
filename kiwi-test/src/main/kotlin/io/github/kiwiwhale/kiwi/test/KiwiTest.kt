package io.github.kiwiwhale.kiwi.test

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.config.Configuration
import io.github.kiwiwhale.kiwi.discord.bot.DiscordBackend
import io.github.kiwiwhale.kiwi.discord.bot.DiscordConfig
import io.github.kiwiwhale.kiwi.setupKiwi
import io.github.kiwiwhale.kiwi.store.Store
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import kotlin.reflect.KClass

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
