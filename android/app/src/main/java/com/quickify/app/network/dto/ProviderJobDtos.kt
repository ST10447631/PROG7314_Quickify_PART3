package com.quickify.app.network.dto

import kotlinx.serialization.Serializable

/**
 * Schema: ProviderJobDto (GET /api/v1/provider/jobs) - a job the provider won.
 * Staged disclosure: preciseAddress, accessNotes and customerPhone are null until the customer
 * confirms the callout time (detailsDisclosed = true).
 */
@Serializable
data class ProviderJobResponse(
    val requestId: String? = null,
    val quoteId: String? = null,
    val categoryId: String? = null,
    val categoryName: String? = null,
    val urgency: UrgencyDto? = null,
    val status: RequestStatusDto? = null,
    val suburb: String? = null,
    val description: String? = null,
    val amount: Double = 0.0,
    val arrivalWindow: ArrivalWindowDto? = null,
    val confirmedCalloutTime: String? = null,
    val completedAt: String? = null,
    val customerFirstName: String? = null,
    val detailsDisclosed: Boolean = false,
    val preciseAddress: String? = null,
    val accessNotes: String? = null,
    val customerPhone: String? = null
)
