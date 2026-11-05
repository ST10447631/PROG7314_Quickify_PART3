package com.quickify.app.ui.requests

import android.content.Context
import android.content.Intent
import com.quickify.app.ui.booking.BookingConfirmedActivity
import com.quickify.app.ui.booking.BookingDetails
import com.quickify.app.ui.quotes.ConfirmCalloutTimeActivity
import com.quickify.app.ui.quotes.Quote
import com.quickify.app.ui.quotes.QuoteComparisonActivity
import com.quickify.app.ui.rating.RateJobActivity
import com.quickify.app.ui.tracking.LiveTrackingActivity
import java.time.LocalDateTime

fun Context.routeIntent(detail: RequestDetail, route: RequestRoute, quote: Quote?): Intent? = when (route) {
    RequestRoute.CHECK_QUOTES, RequestRoute.VIEW_QUOTES ->
        QuoteComparisonActivity.createIntent(this, detail.category, detail.suburb, detail.id)
    RequestRoute.CONFIRM_TIME -> quote?.let { ConfirmCalloutTimeActivity.createIntent(this, it) }
    RequestRoute.BOOKING -> quote?.let {
        BookingConfirmedActivity.createIntent(this, it, confirmedAt(detail), bookingDetails(detail))
    }
    RequestRoute.TRACKING -> quote?.let {
        LiveTrackingActivity.createIntent(this, it, confirmedAt(detail), bookingDetails(detail))
    }
    RequestRoute.RATE_JOB -> quote?.let { RateJobActivity.createIntent(this, it) }
}

private fun confirmedAt(detail: RequestDetail): LocalDateTime = detail.calloutLocalTime ?: LocalDateTime.now()

private fun bookingDetails(detail: RequestDetail): BookingDetails = BookingDetails.of(
    address = detail.preciseAddress.takeIf { detail.detailsDisclosed },
    providerPhone = null
)
