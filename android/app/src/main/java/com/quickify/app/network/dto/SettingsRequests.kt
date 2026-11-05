package com.quickify.app.network.dto

import kotlinx.serialization.Serializable

/**
 * Body for PUT /api/v1/users/me. Every field is optional - only the values the user
 * actually changed are sent; nulls are omitted so the API leaves those fields untouched.
 */
@Serializable
data class UpdateProfileRequest(
    val displayName: String? = null,
    val phone: String? = null,
    val language: String? = null,
    val jobAlertsEnabled: Boolean? = null,
    val marketingNotificationsEnabled: Boolean? = null,
    val biometricEnabled: Boolean? = null,
    val fcmToken: String? = null
)

/**
 * Body for PUT /api/v1/users/me/address. The API geocodes the address server-side
 * (suburb + coordinates), so the app only sends the text and a label.
 */
@Serializable
data class SetAddressRequest(
    val address: String,
    val label: String
)