package com.quickify.app.data

import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.network.dto.IntakeAnswerDto
import com.quickify.app.network.dto.RequestStatusDto
import com.quickify.app.network.dto.ServiceRequestDetailResponse
import com.quickify.app.network.dto.ServiceRequestSummaryResponse
import com.quickify.app.network.dto.UrgencyDto
import com.quickify.app.ui.common.RequestProgress
import com.quickify.app.ui.common.RequestStatus
import com.quickify.app.ui.request.Urgency
import com.quickify.app.ui.requests.RequestDetail
import com.quickify.app.ui.requests.RequestSummary
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeParseException

fun RequestStatusDto?.toProgress(): RequestProgress? = when (this) {
    RequestStatusDto.REQUESTED -> RequestProgress.Step(RequestStatus.REQUESTED)
    RequestStatusDto.QUOTED -> RequestProgress.Step(RequestStatus.QUOTED)
    RequestStatusDto.ACCEPTED -> RequestProgress.Step(RequestStatus.ACCEPTED)
    RequestStatusDto.CONFIRMED -> RequestProgress.Step(RequestStatus.CONFIRMED)
    RequestStatusDto.EN_ROUTE -> RequestProgress.Step(RequestStatus.EN_ROUTE)
    RequestStatusDto.COMPLETED -> RequestProgress.Step(RequestStatus.COMPLETED)
    RequestStatusDto.CANCELLED -> RequestProgress.Cancelled
    RequestStatusDto.EXPIRED -> RequestProgress.Expired
    null -> null
}

fun UrgencyDto?.toUrgency(): Urgency? = when (this) {
    UrgencyDto.EMERGENCY -> Urgency.EMERGENCY
    UrgencyDto.SAME_DAY -> Urgency.SAME_DAY
    UrgencyDto.FLEXIBLE -> Urgency.FLEXIBLE
    null -> null
}

fun parseServerInstant(value: String?): Instant? {
    val text = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return try {
        OffsetDateTime.parse(text).toInstant()
    } catch (offsetFailure: DateTimeParseException) {
        try {
            LocalDateTime.parse(text).toInstant(ZoneOffset.UTC)
        } catch (localFailure: DateTimeParseException) {
            null
        }
    }
}

fun ServiceRequestSummaryResponse.toSummary(): RequestSummary? {
    val requestId = id?.takeIf { it.isNotBlank() } ?: return null
    return RequestSummary(
        id = requestId,
        categoryName = categoryName.orEmpty().trim(),
        description = description.orEmpty().trim(),
        urgency = urgency.toUrgency(),
        progress = status.toProgress(),
        suburb = suburb.orEmpty().trim(),
        quoteCount = quoteCount,
        createdAt = parseServerInstant(createdAt),
        categoryId = categoryId?.takeIf { it.isNotBlank() }
    )
}

fun ServiceRequestDetailResponse.toDetail(): RequestDetail? {
    val requestId = id?.takeIf { it.isNotBlank() } ?: return null
    val progress = status.toProgress() ?: return null
    return RequestDetail(
        id = requestId,
        category = CategoryDto(
            id = categoryId?.takeIf { it.isNotBlank() },
            name = categoryName.orEmpty().trim()
        ),
        description = description.orEmpty().trim(),
        urgency = urgency.toUrgency(),
        progress = progress,
        suburb = suburb.orEmpty().trim(),
        quoteCount = quoteCount,
        createdAt = parseServerInstant(createdAt),
        expiresAt = parseServerInstant(expiresAt),
        confirmedCalloutTime = parseServerInstant(confirmedCalloutTime),
        intakeAnswers = intakeAnswers.orEmpty().mapNotNull { answer ->
            val key = answer.questionKey?.takeIf { it.isNotBlank() }
            val value = answer.answerValue?.takeIf { it.isNotBlank() }
            if (key != null && value != null) IntakeAnswerDto(key, value) else null
        },
        preciseAddress = preciseAddress?.trim()?.takeIf { it.isNotEmpty() },
        detailsDisclosed = detailsDisclosed
    )
}
