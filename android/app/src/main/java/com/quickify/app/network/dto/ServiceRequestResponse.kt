package com.quickify.app.network.dto

import kotlinx.serialization.Serializable

/**
 * Response of POST /api/v1/requests: the created request.
 * NOTE: not in the live swagger.json yet, so only the created request's id is read, assumed to be
 * called "id". Confirm the field name once the endpoint is published.
 */
@Serializable
data class ServiceRequestResponse(
    val id: String? = null
)
