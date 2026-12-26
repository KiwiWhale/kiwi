package io.github.kiwiwhale.kiwi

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
    useCompactLogFormat()
    printBanner()
    val application = launchApplication(root, module)
    Runtime.getRuntime().addShutdownHook(Thread { application.stop() })
    application.await()
}

private fun useCompactLogFormat() {
    val key = "java.util.logging.SimpleFormatter.format"
    if (System.getProperty(key) == null) System.setProperty(key, "%1\$tT %4\$s %3\$s - %5\$s%6\$s%n")
}

private fun printBanner() {
    if (Configuration.load()["kiwi.banner"] == "false") return
    println(
        """
         _    _          _
        | | _(_)_      _(_)
        | |/ / \ \ /\ / / |
        |   <| |\ V  V /| |
        |_|\_\_| \_/\_/ |_|
         :: kiwi ::
        """.trimIndent(),
    )
}
