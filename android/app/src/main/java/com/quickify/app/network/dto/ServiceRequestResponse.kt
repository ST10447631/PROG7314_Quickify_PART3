package com.quickify.app.network.dto

import kotlinx.serialization.Serializable

/**
 * Response of POST /api/v1/requests (schema: CreateServiceRequestResponse): the created request.
 * Only the request's id is read; the live swagger.json names it "requestId" (not "id").
 */
@Serializable
data class ServiceRequestResponse(
    val requestId: String? = null
)
