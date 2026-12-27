package io.github.kiwiwhale.kiwi.voice

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.discord.bot.Discord
import io.github.kiwiwhale.kiwi.discord.bot.Workers
import io.github.kiwiwhale.kiwi.plugin.AutoConfiguration
import io.github.kiwiwhale.kiwi.plugin.Plugin

object VoiceSupport : Plugin<VoiceConfig, Voice> {
    override fun create(application: Application, configure: VoiceConfig.() -> Unit): Voice =
        Voice(application, application.configuration["kiwi.voice.libdave"], application.plugin(Discord))
            .also { it.attach(application.container.get<Workers>()) }
}

/** Makes [Voice] injectable when kiwi-voice is on the classpath. */
class VoiceAutoConfiguration : AutoConfiguration {
    override suspend fun configure(application: Application) {
        if (!application.isInstalled(Discord) || application.isInstalled(VoiceSupport)) return
        application.provide(application.install(VoiceSupport))
    }
}
