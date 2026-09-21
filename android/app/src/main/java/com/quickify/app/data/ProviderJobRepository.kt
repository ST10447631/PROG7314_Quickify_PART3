package com.quickify.app.data

import android.util.Log
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.ui.provider.jobs.ProviderJob
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProviderJobRepository @Inject constructor(
    private val api: QuickifyApiService
) {
    private val tag = "ProviderJobRepository"

    suspend fun getProviderJobs(): Result<List<ProviderJob>> {
        return try {
            Result.success(api.getProviderJobs().mapNotNull { it.toProviderJob() })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(tag, "Loading the provider's jobs failed", e)
            Result.failure(e)
        }
    }
}
