package io.github.kiwiwhale.kiwi.scheduling

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.annotation.Cron
import io.github.kiwiwhale.kiwi.annotation.Every
import io.github.kiwiwhale.kiwi.annotation.Task
import io.github.kiwiwhale.kiwi.plugin.Plugin
import kotlinx.coroutines.*

object Scheduling : Plugin<Unit, Scheduler> {
    override val handles = setOf(Every::class, Cron::class, Task::class)

    override fun create(application: Application, configure: Unit.() -> Unit): Scheduler {
        val tasks = Tasks(application)
        application.provide(tasks)
        return Scheduler(application, tasks)
    }
}
