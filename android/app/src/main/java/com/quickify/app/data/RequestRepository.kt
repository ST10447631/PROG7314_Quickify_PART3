package com.quickify.app.data

import android.util.Log
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.CreateServiceRequestBody
import com.quickify.app.network.dto.RequestStatusDto
import com.quickify.app.ui.common.RequestProgress
import com.quickify.app.ui.common.RequestStatus
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Creates service requests (POST /api/v1/requests) and reads their status (GET /api/v1/requests/{id}).
 * Deliberately no automatic retry on creating: it isn't idempotent, so a retry could book the same job
 * twice. The user retries explicitly.
 */
@Singleton
class RequestRepository @Inject constructor(
    private val api: QuickifyApiService
) {
    private val tag = "RequestRepository"

    /** Returns the id of the created request. */
    suspend fun createRequest(body: CreateServiceRequestBody): Result<String> {
        return try {
            val id = api.createRequest(body).requestId?.takeIf { it.isNotBlank() }
            if (id != null) {
                Result.success(id)
            } else {
                // The request may well have been created; surface it loudly rather than guess an id.
                Log.e(tag, "POST /requests succeeded but the response had no \"requestId\"; check the response shape")
                Result.failure(IllegalStateException("Created request has no id"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(tag, "Creating the request failed", e)
            Result.failure(e)
        }
    }

    /**
     * Where the request is in its lifecycle (GET /api/v1/requests/{id}). Fails when the call fails or the
     * API answers with a status this app doesn't know, so callers never show a made-up step.
     */
    suspend fun getRequestProgress(requestId: String): Result<RequestProgress> {
        return try {
            val progress = when (api.getRequest(requestId).status) {
                RequestStatusDto.REQUESTED -> RequestProgress.Step(RequestStatus.REQUESTED)
                RequestStatusDto.QUOTED -> RequestProgress.Step(RequestStatus.QUOTED)
                RequestStatusDto.ACCEPTED -> RequestProgress.Step(RequestStatus.ACCEPTED)
                RequestStatusDto.CONFIRMED -> RequestProgress.Step(RequestStatus.CONFIRMED)
                RequestStatusDto.EN_ROUTE -> RequestProgress.Step(RequestStatus.EN_ROUTE)
                RequestStatusDto.COMPLETED -> RequestProgress.Step(RequestStatus.COMPLETED)
                RequestStatusDto.CANCELLED -> RequestProgress.Cancelled
                RequestStatusDto.EXPIRED -> RequestProgress.Expired
                null -> {
                    Log.e(tag, "GET /requests/$requestId returned a missing or unknown status")
                    return Result.failure(IllegalStateException("Unknown request status"))
                }
            }
            Result.success(progress)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(tag, "Loading the status of request $requestId failed", e)
            Result.failure(e)
        }
    }
}
