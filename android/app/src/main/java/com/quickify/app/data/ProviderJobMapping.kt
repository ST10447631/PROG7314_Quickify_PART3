package com.quickify.app.data

import com.quickify.app.network.dto.ArrivalWindowDto
import com.quickify.app.network.dto.ProviderJobResponse
import com.quickify.app.network.dto.RequestStatusDto
import com.quickify.app.ui.common.RequestStatus
import com.quickify.app.ui.provider.jobs.ProviderJob
import com.quickify.app.ui.quotes.ArrivalWindow

private fun RequestStatusDto?.toActiveJobStatus(): RequestStatus? = when (this) {
    RequestStatusDto.ACCEPTED -> RequestStatus.ACCEPTED
    RequestStatusDto.CONFIRMED -> RequestStatus.CONFIRMED
    RequestStatusDto.EN_ROUTE -> RequestStatus.EN_ROUTE
    else -> null
}

private fun ArrivalWindowDto?.toArrivalWindow(): ArrivalWindow? = when (this) {
    ArrivalWindowDto.WITHIN_1_HOUR -> ArrivalWindow.WITHIN_1_HOUR
    ArrivalWindowDto.WITHIN_3_HOURS -> ArrivalWindow.WITHIN_3_HOURS
    ArrivalWindowDto.TODAY -> ArrivalWindow.TODAY
    ArrivalWindowDto.TOMORROW -> ArrivalWindow.TOMORROW
    null -> null
}

private fun String?.orNullIfBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

/** Only active jobs make the list: won but not yet confirmed, confirmed, or en route. */
fun ProviderJobResponse.toProviderJob(): ProviderJob? {
    val jobId = requestId.orNullIfBlank() ?: return null
    val jobStatus = status.toActiveJobStatus() ?: return null
    return ProviderJob(
        id = jobId,
        categoryName = categoryName.orNullIfBlank().orEmpty(),
        suburb = suburb.orNullIfBlank().orEmpty(),
        status = jobStatus,
        confirmedCalloutTime = parseServerInstant(confirmedCalloutTime),
        description = description.orNullIfBlank().orEmpty(),
        amount = amount.takeIf { it > 0 },
        arrivalWindow = arrivalWindow.toArrivalWindow(),
        customerFirstName = customerFirstName.orNullIfBlank(),
        detailsDisclosed = detailsDisclosed,
        preciseAddress = preciseAddress.orNullIfBlank(),
        accessNotes = accessNotes.orNullIfBlank(),
        customerPhone = customerPhone.orNullIfBlank()
    )
}
