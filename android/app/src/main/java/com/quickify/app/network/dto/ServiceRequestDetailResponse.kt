package com.quickify.app.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ServiceRequestDetailResponse(
    val id: String? = null,
    val status: RequestStatusDto? = null,
    val preciseAddress: String? = null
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
