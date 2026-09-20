package com.quickify.app.data

import android.util.Log
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.CreateServiceRequestBody
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Creates service requests (POST /api/v1/requests). Deliberately no automatic retry: creating a
 * request isn't idempotent, so a retry could book the same job twice. The user retries explicitly.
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
}
