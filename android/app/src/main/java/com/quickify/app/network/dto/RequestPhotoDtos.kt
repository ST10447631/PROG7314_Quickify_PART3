package com.quickify.app.network.dto

import kotlinx.serialization.Serializable

/** Response of POST /api/v1/requests/{id}/photos. */
@Serializable
data class RequestPhotoResponse(
    val id: String? = null,
    val photoCount: Int = 0
)