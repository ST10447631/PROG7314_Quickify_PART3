package com.quickify.app.push

data class PushPayload(
    val title: String,
    val body: String,
    val requestId: String?
) {
    companion object {
        const val KEY_REQUEST_ID = "requestId"
        private const val KEY_TITLE = "title"
        private const val KEY_BODY = "body"

        fun from(
            data: Map<String, String>,
            notificationTitle: String?,
            notificationBody: String?
        ): PushPayload? {
            val title = data[KEY_TITLE].orBlankTo(notificationTitle)
            val body = data[KEY_BODY].orBlankTo(notificationBody)
            if (title == null && body == null) return null
            return PushPayload(
                title = title ?: body.orEmpty(),
                body = if (title == null) "" else body.orEmpty(),
                requestId = data[KEY_REQUEST_ID]?.trim()?.takeIf { it.isNotEmpty() }
            )
        }

        private fun String?.orBlankTo(fallback: String?): String? =
            this?.takeIf { it.isNotBlank() } ?: fallback?.takeIf { it.isNotBlank() }
    }
}
