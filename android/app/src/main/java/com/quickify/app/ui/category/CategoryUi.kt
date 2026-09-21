package com.quickify.app.ui.category

import android.content.Intent
import androidx.annotation.DrawableRes
import com.quickify.app.R
import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.ui.common.getSerializableCompat

val CategoryDto.displayName: String
    get() = name.orEmpty()

@get:DrawableRes
val CategoryDto.iconRes: Int?
    get() = when (iconKey) {
        "ic_electrical" -> R.drawable.ic_bolt
        "ic_locksmith" -> R.drawable.ic_lock
        "ic_handyman" -> R.drawable.ic_build
        else -> null
    }

fun Intent.getCategoryExtra(name: String): CategoryDto? = getSerializableCompat(name)
