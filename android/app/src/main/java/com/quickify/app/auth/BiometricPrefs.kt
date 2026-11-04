package com.quickify.app.auth

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local on/off flag for biometric unlock, stored per Firebase uid.
 * Kept on the device (not only on the server) so the gate works instantly at launch and offline.
 * Per-uid so switching accounts on the same phone doesn't inherit the previous user's setting.
 */
@Singleton
class BiometricPrefs @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences("biometric_prefs", Context.MODE_PRIVATE)

    fun isEnabled(uid: String): Boolean = prefs.getBoolean(key(uid), false)

    fun setEnabled(uid: String, enabled: Boolean) {
        Log.d("BiometricPrefs", "Biometric unlock enabled=$enabled")
        prefs.edit().putBoolean(key(uid), enabled).apply()
    }

    private fun key(uid: String) = "biometric_enabled_$uid"
}