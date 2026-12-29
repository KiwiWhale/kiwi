package io.github.kiwiwhale.kiwi.test

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.check.Quiet
import io.github.kiwiwhale.kiwi.config.Configuration
import io.github.kiwiwhale.kiwi.discord.bot.DiscordBackend
import io.github.kiwiwhale.kiwi.discord.bot.DiscordConfig
import io.github.kiwiwhale.kiwi.setupKiwi
import io.github.kiwiwhale.kiwi.store.Store
import kotlinx.coroutines.runBlocking
import kotlin.reflect.KClass

/** Starts the bot without a network and runs [block] against it. */
fun kiwiTest(
    root: KClass<*>,
    configuration: Map<String, String> = emptyMap(),
    setup: DiscordConfig.() -> Unit = {},
    showLogs: Boolean = false,
    block: suspend KiwiTestBot.() -> Unit,
) {
    if (showLogs) run(root, configuration, setup, block)
    else Quiet.during { run(root, configuration, setup, block) }
}

private fun run(
    root: KClass<*>, configuration: Map<String, String>, setup: DiscordConfig.() -> Unit,
    block: suspend KiwiTestBot.() -> Unit,
) = runBlocking { runBot(root, configuration, setup, block) }

internal suspend fun runBot(
    root: KClass<*>, configuration: Map<String, String>, setup: DiscordConfig.() -> Unit,
    block: suspend KiwiTestBot.() -> Unit,
) {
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
    showLogs: Boolean = false,
    noinline block: suspend KiwiTestBot.() -> Unit,
) = kiwiTest(T::class, configuration, setup, showLogs, block)
