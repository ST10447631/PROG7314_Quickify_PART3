package com.quickify.app.ui.provider

import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.quickify.app.R
import com.quickify.app.auth.AuthRepository
import com.quickify.app.ui.common.signOutToSignIn
import com.quickify.app.ui.provider.verification.VerificationActivity

/** Provider bottom nav: Home (this screen) and Sign out. Mirrors setupBottomNav's inset handling. */
fun AppCompatActivity.setupProviderBottomNav(authRepository: AuthRepository) {
    val nav = findViewById<View>(R.id.bottomNav)

    // Pad the bar by the gesture/nav-bar height so it sits above it, same as the customer nav.
    val inset = nav.paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(nav) { view, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        view.updatePadding(bottom = inset + bars.bottom)
        insets
    }

    // Home is the only destination and this screen is it, so it is just shown as selected.
    findViewById<View>(R.id.navHome).isSelected = true

    findViewById<View>(R.id.navVerification).setOnClickListener {
        startActivity(VerificationActivity.createIntent(this))
    }

    findViewById<View>(R.id.navSignOut).setOnClickListener { confirmSignOut(authRepository) }
}

/** Confirm first: a mis-tap mid-demo would log the provider out, and role is write-once server-side. */
private fun AppCompatActivity.confirmSignOut(authRepository: AuthRepository) {
    MaterialAlertDialogBuilder(this)
        .setTitle(R.string.provider_sign_out_title)
        .setMessage(R.string.provider_sign_out_message)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(R.string.provider_sign_out_confirm) { _, _ -> signOutToSignIn(authRepository) }
        .show()
}