package com.quickify.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException

private val errorJson = Json { ignoreUnknownKeys = true }

/** Best-effort user-facing text from an API error body ({ "message" } or ProblemDetails detail/title). */
fun HttpException.apiMessage(): String? = try {
    val body = response()?.errorBody()?.string()
    if (body.isNullOrBlank()) null else {
        val obj = errorJson.parseToJsonElement(body).jsonObject
        listOf("message", "detail", "title").firstNotNullOfOrNull { key ->
            obj[key]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        }
    }
} catch (e: Exception) { null }

/** HTTP status code if this failure is an HTTP error response, else null. */
fun Throwable.httpCode(): Int? = (this as? HttpException)?.code()