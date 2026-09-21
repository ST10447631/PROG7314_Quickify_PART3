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
        "ic_plumbing" -> R.drawable.ic_water_drop
        "ic_vehicle" -> R.drawable.ic_car
        "ic_aircon" -> R.drawable.ic_snowflake
        "ic_security" -> R.drawable.ic_shield
        "ic_gas" -> R.drawable.ic_flame
        "ic_painting" -> R.drawable.ic_paint_roller
        else -> null
    }

fun Intent.getCategoryExtra(name: String): CategoryDto? = getSerializableCompat(name)
