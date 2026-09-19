package com.quickify.app.ui.location

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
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
import com.google.android.material.button.MaterialButton
import com.quickify.app.R
import com.quickify.app.data.LoadError
import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.network.dto.CreateServiceRequestBody
import com.quickify.app.network.dto.IntakeAnswerDto
import com.quickify.app.ui.category.displayName
import com.quickify.app.ui.category.getCategoryExtra
import com.quickify.app.ui.customer.CustomerHomeActivity
import com.quickify.app.ui.request.Urgency
import com.quickify.app.ui.request.getIntakeAnswersExtra
import com.quickify.app.ui.request.putIntakeAnswersExtra
import com.quickify.app.ui.request.toDto
import com.quickify.app.ui.sent.RequestSentActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/**
 * New request, step 3 of 4: confirm where the callout is needed, then send the request
 * (POST /api/v1/requests). The customer has a single default address (Home / Work / Other), read from
 * GET /api/v1/users/me; when that can't be read the screen shows a placeholder address instead.
 * Opened from [com.quickify.app.ui.request.RequestIntakeActivity] with everything collected so far
 * passed via intent extras (see [createIntent]).
 */
@AndroidEntryPoint
class ConfirmLocationActivity : AppCompatActivity() {

    private val tag = "ConfirmLocationActivity"

    private val viewModel: ConfirmLocationViewModel by viewModels()

    private lateinit var btnSend: MaterialButton
    private lateinit var progress: View
    private lateinit var statusTitle: TextView
    private lateinit var statusMessage: TextView

    // After a few seconds of waiting, explain that the server may be cold-starting.
    private val revealSlowHint = Runnable {
        statusMessage.setText(R.string.load_slow_hint)
        statusMessage.visibility = View.VISIBLE
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_confirm_location)
        Log.d(tag, "onCreate")

        val category = intent.getCategoryExtra(EXTRA_CATEGORY)
        val categoryId = category?.id
        val urgency = intent.getStringExtra(EXTRA_URGENCY)?.let { name ->
            Urgency.entries.firstOrNull { it.name == name }
        }
        if (category == null || categoryId == null || urgency == null) {
            Log.e(tag, "Opened without a valid category or urgency, finishing")
            finish()
            return
        }
        val description = intent.getStringExtra(EXTRA_DESCRIPTION).orEmpty()
        val photoCount = intent.getIntExtra(EXTRA_PHOTO_COUNT, 0)
        val intakeAnswers = intent.getIntakeAnswersExtra(EXTRA_INTAKE_ANSWERS)

        // accessNotes is optional on the API and is not sent: no screen collects it yet.
        val requestBody = CreateServiceRequestBody(
            categoryId = categoryId,
            description = description,
            urgency = urgency.toDto(),
            intakeAnswers = intakeAnswers
        )

        applyWindowInsets()

        btnSend = findViewById(R.id.btnSendRequest)
        progress = findViewById(R.id.progressSend)
        statusTitle = findViewById(R.id.tvSendStatusTitle)
        statusMessage = findViewById(R.id.tvSendStatusMessage)

        btnSend.setOnClickListener {
            Log.d(
                tag,
                "Send request tapped: category=${category.displayName}, body=$requestBody, photos=$photoCount"
            )
            viewModel.submit(requestBody)
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.address.collect(::renderAddress)
                }
                launch {
                    viewModel.sendState.collect { state ->
                        when (state) {
                            SendState.Idle -> renderIdle()
                            SendState.Sending -> renderSending()
                            is SendState.Failed -> renderFailed(state.error)
                            is SendState.Sent -> {
                                Log.d(tag, "Request created, id=${state.requestId}")
                                // Restart the task at customer home with the sent screen on top, so back
                                // never returns to the completed intake screens (back from the sent screen
                                // lands on home).
                                startActivities(
                                    arrayOf(
                                        Intent(this@ConfirmLocationActivity, CustomerHomeActivity::class.java)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                                        RequestSentActivity.createIntent(
                                            this@ConfirmLocationActivity, category, state.requestId,
                                            description, photoCount, urgency, intakeAnswers
                                        )
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        if (::btnSend.isInitialized) btnSend.removeCallbacks(revealSlowHint)
        super.onDestroy()
    }

    private fun renderAddress(state: AddressState) {
        val label = findViewById<TextView>(R.id.tvAddressLabel)
        val address = findViewById<TextView>(R.id.tvAddress)
        when (state) {
            AddressState.Loading -> {
                label.visibility = View.INVISIBLE
                address.setText(R.string.location_address_loading)
            }
            is AddressState.Saved -> {
                label.visibility = View.VISIBLE
                label.text = state.label
                address.text = state.address
            }
            AddressState.Placeholder -> {
                // TODO: placeholder shown until GET /api/v1/users/me exists and returns the customer's
                //  default address (label Home / Work / Other, plus the address); see UserRepository.
                label.visibility = View.VISIBLE
                label.setText(R.string.location_home_label)
                address.text = PLACEHOLDER_HOME_ADDRESS
            }
        }
    }

    private fun renderIdle() {
        btnSend.removeCallbacks(revealSlowHint)
        progress.visibility = View.GONE
        statusTitle.visibility = View.GONE
        statusMessage.visibility = View.GONE
        btnSend.isEnabled = true
        btnSend.setText(R.string.location_send_request)
    }

    private fun renderSending() {
        renderIdle()
        progress.visibility = View.VISIBLE
        btnSend.isEnabled = false
        btnSend.setText(R.string.location_sending)
        btnSend.postDelayed(revealSlowHint, SLOW_HINT_DELAY_MS)
    }

    private fun renderFailed(error: LoadError) {
        renderIdle()
        when (error) {
            LoadError.NO_INTERNET -> {
                statusTitle.setText(R.string.load_error_no_internet_title)
                statusMessage.setText(R.string.load_error_no_internet_message)
            }
            LoadError.SERVER -> {
                statusTitle.setText(R.string.load_error_server_title)
                statusMessage.setText(R.string.load_error_server_message)
            }
            LoadError.UNAUTHORIZED -> {
                statusTitle.setText(R.string.load_error_unauthorized_title)
                statusMessage.setText(R.string.load_error_unauthorized_message)
            }
        }
        statusTitle.visibility = View.VISIBLE
        statusMessage.visibility = View.VISIBLE
        btnSend.setText(R.string.load_retry)
    }

    /** Keeps the header below the status bar and the Send request button clear of the nav bar. */
    private fun applyWindowInsets() {
        val header = findViewById<View>(R.id.locationHeader)
        val footer = findViewById<View>(R.id.locationFooter)
        val headerTop = header.paddingTop
        val footerBottom = footer.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.locationRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            header.updatePadding(top = headerTop + bars.top)
            footer.updatePadding(bottom = footerBottom + bars.bottom)
            insets
        }
    }

    companion object {
        private const val EXTRA_CATEGORY = "extra_category"
        private const val EXTRA_DESCRIPTION = "extra_description"
        private const val EXTRA_PHOTO_COUNT = "extra_photo_count"
        private const val EXTRA_URGENCY = "extra_urgency"
        private const val EXTRA_INTAKE_ANSWERS = "extra_intake_answers"
        private const val SLOW_HINT_DELAY_MS = 6_000L

        // TODO: placeholder only, see the address TODO in renderAddress.
        // Also shown as the revealed address on the booking confirmed screen until the address travels with the request.
        const val PLACEHOLDER_HOME_ADDRESS = "12 Sample Street, Sandton, Johannesburg"

        /** [category] is the category chosen for this request. */
        fun createIntent(
            context: Context,
            category: CategoryDto,
            description: String,
            photoCount: Int,
            urgency: Urgency,
            intakeAnswers: List<IntakeAnswerDto>
        ): Intent = Intent(context, ConfirmLocationActivity::class.java).apply {
            putExtra(EXTRA_CATEGORY, category)
            putExtra(EXTRA_DESCRIPTION, description)
            putExtra(EXTRA_PHOTO_COUNT, photoCount)
            putExtra(EXTRA_URGENCY, urgency.name)
            putIntakeAnswersExtra(EXTRA_INTAKE_ANSWERS, intakeAnswers)
        }
    }
}
