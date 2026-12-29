package io.github.kiwiwhale.kiwi.log

import java.util.concurrent.CopyOnWriteArrayList

class Log(name: String) {
    private val logger = System.getLogger(name)

    companion object {
        private val listeners = CopyOnWriteArrayList<(String, Throwable?) -> Unit>()

        /** Calls [listener] for every error logged through any [Log], until the result is closed. */
        fun onError(listener: (message: String, cause: Throwable?) -> Unit): AutoCloseable {
            listeners.add(listener)
            return AutoCloseable { listeners.remove(listener) }
        }
    }

    /** Printed with `kiwi.debug=true`. The text is only built then. */
    fun debug(message: () -> String) {
        if (logger.isLoggable(System.Logger.Level.DEBUG)) logger.log(System.Logger.Level.DEBUG, message())
    }

    fun info(message: String) = logger.log(System.Logger.Level.INFO, message)

    fun warn(message: String) = logger.log(System.Logger.Level.WARNING, message)

    fun error(message: String, cause: Throwable? = null) {
        listeners.forEach { it(message, cause) }
        if (cause == null) logger.log(System.Logger.Level.ERROR, message)
        else logger.log(System.Logger.Level.ERROR, message, cause)
    }
}
