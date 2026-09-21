package com.quickify.app.network.dto

import kotlinx.serialization.Serializable

@Serializable
data class ServiceRequestSummaryResponse(
    val id: String? = null,
    val categoryId: String? = null,
    val categoryName: String? = null,
    val description: String? = null,
    val urgency: UrgencyDto? = null,
    val status: RequestStatusDto? = null,
    val suburb: String? = null,
    val quoteCount: Int = 0,
    val createdAt: String? = null,
    val expiresAt: String? = null
)
