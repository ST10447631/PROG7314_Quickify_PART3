package com.quickify.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingRequestDao {

    /**
     * Queues a request. REPLACE rather than ABORT so re-queueing the same client id
     * is harmless - the id is generated per attempt, so a collision means a repeat
     * of the same intent, not a different one.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(request: PendingRequestEntity)

    /**
     * Everything still waiting, oldest first. FIFO is deliberate: a provider seeing
     * a customer's requests out of order would be confusing.
     * SYNCING rows are included so a drain interrupted mid-flight is picked up again.
     */
    @Query("SELECT * FROM pending_requests WHERE status != :failed ORDER BY createdAt ASC")
    suspend fun queued(failed: String = PendingStatus.FAILED): List<PendingRequestEntity>

    /** Everything in the outbox, for the UI. A Flow so the list updates as rows drain. */
    @Query("SELECT * FROM pending_requests ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<PendingRequestEntity>>

    @Query("SELECT COUNT(*) FROM pending_requests WHERE status != :failed")
    fun observeQueuedCount(failed: String = PendingStatus.FAILED): Flow<Int>

    @Query("UPDATE pending_requests SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: String, status: String)

    @Query("UPDATE pending_requests SET status = :status, attemptCount = attemptCount + 1, lastError = :error WHERE id = :id")
    suspend fun recordAttempt(id: String, status: String, error: String?)

    /** A row that reached the API is removed - the request now lives server-side. */
    @Query("DELETE FROM pending_requests WHERE id = :id")
    suspend fun delete(id: String)

    /** Releases rows left SYNCING by a drain that was killed mid-flight. */
    @Query("UPDATE pending_requests SET status = :pending WHERE status = :syncing")
    suspend fun releaseStuck(syncing: String = PendingStatus.SYNCING, pending: String = PendingStatus.PENDING)
}
