package io.github.kiwiwhale.kiwi.dashboard

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.dashboard.annotation.Dashboard
import io.github.kiwiwhale.kiwi.discord.settings.GuildSettings
import io.github.kiwiwhale.kiwi.log.Log
import io.github.kiwiwhale.kiwi.plugin.AutoConfiguration

/** Makes [WebDashboard] injectable and, when `kiwi.dashboard.port` is set, serves it. */
class DashboardAutoConfiguration : AutoConfiguration {
    override suspend fun configure(application: Application) {
        val settings = application.configuration
        val port = settings["kiwi.dashboard.port"]?.toInt()
        val sections = if (port == null) emptyList() else application.annotated(Dashboard::class).map(::Section)
        val dashboard = WebDashboard(
            sections, { application.container.get<GuildSettings>() }, { application.time },
        )
        application.provide(dashboard)
        if (port == null) return
        val host = settings["kiwi.dashboard.host"] ?: "127.0.0.1"
        dashboard.start(host, port, settings["kiwi.dashboard.url"])
        application.closeOnStop(dashboard)
        Log("kiwi.dashboard").info("Dashboard at ${dashboard.address}, ${sections.size} section(s)")
    }
}
