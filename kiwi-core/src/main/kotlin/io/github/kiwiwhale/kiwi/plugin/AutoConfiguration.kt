package io.github.kiwiwhale.kiwi.plugin

import io.github.kiwiwhale.kiwi.Application

/**
 * Lets an optional module set itself up when it is on the classpath, without any code in the bot.
 * Listed in META-INF/services and found with ServiceLoader.
 */
fun interface AutoConfiguration {
    /** Runs before components are created. */
    suspend fun configure(application: Application)
}
