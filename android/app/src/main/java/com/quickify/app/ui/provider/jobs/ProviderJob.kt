package com.quickify.app.ui.provider.jobs

import com.quickify.app.ui.common.RequestProgress
import com.quickify.app.ui.common.RequestStatus
import com.quickify.app.ui.quotes.ArrivalWindow
import java.time.Instant

data class ProviderJob(
    val id: String,
    val categoryName: String,
    val suburb: String,
    val status: RequestStatus,
    val confirmedCalloutTime: Instant?,
    val description: String = "",
    val amount: Double? = null,
    val arrivalWindow: ArrivalWindow? = null,
    val customerFirstName: String? = null,
    val detailsDisclosed: Boolean = false,
    val preciseAddress: String? = null,
    val accessNotes: String? = null,
    val customerPhone: String? = null,
    val categoryId: String? = null
) {
    val progress: RequestProgress
        get() = RequestProgress.Step(status)
}
