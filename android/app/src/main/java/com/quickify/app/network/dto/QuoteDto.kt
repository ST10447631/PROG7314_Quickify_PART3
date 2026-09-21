package com.quickify.app.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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
    val amount: Double = 0.0,
    val arrivalWindow: ArrivalWindowDto = ArrivalWindowDto.TODAY,
    val note: String? = null,
    val status: QuoteStatusDto = QuoteStatusDto.PENDING,
    val submittedAt: String? = null
)

@Serializable
enum class ReliabilityTierDto {
    @SerialName("Bronze")
    BRONZE,

    @SerialName("Silver")
    SILVER,

    @SerialName("Gold")
    GOLD
}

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

@Serializable
data class AcceptQuoteBody(
    val quoteId: String
)

@Serializable
data class AcceptQuoteResponse(
    val requestId: String? = null,
    val acceptedQuote: QuoteDto? = null
)
