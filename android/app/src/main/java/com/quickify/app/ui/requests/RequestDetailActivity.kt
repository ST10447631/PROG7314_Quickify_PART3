package com.quickify.app.ui.requests

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButton
import com.quickify.app.R
import com.quickify.app.ui.category.intakeOptionLabel
import com.quickify.app.ui.category.intakeQuestionLabel
import com.quickify.app.ui.category.label
import com.quickify.app.ui.common.LoadStateView
import com.quickify.app.ui.common.RequestProgress
import com.quickify.app.ui.common.messageRes
import com.quickify.app.ui.common.StatusTimelineView
import com.quickify.app.ui.quotes.Quote
import com.quickify.app.ui.quotes.showRatingOrNewProvider
import com.quickify.app.ui.quotes.styleAsTierBadge
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.NumberFormat
import com.quickify.app.ui.common.setupBackButton

@AndroidEntryPoint
class RequestDetailActivity : AppCompatActivity() {

    private val tag = "RequestDetailActivity"

    private val viewModel: RequestDetailViewModel by viewModels()

    private lateinit var loadState: LoadStateView
    private lateinit var scroll: View
    private lateinit var footer: View
    private lateinit var actionError: TextView
    private lateinit var actionButton: MaterialButton
    private lateinit var timeline: StatusTimelineView
    private lateinit var notice: TextView
    private lateinit var rows: LinearLayout
    private lateinit var answers: LinearLayout

    private var currentDetail: RequestDetail? = null
    private var alreadyRated = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_request_detail)
        setupBackButton()
        Log.d(tag, "onCreate")

        if (intent.getStringExtra(EXTRA_REQUEST_ID).isNullOrBlank()) {
            Log.e(tag, "Opened without a request id, finishing")
            finish()
            return
        }

        scroll = findViewById(R.id.requestDetailScroll)
        footer = findViewById(R.id.requestDetailFooter)
        actionError = findViewById(R.id.tvRequestActionError)
        actionButton = findViewById(R.id.btnRequestAction)
        timeline = findViewById(R.id.requestDetailTimeline)
        notice = findViewById(R.id.tvStatusNotice)
        rows = findViewById(R.id.requestDetailRows)
        answers = findViewById(R.id.requestDetailAnswers)
        loadState = LoadStateView(findViewById(R.id.requestDetailLoadState)) { viewModel.load() }

        applyWindowInsets()
        actionButton.setOnClickListener { viewModel.open() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect(::render) }
                launch { viewModel.openState.collect(::renderOpen) }
            }
        }
    }

    override fun onRestart() {
        super.onRestart()
        viewModel.refresh()
    }

    private fun render(state: DetailUiState) {
        when (state) {
            DetailUiState.Loading -> {
                scroll.visibility = View.GONE
                footer.visibility = View.GONE
                loadState.showLoading(R.string.request_detail_loading)
            }
            is DetailUiState.Failed -> {
                scroll.visibility = View.GONE
                footer.visibility = View.GONE
                loadState.showError(state.error)
            }
            is DetailUiState.Loaded -> {
                loadState.hide()
                scroll.visibility = View.VISIBLE
                alreadyRated = state.alreadyRated
                showDetail(state.detail, state.quote)
            }
        }
    }

    private fun showDetail(detail: RequestDetail, quote: Quote?) {
        currentDetail = detail

        findViewById<TextView>(R.id.tvRequestDetailTitle).text = detail.category.label(this)
        findViewById<TextView>(R.id.tvRequestDetailSubtitle).apply {
            val urgency = detail.urgency?.let { getString(it.labelRes) }
            val parts = listOfNotNull(detail.suburb.takeIf { it.isNotBlank() }, urgency)
            text = when (parts.size) {
                2 -> getString(R.string.requests_meta, parts[0], parts[1])
                1 -> parts[0]
                else -> ""
            }
            visibility = if (parts.isEmpty()) View.GONE else View.VISIBLE
        }

        when (val progress = detail.progress) {
            is RequestProgress.Step -> {
                timeline.currentState = progress.status
                timeline.visibility = View.VISIBLE
                notice.visibility = View.GONE
            }
            RequestProgress.Cancelled -> showNotice(R.string.status_notice_cancelled)
            RequestProgress.Expired -> showNotice(R.string.status_notice_expired)
        }

        showQuote(quote)

        findViewById<View>(R.id.sectionRequestDescription).visibility =
            if (detail.description.isNotBlank()) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.tvRequestDetailDescription).text = detail.description

        populateAnswers(detail)
        populateRows(detail)
        renderOpen(viewModel.openState.value.takeUnless { it is OpenState.Ready } ?: OpenState.Idle)
    }

    private fun showNotice(@StringRes messageRes: Int) {
        timeline.visibility = View.GONE
        notice.setText(messageRes)
        notice.visibility = View.VISIBLE
    }

    private fun showQuote(quote: Quote?) {
        val section = findViewById<View>(R.id.sectionRequestQuote)
        if (quote == null) {
            section.visibility = View.GONE
            return
        }
        findViewById<TextView>(R.id.tvRequestQuoteProvider).text = quote.businessName
        findViewById<View>(R.id.ivRequestQuoteStar).visibility = if (quote.rating > 0f) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.tvRequestQuoteRating).showRatingOrNewProvider(quote.rating)
        findViewById<TextView>(R.id.badgeRequestQuoteTier).apply {
            text = getString(R.string.quote_detail_tier_badge, getString(quote.tier.labelRes))
            styleAsTierBadge(quote.tier)
        }
        findViewById<TextView>(R.id.tvRequestQuotePrice).text =
            getString(R.string.quote_price, NumberFormat.getIntegerInstance().format(quote.amount))
        section.visibility = View.VISIBLE
    }

    private fun populateAnswers(detail: RequestDetail) {
        answers.removeAllViews()
        detail.intakeAnswers.forEach { answer ->
            val row = layoutInflater.inflate(R.layout.item_answer_row, answers, false)
            row.findViewById<TextView>(R.id.tvAnswerQuestion).text =
                intakeQuestionLabel(answer.questionKey, answer.questionKey)
            row.findViewById<TextView>(R.id.tvAnswerValue).text = answerLabel(answer.answerValue)
            answers.addView(row)
        }
        findViewById<View>(R.id.sectionRequestAnswers).visibility =
            if (detail.intakeAnswers.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun answerLabel(value: String): String = when (value) {
        "yes" -> getString(R.string.answer_yes)
        "no" -> getString(R.string.answer_no)
        else -> intakeOptionLabel(value)
    }

    private fun populateRows(detail: RequestDetail) {
        rows.removeAllViews()
        detail.createdAt?.let { addRow(R.string.request_detail_sent, it.formatDateTime(this)) }
        if (detail.progress.isActive) {
            detail.expiresAt?.let { addRow(R.string.request_detail_expires, it.formatDateTime(this)) }
        }
        addRow(
            R.string.request_detail_quotes,
            resources.getQuantityString(R.plurals.quotes_title, detail.quoteCount, detail.quoteCount)
        )
        detail.confirmedCalloutTime?.let { addRow(R.string.request_detail_callout, it.formatDateTime(this)) }
        if (detail.detailsDisclosed) {
            detail.preciseAddress?.let { addRow(R.string.request_detail_address, it) }
        }
        findViewById<View>(R.id.sectionRequestDetails).visibility =
            if (rows.childCount == 0) View.GONE else View.VISIBLE
    }

    private fun addRow(@StringRes labelRes: Int, value: String) {
        val row = layoutInflater.inflate(R.layout.item_detail_row, rows, false)
        row.findViewById<TextView>(R.id.tvDetailRowLabel).setText(labelRes)
        row.findViewById<TextView>(R.id.tvDetailRowValue).text = value
        rows.addView(row)
    }

    private fun renderOpen(state: OpenState) {
        val detail = currentDetail
        val route = detail?.progress.route()
        if (detail == null || route == null) {
            footer.visibility = View.GONE
            return
        }
        footer.visibility = View.VISIBLE
        actionError.visibility = View.GONE
        actionButton.isEnabled = true
        actionButton.setText(route.actionLabelRes)

        if (route == RequestRoute.RATE_JOB && alreadyRated) {
            actionButton.isEnabled = false
            actionButton.setText(R.string.request_action_already_rated)
            return
        }

        when (state) {
            OpenState.Idle -> Unit
            OpenState.Opening -> {
                actionButton.isEnabled = false
                actionButton.setText(R.string.request_action_opening)
            }
            is OpenState.Failed -> showActionError(state.error.messageRes())
            OpenState.NoQuote -> showActionError(R.string.request_action_no_quote)
            is OpenState.Ready -> {
                val target = routeIntent(detail, state.route, state.quote)
                viewModel.onOpened()
                if (target != null) {
                    Log.d(tag, "Opening ${state.route} for request ${detail.id}")
                    startActivity(target)
                } else if (state.quote != null && detail.calloutLocalTime == null) {
                    showActionError(R.string.request_action_no_time)
                } else {
                    showActionError(R.string.request_action_no_quote)
                }
            }
        }
    }

    private fun showActionError(@StringRes messageRes: Int) {
        actionError.setText(messageRes)
        actionError.visibility = View.VISIBLE
    }

    private fun applyWindowInsets() {
        val header = findViewById<View>(R.id.requestDetailHeader)
        val headerTop = header.paddingTop
        val footerBottom = footer.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.requestDetailRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            header.updatePadding(top = headerTop + bars.top)
            footer.updatePadding(bottom = footerBottom + bars.bottom)
            insets
        }
    }

    companion object {
        const val EXTRA_REQUEST_ID = "extra_request_id"

        fun createIntent(context: Context, requestId: String): Intent =
            Intent(context, RequestDetailActivity::class.java).putExtra(EXTRA_REQUEST_ID, requestId)
    }
}
