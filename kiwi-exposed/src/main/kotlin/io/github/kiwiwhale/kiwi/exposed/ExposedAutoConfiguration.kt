package io.github.kiwiwhale.kiwi.exposed

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.exposed.table.TableSupport
import io.github.kiwiwhale.kiwi.plugin.AutoConfiguration

/** Makes [ExposedDatabase] injectable when `database.url` or `database.type` is set. */
class ExposedAutoConfiguration : AutoConfiguration {
    override suspend fun configure(application: Application) {
        if (!application.isInstalled(TableSupport)) application.install(TableSupport)
        // One provided by the application or a test wins.
        if (application.container.find(ExposedDatabase::class) != null) return
        val settings = application.configuration
        val url = settings["database.url"]
        val type = settings["database.type"]?.let(DatabaseType::of)
        if (url == null && type == null) return

        val user = settings["database.user"].orEmpty()
        val password = settings["database.password"].orEmpty()
        val poolSize = settings["database.poolSize"]?.toInt()
        val database = if (url != null) {
            ExposedDatabase.connect(url, user, password, poolSize)
        } else {
            ExposedDatabase.connect(
                type!!,
                name = settings["database.name"] ?: type.defaultName,
                host = settings["database.host"] ?: "localhost",
                port = settings["database.port"]?.toInt() ?: type.defaultPort,
                user = user,
                password = password,
                poolSize = poolSize,
            )
        }
        application.provide(database)
        application.closeOnStop(database)
    }
}
