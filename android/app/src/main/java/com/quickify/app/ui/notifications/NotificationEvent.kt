package com.quickify.app.ui.notifications

import androidx.annotation.DrawableRes
import com.quickify.app.R

/** The kinds of event the notification history shows, each with its icon. */
enum class NotificationType(@DrawableRes val iconRes: Int) {
    NEW_QUOTE(R.drawable.ic_document),
    JOB_CONFIRMED(R.drawable.ic_check),
    PROVIDER_EN_ROUTE(R.drawable.ic_truck)
}

/**
 * One entry in the notification history.
 * TODO: align with the API's notification payload once push notifications / GET /notifications
 *  exist; deep-linking will need the request / quote id it refers to.
 */
data class NotificationEvent(
    val id: String,
    val type: NotificationType,
    val title: String,
    val description: String,
    /** When the event happened, in epoch milliseconds. */
    val timestampMillis: Long
)
