package com.quickify.app.ui.notifications

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.quickify.app.push.ensureNotificationChannel

private const val PREFS_NAME = "notification_prefs"
private const val KEY_ASKED = "permission_asked"

fun shouldAskForNotifications(sdkInt: Int, granted: Boolean, alreadyAsked: Boolean): Boolean =
    sdkInt >= Build.VERSION_CODES.TIRAMISU && !granted && !alreadyAsked

fun AppCompatActivity.askForNotificationsOnce() {
    ensureNotificationChannel(this)
    val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    if (!shouldAskForNotifications(Build.VERSION.SDK_INT, granted, prefs.getBoolean(KEY_ASKED, false))) return
    prefs.edit().putBoolean(KEY_ASKED, true).apply()
    registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
        .launch(Manifest.permission.POST_NOTIFICATIONS)
}
