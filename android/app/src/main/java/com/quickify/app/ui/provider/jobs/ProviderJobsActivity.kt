package com.quickify.app.ui.provider.jobs

import android.content.Context
import android.content.Intent
import android.os.Bundle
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
import com.google.android.material.button.MaterialButton
import com.quickify.app.R
import com.quickify.app.ui.category.categoryLabel
import com.quickify.app.ui.common.EmptyStateView
import com.quickify.app.ui.common.LoadStateView
import com.quickify.app.ui.common.RequestStatus
import com.quickify.app.ui.common.messageRes
import com.quickify.app.ui.common.setupBackButton
import com.quickify.app.ui.notifications.askForNotificationsOnce
import com.quickify.app.ui.rating.RateJobActivity
import com.quickify.app.ui.requests.formatDateTime
import com.quickify.app.ui.requests.showRequestStatus
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.NumberFormat

@AndroidEntryPoint
class ProviderJobsActivity : AppCompatActivity() {

    private val tag = "ProviderJobsActivity"

    private val viewModel: ProviderJobsViewModel by viewModels()

    private lateinit var loadState: LoadStateView
    private lateinit var scroll: View
    private lateinit var empty: EmptyStateView
    private lateinit var list: LinearLayout
    private lateinit var completedList: LinearLayout
    private lateinit var activeHeading: TextView
    private lateinit var completedHeading: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_provider_jobs)
        Log.d(tag, "onCreate")

        scroll = findViewById(R.id.providerJobsScroll)
        empty = EmptyStateView(findViewById(R.id.providerJobsEmpty)).apply {
            bind(
                iconRes = R.drawable.ic_build,
                titleRes = R.string.provider_jobs_empty_title,
                messageRes = R.string.provider_jobs_empty_message
            )
        }
        list = findViewById(R.id.providerJobList)
        completedList = findViewById(R.id.providerCompletedList)
        activeHeading = findViewById(R.id.tvActiveHeading)
        completedHeading = findViewById(R.id.tvCompletedHeading)
        loadState = LoadStateView(findViewById(R.id.providerJobsLoadState)) { viewModel.load() }

        setupBackButton()
        applyWindowInsets()
        askForNotificationsOnce()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::render)
            }
        }
    }

    override fun onRestart() {
        super.onRestart()
        viewModel.refresh()
    }

    private fun render(state: ProviderJobsUiState) {
        when (state) {
            ProviderJobsUiState.Loading -> {
                scroll.visibility = View.GONE
                empty.hide()
                loadState.showLoading(R.string.provider_jobs_loading)
            }
            is ProviderJobsUiState.Failed -> {
                scroll.visibility = View.GONE
                empty.hide()
                loadState.showError(state.error)
            }
            is ProviderJobsUiState.Loaded -> {
                loadState.hide()
                val hasJobs = state.jobs.isNotEmpty()
                if (hasJobs) empty.hide() else empty.show()
                scroll.visibility = if (hasJobs) View.VISIBLE else View.GONE
                populate(state)
            }
        }
    }

    private fun populate(state: ProviderJobsUiState.Loaded) {
        val active = state.active
        val completed = state.completed

        // Headings only earn their place when both sections have something in them.
        val showHeadings = active.isNotEmpty() && completed.isNotEmpty()
        activeHeading.visibility = if (showHeadings) View.VISIBLE else View.GONE
        completedHeading.visibility = if (completed.isNotEmpty()) View.VISIBLE else View.GONE

        fill(list, active, state.actions)
        fill(completedList, completed, state.actions)
    }

    private fun fill(container: LinearLayout, jobs: List<ProviderJob>, actions: Map<String, JobActionState>) {
        container.removeAllViews()
        jobs.forEach { job ->
            val card = layoutInflater.inflate(R.layout.item_provider_job, container, false)
            card.findViewById<TextView>(R.id.tvJobCategory).text = card.context.categoryLabel(job.categoryId, job.categoryName)
            card.findViewById<TextView>(R.id.badgeJobStatus).showRequestStatus(job.progress)
            card.findViewById<TextView>(R.id.tvJobMeta).text = metaLine(job)
            card.findViewById<TextView>(R.id.tvJobDescription).showIfNotBlank(job.description)
            card.findViewById<TextView>(R.id.tvJobDeal).showIfNotBlank(dealLine(job))
            card.findViewById<TextView>(R.id.tvJobDetails).showIfNotBlank(detailsText(job))
            bindAction(card, job, actions[job.id])
            container.addView(card)
        }
    }

    private fun bindAction(card: View, job: ProviderJob, action: JobActionState?) {
        val button = card.findViewById<MaterialButton>(R.id.btnJobAction)
        val error = card.findViewById<TextView>(R.id.tvJobActionError)
        error.visibility = View.GONE

        // A completed job's only remaining action is rating the customer, which is
        // what releases the other side's rating under the double-blind rule.
        if (job.status == RequestStatus.COMPLETED) {
            button.setText(R.string.provider_job_action_rate)
            button.isEnabled = true
            button.setOnClickListener {
                Log.d(tag, "Rate customer tapped for job ${job.id}")
                startActivity(
                    RateJobActivity.createIntent(
                        this,
                        requestId = job.id,
                        counterpartyName = job.customerFirstName
                            ?: getString(R.string.provider_job_rate_fallback_name)
                    )
                )
            }
            return
        }

        button.setText(
            when (job.status) {
                RequestStatus.CONFIRMED -> R.string.provider_job_action_en_route
                RequestStatus.EN_ROUTE -> R.string.provider_job_action_complete
                else -> R.string.provider_job_action_waiting
            }
        )
        val actionable = job.status == RequestStatus.CONFIRMED || job.status == RequestStatus.EN_ROUTE
        button.isEnabled = actionable

        when (action) {
            null -> Unit
            JobActionState.Working -> {
                button.isEnabled = false
                button.setText(R.string.provider_job_action_working)
            }
            is JobActionState.Rejected -> {
                if (action.message.isNullOrBlank()) error.setText(R.string.provider_job_rejected)
                else error.text = action.message
                error.visibility = View.VISIBLE
            }
            is JobActionState.Failed -> {
                error.setText(action.error.messageRes())
                error.visibility = View.VISIBLE
            }
        }

        button.setOnClickListener {
            Log.d(tag, "Job action tapped: ${job.categoryName} (${job.id}), status=${job.status}")
            viewModel.advance(job)
        }
    }

    private fun TextView.showIfNotBlank(value: String) {
        text = value
        visibility = if (value.isBlank()) View.GONE else View.VISIBLE
    }

    private fun dealLine(job: ProviderJob): String {
        val price = job.amount?.let {
            getString(R.string.quote_price, NumberFormat.getIntegerInstance().format(it))
        }
        val arrival = job.arrivalWindow?.let { getString(it.labelRes) }
        return when {
            price != null && arrival != null -> getString(R.string.requests_meta, price, arrival)
            else -> price ?: arrival.orEmpty()
        }
    }

    private fun detailsText(job: ProviderJob): String {
        val lines = buildList {
            job.customerFirstName?.let { add(getString(R.string.provider_job_customer, it)) }
            if (job.detailsDisclosed) {
                job.preciseAddress?.let { add(getString(R.string.provider_job_address, it)) }
                job.accessNotes?.let { add(getString(R.string.provider_job_access_notes, it)) }
                job.customerPhone?.let { add(getString(R.string.provider_job_phone, it)) }
            } else {
                add(getString(R.string.provider_job_details_locked))
            }
        }
        return lines.joinToString(System.lineSeparator())
    }

    private fun metaLine(job: ProviderJob): String {
        val callout = job.confirmedCalloutTime?.formatDateTime(this)
        val suburb = job.suburb.takeIf { it.isNotBlank() }
        return when {
            suburb != null && callout != null -> getString(R.string.requests_meta, suburb, callout)
            else -> suburb ?: callout.orEmpty()
        }
    }

    private fun applyWindowInsets() {
        val header = findViewById<View>(R.id.providerJobsHeader)
        val headerTop = header.paddingTop
        val scrollBottom = scroll.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.providerJobsRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            header.updatePadding(top = headerTop + bars.top)
            scroll.updatePadding(bottom = scrollBottom + bars.bottom)
            insets
        }
    }

    companion object {
        fun createIntent(context: Context): Intent = Intent(context, ProviderJobsActivity::class.java)
    }
}
