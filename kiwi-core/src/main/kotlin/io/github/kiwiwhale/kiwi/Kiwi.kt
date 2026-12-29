package io.github.kiwiwhale.kiwi

import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.config.Configuration
import io.github.kiwiwhale.kiwi.log.Log
import io.github.kiwiwhale.kiwi.log.printBanner
import io.github.kiwiwhale.kiwi.log.useKiwiLogFormat
import kotlinx.coroutines.runBlocking
import java.util.ServiceLoader
import kotlin.reflect.KClass
import kotlin.reflect.full.hasAnnotation
import kotlin.system.exitProcess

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
    val restarter = ServiceLoader.load(Restarter::class.java, root.java.classLoader).firstOrNull()
    if (restarter?.supervise() == true) return
    if (restarter?.restarted != true) printBanner()
    val application = try {
        launchApplication(root, module)
    } catch (e: KiwiException) {
        // Its message says what to fix, which a stack trace would bury. Devtools keeps waiting instead.
        if (restarter?.supervised == true) throw e
        Log("kiwi").error(e.message.orEmpty(), e.takeIf { Configuration.load()["kiwi.debug"] == "true" })
        exitProcess(1)
    }
    val hook = Thread { application.stop() }
    Runtime.getRuntime().addShutdownHook(hook)
    restarter?.attach(application)
    application.await()
    // Fails only while the process is already shutting down.
    runCatching { Runtime.getRuntime().removeShutdownHook(hook) }
}
