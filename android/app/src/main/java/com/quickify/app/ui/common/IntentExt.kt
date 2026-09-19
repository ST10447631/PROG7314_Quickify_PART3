package com.quickify.app.ui.common

import android.content.Intent
import android.os.Build
import java.io.Serializable

/** Reads a Serializable Intent extra of type [T] on every API level (the typed overload needs API 33). */
inline fun <reified T : Serializable> Intent.getSerializableCompat(name: String): T? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getSerializableExtra(name, T::class.java)
    } else {
        @Suppress("DEPRECATION")
        getSerializableExtra(name) as? T
    }
