package com.quickify.app.ui.notifications

data class NotificationEvent(
    val id: String,
    val title: String,
    val description: String,
    val requestId: String?,
    val timestampMillis: Long
)
