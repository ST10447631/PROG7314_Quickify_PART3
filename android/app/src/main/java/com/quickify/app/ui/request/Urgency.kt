package com.quickify.app.ui.request

import androidx.annotation.StringRes
import com.quickify.app.R
import com.quickify.app.network.dto.UrgencyDto

enum class Urgency(@StringRes val labelRes: Int) {
    EMERGENCY(R.string.urgency_emergency),
    SAME_DAY(R.string.urgency_same_day),
    FLEXIBLE(R.string.urgency_flexible)
}

fun Urgency.toDto(): UrgencyDto = when (this) {
    Urgency.EMERGENCY -> UrgencyDto.EMERGENCY
    Urgency.SAME_DAY -> UrgencyDto.SAME_DAY
    Urgency.FLEXIBLE -> UrgencyDto.FLEXIBLE
}
