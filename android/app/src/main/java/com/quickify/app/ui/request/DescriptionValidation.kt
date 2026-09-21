package com.quickify.app.ui.request

const val MIN_DESCRIPTION_LENGTH = 20
const val MAX_DESCRIPTION_LENGTH = 500

fun isValidDescription(text: CharSequence?): Boolean {
    val length = text?.toString()?.trim()?.length ?: return false
    return length >= MIN_DESCRIPTION_LENGTH && length <= MAX_DESCRIPTION_LENGTH
}
