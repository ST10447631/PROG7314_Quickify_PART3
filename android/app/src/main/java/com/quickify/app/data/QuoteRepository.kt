package com.quickify.app.data

import android.util.Log
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.AcceptQuoteBody
import com.quickify.app.network.dto.ArrivalWindowDto
import com.quickify.app.network.dto.FeedItemResponse
import com.quickify.app.network.dto.QuoteDto
import com.quickify.app.network.dto.QuoteResponse
import com.quickify.app.network.dto.QuoteStatusDto
import com.quickify.app.network.dto.ReliabilityTierDto
import com.quickify.app.network.dto.SubmitQuoteRequest
import com.quickify.app.ui.quotes.ArrivalWindow
import com.quickify.app.ui.quotes.Quote
import com.quickify.app.ui.quotes.ReliabilityTier
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton

/** How accepting a quote ended. */
sealed interface AcceptOutcome {
    data object Accepted : AcceptOutcome

    /** HTTP 409: the request is no longer open, or another quote was already taken / withdrawn. */
    data object NoLongerAvailable : AcceptOutcome

    data class Failed(val error: LoadError) : AcceptOutcome
}

/**
 * Reads the quotes on a request (GET /api/v1/requests/{requestId}/quotes) and accepts one
 * (POST /api/v1/requests/{requestId}/accept). Deliberately no automatic retry on either: the list is
 * polled by its callers, and accepting isn't something to repeat blindly. The user retries explicitly.
 *
 * Also the provider side of quoting (UD2 - Structured Quoting): the nearby-jobs feed and sending a quote.
 * The API enforces the rules there (max 5 quotes, one per provider, category and radius checks); this
 * maps its error codes to messages the provider can act on.
 */
@Singleton
class QuoteRepository @Inject constructor(
    private val api: QuickifyApiService
) {
    private val tag = "QuoteRepository"

    suspend fun getQuotes(requestId: String): Result<List<Quote>> {
        return try {
            Result.success(api.getQuotes(requestId).mapNotNull { it.toQuote(requestId) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(tag, "Loading the quotes for request $requestId failed", e)
            Result.failure(e)
        }
    }

    suspend fun acceptQuote(requestId: String, quoteId: String): AcceptOutcome {
        return try {
            api.acceptQuote(requestId, AcceptQuoteBody(quoteId))
            AcceptOutcome.Accepted
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            if (e.code() == 409) {
                // A retry after a lost response also lands here: the first attempt may have gone
                // through, so check whether this very quote is now the accepted one.
                if (isAccepted(requestId, quoteId)) AcceptOutcome.Accepted else AcceptOutcome.NoLongerAvailable
            } else {
                Log.e(tag, "Accepting quote $quoteId failed with HTTP ${e.code()}", e)
                AcceptOutcome.Failed(e.toLoadError())
            }
        } catch (e: Exception) {
            Log.e(tag, "Accepting quote $quoteId failed", e)
            AcceptOutcome.Failed(e.toLoadError())
        }
    }

    private suspend fun isAccepted(requestId: String, quoteId: String): Boolean = try {
        api.getQuotes(requestId).any { it.id == quoteId && it.status == QuoteStatusDto.ACCEPTED }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }

    /** Open jobs near the provider. */
    suspend fun getFeed(): Result<List<FeedItemResponse>> = call("load job feed") {
        api.getProviderFeed()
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

    /** Null when the quote has no id, so it can't be opened or accepted. */
    private fun QuoteDto.toQuote(fallbackRequestId: String): Quote? {
        val quoteId = id?.takeIf { it.isNotBlank() } ?: return null
        return Quote(
            id = quoteId,
            requestId = requestId?.takeIf { it.isNotBlank() } ?: fallbackRequestId,
            businessName = businessName.orEmpty(),
            rating = ratingMean.toFloat(),
            completedJobCount = completedJobCount,
            tier = when (tier) {
                ReliabilityTierDto.BRONZE -> ReliabilityTier.BRONZE
                ReliabilityTierDto.SILVER -> ReliabilityTier.SILVER
                ReliabilityTierDto.GOLD -> ReliabilityTier.GOLD
            },
            certifications = badges.orEmpty().filter { it.isNotBlank() },
            distanceKm = distanceKm,
            amount = BigDecimal.valueOf(amount),
            arrivalWindow = when (arrivalWindow) {
                ArrivalWindowDto.WITHIN_1_HOUR -> ArrivalWindow.WITHIN_1_HOUR
                ArrivalWindowDto.WITHIN_3_HOURS -> ArrivalWindow.WITHIN_3_HOURS
                ArrivalWindowDto.TODAY -> ArrivalWindow.TODAY
                ArrivalWindowDto.TOMORROW -> ArrivalWindow.TOMORROW
            },
            note = note?.takeIf { it.isNotBlank() }
        )
    }
}
