package com.quickify.app.data

import android.util.Log
import com.quickify.app.data.local.PendingRequestDao
import com.quickify.app.data.local.PendingRequestEntity
import com.quickify.app.data.local.PendingStatus
import com.quickify.app.data.sync.OutboxSync
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.CreateServiceRequestBody
import com.quickify.app.ui.common.RequestProgress
import com.quickify.app.ui.requests.RequestDetail
import com.quickify.app.ui.requests.RequestSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What happened to a request the customer submitted.
 *
 * [Queued] is not a failure: the request is safely on the device and will be sent
 * when the network returns. The screens treat it differently from [Sent] only so
 * the app doesn't claim something reached the server when it hasn't.
 */
sealed interface CreateRequestOutcome {
    data class Sent(val requestId: String) : CreateRequestOutcome
    data class Queued(val localId: String) : CreateRequestOutcome
}

@Singleton
class RequestRepository @Inject constructor(
    private val api: QuickifyApiService,
    private val pendingRequests: PendingRequestDao,
    private val outboxSync: OutboxSync,
    private val json: Json
) {
    private val tag = "RequestRepository"

    /**
     * Creates a service request.
     *
     * Tries the API first. If the call fails *because there is no network*, the
     * request goes into the local outbox and this returns success - the customer
     * is not blocked by connectivity, which is the point of offline support.
     *
     * Any other failure - a rejected body, an expired token, a malformed response -
     * is returned as a failure exactly as before. Queueing a request the server
     * actively refused would mean retrying a permanent error forever.
     */
    suspend fun createRequest(
        body: CreateServiceRequestBody,
        categoryName: String = ""
    ): Result<CreateRequestOutcome> {
        return try {
            val id = api.createRequest(body).requestId?.takeIf { it.isNotBlank() }
            if (id != null) {
                Result.success(CreateRequestOutcome.Sent(id))
            } else {
                Log.e(tag, "POST /requests succeeded but the response had no \"requestId\"; check the response shape")
                Result.failure(IllegalStateException("Created request has no id"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e.toLoadError() == LoadError.NO_INTERNET) {
                queue(body, categoryName)
            } else {
                Log.e(tag, "Creating the request failed", e)
                Result.failure(e)
            }
        }
    }

    /**
     * Writes the request to the outbox. The id is generated here and travels with
     * the request as its idempotency key, so a retry of the same queued row is
     * recognisable as a repeat rather than a second request.
     */
    private suspend fun queue(
        body: CreateServiceRequestBody,
        categoryName: String
    ): Result<CreateRequestOutcome> = try {
        val localId = UUID.randomUUID().toString()
        pendingRequests.insert(
            PendingRequestEntity(
                id = localId,
                payloadJson = json.encodeToString(CreateServiceRequestBody.serializer(), body),
                categoryName = categoryName,
                description = body.description,
                status = PendingStatus.PENDING,
                createdAt = System.currentTimeMillis()
            )
        )
        Log.i(tag, "No network - request queued locally as $localId")

        // Hand it to WorkManager, which will run the drain as soon as there is a
        // network - even if the app has been closed by then.
        outboxSync.requestDrain()

        Result.success(CreateRequestOutcome.Queued(localId))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(tag, "Could not queue the request locally", e)
        Result.failure(e)
    }

    /** Requests still waiting to reach the API, for the home screen. */
    fun observePending(): Flow<List<PendingRequestEntity>> = pendingRequests.observeAll()

    suspend fun getRequestProgress(requestId: String): Result<RequestProgress> {
        return try {
            val progress = api.getRequest(requestId).status.toProgress()
            if (progress == null) {
                Log.e(tag, "GET /requests/$requestId returned a missing or unknown status")
                return Result.failure(IllegalStateException("Unknown request status"))
            }
            Result.success(progress)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(tag, "Loading the status of request $requestId failed", e)
            Result.failure(e)
        }
    }

    suspend fun getMyRequests(): Result<List<RequestSummary>> = load("Loading your requests") {
        api.getMyRequests()
            .mapNotNull { it.toSummary() }
            .sortedByDescending { it.createdAt }
    }

    suspend fun getRequestDetail(requestId: String): Result<RequestDetail> = load("Loading request $requestId") {
        api.getRequest(requestId).toDetail()
            ?: throw IllegalStateException("GET /requests/$requestId returned no id or an unknown status")
    }

    private suspend fun <T> load(action: String, block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(tag, "$action failed", e)
            Result.failure(e)
        }
}
