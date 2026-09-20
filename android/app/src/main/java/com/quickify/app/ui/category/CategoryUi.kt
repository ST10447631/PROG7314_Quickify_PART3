package com.quickify.app.ui.category

import android.content.Intent
import androidx.annotation.DrawableRes
import com.quickify.app.R
import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.ui.common.getSerializableCompat

/** The category's name for display (the API marks it nullable). */
val CategoryDto.displayName: String
    get() = name.orEmpty()

/**
 * Local icon for the category, chosen by the API's [CategoryDto.iconKey]. Only Electrical, Locksmith
 * and Handyman have a sensible existing icon; every other (or unrecognised) key returns null, which
 * means "show as a plain category with no icon".
 */
@get:DrawableRes
val CategoryDto.iconRes: Int?
    get() = when (iconKey) {
        "ic_electrical" -> R.drawable.ic_bolt
        "ic_locksmith" -> R.drawable.ic_lock
        "ic_handyman" -> R.drawable.ic_build
        else -> null
    }

/** Reads the [CategoryDto] passed as an Intent extra (see [CategoryDto], which is java.io.Serializable). */
fun Intent.getCategoryExtra(name: String): CategoryDto? = getSerializableCompat(name)
