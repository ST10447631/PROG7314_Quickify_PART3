package com.quickify.app.network.dto

import kotlinx.serialization.Serializable
import java.io.Serializable as JavaSerializable

/**
 * One service category from GET /api/v1/categories (schema: CategoryDto).
 * Also java.io.Serializable so the chosen category can travel in an Intent extra.
 */
@Serializable
data class CategoryDto(
    val id: String? = null,
    val name: String? = null,
    val iconKey: String? = null,
    val isRegulated: Boolean = false,
    val regulatoryBody: String? = null,
    val sortOrder: Int = 0,
    val intakeQuestions: List<IntakeQuestionDto>? = null
) : JavaSerializable
