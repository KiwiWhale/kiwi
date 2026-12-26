package io.github.kiwiwhale.kiwi.exposed

import io.github.kiwiwhale.kiwi.KiwiException
import java.io.File

/** The databases kiwi can connect to. Add the JDBC driver of the one you use to your build. */
enum class DatabaseType(
    val driver: String,
    /** The JDBC driver's Maven coordinates, without a version. */
    val dependency: String,
    val defaultPort: Int? = null,
    val defaultName: String = "kiwi",
) {
    SQLITE("org.sqlite.JDBC", "org.xerial:sqlite-jdbc", defaultName = "data/kiwi.db"),
    H2("org.h2.Driver", "com.h2database:h2", defaultName = "data/kiwi"),
    MYSQL("com.mysql.cj.jdbc.Driver", "com.mysql:mysql-connector-j", defaultPort = 3306),
    MARIADB("org.mariadb.jdbc.Driver", "org.mariadb.jdbc:mariadb-java-client", defaultPort = 3306),
    POSTGRESQL("org.postgresql.Driver", "org.postgresql:postgresql", defaultPort = 5432);

    /** Whether it lives in a file of the bot's own and needs no server. */
    val embedded: Boolean get() = defaultPort == null

    /** [name] is the database, or the file for SQLite and H2. H2 also takes `mem:name`. */
    fun url(name: String = defaultName, host: String = "localhost", port: Int? = defaultPort): String = when (this) {
        SQLITE -> "jdbc:sqlite:$name"
        H2 -> if (name.startsWith("mem:")) "jdbc:h2:$name" else "jdbc:h2:file:${File(name).absolutePath}"
        MYSQL -> "jdbc:mysql://$host:$port/$name"
        MARIADB -> "jdbc:mariadb://$host:$port/$name"
        POSTGRESQL -> "jdbc:postgresql://$host:$port/$name"
    }

    companion object {
        /** Reads `database.type`, such as `postgresql` or `mariadb`. */
        fun of(name: String): DatabaseType = when (val wanted = name.trim().uppercase()) {
            "POSTGRES", "PSQL" -> POSTGRESQL
            else -> entries.firstOrNull { it.name == wanted }
                ?: throw KiwiException("Unknown database.type '$name'. Use one of ${entries.joinToString { it.name.lowercase() }}")
        }

        fun fromUrl(url: String): DatabaseType =
            entries.firstOrNull { url.startsWith("jdbc:${it.name.lowercase()}:") }
                ?: throw KiwiException("Unsupported database URL. It must start with jdbc:sqlite:, jdbc:postgresql: and so on")
    }
}
