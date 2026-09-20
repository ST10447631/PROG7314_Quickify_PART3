package com.quickify.app.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A quote on a request, as returned by GET /api/v1/requests/{requestId}/quotes (a JSON array of these).
 * NOTE: the quote routes are NOT in the live swagger.json yet (they return 404), so this shape comes
 * from QuoteDto in the backend's feature/api-backend branch (Dtos/QuoteDtos.cs). Re-check it against
 * swagger.json once the quote endpoints are deployed. There is no review count or document URL on it:
 * the provider trust signals are ratingMean and completedJobCount.
 */
@Serializable
data class QuoteDto(
    val id: String? = null,
    val requestId: String? = null,
    val providerId: String? = null,
    val businessName: String? = null,
    val tier: ReliabilityTierDto = ReliabilityTierDto.BRONZE,
    val ratingMean: Double = 0.0,
    val completedJobCount: Int = 0,
    val distanceKm: Double? = null,
    val badges: List<String>? = null,
    /** Authoritative price in Rand (a decimal on the server). */
    val amount: Double = 0.0,
    val arrivalWindow: ArrivalWindowDto = ArrivalWindowDto.TODAY,
    val note: String? = null,
    val status: QuoteStatusDto = QuoteStatusDto.PENDING,
    val submittedAt: String? = null
)

/** Schema: ReliabilityTier, serialized by name. */
@Serializable
enum class ReliabilityTierDto {
    @SerialName("Bronze")
    BRONZE,

    @SerialName("Silver")
    SILVER,

    @SerialName("Gold")
    GOLD
}

/** Schema: ArrivalWindow, serialized by name. */
@Serializable
enum class ArrivalWindowDto {
    @SerialName("Within1Hour")
    WITHIN_1_HOUR,

    @SerialName("Within3Hours")
    WITHIN_3_HOURS,

    @SerialName("Today")
    TODAY,

    @SerialName("Tomorrow")
    TOMORROW
}

/** Schema: QuoteStatus, serialized by name. */
@Serializable
enum class QuoteStatusDto {
    @SerialName("Pending")
    PENDING,

    @SerialName("Accepted")
    ACCEPTED,

    @SerialName("Rejected")
    REJECTED,

    @SerialName("Withdrawn")
    WITHDRAWN
}

/** Body of POST /api/v1/requests/{requestId}/accept. */
@Serializable
data class AcceptQuoteBody(
    val quoteId: String
)

/** Response of POST /api/v1/requests/{requestId}/accept. Only read for success; nothing in it is needed yet. */
@Serializable
data class AcceptQuoteResponse(
    val requestId: String? = null,
    val acceptedQuote: QuoteDto? = null
)
