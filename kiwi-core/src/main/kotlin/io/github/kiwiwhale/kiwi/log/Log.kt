package io.github.kiwiwhale.kiwi.log

class Log(name: String) {
    private val logger = System.getLogger(name)

    fun info(message: String) = logger.log(System.Logger.Level.INFO, message)

    fun warn(message: String) = logger.log(System.Logger.Level.WARNING, message)

    fun error(message: String, cause: Throwable? = null) {
        if (cause == null) logger.log(System.Logger.Level.ERROR, message)
        else logger.log(System.Logger.Level.ERROR, message, cause)
    }
}
