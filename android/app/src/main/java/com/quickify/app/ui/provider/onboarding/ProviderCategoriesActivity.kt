package com.quickify.app.ui.provider.onboarding

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.quickify.app.R
import com.quickify.app.data.CategoryRepository
import com.quickify.app.data.LoadError
import com.quickify.app.data.toLoadError
import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.ui.category.label
import com.quickify.app.ui.category.iconRes
import com.quickify.app.ui.common.LoadStateView
import com.quickify.app.ui.common.applySelectedStyle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Provider onboarding step 2 of 3: pick every category the provider works in (multi-select).
 * Deliberately reuses the customer category screen's layout and card item so both stay visually
 * identical (and follow the final theming pass); only the copy and progress are overridden here.
 * Do not rename the ids in activity_category_selection.xml without updating this class.
 */
@AndroidEntryPoint
class ProviderCategoriesActivity : AppCompatActivity() {

    private val tag = "ProviderCategoriesActivity"

    @Inject
    lateinit var categoryRepository: CategoryRepository

    private var categories: List<CategoryDto> = emptyList()

    // A set, because a category is either chosen or not; linked keeps a stable order for the log/extras.
    private val selectedIds = linkedSetOf<String>()

    private lateinit var btnContinue: MaterialButton
    private lateinit var adapter: CategoryAdapter
    private lateinit var loadState: LoadStateView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_category_selection)
        Log.d(tag, "onCreate")

        // Override the customer copy: this is step 2 of 3 of PROVIDER onboarding (layout says 1 of 4).
        findViewById<TextView>(R.id.tvStepLabel).setText(R.string.provider_onb_step_categories)
        findViewById<TextView>(R.id.tvCategoryTitle).setText(R.string.provider_onb_categories_title)
        findViewById<LinearProgressIndicator>(R.id.progressSteps).apply {
            max = 3
            progress = 2
        }

        // Rotation: keep what the provider already ticked.
        savedInstanceState?.getStringArrayList(STATE_SELECTED)?.let { selectedIds.addAll(it) }

        applyWindowInsets()

        adapter = CategoryAdapter()
        findViewById<RecyclerView>(R.id.rvCategories).apply {
            layoutManager = GridLayoutManager(this@ProviderCategoriesActivity, 2)
            adapter = this@ProviderCategoriesActivity.adapter
        }

        btnContinue = findViewById(R.id.btnContinue)
        btnContinue.isEnabled = false
        btnContinue.setOnClickListener {
            if (selectedIds.isEmpty()) return@setOnClickListener
            Log.d(tag, "Continue tapped, ${selectedIds.size} categories selected: $selectedIds")
            startActivity(
                Intent(this, ProviderWorkAreaActivity::class.java)
                    .putExtras(intent)   // carry the business name / email / phone from step 1 forward
                    .putStringArrayListExtra(ProviderOnboardingExtras.CATEGORY_IDS, ArrayList(selectedIds))
            )
        }

        loadState = LoadStateView(findViewById(R.id.categoriesLoadState)) { loadCategories() }
        loadCategories()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(STATE_SELECTED, ArrayList(selectedIds))
    }

    private fun loadCategories() {
        loadState.showLoading(R.string.categories_loading)
        lifecycleScope.launch {
            categoryRepository.getCategories()
                .onSuccess { showCategories(it) }
                .onFailure {
                    Log.w(tag, "Categories could not be loaded", it)
                    loadState.showError(it.toLoadError())
                }
        }
    }

    private fun showCategories(loaded: List<CategoryDto>) {
        // id is nullable in the DTO; a category with no id can't be sent to the API, so drop it.
        categories = loaded.filter { it.id != null }.sortedBy { it.sortOrder }
        if (categories.isEmpty()) {
            loadState.showError(LoadError.SERVER)
            return
        }
        // Forget restored selections that no longer exist in the list.
        selectedIds.retainAll(categories.mapNotNull { it.id }.toSet())
        btnContinue.isEnabled = selectedIds.isNotEmpty()
        adapter.notifyDataSetChanged()
        loadState.hide()
    }

    /** Keeps the header below the status bar and the Continue button clear of the nav bar. */
    private fun applyWindowInsets() {
        val header = findViewById<View>(R.id.categoryHeader)
        val footer = findViewById<View>(R.id.categoryFooter)
        val headerTop = header.paddingTop
        val footerBottom = footer.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.categoryRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            header.updatePadding(top = headerTop + bars.top)
            footer.updatePadding(bottom = footerBottom + bars.bottom)
            insets
        }
    }

    /** Tapping toggles: add if absent, remove if already chosen. Continue needs at least one (API: min 1). */
    private fun onCategoryTapped(category: CategoryDto) {
        val id = category.id ?: return
        if (!selectedIds.add(id)) selectedIds.remove(id)
        btnContinue.isEnabled = selectedIds.isNotEmpty()
        adapter.notifyItemChanged(categories.indexOf(category))
    }

    private inner class CategoryAdapter : RecyclerView.Adapter<CategoryAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val card: MaterialCardView = view as MaterialCardView
            val icon: ImageView = view.findViewById(R.id.iconCategory)
            val name: TextView = view.findViewById(R.id.tvCategoryName)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
            ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_category_card, parent, false))

        override fun getItemCount() = categories.size

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val category = categories[position]
            val context = holder.card.context

            holder.name.text = category.label(holder.name.context)
            val iconRes = category.iconRes
            if (iconRes != null) {
                holder.icon.setImageDrawable(ContextCompat.getDrawable(context, iconRes))
                holder.icon.visibility = View.VISIBLE
            } else {
                holder.icon.visibility = View.GONE
            }

            holder.card.applySelectedStyle(category.id in selectedIds)
            holder.card.setOnClickListener { onCategoryTapped(category) }
        }
    }

    private companion object {
        const val STATE_SELECTED = "state_selected_provider_categories"
    }
}