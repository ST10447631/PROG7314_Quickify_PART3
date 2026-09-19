package com.quickify.app.network.dto

import kotlinx.serialization.Serializable
import java.io.Serializable as JavaSerializable

/**
 * One answer to a category intake question: the intakeAnswers entry of a service request.
 * Mirrors the backend's IntakeResponse (QuestionKey max 50 chars, AnswerValue max 250 chars).
 * yes/no questions answer "yes" or "no"; select questions answer with the chosen option's text.
 * Also java.io.Serializable so the answers can travel in Intent extras.
 */
@Serializable
data class IntakeAnswerDto(
    val questionKey: String,
    val answerValue: String
) : JavaSerializable
