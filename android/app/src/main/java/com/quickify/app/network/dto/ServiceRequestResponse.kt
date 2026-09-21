package com.quickify.app.network.dto

import kotlinx.serialization.Serializable

@Serializable
data class ServiceRequestResponse(
    val requestId: String? = null
)
