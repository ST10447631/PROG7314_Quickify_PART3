package com.quickify.app.network.dto

import kotlinx.serialization.Serializable


// Mirrors GET /provider/profile from the deployed swagger (21 Sep).
// Anything the server might omit is nullable WITH a default, because
// coerceInputValues only rescues fields that have a default to fall back on.
@Serializable
data class ProviderProfileResponse(
    val userId: String? = null,
    val businessName: String? = null,
    val businessEmail: String? = null,
    val baseSuburb: String? = null,
    val baseLatitude: Double? = null,
    val baseLongitude: Double? = null,
    val serviceRadiusKm: Int = 25,
    val isAvailable: Boolean = false,
    val isVerified: Boolean = false,
    val tier: String? = null,
    val ratingMean: Double? = null,
    val completedJobCount: Int = 0,
    val categories: List<ProviderCategoryDto> = emptyList()
)

// status is "Active" or "PendingVerification" (regulated categories start pending).
@Serializable
data class ProviderCategoryDto(
    val categoryId: String? = null,
    val name: String? = null,
    val status: String? = null
)

// Body for PUT /provider/profile. The address is TYPED text: the server geocodes it,
// same as the customer address, so the app never sends lat/lng.
@Serializable
data class UpdateProviderProfileRequest(
    val businessName: String,
    val businessEmail: String? = null,
    val baseAddress: String,
    val serviceRadiusKm: Int,
    val categoryIds: List<String>
)

// Body for PUT /provider/availability.
@Serializable
data class SetAvailabilityRequest(val isAvailable: Boolean)