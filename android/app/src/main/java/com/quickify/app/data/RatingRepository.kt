package com.quickify.app.data

import android.util.Log
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.RatingResponse
import com.quickify.app.network.dto.SubmitRatingBody
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

sealed interface RatingOutcome {
    data class Done(val rating: RatingResponse) : RatingOutcome

    /** The API refused it for a reason worth showing - wrong status, already rated. */
    data class Rejected(val message: String?) : RatingOutcome

    data class Failed(val error: LoadError) : RatingOutcome
}

@Singleton
class RatingRepository @Inject constructor(
    private val api: QuickifyApiService
) {
    private val tag = "RatingRepository"

    /** The caller's rating state for a job - what they wrote, and the other side's if it has been released. */
    suspend fun getRating(requestId: String): Result<RatingResponse> = try {
        Result.success(api.getRating(requestId))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(tag, "Loading the rating for request $requestId failed", e)
        Result.failure(e)
    }

    /**
     * Rates the other party. A 409 means this job was already rated - by a retry,
     * a double tap, or an earlier attempt whose response never arrived - so the
     * existing rating is fetched and returned as success rather than shown as an
     * error the user can do nothing about.
     */
    suspend fun submit(requestId: String, stars: Int, review: String?): RatingOutcome = try {
        val response = api.submitRating(
            requestId,
            SubmitRatingBody(stars = stars, review = review?.takeIf { it.isNotBlank() })
        )
        RatingOutcome.Done(response)
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        if (e.code() == 409) {
            alreadyRated(requestId)?.let { return RatingOutcome.Done(it) }
        }
        Log.e(tag, "Rating request $requestId failed with HTTP ${e.code()}", e)
        if (e.code() in REJECTED_CODES) {
            RatingOutcome.Rejected(e.apiMessage())
        } else {
            RatingOutcome.Failed(e.toLoadError())
        }
    } catch (e: Exception) {
        Log.e(tag, "Rating request $requestId failed", e)
        RatingOutcome.Failed(e.toLoadError())
    }

    private suspend fun alreadyRated(requestId: String): RatingResponse? = try {
        api.getRating(requestId).takeIf { it.hasRated }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private companion object {
        val REJECTED_CODES = setOf(400, 404, 409)
    }
}
