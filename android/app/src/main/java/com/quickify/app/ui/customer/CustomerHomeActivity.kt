package com.quickify.app.ui.customer

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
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
import com.quickify.app.ui.category.displayName
import com.quickify.app.ui.category.iconRes
import com.quickify.app.ui.common.LoadStateView
import com.quickify.app.ui.common.NavTab
import com.quickify.app.ui.common.setupBottomNav
import com.quickify.app.ui.notifications.NotificationsActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Customer home dashboard: describe a problem, jump into a category, see the active request.
 * The category shortcuts load from the API through [CategoryRepository] (with loading and error
 * states). The active-request card is still a placeholder until GET /requests is available.
 */
@AndroidEntryPoint
class CustomerHomeActivity : AppCompatActivity() {

    private val tag = "CustomerHomeActivity"

    @Inject
    lateinit var authRepository: AuthRepository

    @Inject
    lateinit var categoryRepository: CategoryRepository

    private lateinit var categoriesLoadState: LoadStateView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_customer_home)
        Log.d(tag, "onCreate — Customer home reached")

        applyWindowInsets()
        setupBottomNav(NavTab.HOME)
        showGreeting()
        categoriesLoadState = LoadStateView(findViewById(R.id.categoriesLoadState)) { loadCategories() }
        loadCategories()
        wireNewRequestEntryPoints()
        findViewById<View>(R.id.btnNotifications).setOnClickListener {
            startActivity(Intent(this, NotificationsActivity::class.java))
        }

        // TODO: wire the "Add photo" button (R.id.btnAddPhoto) to an image picker once request
        //  submission exists (for now it only opens the category selection screen).
        // TODO: submit the problem description (R.id.etProblem) plus category / photo to the
        //  backend once the request endpoint exists (POST /requests), with loading and error states.
        // TODO: replace the "No active requests" empty state (R.id.cardActiveRequest) with the
        //  customer's live request status once GET /requests is available.
    }

    /** Keeps the header below the status bar; the bottom navigation looks after the nav bar itself. */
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

    /** Loads the categories from the shared repository; the chip row shows once they arrive. */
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
            chip.text = category.displayName
            category.iconRes?.let {
                chip.chipIcon = ContextCompat.getDrawable(this, it)
                chip.isChipIconVisible = true
            }
            chip.setOnClickListener { openCategorySelection(category) }
            group.addView(chip)
        }
    }

    /** The problem field and "Add photo" start a new request with no category chosen yet. */
    private fun wireNewRequestEntryPoints() {
        val openWithNothingSelected = View.OnClickListener { openCategorySelection(null) }
        // The field only launches the flow for now, so it must not take focus (or the first tap
        // would just focus it and the keyboard would open).
        findViewById<TextInputEditText>(R.id.etProblem).apply {
            isFocusable = false
            isFocusableInTouchMode = false
            isCursorVisible = false
            setOnClickListener(openWithNothingSelected)
        }
        findViewById<View>(R.id.layoutProblem).setOnClickListener(openWithNothingSelected)
        findViewById<View>(R.id.btnAddPhoto).setOnClickListener(openWithNothingSelected)
    }

    private fun openCategorySelection(preselected: CategoryDto?) {
        startActivity(CategorySelectionActivity.createIntent(this, preselected))
    }
}
