package com.quickify.app.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Body of POST /api/v1/requests.
 * NOTE: this endpoint is not in the live swagger.json yet (the route returns 404), so this shape comes
 * from the agreed contract: categoryId, description, urgency, intakeAnswers. accessNotes is optional
 * on the API and deliberately omitted: no field in the app collects it yet.
 */
@Serializable
data class CreateServiceRequestBody(
    val categoryId: String,
    val description: String,
    val urgency: UrgencyDto,
    val intakeAnswers: List<IntakeAnswerDto>
)

/**
 * How urgent the request is, as the API names it. The wire names are the backend's C# enum names
 * (Emergency, SameDay, Flexible): its Program.cs registers a plain JsonStringEnumConverter with no naming
 * policy, which is also how the live UserRole enum appears. The live swagger.json doesn't list Urgency
 * yet, so re-check these against it once POST /requests is published.
 */
@Serializable
enum class UrgencyDto {
    @SerialName("Emergency")
    EMERGENCY,

    @SerialName("SameDay")
    SAME_DAY,

    @SerialName("Flexible")
    FLEXIBLE
}
