package com.quickify.app.ui.category

import android.content.Context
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
import com.quickify.app.R
import com.quickify.app.data.CategoryRepository
import com.quickify.app.data.LoadError
import com.quickify.app.data.toLoadError
import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.ui.common.LoadStateView
import com.quickify.app.ui.common.applySelectedStyle
import com.quickify.app.ui.request.RequestIntakeActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.quickify.app.ui.common.setupBackButton

@AndroidEntryPoint
class CategorySelectionActivity : AppCompatActivity() {

    private val tag = "CategorySelectionActivity"

    @Inject
    lateinit var categoryRepository: CategoryRepository

    private var categories: List<CategoryDto> = emptyList()
    private var selectedId: String? = null

    private lateinit var btnContinue: MaterialButton
    private lateinit var adapter: CategoryAdapter
    private lateinit var loadState: LoadStateView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_category_selection)
        setupBackButton()
        Log.d(tag, "onCreate")

        selectedId = savedInstanceState?.getString(STATE_SELECTED)
            ?: intent.getCategoryExtra(EXTRA_CATEGORY)?.id

        applyWindowInsets()

        adapter = CategoryAdapter()
        findViewById<RecyclerView>(R.id.rvCategories).apply {
            layoutManager = GridLayoutManager(this@CategorySelectionActivity, 2).apply {
                spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                    override fun getSpanSize(position: Int): Int =
                        if (categories.size % 2 == 1 && position == categories.lastIndex) 2 else 1
                }
            }
            adapter = this@CategorySelectionActivity.adapter
        }

        btnContinue = findViewById(R.id.btnContinue)
        btnContinue.isEnabled = false
        btnContinue.setOnClickListener {
            val selected = categories.firstOrNull { it.id == selectedId } ?: return@setOnClickListener
            Log.d(tag, "Continue tapped, selected category: ${selected.displayName} (${selected.id})")
            // Forward whatever the customer typed on the home screen so the intake box can prefill it
            startActivity(RequestIntakeActivity.createIntent(this, selected, intent.getStringExtra(EXTRA_PROBLEM)))
        }

        loadState = LoadStateView(findViewById(R.id.categoriesLoadState)) { loadCategories() }
        loadCategories()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        selectedId?.let { outState.putString(STATE_SELECTED, it) }
    }

    private fun loadCategories() {
        loadState.showLoading(R.string.categories_loading)
        lifecycleScope.launch {
            categoryRepository.getCategories()
                .onSuccess { loaded ->
                    if (loaded.isEmpty()) {
                        loadState.showMessage(R.string.home_categories_empty_title, R.string.home_categories_empty_message)
                    } else {
                        showCategories(loaded)
                    }
                }
                .onFailure { showLoadError(it.toLoadError()) }
        }
    }

    private fun showCategories(loaded: List<CategoryDto>) {
        categories = loaded
        if (categories.none { it.id == selectedId }) selectedId = null
        btnContinue.isEnabled = selectedId != null
        adapter.notifyDataSetChanged()
        loadState.hide()
    }

    private fun showLoadError(error: LoadError) {
        Log.w(tag, "Categories could not be loaded: $error")
        loadState.showError(error)
    }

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

    private fun onCategoryTapped(category: CategoryDto) {
        val previous = selectedId
        selectedId = category.id
        btnContinue.isEnabled = true
        if (previous != null) {
            categories.indexOfFirst { it.id == previous }
                .takeIf { it >= 0 }
                ?.let(adapter::notifyItemChanged)
        }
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
            val selected = category.id == selectedId
            val context = holder.card.context

            holder.name.text = category.label(holder.name.context)
            val iconRes = category.iconRes
            if (iconRes != null) {
                holder.icon.setImageDrawable(ContextCompat.getDrawable(context, iconRes))
                holder.icon.visibility = View.VISIBLE
            } else {
                holder.icon.setImageDrawable(null)
                holder.icon.visibility = View.INVISIBLE
            }

            holder.card.applySelectedStyle(selected)
            holder.card.setOnClickListener { onCategoryTapped(category) }
        }
    }

    companion object {
        private const val EXTRA_CATEGORY = "extra_category"
        private const val STATE_SELECTED = "state_selected_category"
        private const val EXTRA_PROBLEM = "extra_problem"

        // problem is optional so the existing callers (home chips) still compile unchanged
        fun createIntent(context: Context, preselected: CategoryDto? = null, problem: String? = null): Intent =
            Intent(context, CategorySelectionActivity::class.java).apply {
                preselected?.let { putExtra(EXTRA_CATEGORY, it) }
                problem?.let { putExtra(EXTRA_PROBLEM, it) }
            }
    }
}
