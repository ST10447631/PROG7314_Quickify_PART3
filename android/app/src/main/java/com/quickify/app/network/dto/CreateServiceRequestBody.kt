package com.quickify.app.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CreateServiceRequestBody(
    val categoryId: String,
    val description: String,
    val urgency: UrgencyDto,
    val intakeAnswers: List<IntakeAnswerDto>
)

@Serializable
enum class UrgencyDto {
    @SerialName("Emergency")
    EMERGENCY,

    @SerialName("SameDay")
    SAME_DAY,

    @SerialName("Flexible")
    FLEXIBLE
}
