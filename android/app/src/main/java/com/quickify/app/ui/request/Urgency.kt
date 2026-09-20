package com.quickify.app.ui.request

import androidx.annotation.StringRes
import com.quickify.app.R
import com.quickify.app.network.dto.UrgencyDto

/** How urgent a request is. Mirrors the backend's Urgency enum (Emergency, SameDay, Flexible). */
enum class Urgency(@StringRes val labelRes: Int) {
    EMERGENCY(R.string.urgency_emergency),
    SAME_DAY(R.string.urgency_same_day),
    FLEXIBLE(R.string.urgency_flexible)
}

/** The API's name for this urgency (see [UrgencyDto]). */
fun Urgency.toDto(): UrgencyDto = when (this) {
    Urgency.EMERGENCY -> UrgencyDto.EMERGENCY
    Urgency.SAME_DAY -> UrgencyDto.SAME_DAY
    Urgency.FLEXIBLE -> UrgencyDto.FLEXIBLE
}
