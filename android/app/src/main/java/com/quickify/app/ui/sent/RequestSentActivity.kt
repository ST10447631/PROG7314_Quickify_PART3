package com.quickify.app.ui.sent

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.quickify.app.R
import com.quickify.app.ui.customer.CustomerHomeActivity
import com.quickify.app.ui.request.Urgency
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class RequestSentActivity : AppCompatActivity() {

    private val tag = "RequestSentActivity"

    private var pulseAnimator: ObjectAnimator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_request_sent)
        Log.d(tag, "onCreate")

        val urgency = intent.getStringExtra(EXTRA_URGENCY)?.let { name ->
            Urgency.entries.firstOrNull { it.name == name }
        }
        if (urgency == null) {
            Log.e(tag, "Opened without a valid urgency, finishing")
            finish()
            return
        }

        applyWindowInsets()
        findViewById<TextView>(R.id.badgeSentUrgency).setText(urgency.labelRes)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                delay(REDIRECT_DELAY_MS)
                openHome()
            }
        }
    }

    private fun openHome() {
        Log.d(tag, "Confirmation shown, going home")
        startActivity(
            Intent(this, CustomerHomeActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        finish()
    }

    override fun onStart() {
        super.onStart()
        if (!ValueAnimator.areAnimatorsEnabled()) return
        pulseAnimator = ObjectAnimator.ofPropertyValuesHolder(
            findViewById<View>(R.id.pulseOuterRing),
            PropertyValuesHolder.ofFloat(View.SCALE_X, 0.72f, 1f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.72f, 1f),
            PropertyValuesHolder.ofFloat(View.ALPHA, 1f, 0f)
        ).apply {
            duration = 1600
            interpolator = DecelerateInterpolator()
            repeatCount = ValueAnimator.INFINITE
            start()
        }
    }

    override fun onStop() {
        super.onStop()
        pulseAnimator?.cancel()
        pulseAnimator = null
        findViewById<View>(R.id.pulseOuterRing)?.apply {
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
        }
    }

    private fun applyWindowInsets() {
        val scroll = findViewById<View>(R.id.sentScroll)
        val scrollTop = scroll.paddingTop
        val scrollBottom = scroll.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.sentRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            scroll.updatePadding(top = scrollTop + bars.top, bottom = scrollBottom + bars.bottom)
            insets
        }
    }

    companion object {
        private const val EXTRA_URGENCY = "extra_urgency"

        private const val REDIRECT_DELAY_MS = 2_500L

        fun createIntent(context: Context, urgency: Urgency): Intent =
            Intent(context, RequestSentActivity::class.java).putExtra(EXTRA_URGENCY, urgency.name)
    }
}
