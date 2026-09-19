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
import com.quickify.app.R
import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.network.dto.IntakeAnswerDto
import com.quickify.app.ui.category.displayName
import com.quickify.app.ui.category.getCategoryExtra
import com.quickify.app.ui.quotes.QuoteComparisonActivity
import com.quickify.app.ui.request.Urgency
import com.quickify.app.ui.request.getIntakeAnswersExtra
import com.quickify.app.ui.request.putIntakeAnswersExtra

/**
 * Request sent: confirms the broadcast and waits for quotes.
 * Opened from [com.quickify.app.ui.location.ConfirmLocationActivity] with everything collected so far
 * passed via intent extras (see [createIntent]).
 */
class RequestSentActivity : AppCompatActivity() {

    private val tag = "RequestSentActivity"

    private var pulseAnimator: ObjectAnimator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_request_sent)
        Log.d(tag, "onCreate")

        val category = intent.getCategoryExtra(EXTRA_CATEGORY)
        val urgency = intent.getStringExtra(EXTRA_URGENCY)?.let { name ->
            Urgency.entries.firstOrNull { it.name == name }
        }
        val requestId = intent.getStringExtra(EXTRA_REQUEST_ID)
        if (category == null || urgency == null || requestId.isNullOrBlank()) {
            Log.e(tag, "Opened without a valid category, urgency or request id, finishing")
            finish()
            return
        }
        val description = intent.getStringExtra(EXTRA_DESCRIPTION).orEmpty()
        val photoCount = intent.getIntExtra(EXTRA_PHOTO_COUNT, 0)
        val intakeAnswers = intent.getIntakeAnswersExtra(EXTRA_INTAKE_ANSWERS)
        Log.d(
            tag,
            "Request sent: requestId=$requestId, category=${category.displayName}, description=\"$description\", " +
                "photos=$photoCount, urgency=$urgency, intakeAnswers=$intakeAnswers"
        )

        applyWindowInsets()

        // TODO: replace this hard-coded suburb with the request's real suburb, and show how many
        //  matching pros were notified, once the API can return that (there's no matching count yet).
        findViewById<TextView>(R.id.tvSentNotifying).text = getString(R.string.sent_notifying, PLACEHOLDER_SUBURB)
        findViewById<TextView>(R.id.badgeSentUrgency).setText(urgency.labelRes)

        // TODO: poll / listen for incoming quotes for [requestId] (GET /requests/{id}/quotes, push
        //  notification) and move on to the quotes screen automatically.

        // TEMP-SAMPLE-QUOTES START: debug-only shortcut, delete this block and the button in
        // activity_request_sent.xml (plus the debug_view_sample_quotes string and the
        // QuoteComparisonActivity import) before committing.
        findViewById<View>(R.id.btnDebugSampleQuotes).setOnClickListener {
            Log.d(tag, "DEBUG: View sample quotes tapped")
            startActivity(QuoteComparisonActivity.createIntent(this, category, PLACEHOLDER_SUBURB))
        }
        // TEMP-SAMPLE-QUOTES END
    }

    override fun onStart() {
        super.onStart()
        // Skipped when the user has animations turned off.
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

    /** Keeps the content clear of the status bar and the footer clear of the nav bar. */
    private fun applyWindowInsets() {
        val scroll = findViewById<View>(R.id.sentScroll)
        val footer = findViewById<View>(R.id.sentFooter)
        val scrollTop = scroll.paddingTop
        val footerBottom = footer.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.sentRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            scroll.updatePadding(top = scrollTop + bars.top)
            footer.updatePadding(bottom = footerBottom + bars.bottom)
            insets
        }
    }

    companion object {
        private const val EXTRA_CATEGORY = "extra_category"
        private const val EXTRA_REQUEST_ID = "extra_request_id"
        private const val EXTRA_DESCRIPTION = "extra_description"
        private const val EXTRA_PHOTO_COUNT = "extra_photo_count"
        private const val EXTRA_URGENCY = "extra_urgency"
        private const val EXTRA_INTAKE_ANSWERS = "extra_intake_answers"

        // TODO: placeholder only, see the suburb TODO in onCreate.
        private const val PLACEHOLDER_SUBURB = "Sandton"

        /** [category] is the category chosen for this request; [requestId] is the id of the request the API created. */
        fun createIntent(
            context: Context,
            category: CategoryDto,
            requestId: String,
            description: String,
            photoCount: Int,
            urgency: Urgency,
            intakeAnswers: List<IntakeAnswerDto>
        ): Intent = Intent(context, RequestSentActivity::class.java).apply {
            putExtra(EXTRA_CATEGORY, category)
            putExtra(EXTRA_REQUEST_ID, requestId)
            putExtra(EXTRA_DESCRIPTION, description)
            putExtra(EXTRA_PHOTO_COUNT, photoCount)
            putExtra(EXTRA_URGENCY, urgency.name)
            putIntakeAnswersExtra(EXTRA_INTAKE_ANSWERS, intakeAnswers)
        }
    }
}
