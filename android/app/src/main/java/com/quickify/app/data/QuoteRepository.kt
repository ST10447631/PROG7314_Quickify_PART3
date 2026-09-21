package com.quickify.app.data

import android.util.Log
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.FeedItemResponse
import com.quickify.app.network.dto.QuoteResponse
import com.quickify.app.network.dto.SubmitQuoteRequest
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Quoting data source (UD2 - Structured Quoting).
 * The API enforces the rules (max 5 quotes, one per provider, category and radius checks);
 * this maps its error codes to messages the provider can act on.
 */
@Singleton
class QuoteRepository @Inject constructor(
    private val api: QuickifyApiService
) {
    private val tag = "QuoteRepository"

    /** Open jobs near the provider. */
    suspend fun getFeed(): Result<List<FeedItemResponse>> = call("load job feed") {
        api.getProviderFeed()
    }

    /** Quotes on a request: the provider's own when called by a provider. */
    suspend fun getQuotes(requestId: String): Result<List<QuoteResponse>> = call("load quotes") {
        api.getQuotes(requestId)
    }

    /** Sends a quote. Fails with a clear message when the API rejects it. */
    suspend fun submitQuote(
        requestId: String,
        amount: Double,
        arrivalWindow: String,
        note: String?
    ): Result<QuoteResponse> = call("send quote") {
        api.submitQuote(
            requestId,
            SubmitQuoteRequest(
                amount = amount,
                arrivalWindow = arrivalWindow,
                note = note?.takeIf { it.isNotBlank() }
            )
        )
    }

    private suspend fun <T> call(action: String, block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(tag, "Failed to $action", e)
            Result.failure(e)
        }

    /** Turns an API failure into something worth showing the provider. */
    fun messageFor(error: Throwable): String = when ((error as? HttpException)?.code()) {
        409 -> "This job already has the maximum of 5 quotes, or you've already quoted on it."
        403 -> "You can't quote on this job - check your categories and travel radius."
        404 -> "This job is no longer available."
        401 -> "Please sign in again."
        else -> "Couldn't send your quote. Check your connection and try again."
    }
}
