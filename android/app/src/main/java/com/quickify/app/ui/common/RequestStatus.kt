package com.quickify.app.ui.common

import androidx.annotation.StringRes
import com.quickify.app.R

/**
 * The request lifecycle steps the status timeline shows, in order. Mirrors the backend's RequestStatus
 * (Requested, Quoted, Accepted, Confirmed, EnRoute, Completed); its terminal side-exits (Cancelled,
 * Expired) aren't steps in this progression, so they aren't listed.
 */
enum class RequestStatus(@StringRes val labelRes: Int) {
    REQUESTED(R.string.status_requested),
    QUOTED(R.string.status_quoted),
    ACCEPTED(R.string.status_accepted),
    CONFIRMED(R.string.status_confirmed),
    EN_ROUTE(R.string.status_en_route),
    COMPLETED(R.string.status_completed)
}
