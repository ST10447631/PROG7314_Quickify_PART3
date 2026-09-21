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

sealed interface LifecycleOutcome<out T> {
    data class Done<T>(val value: T) : LifecycleOutcome<T>

    data class Rejected(val message: String?) : LifecycleOutcome<Nothing>

    data class Failed(val error: LoadError) : LifecycleOutcome<Nothing>
}

@Singleton
class LifecycleRepository @Inject constructor(
    private val api: QuickifyApiService
) {
    private val tag = "LifecycleRepository"

    suspend fun confirmTime(requestId: String, calloutTime: LocalDateTime): LifecycleOutcome<BookingDetails> {
        val instant = calloutTime.atZone(ZoneId.systemDefault()).toInstant().toString()
        return try {
            val response = api.confirmTime(requestId, ConfirmTimeBody(instant))
            LifecycleOutcome.Done(BookingDetails.of(response.preciseAddress, response.providerPhone))
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            if (e.code() == 409) {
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

    suspend fun markEnRoute(requestId: String): LifecycleOutcome<Unit> =
        transition("Marking request $requestId en route") { api.setEnRoute(requestId) }

    suspend fun markComplete(requestId: String): LifecycleOutcome<Unit> =
        transition("Completing request $requestId") { api.completeRequest(requestId) }

    private suspend fun transition(what: String, call: suspend () -> Any): LifecycleOutcome<Unit> {
        return try {
            call()
            LifecycleOutcome.Done(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            failure(e, what)
        } catch (e: Exception) {
            Log.e(tag, "$what failed", e)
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
