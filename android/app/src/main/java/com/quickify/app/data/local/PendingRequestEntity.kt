package com.quickify.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One service request waiting to reach the API - a row in the outbox.
 *
 * The whole request body is stored as JSON rather than as columns. The outbox's
 * job is to remember an *intent to send*, not to model the domain, so keeping the
 * payload verbatim means a change to CreateServiceRequestBody never needs a
 * database migration.
 *
 * [id] is generated on the device when the row is queued and sent to the API as
 * the request's idempotency key. The same queued request retried twice carries
 * the same id, so the server can recognise the repeat.
 */
@Entity(tableName = "pending_requests")
data class PendingRequestEntity(

    @PrimaryKey
    val id: String,

    /** The serialised CreateServiceRequestBody, sent as-is when the queue drains. */
    val payloadJson: String,

    /** Held separately so the list can show the row without deserialising the payload. */
    val categoryName: String,
    val description: String,

    /** PENDING, SYNCING or FAILED - see [PendingStatus]. */
    val status: String,

    val createdAt: Long,

    /** How many times the drain has tried this row; used to stop retrying forever. */
    val attemptCount: Int = 0,

    /** The last failure, kept so a stuck row can explain itself. */
    val lastError: String? = null
)

object PendingStatus {
    /** Waiting for a network. */
    const val PENDING = "PENDING"

    /** A drain is in flight for this row - stops a second drain picking it up. */
    const val SYNCING = "SYNCING"

    /** The server rejected it permanently (a 4xx). Retrying cannot help. */
    const val FAILED = "FAILED"
}
