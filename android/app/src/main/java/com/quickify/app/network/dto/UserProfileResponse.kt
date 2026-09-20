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
/** Schema: AddressDto. The API geocodes server-side, so suburb/lat/lng are read-only. */
@Serializable
data class AddressDto(
    val label: String? = null,
    val address: String? = null,
    val suburb: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null
)

/** Schema: UserProfileDto (GET/PUT /api/v1/users/me, and the role/address endpoints). */
@Serializable
data class UserProfileResponse(
    val id: String? = null,
    val email: String? = null,
    val displayName: String? = null,
    val role: UserRole? = null,
    val phone: String? = null,
    val language: String? = null,
    val jobAlertsEnabled: Boolean = false,
    val marketingNotificationsEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val defaultAddress: AddressDto? = null,
    val createdAt: String? = null
)