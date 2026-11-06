package com.quickify.app.ui.provider

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.quickify.app.ui.provider.verification.VerificationActivity
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.quickify.app.R
import com.quickify.app.network.dto.FeedItemResponse
import com.quickify.app.ui.category.categoryLabel
import com.quickify.app.ui.notifications.NotificationsActivity
import com.quickify.app.ui.notifications.askForNotificationsOnce
import com.quickify.app.ui.provider.jobs.ProviderJobsActivity
import com.quickify.app.auth.AuthRepository
import com.quickify.app.ui.quote.SendQuoteActivity
import javax.inject.Inject
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch


/**
 * Provider home: nearby open jobs (GET /api/v1/provider/feed), emergencies first.
 * Tapping a job opens Send Quote (UD2). The feed reloads on return so a sent
 * quote shows as "You quoted".
 */
@AndroidEntryPoint
class ProviderFeedActivity : AppCompatActivity() {

    private val tag = "ProviderFeedActivity"

    @Inject
    lateinit var authRepository: AuthRepository
    private val viewModel: ProviderFeedViewModel by viewModels()
    private val adapter = FeedAdapter(::onJobClicked)

    private lateinit var tvEmpty: TextView
    private lateinit var progress: ProgressBar
    private lateinit var cardVerifyBanner: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_provider_feed)
        Log.d(tag, "onCreate")

        tvEmpty = findViewById(R.id.tvFeedEmpty)
        progress = findViewById(R.id.feedProgress)

        cardVerifyBanner = findViewById(R.id.cardVerifyBanner)

        findViewById<RecyclerView>(R.id.rvFeed).apply {
            layoutManager = LinearLayoutManager(this@ProviderFeedActivity)
            adapter = this@ProviderFeedActivity.adapter
        }

        findViewById<MaterialButton>(R.id.btnRefreshFeed).setOnClickListener {
            Log.d(tag, "Refresh tapped")
            viewModel.load()
        }

        findViewById<MaterialButton>(R.id.btnMyJobs).setOnClickListener { startActivity(ProviderJobsActivity.createIntent(this)) }
        findViewById<View>(R.id.btnNotifications).setOnClickListener {
            startActivity(Intent(this, NotificationsActivity::class.java))
        }

        findViewById<MaterialButton>(R.id.btnGetVerified).setOnClickListener {
            startActivity(VerificationActivity.createIntent(this))
        }

        applyWindowInsets()
        setupProviderBottomNav(authRepository)
        askForNotificationsOnce()
        observeViewModel()
        observeVerificationBanner()
    }

    /** Reload every time the screen is shown, e.g. after sending a quote. */
    override fun onResume() {
        super.onResume()
        viewModel.load()
    }

    private fun applyWindowInsets() {
        val header = findViewById<View>(R.id.feedHeader)
        val headerTop = header.paddingTop


        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.feedRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            header.updatePadding(top = headerTop + bars.top)
            insets
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    progress.visibility = if (state is FeedUiState.Loading) View.VISIBLE else View.GONE

                    when (state) {
                        is FeedUiState.Loading -> tvEmpty.visibility = View.GONE
                        is FeedUiState.Loaded -> {
                            tvEmpty.visibility = View.GONE
                            adapter.submitList(state.jobs)
                            Log.d(tag, "Showing ${state.jobs.size} nearby jobs")
                        }
                        is FeedUiState.Empty -> showMessage(state.messageRes)
                        is FeedUiState.Error -> showMessage(state.messageRes)
                    }
                }
            }
        }
    }

    // Own collector: the feed collector above suspends forever, so this can't share its block.
    private fun observeVerificationBanner() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.needsVerification.collect { needs ->
                    cardVerifyBanner.visibility = if (needs) View.VISIBLE else View.GONE
                }
            }
        }
    }

    private fun showMessage(@StringRes messageRes: Int) {
        adapter.submitList(emptyList())
        tvEmpty.setText(messageRes)
        tvEmpty.visibility = View.VISIBLE
    }

    private fun onJobClicked(job: FeedItemResponse) {
        when {
            job.myQuoteStatus == "Pending" ->
                Toast.makeText(this, R.string.feed_already_quoted, Toast.LENGTH_SHORT).show()
            job.quoteSlotsFull ->
                Toast.makeText(this, R.string.feed_slots_full, Toast.LENGTH_SHORT).show()
            else -> {
                Log.d(tag, "Opening Send Quote for request ${job.requestId}")
                startActivity(
                    SendQuoteActivity.intent(
                        this,
                        requestId = job.requestId,
                        categoryName = categoryLabel(job.categoryId, job.categoryName),
                        suburb = job.suburb,
                        distanceKm = job.distanceKm,
                        slotsUsed = job.activeQuoteCount
                    )
                )
            }
        }
    }
}
