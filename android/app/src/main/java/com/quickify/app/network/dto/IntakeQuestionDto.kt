package com.quickify.app.network.dto

import kotlinx.serialization.Serializable
import java.io.Serializable as JavaSerializable

@Serializable
data class IntakeQuestionDto(
    val key: String? = null,
    val label: String? = null,
    val type: String? = null,
    val options: List<String>? = null,
    val required: Boolean = false
) : JavaSerializable
