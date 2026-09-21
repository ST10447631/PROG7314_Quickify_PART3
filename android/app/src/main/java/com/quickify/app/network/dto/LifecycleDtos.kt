package com.quickify.app.network.dto

import kotlinx.serialization.Serializable

/**
 * Bodies and response of the job lifecycle endpoints, taken from the live swagger.json:
 * POST /api/v1/requests/{requestId}/confirm-time, /en-route, /complete and /cancel.
 */

/** Body of confirm-time (schema: ConfirmTimeRequest). */
@Serializable
data class ConfirmTimeBody(
    /** ISO-8601 instant, e.g. "2026-09-21T13:30:00Z". Must be in the future and within 14 days. */
    val calloutTime: String
)

/** Body of cancel (schema: CancelRequestRequest). [reason] is 3-60 characters, [note] at most 250. */
@Serializable
data class CancelRequestBody(
    val reason: String,
    val note: String? = null
)

/**
 * Response of all four transitions (schema: LifecycleResponse). Staged disclosure: [preciseAddress] and
 * [providerPhone] are null until the request is Confirmed, by design, so every use must cope with null.
 * A customer only ever gets [providerPhone] (never their own number echoed back in [customerPhone]).
 */
@Serializable
data class LifecycleResponse(
    val requestId: String? = null,
    /** Null when the API sends a status this app doesn't know. */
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
