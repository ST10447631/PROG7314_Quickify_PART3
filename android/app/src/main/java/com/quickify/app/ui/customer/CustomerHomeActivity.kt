package com.quickify.app.ui.customer

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.TextInputEditText
import com.quickify.app.R
import com.quickify.app.auth.AuthRepository
import com.quickify.app.data.CategoryRepository
import com.quickify.app.data.LoadError
import com.quickify.app.data.toLoadError
import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.ui.category.CategorySelectionActivity
import com.quickify.app.ui.category.categoryLabel
import com.quickify.app.ui.category.label
import com.quickify.app.ui.category.iconRes
import com.quickify.app.ui.common.LoadStateView
import com.quickify.app.ui.common.NavTab
import com.quickify.app.ui.common.setupBottomNav
import com.quickify.app.ui.notifications.NotificationsActivity
import com.quickify.app.ui.notifications.askForNotificationsOnce
import com.quickify.app.ui.requests.RequestDetailActivity
import com.quickify.app.ui.requests.RequestSummary
import com.quickify.app.ui.requests.formatDate
import com.quickify.app.ui.requests.showRequestStatus
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class CustomerHomeActivity : AppCompatActivity() {

    private val tag = "CustomerHomeActivity"

    @Inject
    lateinit var authRepository: AuthRepository

    @Inject
    lateinit var categoryRepository: CategoryRepository

    private val viewModel: CustomerHomeViewModel by viewModels()

    private lateinit var categoriesLoadState: LoadStateView
    private lateinit var activeLoadState: LoadStateView
    private lateinit var activeRequestContainer: LinearLayout
    private lateinit var cardActiveRequest: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_customer_home)
        Log.d(tag, "onCreate — Customer home reached")

        applyWindowInsets()
        setupBottomNav(NavTab.HOME)
        showGreeting()
        askForNotificationsOnce()

        categoriesLoadState = LoadStateView(findViewById(R.id.categoriesLoadState)) { loadCategories() }
        loadCategories()

        activeRequestContainer = findViewById(R.id.activeRequestContainer)
        cardActiveRequest = findViewById(R.id.cardActiveRequest)
        activeLoadState = LoadStateView(findViewById(R.id.activeLoadState)) { viewModel.load() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.activeRequest.collect(::renderActiveRequest)
            }
        }

        wireNewRequestEntryPoints()
        findViewById<View>(R.id.btnNotifications).setOnClickListener {
            startActivity(Intent(this, NotificationsActivity::class.java))
        }

        // The problem text is submitted by the existing intake -> confirm-location flow, which
        // validates it. Photos are picked on the intake screen's photo slots, not here.
    }

    override fun onRestart() {
        super.onRestart()
        viewModel.refresh()
    }

    private fun renderActiveRequest(state: ActiveRequestState) {
        when (state) {
            ActiveRequestState.Loading -> {
                activeRequestContainer.visibility = View.GONE
                cardActiveRequest.visibility = View.GONE
                activeLoadState.showLoading(R.string.requests_loading)
            }
            is ActiveRequestState.Failed -> {
                activeRequestContainer.visibility = View.GONE
                cardActiveRequest.visibility = View.GONE
                activeLoadState.showError(state.error)
            }
            ActiveRequestState.None -> {
                activeLoadState.hide()
                activeRequestContainer.visibility = View.GONE
                activeRequestContainer.removeAllViews()
                cardActiveRequest.visibility = View.VISIBLE
            }
            is ActiveRequestState.Active -> {
                activeLoadState.hide()
                cardActiveRequest.visibility = View.GONE
                bindActiveRequest(state.request)
                activeRequestContainer.visibility = View.VISIBLE
            }
        }
    }

    private fun bindActiveRequest(request: RequestSummary) {
        activeRequestContainer.removeAllViews()
        val card = layoutInflater.inflate(R.layout.item_request, activeRequestContainer, false)
        card.findViewById<TextView>(R.id.tvRequestCategory).text = card.context.categoryLabel(request.categoryId, request.categoryName)
        card.findViewById<TextView>(R.id.badgeRequestStatus).showRequestStatus(request.progress)
        card.findViewById<TextView>(R.id.tvRequestDescription).apply {
            text = request.description
            visibility = if (request.description.isBlank()) View.GONE else View.VISIBLE
        }
        card.findViewById<TextView>(R.id.tvRequestMeta).text = metaLine(request)
        card.setOnClickListener {
            Log.d(tag, "Active request tapped: ${request.categoryName} (${request.id})")
            startActivity(RequestDetailActivity.createIntent(this, request.id))
        }
        activeRequestContainer.addView(card)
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
        val header = findViewById<View>(R.id.homeHeader)
        val headerTop = header.paddingTop

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.homeRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            header.updatePadding(top = headerTop + bars.top)
            insets
        }
    }

    private fun showGreeting() {
        val firstName = authRepository.currentUser?.displayName
            ?.trim()
            ?.substringBefore(' ')
            ?.takeIf { it.isNotEmpty() }
        if (firstName != null) {
            findViewById<TextView>(R.id.tvGreeting).text =
                getString(R.string.home_greeting_named, firstName)
        }
    }

    private fun loadCategories() {
        val chipRow = findViewById<View>(R.id.scrollCategories)
        chipRow.visibility = View.GONE
        categoriesLoadState.showLoading(R.string.categories_loading)
        lifecycleScope.launch {
            categoryRepository.getCategories()
                .onSuccess { categories ->
                    if (categories.isEmpty()) {
                        categoriesLoadState.showError(LoadError.SERVER)
                    } else {
                        populateCategoryChips(categories)
                        chipRow.visibility = View.VISIBLE
                        categoriesLoadState.hide()
                    }
                }
                .onFailure {
                    Log.w(tag, "Categories could not be loaded", it)
                    categoriesLoadState.showError(it.toLoadError())
                }
        }
    }

    private fun populateCategoryChips(categories: List<CategoryDto>) {
        val group = findViewById<ChipGroup>(R.id.chipGroupCategories)
        group.removeAllViews()
        categories.forEach { category ->
            val chip = layoutInflater.inflate(R.layout.item_category_chip, group, false) as Chip
            chip.text = category.label(chip.context)
            category.iconRes?.let {
                chip.chipIcon = ContextCompat.getDrawable(this, it)
                chip.isChipIconVisible = true
            }
            chip.setOnClickListener { openCategorySelection(category) }
            group.addView(chip)
        }
    }

    private fun wireNewRequestEntryPoints() {
        // The box is now a real input (it used to be non-focusable and just opened the category
        // screen, which threw the typed text away). Both buttons start the flow with that text.
        val openWithNothingSelected = View.OnClickListener { openCategorySelection(null) }
        findViewById<View>(R.id.btnAddPhoto).setOnClickListener(openWithNothingSelected)
        findViewById<View>(R.id.btnContinueRequest).setOnClickListener(openWithNothingSelected)
    }

    private fun openCategorySelection(preselected: CategoryDto?) {
        // Read the text here so the category chips carry it too. Blank becomes null, and the
        // intake screen still enforces the minimum length, so short text cannot be submitted.
        val problem = findViewById<TextInputEditText>(R.id.etProblem).text
            ?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        Log.d(tag, "Starting request flow, problem text length=${problem?.length ?: 0}")
        startActivity(CategorySelectionActivity.createIntent(this, preselected, problem))
    }
}
