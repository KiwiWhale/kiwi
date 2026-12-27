package io.github.kiwiwhale.kiwi.data

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.data.migration.migrate
import io.github.kiwiwhale.kiwi.log.Log
import io.github.kiwiwhale.kiwi.plugin.AutoConfiguration

/** Makes [Database] injectable and runs migrations at startup. */
class DataAutoConfiguration : AutoConfiguration {
    override suspend fun configure(application: Application) {
        // One provided by the application or a test wins.
        if (application.container.find(Database::class) != null) return
        val settings = application.configuration
        val url = settings["database.url"]
        val database = Database(
            url, settings["database.user"], settings["database.password"], settings["database.poolSize"]?.toInt(),
        )
        application.provide(database)
        application.closeOnStop(database)
        if (url == null) return
        val ran = database.migrate(loader = application.root.java.classLoader)
        if (ran > 0) Log("kiwi.data").info("Ran $ran database migration(s)")
    }
}
