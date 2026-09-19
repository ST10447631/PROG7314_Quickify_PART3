package com.quickify.app.data

import android.util.Log
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.CategoryDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The one place the app fetches service categories (GET /api/v1/categories). Home and the category
 * selection screen both read from here: the result is cached for the life of the process and
 * overlapping requests share a single network call.
 */
@Singleton
class CategoryRepository @Inject constructor(
    private val api: QuickifyApiService
) {
    private val tag = "CategoryRepository"

    // App-scoped so an in-flight cold-start request isn't cancelled when a screen goes away.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var cached: List<CategoryDto>? = null
    private var inFlight: Deferred<Result<List<CategoryDto>>>? = null

    suspend fun getCategories(): Result<List<CategoryDto>> {
        val request = synchronized(this) {
            cached?.let { return Result.success(it) }
            inFlight?.takeIf { it.isActive } ?: scope.async { fetch() }.also { inFlight = it }
        }
        return request.await()
    }

    private suspend fun fetch(): Result<List<CategoryDto>> {
        var attempt = 1
        while (true) {
            try {
                val categories = api.getCategories()
                    .filter { it.id != null && it.name != null }
                    .sortedBy { it.sortOrder }
                cached = categories
                return Result.success(categories)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The API can answer 5xx on the very first call while it cold-starts, so retry once.
                val serverError = e is HttpException && e.code() in 500..599
                if (serverError && attempt < MAX_ATTEMPTS) {
                    Log.w(tag, "Categories request failed with a server error, retrying", e)
                    attempt++
                    delay(RETRY_DELAY_MS)
                } else {
                    Log.e(tag, "Categories request failed", e)
                    return Result.failure(e)
                }
            }
        }
    }

    private companion object {
        const val MAX_ATTEMPTS = 2
        const val RETRY_DELAY_MS = 3_000L
    }
}
