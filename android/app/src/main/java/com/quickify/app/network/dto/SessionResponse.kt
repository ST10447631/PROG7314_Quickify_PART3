package com.quickify.app.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SessionResponse(
    val userId: String? = null,
    val email: String? = null,
    val displayName: String? = null,
    val role: UserRole? = null,
    val isNewUser: Boolean = false,
    val roleSelected: Boolean = false
)

@Serializable
enum class UserRole {
    @SerialName("Customer")
    CUSTOMER,

    @SerialName("Provider")
    PROVIDER
}
