package io.github.kiwiwhale.kiwi

import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.log.printBanner
import io.github.kiwiwhale.kiwi.log.useKiwiLogFormat
import kotlinx.coroutines.runBlocking
import kotlin.reflect.KClass
import kotlin.reflect.full.hasAnnotation

/** Starts the application and returns immediately. */
inline fun <reified T : Any> start(noinline module: Application.() -> Unit = {}): Application =
    launchApplication(T::class, module)

@PublishedApi
internal fun launchApplication(root: KClass<*>, module: Application.() -> Unit): Application {
    if (!root.hasAnnotation<KiwiApplication>()) throw KiwiException("Add @KiwiApplication to ${root.simpleName}")
    val application = Application(root)
    try {
        application.module()
        runBlocking { application.startSuspending() }
    } catch (e: Throwable) {
        application.stop()
        throw e
    }
    return application
}

/** Starts the application and blocks until it is stopped. */
fun launchAndAwait(root: KClass<*>, module: Application.() -> Unit) {
    useKiwiLogFormat()
    printBanner()
    val application = launchApplication(root, module)
    Runtime.getRuntime().addShutdownHook(Thread { application.stop() })
    application.await()
}
