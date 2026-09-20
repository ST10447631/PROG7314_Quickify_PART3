package com.quickify.app.network.dto

import kotlinx.serialization.Serializable

/** Body of PUT /api/v1/users/me/role. The role can only be set once. */
@Serializable
data class SetRoleRequest(val role: UserRole)