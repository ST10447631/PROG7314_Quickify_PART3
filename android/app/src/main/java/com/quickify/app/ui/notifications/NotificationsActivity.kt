package com.quickify.app.ui.notifications

import android.os.Bundle
import android.text.format.DateUtils
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.quickify.app.R

/**
 * Notification history: a read-only, newest-first list of things that happened on the customer's
 * requests. Not a settings screen: notification preferences belong to the Settings feature.
 * UI only for now: nothing here talks to the backend yet.
 */
class NotificationsActivity : AppCompatActivity() {

    private val tag = "NotificationsActivity"

    // SAMPLE DATA — replace with real notification events once push notifications / GET /notifications exist.
    private val events = listOf(
        NotificationEvent(
            id = "sample-1",
            type = NotificationType.PROVIDER_EN_ROUTE,
            title = "Provider en route",
            description = "Swift Callout Co is on the way, about 12 min away.",
            timestampMillis = System.currentTimeMillis() - 2 * DateUtils.MINUTE_IN_MILLIS
        ),
        NotificationEvent(
            id = "sample-2",
            type = NotificationType.JOB_CONFIRMED,
            title = "Job confirmed",
            description = "Swift Callout Co confirmed your callout for today.",
            timestampMillis = System.currentTimeMillis() - 65 * DateUtils.MINUTE_IN_MILLIS
        ),
        NotificationEvent(
            id = "sample-3",
            type = NotificationType.NEW_QUOTE,
            title = "New quote received",
            description = "Reliable Trades quoted R720 for your request.",
            timestampMillis = System.currentTimeMillis() - 3 * DateUtils.HOUR_IN_MILLIS
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_notifications)
        Log.d(tag, "onCreate")

        applyWindowInsets()
        populateEvents()
    }

    /** Keeps the content clear of the status bar and the nav bar. */
    private fun applyWindowInsets() {
        val scroll = findViewById<View>(R.id.notificationsScroll)
        val scrollTop = scroll.paddingTop
        val scrollBottom = scroll.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.notificationsRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            scroll.updatePadding(top = scrollTop + bars.top, bottom = scrollBottom + bars.bottom)
            insets
        }
    }

    private fun populateEvents() {
        if (events.isEmpty()) {
            findViewById<View>(R.id.tvNotificationsEmpty).visibility = View.VISIBLE
            return
        }

        val container = findViewById<LinearLayout>(R.id.notificationList)
        val now = System.currentTimeMillis()
        events.sortedByDescending { it.timestampMillis }.forEach { event ->
            val card = layoutInflater.inflate(R.layout.item_notification, container, false)
            card.findViewById<ImageView>(R.id.iconNotification).setImageResource(event.type.iconRes)
            card.findViewById<TextView>(R.id.tvNotificationTitle).text = event.title
            card.findViewById<TextView>(R.id.tvNotificationDesc).text = event.description
            card.findViewById<TextView>(R.id.tvNotificationTime).text = DateUtils.getRelativeTimeSpanString(
                event.timestampMillis, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE
            )
            card.setOnClickListener {
                Log.d(tag, "Notification tapped: ${event.type} (${event.id}) \"${event.title}\"")
                // TODO: deep-link to the screen this notification refers to (quotes, booking or
                //  live tracking) once real notifications carry the request / quote id.
            }
            container.addView(card)
        }
    }
}
