package com.quickify.app.network.dto

import kotlinx.serialization.Serializable

/**
 * The parts of GET /api/v1/users/me the app reads: the customer's single default address
 * (label Home / Work / Other, plus the address).
 * NOTE: this endpoint is not in the live swagger.json yet (the route returns 404). The field names
 * follow the backend User model's DefaultAddressLabel / DefaultAddress; if the real response names
 * them differently these stay null and the app falls back to its placeholder address rather than
 * showing wrong data.
 */
@Serializable
data class UserProfileResponse(
    val defaultAddressLabel: String? = null,
    val defaultAddress: String? = null
)
