package com.quickify.app.data.sync

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.quickify.app.data.local.PendingRequestDao
import com.quickify.app.data.local.PendingStatus
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.CreateServiceRequestBody
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.serialization.json.Json
import retrofit2.HttpException

/**
 * Drains the outbox: every request queued on the device while it was offline is
 * sent to the API, oldest first.
 *
 * WorkManager runs this under a CONNECTED constraint, so it only starts when there
 * is a network, and it survives the app being closed or the phone restarting - a
 * connectivity listener inside the app would not.
 *
 * Failures are split into two kinds, which is the part that matters:
 *  - permanent (the server refused the content) - the row is marked FAILED and left
 *    alone, because retrying a rejected body forever is a bug, not resilience
 *  - transient (no network, a timeout, a 5xx, an expired token) - the row stays
 *    PENDING and the worker asks WorkManager to retry with backoff
 */
@HiltWorker
class SyncRequestsWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val api: QuickifyApiService,
    private val dao: PendingRequestDao,
    private val json: Json
) : CoroutineWorker(appContext, workerParams) {

    private val tag = "SyncRequestsWorker"

    override suspend fun doWork(): Result {
        // A previous drain may have been killed mid-flight, leaving rows marked
        // SYNCING that nothing would ever pick up again.
        dao.releaseStuck()

        val queued = dao.queued()
        if (queued.isEmpty()) {
            Log.d(tag, "Outbox is empty, nothing to sync")
            return Result.success()
        }

        Log.i(tag, "Draining the outbox: ${queued.size} request(s) waiting")
        var retryNeeded = false

        for (row in queued) {
            dao.updateStatus(row.id, PendingStatus.SYNCING)
            try {
                val body = json.decodeFromString(CreateServiceRequestBody.serializer(), row.payloadJson)
                val requestId = api.createRequest(body).requestId

                // It reached the server, so the device no longer needs to remember it.
                dao.delete(row.id)
                Log.i(tag, "Queued request ${row.id} sent, server id=$requestId")
            } catch (e: HttpException) {
                if (isPermanent(e.code())) {
                    Log.e(tag, "Queued request ${row.id} rejected permanently (HTTP ${e.code()}), giving up", e)
                    dao.recordAttempt(row.id, PendingStatus.FAILED, "HTTP ${e.code()}")
                } else {
                    Log.w(tag, "Queued request ${row.id} failed with HTTP ${e.code()}, will retry", e)
                    dao.recordAttempt(row.id, PendingStatus.PENDING, "HTTP ${e.code()}")
                    retryNeeded = true
                }
            } catch (e: Exception) {
                Log.w(tag, "Queued request ${row.id} could not be sent, will retry", e)
                dao.recordAttempt(row.id, PendingStatus.PENDING, e.message)
                retryNeeded = true
            }
        }

        return if (retryNeeded) Result.retry() else Result.success()
    }

    /**
     * A 4xx means the server understood and refused, so sending it again changes
     * nothing. The exceptions are the codes that say "not now" rather than "no":
     * 401 clears when the token refreshes, 408 and 429 are explicitly retryable.
     */
    private fun isPermanent(code: Int): Boolean =
        code in 400..499 && code != 401 && code != 408 && code != 429
}
