package com.quickify.app.network.dto

import kotlinx.serialization.Serializable

@Serializable
data class ConfirmTimeBody(
    val calloutTime: String
)

@Serializable
data class CancelRequestBody(
    val reason: String,
    val note: String? = null
)

@Serializable
data class LifecycleResponse(
    val requestId: String? = null,
    val status: RequestStatusDto? = null,
    val confirmedCalloutTime: String? = null,
    val completedAt: String? = null,
    val detailsDisclosed: Boolean = false,
    val preciseAddress: String? = null,
    val accessNotes: String? = null,
    val customerPhone: String? = null,
    val providerPhone: String? = null,
    val providerBusinessName: String? = null,
    val agreedAmount: Double? = null
)
