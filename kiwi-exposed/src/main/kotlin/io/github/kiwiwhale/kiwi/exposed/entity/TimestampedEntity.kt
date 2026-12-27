package io.github.kiwiwhale.kiwi.exposed.entity

import io.github.kiwiwhale.kiwi.exposed.table.Timestamps
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.dao.EntityBatchUpdate
import org.jetbrains.exposed.v1.dao.LongEntity
import java.time.Instant

/** An entity of a table with [Timestamps]. `updatedAt` moves forward when a change is saved. */
abstract class TimestampedEntity(id: EntityID<Long>, private val timestamps: Timestamps) : LongEntity(id) {
    val createdAt: Instant by timestamps.createdAt
    val updatedAt: Instant by timestamps.updatedAt

    @Suppress("UNCHECKED_CAST")
    override fun flush(batch: EntityBatchUpdate?): Boolean {
        // Written straight into the pending values, so saving doesn't schedule another save.
        if (writeValues.isNotEmpty()) writeValues[timestamps.updatedAt as Column<Any?>] = Instant.now()
        return super.flush(batch)
    }
}
