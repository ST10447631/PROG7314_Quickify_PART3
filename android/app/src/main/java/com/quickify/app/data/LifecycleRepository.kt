package com.quickify.app.data

import android.util.Log
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.CancelRequestBody
import com.quickify.app.network.dto.ConfirmTimeBody
import com.quickify.app.network.dto.RequestStatusDto
import com.quickify.app.ui.booking.BookingDetails
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** How a lifecycle transition ended. */
sealed interface LifecycleOutcome<out T> {
    data class Done<T>(val value: T) : LifecycleOutcome<T>

    /**
     * The API refused it (HTTP 400, 404 or 409): a time in the past, a request that isn't the caller's, or
     * one in the wrong status. Retrying can't help; [message] is the API's own explanation when it sent one.
     */
    data class Rejected(val message: String?) : LifecycleOutcome<Nothing>

    /** Couldn't reach the API, or it errored: worth retrying. */
    data class Failed(val error: LoadError) : LifecycleOutcome<Nothing>
}

/**
 * The customer's side of the job lifecycle: confirming the callout time (POST .../confirm-time) and
 * cancelling (POST .../cancel). En route and complete are provider actions on the backend, so the customer
 * app only sees them through the request's status (see [RequestRepository.getRequestProgress]).
 * Deliberately no automatic retry: a transition isn't something to repeat blindly. The user retries.
 */
@Singleton
class LifecycleRepository @Inject constructor(
    private val api: QuickifyApiService
) {
    private val tag = "LifecycleRepository"

    /** Confirms [calloutTime] (local time); on success returns what the API now discloses. */
    suspend fun confirmTime(requestId: String, calloutTime: LocalDateTime): LifecycleOutcome<BookingDetails> {
        val instant = calloutTime.atZone(ZoneId.systemDefault()).toInstant().toString()
        return try {
            val response = api.confirmTime(requestId, ConfirmTimeBody(instant))
            LifecycleOutcome.Done(BookingDetails.of(response.preciseAddress, response.providerPhone))
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            if (e.code() == 409) {
                // A retry after a lost response also lands here: the first attempt may have gone
                // through, so check whether the request is now confirmed. The phone only comes back from
                // confirm-time itself, so it stays unavailable on this path.
                alreadyConfirmed(requestId)?.let { return LifecycleOutcome.Done(it) }
            }
            failure(e, "Confirming the time for request $requestId")
        } catch (e: Exception) {
            Log.e(tag, "Confirming the time for request $requestId failed", e)
            LifecycleOutcome.Failed(e.toLoadError())
        }
    }

    suspend fun cancel(requestId: String, reason: String): LifecycleOutcome<Unit> {
        return try {
            api.cancelRequest(requestId, CancelRequestBody(reason))
            LifecycleOutcome.Done(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            if (e.code() == 409 && isCancelled(requestId)) {
                LifecycleOutcome.Done(Unit)
            } else {
                failure(e, "Cancelling request $requestId")
            }
        } catch (e: Exception) {
            Log.e(tag, "Cancelling request $requestId failed", e)
            LifecycleOutcome.Failed(e.toLoadError())
        }
    }

    private fun failure(e: HttpException, what: String): LifecycleOutcome<Nothing> {
        Log.e(tag, "$what failed with HTTP ${e.code()}", e)
        return if (e.code() in REJECTED_CODES) {
            LifecycleOutcome.Rejected(e.apiMessage())
        } else {
            LifecycleOutcome.Failed(e.toLoadError())
        }
    }

    private suspend fun alreadyConfirmed(requestId: String): BookingDetails? = try {
        val request = api.getRequest(requestId)
        when (request.status) {
            RequestStatusDto.CONFIRMED, RequestStatusDto.EN_ROUTE, RequestStatusDto.COMPLETED ->
                BookingDetails.of(request.preciseAddress, providerPhone = null)
            else -> null
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private suspend fun isCancelled(requestId: String): Boolean = try {
        api.getRequest(requestId).status == RequestStatusDto.CANCELLED
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }

    private companion object {
        val REJECTED_CODES = setOf(400, 404, 409)
    }
}
