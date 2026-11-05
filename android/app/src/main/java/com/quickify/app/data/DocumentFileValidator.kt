package com.quickify.app.data

import java.util.Locale

/**
 * Checks a picked file before anything is uploaded. Pure Kotlin (no Android classes) so it is
 * unit-tested on the JVM. The API repeats these checks and also reads the file's first bytes -
 * this just gives the user an instant, friendly answer instead of a failed upload.
 */
object DocumentFileValidator {

    const val MAX_BYTES: Long = 5L * 1024 * 1024

    private val allowedMimeTypes = setOf("application/pdf", "image/jpeg", "image/png")

    private val mimeByExtension = mapOf(
        "pdf" to "application/pdf",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png"
    )

    enum class Problem { Empty, TooLarge, UnsupportedType, Unreadable }

    /**
     * The type to trust: the picker's reported type when it is specific, otherwise a guess from
     * the file extension. Some pickers report null or application/octet-stream for good files.
     */
    fun resolveMimeType(reportedMime: String?, fileName: String?): String? {
        val reported = reportedMime?.trim()?.lowercase(Locale.ROOT)
        if (!reported.isNullOrEmpty() && reported != "application/octet-stream") {
            return if (reported == "image/jpg") "image/jpeg" else reported
        }
        val extension = fileName?.substringAfterLast('.', "")?.lowercase(Locale.ROOT).orEmpty()
        return mimeByExtension[extension]
    }

    /** Null when the file is fine, otherwise the first problem found. A null size means "unknown". */
    fun validate(mimeType: String?, sizeBytes: Long?): Problem? = when {
        mimeType == null || mimeType !in allowedMimeTypes -> Problem.UnsupportedType
        sizeBytes != null && sizeBytes <= 0L -> Problem.Empty
        sizeBytes != null && sizeBytes > MAX_BYTES -> Problem.TooLarge
        else -> null
    }
}