package com.quickify.app.ui.requests

import android.content.Context
import android.text.format.DateUtils
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.quickify.app.R
import com.quickify.app.ui.common.RequestProgress
import java.time.Instant

private const val DATE_FLAGS =
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_YEAR

fun Instant.formatDate(context: Context): String =
    DateUtils.formatDateTime(context, toEpochMilli(), DATE_FLAGS)

fun Instant.formatDateTime(context: Context): String =
    DateUtils.formatDateTime(context, toEpochMilli(), DATE_FLAGS or DateUtils.FORMAT_SHOW_TIME)

fun TextView.showRequestStatus(progress: RequestProgress?) {
    setText(progress.labelRes())
    if (progress.isActive) {
        setBackgroundResource(R.drawable.bg_badge_soft)
        setTextColor(ContextCompat.getColor(context, R.color.brand_coral))
    } else {
        setBackgroundResource(R.drawable.bg_badge_neutral)
        setTextColor(ContextCompat.getColor(context, R.color.ink_secondary))
    }
}
