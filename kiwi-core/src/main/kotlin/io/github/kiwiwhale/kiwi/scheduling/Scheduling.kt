package io.github.kiwiwhale.kiwi.scheduling

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.annotation.Cron
import io.github.kiwiwhale.kiwi.annotation.Every
import io.github.kiwiwhale.kiwi.plugin.Plugin
import kotlinx.coroutines.*

object Scheduling : Plugin<Unit, Scheduler> {
    override val handles = setOf(Every::class, Cron::class)

    override fun create(application: Application, configure: Unit.() -> Unit) = Scheduler(application)
}
