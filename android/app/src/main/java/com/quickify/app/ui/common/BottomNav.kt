package com.quickify.app.ui.common

import android.content.Intent
import android.util.Log
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.quickify.app.R
import com.quickify.app.ui.account.AccountActivity
import com.quickify.app.ui.customer.CustomerHomeActivity

/** The destinations of the shared bottom navigation bar (view_bottom_nav). */
enum class NavTab { HOME, REQUESTS, ACCOUNT }

private const val TAG = "BottomNav"

/**
 * Wires the [R.layout.view_bottom_nav] bar that the layout includes as R.id.bottomNav:
 * highlights [selected], navigates between Home and Account, and keeps the bar clear of the
 * system navigation bar. Requests is a deferred stub: it shows a "Soon" pill and only logs.
 */
fun AppCompatActivity.setupBottomNav(selected: NavTab) {
    val nav = findViewById<View>(R.id.bottomNav)

    val inset = nav.paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(nav) { view, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        view.updatePadding(bottom = inset + bars.bottom)
        insets
    }

    val tabViews = mapOf(
        NavTab.HOME to findViewById<View>(R.id.navHome),
        NavTab.REQUESTS to findViewById<View>(R.id.navRequests),
        NavTab.ACCOUNT to findViewById<View>(R.id.navAccount)
    )
    tabViews.forEach { (tab, view) -> view.isSelected = tab == selected }

    tabViews.getValue(NavTab.HOME).setOnClickListener {
        if (selected != NavTab.HOME) {
            // Return to the existing home screen instead of stacking a second one.
            startActivity(
                Intent(this, CustomerHomeActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
    }
    tabViews.getValue(NavTab.REQUESTS).setOnClickListener {
        Log.d(TAG, "Requests tapped (deferred, no destination yet)")
        // TODO: open the Requests screen once it exists.
    }
    tabViews.getValue(NavTab.ACCOUNT).setOnClickListener {
        if (selected != NavTab.ACCOUNT) {
            startActivity(
                Intent(this, AccountActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
    }
}
