package com.quickify.app.ui.signin

import com.quickify.app.network.dto.SessionResponse
import com.quickify.app.network.dto.UserRole

/** Where a signed-in user should land, decided from the API's session. Pure logic, so it's unit-testable. */
enum class PostLoginDestination { ROLE_SELECTION, CUSTOMER_HOME, PROVIDER_UNAVAILABLE }

fun destinationFor(session: SessionResponse): PostLoginDestination = when {
    !session.roleSelected || session.role == null -> PostLoginDestination.ROLE_SELECTION
    session.role == UserRole.CUSTOMER -> PostLoginDestination.CUSTOMER_HOME
    else -> PostLoginDestination.PROVIDER_UNAVAILABLE
}