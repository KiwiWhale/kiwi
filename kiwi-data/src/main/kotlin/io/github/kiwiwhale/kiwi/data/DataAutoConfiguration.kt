package io.github.kiwiwhale.kiwi.data

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.data.migration.migrate
import io.github.kiwiwhale.kiwi.log.Log
import io.github.kiwiwhale.kiwi.plugin.AutoConfiguration

/** Makes [Database] injectable and runs migrations at startup. */
class DataAutoConfiguration : AutoConfiguration {
    override suspend fun configure(application: Application) {
        // One provided by the application or a test wins.
        val database = application.container.find(Database::class) as Database? ?: open(application)
        val leases = application.configuration["kiwi.leases"] ?: return
        if (leases != "database") throw KiwiException("kiwi.leases is 'database' or left out")
        DatabaseLeases(database) { application.time }.also {
            it.createTable()
            application.provide(it)
        }
    }

    private suspend fun open(application: Application): Database {
        val settings = application.configuration
        val url = settings["database.url"]
        val database = Database(
            url, settings["database.user"], settings["database.password"], settings["database.poolSize"]?.toInt(),
        )
        application.provide(database)
        application.closeOnStop(database)
        if (url == null) return database
        val ran = database.migrate(loader = application.root.java.classLoader)
        if (ran > 0) Log("kiwi.data").info("Ran $ran database migration(s)")
        return database
    }
}
