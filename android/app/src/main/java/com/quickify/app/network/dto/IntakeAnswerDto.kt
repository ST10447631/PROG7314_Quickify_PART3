package com.quickify.app.network.dto

import kotlinx.serialization.Serializable
import java.io.Serializable as JavaSerializable

@Serializable
data class IntakeAnswerDto(
    val questionKey: String,
    val answerValue: String
) : JavaSerializable
