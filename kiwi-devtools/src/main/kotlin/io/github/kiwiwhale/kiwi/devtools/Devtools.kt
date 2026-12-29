package io.github.kiwiwhale.kiwi.devtools

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.Restarter
import io.github.kiwiwhale.kiwi.config.Configuration
import io.github.kiwiwhale.kiwi.log.Log
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Modifier
import kotlin.concurrent.thread

/**
 * Restarts the application when its compiled classes change: after a build in the IDE, or with
 * `./gradlew -t classes` in another terminal. It does nothing in a jar, or with `kiwi.devtools=false`.
 */
class Devtools : Restarter {
    private val log = Log("kiwi.devtools")

    override val supervised: Boolean
        get() = Thread.currentThread().contextClassLoader is RestartLoader

    override val restarted: Boolean get() = runs > 1

    override fun supervise(): Boolean {
        if (supervised || Configuration.load()["kiwi.devtools"] == "false") return false
        val main = Thread.currentThread().stackTrace.lastOrNull { it.methodName == "main" }?.className ?: return false
        val directories = watched()
        // Run from a jar, there is nothing that a build could change.
        val path = main.replace('.', '/') + ".class"
        if (directories.none { File(it, path).isFile }) return false

        val parent = Thread.currentThread().contextClassLoader
        Runtime.getRuntime().addShutdownHook(Thread { stopCurrent() })
        log.info("Devtools: restarts when the build changes (kiwi.devtools=false turns it off)")
        var seen = snapshot(directories)
        while (true) {
            val running = run(RestartLoader(directories, parent), main)
            seen = awaitChange(directories, seen)
            log.info("Code changed, restarting")
            stopCurrent()
            running.join()
        }
    }

    override fun attach(application: Application) {
        current = application
    }

    private fun stopCurrent() {
        val application = current ?: return
        current = null
        application.stop()
    }

    private fun run(loader: RestartLoader, main: String): Thread =
        thread(name = "kiwi-main", contextClassLoader = loader, start = false) {
            try {
                invokeMain(loader.loadClass(main))
            } catch (e: Throwable) {
                val cause = if (e is InvocationTargetException) e.targetException else e
                // A KiwiException says what to fix, so its trace is left out.
                val told = cause is KiwiException
                log.error(
                    "Could not start. Waiting for the next change" + if (told) ": ${cause.message}" else "",
                    cause.takeIf { !told },
                )
            }
        }.also {
            runs++
            it.start()
        }

    private fun invokeMain(type: Class<*>) {
        val method = type.declaredMethods.filter { it.name == "main" && Modifier.isStatic(it.modifiers) }
            .maxByOrNull { it.parameterCount } ?: error("No main in ${type.name}")
        method.isAccessible = true
        if (method.parameterCount == 0) method.invoke(null) else method.invoke(null, emptyArray<String>())
    }

    /** Directories on the class path, except kiwi's own when it is built from source. */
    private fun watched(): List<File> = System.getProperty("java.class.path").split(File.pathSeparatorChar)
        .map(::File)
        .filter { it.isDirectory && !File(it, "io/github/kiwiwhale/kiwi").isDirectory }

    private companion object {
        @Volatile
        var current: Application? = null

        @Volatile
        var runs = 0
    }
}
