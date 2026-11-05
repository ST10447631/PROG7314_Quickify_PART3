package com.quickify.app.ui.notifications

import android.os.Bundle
import android.text.format.DateUtils
import android.util.Log
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.quickify.app.R
import com.quickify.app.push.PushTokenSync
import com.quickify.app.ui.common.setupBackButton
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class NotificationsActivity : AppCompatActivity() {

    private val tag = "NotificationsActivity"

    @Inject
    lateinit var pushTokenSync: PushTokenSync

    private val viewModel: NotificationsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_notifications)
        Log.d(tag, "onCreate")

        setupBackButton()
        applyWindowInsets()
        pushTokenSync.logTokenIfDebuggable()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { events -> if (events != null) render(events) }
            }
        }
    }

    private fun applyWindowInsets() {
        val header = findViewById<View>(R.id.notificationsHeader)
        val scroll = findViewById<View>(R.id.notificationsScroll)
        val headerTop = header.paddingTop
        val scrollBottom = scroll.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.notificationsRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            header.updatePadding(top = headerTop + bars.top)
            scroll.updatePadding(bottom = scrollBottom + bars.bottom)
            insets
        }
    }

    private fun render(events: List<NotificationEvent>) {
        findViewById<View>(R.id.tvNotificationsEmpty).visibility = if (events.isEmpty()) View.VISIBLE else View.GONE

        val container = findViewById<LinearLayout>(R.id.notificationList)
        container.removeAllViews()
        val now = System.currentTimeMillis()
        events.forEach { event ->
            val card = layoutInflater.inflate(R.layout.item_notification, container, false)
            card.findViewById<TextView>(R.id.tvNotificationTitle).text = event.title
            card.findViewById<TextView>(R.id.tvNotificationDesc).text = event.description
            card.findViewById<TextView>(R.id.tvNotificationTime).text = DateUtils.getRelativeTimeSpanString(
                event.timestampMillis, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE
            )
            val requestId = event.requestId
            if (requestId != null) {
                card.setOnClickListener {
                    startActivity(NotificationRouteActivity.createIntent(this, requestId, unlocked = true))
                }
            } else {
                card.isClickable = false
                card.isFocusable = false
            }
            container.addView(card)
        }
    }
}
