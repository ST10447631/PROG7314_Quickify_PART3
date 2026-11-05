package com.quickify.app.ui.requests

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
import com.quickify.app.R
import com.quickify.app.ui.category.CategorySelectionActivity
import com.quickify.app.ui.category.categoryLabel
import com.quickify.app.ui.common.EmptyStateView
import com.quickify.app.ui.common.LoadStateView
import com.quickify.app.ui.common.NavTab
import com.quickify.app.ui.common.setupBottomNav
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class RequestsActivity : AppCompatActivity() {

    private val tag = "RequestsActivity"

    private val viewModel: RequestsViewModel by viewModels()

    private lateinit var loadState: LoadStateView
    private lateinit var scroll: View
    private lateinit var empty: EmptyStateView
    private lateinit var list: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_requests)
        Log.d(tag, "onCreate")

        scroll = findViewById(R.id.requestsScroll)
        empty = EmptyStateView(findViewById(R.id.requestsEmpty)).apply {
            bind(
                iconRes = R.drawable.ic_list,
                titleRes = R.string.requests_empty_title,
                messageRes = R.string.requests_empty_message,
                actionLabelRes = R.string.requests_empty_action
            ) { startActivity(CategorySelectionActivity.createIntent(this@RequestsActivity)) }
        }
        list = findViewById(R.id.requestList)
        loadState = LoadStateView(findViewById(R.id.requestsLoadState)) { viewModel.load() }

        applyWindowInsets()
        setupBottomNav(NavTab.REQUESTS)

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

    private fun render(state: RequestsUiState) {
        when (state) {
            RequestsUiState.Loading -> {
                scroll.visibility = View.GONE
                empty.hide()
                loadState.showLoading(R.string.requests_loading)
            }
            is RequestsUiState.Failed -> {
                scroll.visibility = View.GONE
                empty.hide()
                loadState.showError(state.error)
            }
            is RequestsUiState.Loaded -> {
                loadState.hide()
                val hasRequests = state.requests.isNotEmpty()
                if (hasRequests) empty.hide() else empty.show()
                scroll.visibility = if (hasRequests) View.VISIBLE else View.GONE
                populate(state.requests)
            }
        }
    }

    private fun populate(requests: List<RequestSummary>) {
        list.removeAllViews()
        requests.forEach { request ->
            val card = layoutInflater.inflate(R.layout.item_request, list, false)
            card.findViewById<TextView>(R.id.tvRequestCategory).text = card.context.categoryLabel(request.categoryId, request.categoryName)
            card.findViewById<TextView>(R.id.badgeRequestStatus).showRequestStatus(request.progress)
            card.findViewById<TextView>(R.id.tvRequestDescription).apply {
                text = request.description
                visibility = if (request.description.isBlank()) View.GONE else View.VISIBLE
            }
            card.findViewById<TextView>(R.id.tvRequestMeta).text = metaLine(request)
            card.setOnClickListener {
                Log.d(tag, "Request tapped: ${request.categoryName} (${request.id})")
                startActivity(RequestDetailActivity.createIntent(this, request.id))
            }
            list.addView(card)
        }
    }

    private fun metaLine(request: RequestSummary): String {
        val urgency = request.urgency?.let { getString(it.labelRes) }
        val date = request.createdAt?.formatDate(this)
        return when {
            urgency != null && date != null -> getString(R.string.requests_meta, urgency, date)
            else -> urgency ?: date.orEmpty()
        }
    }

    private fun applyWindowInsets() {
        val header = findViewById<View>(R.id.requestsHeader)
        val headerTop = header.paddingTop

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.requestsRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            header.updatePadding(top = headerTop + bars.top)
            insets
        }
    }
}
