package com.quickify.app.network.dto

import kotlinx.serialization.Serializable

/**
 * Body for POST /api/v1/requests/{id}/quotes (UD2 - Structured Quoting).
 * The typed amount is authoritative: it is what the customer compares and accepts.
 */
@Serializable
data class SubmitQuoteRequest(
    val amount: Double,
    val arrivalWindow: String,
    val note: String? = null
)

/** Body for POST /api/v1/requests/{id}/accept. */
@Serializable
data class AcceptQuoteRequest(
    val quoteId: String
)

/** Schema: QuoteDto - a quote with the provider's trust signals. */
@Serializable
data class QuoteResponse(
    val id: String,
    val requestId: String,
    val providerId: String,
    val businessName: String? = null,
    val tier: String? = null,
    val ratingMean: Double = 0.0,
    val completedJobCount: Int = 0,
    val distanceKm: Double? = null,
    val badges: List<String> = emptyList(),
    val amount: Double,
    val arrivalWindow: String,
    val note: String? = null,
    val status: String,
    val submittedAt: String? = null
)

/**
 * Schema: FeedItemDto - one card in the provider's nearby jobs feed.
 * Staged disclosure: suburb and an approximate location only, never the exact address.
 */
@Serializable
data class FeedItemResponse(
    val requestId: String,
    val categoryId: String,
    val categoryName: String,
    val urgency: String,
    val status: String,
    val suburb: String,
    val distanceKm: Double,
    val approxLatitude: Double = 0.0,
    val approxLongitude: Double = 0.0,
    val descriptionPreview: String,
    val activeQuoteCount: Int = 0,
    val maxQuotes: Int = 5,
    val quoteSlotsFull: Boolean = false,
    val myQuoteStatus: String? = null,
    val createdAt: String? = null,
    val expiresAt: String? = null
)
