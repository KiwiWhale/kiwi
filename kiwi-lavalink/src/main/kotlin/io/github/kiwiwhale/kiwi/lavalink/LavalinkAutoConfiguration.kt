package io.github.kiwiwhale.kiwi.lavalink

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.discord.bot.Discord
import io.github.kiwiwhale.kiwi.plugin.AutoConfiguration
import io.github.kiwiwhale.kiwi.plugin.Plugin

object LavalinkSupport : Plugin<LavalinkConfig, Lavalink> {
    override fun create(application: Application, configure: LavalinkConfig.() -> Unit): Lavalink {
        val settings = application.configuration
        val config = LavalinkConfig().apply {
            settings["kiwi.lavalink.url"]?.let { url = it }
            password = settings["kiwi.lavalink.password"]
            restore = settings["kiwi.lavalink.restore"].toBoolean()
            configure()
        }
        val password = config.password ?: settings.require("kiwi.lavalink.password")
        return Lavalink(application, application.plugin(Discord), config.url, password, config.restore)
    }
}

/** Makes [Lavalink] injectable when kiwi-lavalink is on the classpath and a password is set. */
class LavalinkAutoConfiguration : AutoConfiguration {
    override suspend fun configure(application: Application) {
        if (!application.isInstalled(Discord) || application.isInstalled(LavalinkSupport)) return
        if (application.configuration["kiwi.lavalink.password"] == null) return
        application.provide(application.install(LavalinkSupport))
    }
}
