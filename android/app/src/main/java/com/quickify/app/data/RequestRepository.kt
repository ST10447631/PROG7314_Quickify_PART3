package com.quickify.app.data

import android.util.Log
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.CreateServiceRequestBody
import com.quickify.app.ui.common.RequestProgress
import com.quickify.app.ui.requests.RequestDetail
import com.quickify.app.ui.requests.RequestSummary
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RequestRepository @Inject constructor(
    private val api: QuickifyApiService
) {
    private val tag = "RequestRepository"

    suspend fun createRequest(body: CreateServiceRequestBody): Result<String> {
        return try {
            val id = api.createRequest(body).requestId?.takeIf { it.isNotBlank() }
            if (id != null) {
                Result.success(id)
            } else {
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
