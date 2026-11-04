package com.quickify.app.network.dto

import kotlinx.serialization.Serializable

/** Body for POST /api/v1/requests/{id}/rating. */
@Serializable
data class SubmitRatingBody(
    val stars: Int,
    val review: String? = null
)

/**
 * The caller's own rating for a job, plus the one written about them once the
 * blind lifts. The API withholds the counterparty fields until the caller has
 * rated or the blind window has passed, so a null there means "not released
 * yet", not "not rated".
 */
@Serializable
data class RatingResponse(
    val requestId: String? = null,
    val hasRated: Boolean = false,
    val stars: Int? = null,
    val review: String? = null,
    val ratedAt: String? = null,
    val counterpartyName: String? = null,
    val counterpartyVisible: Boolean = false,
    val counterpartyStars: Int? = null,
    val counterpartyReview: String? = null
)
