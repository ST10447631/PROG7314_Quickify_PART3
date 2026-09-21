package com.quickify.app.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Response of GET /api/v1/requests/{id} (schema: ServiceRequestDetailDto). Only the lifecycle status and
 * the disclosed address are read; every other field on it is ignored.
 */
@Serializable
data class ServiceRequestDetailResponse(
    val id: String? = null,
    /** Null when the API sends a status this app doesn't know, so it can't be shown as a step. */
    val status: RequestStatusDto? = null,
    /** Null until the request is Confirmed (staged disclosure). */
    val preciseAddress: String? = null
)

/**
 * Schema: RequestStatus, serialized by name. Note the wire name "EnRoute", and that the API has two
 * terminal side-exits (Cancelled, Expired) that aren't steps in the app's six-step timeline.
 */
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
