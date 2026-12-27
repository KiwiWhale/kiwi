package io.github.kiwiwhale.kiwi

import io.github.kiwiwhale.kiwi.discord.bot.Discord
import io.github.kiwiwhale.kiwi.discord.bot.DiscordConfig
import io.github.kiwiwhale.kiwi.scheduling.Scheduling

/** Runs the bot and blocks until it is stopped. */
inline fun <reified T : Any> kiwi(noinline configure: DiscordConfig.() -> Unit = {}) =
    launchAndAwait(T::class) { setupKiwi(configure) }

/** Installs what every bot needs. Used by [kiwi] and the test module. */
fun Application.setupKiwi(configure: DiscordConfig.() -> Unit = {}) {
    install(Scheduling)
    lateinit var config: DiscordConfig
    val bot = install(Discord) {
        config = this
        configure()
    }
    config.commandBlocks.forEach { bot.it() }
    config.moduleBlocks.forEach { it() }
}
