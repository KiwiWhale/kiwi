package io.github.kiwiwhale.kiwi.data.migration

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.data.Database
import java.io.File
import java.net.JarURLConnection
import java.time.Instant

private class Migration(val version: Int, val name: String, val sql: String)

/**
 * Runs the `V1__name.sql` files found in [location] on the classpath that haven't run yet, in
 * version order, each in its own transaction. Returns how many ran.
 */
suspend fun Database.migrate(
    location: String = "db/migration", loader: ClassLoader = Thread.currentThread().contextClassLoader,
): Int {
    val migrations = findMigrations(location, loader)
    if (migrations.isEmpty()) return 0
    execute(
        "CREATE TABLE IF NOT EXISTS kiwi_migrations " +
            "(version INTEGER PRIMARY KEY, name VARCHAR(255) NOT NULL, applied_at TIMESTAMP NOT NULL)",
    )
    val applied = query("SELECT version FROM kiwi_migrations") { it.int("version") }.toSet()
    val pending = migrations.filter { it.version !in applied }
    for (migration in pending) {
        transaction {
            splitStatements(migration.sql).forEach { execute(it) }
            execute(
                "INSERT INTO kiwi_migrations (version, name, applied_at) VALUES (?, ?, ?)",
                migration.version, migration.name, Instant.now(),
            )
        }
    }
    return pending.size
}

private fun findMigrations(location: String, loader: ClassLoader): List<Migration> {
    val path = location.trim('/')
    val names = loader.getResources(path).asSequence().flatMap { url ->
        when (url.protocol) {
            "file" -> File(url.toURI()).list().orEmpty().asList()
            "jar" -> {
                val connection = url.openConnection() as JarURLConnection
                connection.useCaches = false
                connection.jarFile.use { jar ->
                    jar.entries().asSequence().map { it.name }
                        .filter { it.startsWith("$path/") }.map { it.removePrefix("$path/") }.toList()
                }
            }
            else -> throw KiwiException("Cannot read migrations from $url")
        }
    }.filter { it.endsWith(".sql") }.distinct().toList()

    val migrations = names.map { file ->
        val match = Regex("V(\\d+)__(.+)\\.sql").matchEntire(file)
            ?: throw KiwiException("Name migrations like V1__create_notes.sql, not $file")
        val sql = loader.getResourceAsStream("$path/$file")!!.use { it.readBytes().decodeToString() }
        Migration(match.groupValues[1].toInt(), match.groupValues[2], sql)
    }.sortedBy { it.version }
    migrations.zipWithNext().firstOrNull { [a, b] -> a.version == b.version }?.let { [a, _] ->
        throw KiwiException("Two migrations have version ${a.version}")
    }
    return migrations
}

/** Splits at semicolons that are outside quotes and comments. Trigger bodies aren't supported. */
internal fun splitStatements(sql: String): List<String> {
    val statements = ArrayList<String>()
    val current = StringBuilder()
    var index = 0
    var quote: Char? = null
    fun finish() {
        current.toString().trim().takeIf { it.isNotEmpty() }?.let(statements::add)
        current.clear()
    }
    while (index < sql.length) {
        val char = sql[index]
        when {
            quote != null -> {
                current.append(char)
                if (char == quote) quote = null
            }
            char == '\'' || char == '"' -> {
                quote = char
                current.append(char)
            }
            sql.startsWith("--", index) -> {
                index = sql.indexOf('\n', index).takeIf { it >= 0 } ?: sql.length
                continue
            }
            sql.startsWith("/*", index) -> {
                index = sql.indexOf("*/", index + 2).takeIf { it >= 0 }?.plus(2) ?: sql.length
                current.append(' ')
                continue
            }
            char == ';' -> finish()
            else -> current.append(char)
        }
        index++
    }
    finish()
    return statements
}
