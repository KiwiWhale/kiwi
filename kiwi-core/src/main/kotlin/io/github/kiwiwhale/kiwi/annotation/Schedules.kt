package io.github.kiwiwhale.kiwi.annotation

import kotlinx.coroutines.*

/** Runs repeatedly, waiting [interval] after each run. Examples: "30s", "5m", "1h". */
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Every(val interval: String, val initialDelay: String = "0s")

/**
 * Runs on a calendar schedule. `@Cron("0 9 * * MON-FRI", zone = "Asia/Seoul")` is 9 am on weekdays.
 * Without a [zone] the machine's time zone is used.
 */
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Cron(val value: String, val zone: String = "")

/**
 * Work to run once, later, through [io.github.kiwiwhale.kiwi.scheduling.Tasks]. What is waiting survives a restart.
 * [name] defaults to the function's name. Parameters can be String, Int, Long, Double or Boolean.
 */
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Task(val name: String = "")
