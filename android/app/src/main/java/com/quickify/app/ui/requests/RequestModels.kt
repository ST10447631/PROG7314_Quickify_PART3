package com.quickify.app.ui.requests

import androidx.annotation.StringRes
import com.quickify.app.R
import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.network.dto.IntakeAnswerDto
import com.quickify.app.ui.common.RequestProgress
import com.quickify.app.ui.common.RequestStatus
import com.quickify.app.ui.request.Urgency
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

data class RequestSummary(
    val id: String,
    val categoryName: String,
    val description: String,
    val urgency: Urgency?,
    val progress: RequestProgress?,
    val suburb: String,
    val quoteCount: Int,
    val createdAt: Instant?,
    val categoryId: String? = null
)

data class RequestDetail(
    val id: String,
    val category: CategoryDto,
    val description: String,
    val urgency: Urgency?,
    val progress: RequestProgress,
    val suburb: String,
    val quoteCount: Int,
    val createdAt: Instant?,
    val expiresAt: Instant?,
    val confirmedCalloutTime: Instant?,
    val intakeAnswers: List<IntakeAnswerDto>,
    val preciseAddress: String?,
    val detailsDisclosed: Boolean
) {
    val calloutLocalTime: LocalDateTime?
        get() = confirmedCalloutTime?.atZone(ZoneId.systemDefault())?.toLocalDateTime()
}

enum class RequestRoute(@StringRes val actionLabelRes: Int) {
    CHECK_QUOTES(R.string.request_action_awaiting_quotes),
    VIEW_QUOTES(R.string.request_action_view_quotes),
    CONFIRM_TIME(R.string.request_action_confirm_time),
    BOOKING(R.string.request_action_booking),
    TRACKING(R.string.request_action_tracking),
    RATE_JOB(R.string.request_action_rate_job);

    val needsAcceptedQuote: Boolean
        get() = this == CONFIRM_TIME || this == BOOKING || this == TRACKING || this == RATE_JOB
}

fun RequestProgress?.route(): RequestRoute? = when (this) {
    is RequestProgress.Step -> when (status) {
        RequestStatus.REQUESTED -> RequestRoute.CHECK_QUOTES
        RequestStatus.QUOTED -> RequestRoute.VIEW_QUOTES
        RequestStatus.ACCEPTED -> RequestRoute.CONFIRM_TIME
        RequestStatus.CONFIRMED -> RequestRoute.BOOKING
        RequestStatus.EN_ROUTE -> RequestRoute.TRACKING
        RequestStatus.COMPLETED -> RequestRoute.RATE_JOB
    }
    RequestProgress.Cancelled, RequestProgress.Expired, null -> null
}

val RequestProgress?.isActive: Boolean
    get() = this is RequestProgress.Step && status != RequestStatus.COMPLETED

@StringRes
fun RequestProgress?.labelRes(): Int = when (this) {
    is RequestProgress.Step -> status.labelRes
    RequestProgress.Cancelled -> R.string.status_cancelled
    RequestProgress.Expired -> R.string.status_expired
    null -> R.string.status_unknown
}
