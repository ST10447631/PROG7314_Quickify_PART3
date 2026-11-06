package com.quickify.app.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ServiceRequestDetailResponse(
    val id: String? = null,
    val categoryId: String? = null,
    val categoryName: String? = null,
    val description: String? = null,
    val urgency: UrgencyDto? = null,
    val status: RequestStatusDto? = null,
    val suburb: String? = null,
    val distanceKm: Double? = null,
    val intakeAnswers: List<RequestIntakeAnswerResponse>? = null,
    val quoteCount: Int = 0,
    val createdAt: String? = null,
    val expiresAt: String? = null,
    val confirmedCalloutTime: String? = null,
    val detailsDisclosed: Boolean = false,
    val preciseAddress: String? = null,
    // Short-lived read links for the customer's photos (private container, so never permanent URLs)
    val photoUrls: List<String>? = null
)

@Serializable
data class RequestIntakeAnswerResponse(
    val questionKey: String? = null,
    val label: String? = null,
    val answerValue: String? = null
)

@Serializable
enum class RequestStatusDto {
    @SerialName("Requested")
    REQUESTED,

    @SerialName("Quoted")
    QUOTED,

    @SerialName("Accepted")
    ACCEPTED,

    @SerialName("Confirmed")
    CONFIRMED,

    @SerialName("EnRoute")
    EN_ROUTE,

    @SerialName("Completed")
    COMPLETED,

    @SerialName("Cancelled")
    CANCELLED,

    @SerialName("Expired")
    EXPIRED
}
