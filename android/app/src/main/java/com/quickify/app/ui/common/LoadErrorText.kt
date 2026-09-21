package com.quickify.app.ui.common

import androidx.annotation.StringRes
import com.quickify.app.R
import com.quickify.app.data.LoadError

/** The headline shown for this failure (the same wording as [LoadStateView] and Confirm Location). */
@StringRes
fun LoadError.titleRes(): Int = when (this) {
    LoadError.NO_INTERNET -> R.string.load_error_no_internet_title
    LoadError.SERVER -> R.string.load_error_server_title
    LoadError.UNAUTHORIZED -> R.string.load_error_unauthorized_title
}

/** The explanation shown under [titleRes]. */
@StringRes
fun LoadError.messageRes(): Int = when (this) {
    LoadError.NO_INTERNET -> R.string.load_error_no_internet_message
    LoadError.SERVER -> R.string.load_error_server_message
    LoadError.UNAUTHORIZED -> R.string.load_error_unauthorized_message
}
