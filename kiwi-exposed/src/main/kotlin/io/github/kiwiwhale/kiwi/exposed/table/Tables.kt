package io.github.kiwiwhale.kiwi.exposed.table

import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.IdTable
import org.jetbrains.exposed.v1.core.dao.id.LongIdTable
import org.jetbrains.exposed.v1.javatime.timestamp
import java.time.Instant

/** A Discord id: a number in the database, a String in code. */
fun Table.snowflake(name: String): Column<String> =
    long(name).transform(wrap = { it.toString() }, unwrap = { it.toLong() })

/** A table that records when each row was made and last changed. */
interface Timestamps {
    val createdAt: Column<Instant>
    val updatedAt: Column<Instant>
}

private fun Table.timestampedNow(name: String): Column<Instant> = timestamp(name).clientDefault { Instant.now() }

/** Rows numbered by the database. */
open class TimestampedTable(name: String = "") : LongIdTable(name), Timestamps {
    final override val createdAt = timestampedNow("created_at")
    final override val updatedAt = timestampedNow("updated_at")
}

/** Rows keyed by a Discord id: one per server, user or channel. */
open class SnowflakeTable(name: String = "") : IdTable<Long>(name), Timestamps {
    final override val id: Column<EntityID<Long>> = long("id").entityId()
    final override val primaryKey = PrimaryKey(id)
    final override val createdAt = timestampedNow("created_at")
    final override val updatedAt = timestampedNow("updated_at")
}

/** One row for each member of each server, for coins, levels and the like. */
open class MemberTable(name: String = "") : TimestampedTable(name) {
    val guildId = snowflake("guild_id")
    val userId = snowflake("user_id")

    init {
        uniqueIndex(guildId, userId)
    }
}
