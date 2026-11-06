package com.quickify.app.ui.provider.verification

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButton
import com.quickify.app.R
import com.quickify.app.data.DocumentFileValidator.Problem
import com.quickify.app.network.dto.VerificationDocumentDto
import com.quickify.app.network.dto.VerificationDocumentStatus
import com.quickify.app.network.dto.VerificationDocumentType
import com.quickify.app.ui.category.categoryLabel
import com.quickify.app.ui.common.LoadStateView
import com.quickify.app.ui.common.messageRes
import com.quickify.app.ui.common.setupBackButton
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/**
 * Provider document upload and review status (UD6). The file picker is the system
 * document picker, so no storage permission is needed. Every bad-input path ends in
 * an inline message, never a crash.
 */
@AndroidEntryPoint
class VerificationActivity : AppCompatActivity() {

    private val tag = "VerificationActivity"

    private val viewModel: VerificationViewModel by viewModels()

    private val docTypes = VerificationDocumentType.entries.toList()

    private lateinit var loadState: LoadStateView
    private lateinit var scroll: View
    private lateinit var spinnerType: Spinner
    private lateinit var spinnerCategory: Spinner
    private lateinit var categoryGroup: View
    private lateinit var btnPick: MaterialButton
    private lateinit var tvMessage: TextView
    private lateinit var tvNoDocuments: TextView
    private lateinit var documentList: LinearLayout

    // Categories currently loaded into the category spinner. Compared before re-setting the
    // adapter so a re-render does not reset what the user picked.
    private var shownCategories: List<CategoryOption> = emptyList()

    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) {
            Log.d(tag, "File picker cancelled")
        } else {
            onFilePicked(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_verification)
        Log.d(tag, "onCreate")

        scroll = findViewById(R.id.verificationScroll)
        spinnerType = findViewById(R.id.spinnerDocType)
        spinnerCategory = findViewById(R.id.spinnerCategory)
        categoryGroup = findViewById(R.id.categoryGroup)
        btnPick = findViewById(R.id.btnPickFile)
        tvMessage = findViewById(R.id.tvUploadMessage)
        tvNoDocuments = findViewById(R.id.tvNoDocuments)
        documentList = findViewById(R.id.documentList)
        loadState = LoadStateView(findViewById(R.id.verificationLoadState)) { viewModel.load() }

        spinnerType.adapter = spinnerAdapter(docTypes.map { typeLabel(it) })
        spinnerType.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                updateCategoryVisibility()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        btnPick.setOnClickListener { onChooseFileTapped() }

        setupBackButton()
        applyWindowInsets()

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

    // ---------- Picking ----------

    private fun selectedType(): VerificationDocumentType = docTypes[spinnerType.selectedItemPosition]

    private fun onChooseFileTapped() {
        // A trade certificate must say which trade it covers; stop here if there is none to pick.
        if (selectedType() == VerificationDocumentType.TradeCertification && shownCategories.isEmpty()) {
            showMessage(R.string.verification_no_category, error = true)
            return
        }
        Log.d(tag, "Choose file tapped, type=${selectedType().name}")
        pickFile.launch(arrayOf("application/pdf", "image/png", "image/jpeg"))
    }

    private fun onFilePicked(uri: Uri) {
        val type = selectedType()
        val categoryId = if (type == VerificationDocumentType.TradeCertification) {
            shownCategories.getOrNull(spinnerCategory.selectedItemPosition)?.id
        } else {
            null
        }
        Log.d(tag, "File picked, uploading as ${type.name}, category=$categoryId")
        viewModel.upload(uri, type, categoryId)
    }

    private fun updateCategoryVisibility() {
        val isTrade = selectedType() == VerificationDocumentType.TradeCertification
        categoryGroup.visibility = if (isTrade) View.VISIBLE else View.GONE
    }

    // ---------- Rendering ----------

    private fun render(state: VerificationUiState) {
        when (state) {
            VerificationUiState.Loading -> {
                scroll.visibility = View.GONE
                loadState.showLoading(R.string.verification_loading)
            }
            is VerificationUiState.Failed -> {
                scroll.visibility = View.GONE
                loadState.showError(state.error)
            }
            is VerificationUiState.Loaded -> {
                loadState.hide()
                scroll.visibility = View.VISIBLE
                bindCategories(state.categories)
                bindDocuments(state.documents)
                bindUpload(state.upload)
            }
        }
    }

    private fun bindCategories(categories: List<CategoryOption>) {
        if (categories == shownCategories) return
        shownCategories = categories
        spinnerCategory.adapter = spinnerAdapter(categories.map { categoryLabel(it.id, it.label) })
        updateCategoryVisibility()
    }

    private fun bindDocuments(documents: List<VerificationDocumentDto>) {
        documentList.removeAllViews()
        tvNoDocuments.visibility = if (documents.isEmpty()) View.VISIBLE else View.GONE

        documents.forEach { doc ->
            val row = layoutInflater.inflate(R.layout.item_verification_document, documentList, false)
            val type = VerificationDocumentType.fromApi(doc.type)
            val status = VerificationDocumentStatus.fromApi(doc.status)

            row.findViewById<TextView>(R.id.tvDocName).text = doc.fileName

            val typeText = type?.let { typeLabel(it) } ?: doc.type
            val category = doc.categoryId?.let { id ->
                categoryLabel(id, shownCategories.firstOrNull { it.id == id }?.label ?: id)
            }
            row.findViewById<TextView>(R.id.tvDocMeta).text =
                if (category != null) getString(R.string.verification_doc_meta, typeText, category) else typeText

            val statusView = row.findViewById<TextView>(R.id.tvDocStatus)
            val (labelRes, colorRes) = statusStyle(status)
            statusView.setText(labelRes)
            statusView.setTextColor(ContextCompat.getColor(this, colorRes))

            val notes = row.findViewById<TextView>(R.id.tvDocNotes)
            if (doc.reviewNotes.isNullOrBlank()) {
                notes.visibility = View.GONE
            } else {
                notes.text = getString(R.string.verification_review_note, doc.reviewNotes)
                notes.visibility = View.VISIBLE
            }
            documentList.addView(row)
        }
    }

    private fun bindUpload(upload: UploadState) {
        val uploading = upload == UploadState.Uploading
        btnPick.isEnabled = !uploading
        btnPick.setText(if (uploading) R.string.verification_uploading else R.string.verification_choose_file)

        when (upload) {
            UploadState.Idle, UploadState.Uploading -> tvMessage.visibility = View.GONE
            UploadState.Done -> showMessage(R.string.verification_upload_done, error = false)
            is UploadState.Invalid -> showMessage(problemRes(upload.problem), error = true)
            is UploadState.Rejected ->
                if (upload.message.isNullOrBlank()) {
                    showMessage(R.string.verification_rejected_generic, error = true)
                } else {
                    showMessage(upload.message, error = true)
                }
            is UploadState.Failed -> showMessage(upload.error.messageRes(), error = true)
        }
    }

    private fun showMessage(resId: Int, error: Boolean) = showMessage(getString(resId), error)

    private fun showMessage(text: String, error: Boolean) {
        tvMessage.text = text
        tvMessage.setTextColor(
            ContextCompat.getColor(this, if (error) R.color.verification_rejected else R.color.verification_approved)
        )
        tvMessage.visibility = View.VISIBLE
    }

    // ---------- Labels ----------

    private fun spinnerAdapter(labels: List<String>) =
        ArrayAdapter(this, android.R.layout.simple_spinner_item, labels).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }

    private fun typeLabel(type: VerificationDocumentType): String = getString(
        when (type) {
            VerificationDocumentType.IdentityDocument -> R.string.verification_type_identity
            VerificationDocumentType.ProofOfBusinessAddress -> R.string.verification_type_address
            VerificationDocumentType.TradeCertification -> R.string.verification_type_trade
            VerificationDocumentType.PublicLiabilityInsurance -> R.string.verification_type_insurance
        }
    )

    /** An unknown status string falls back to Pending styling rather than crashing. */
    private fun statusStyle(status: VerificationDocumentStatus?): Pair<Int, Int> = when (status) {
        VerificationDocumentStatus.Approved -> R.string.verification_status_approved to R.color.verification_approved
        VerificationDocumentStatus.Rejected -> R.string.verification_status_rejected to R.color.verification_rejected
        VerificationDocumentStatus.Expired -> R.string.verification_status_expired to R.color.verification_expired
        VerificationDocumentStatus.Pending, null -> R.string.verification_status_pending to R.color.verification_pending
    }

    private fun problemRes(problem: Problem): Int = when (problem) {
        Problem.Empty -> R.string.verification_problem_empty
        Problem.TooLarge -> R.string.verification_problem_too_large
        Problem.UnsupportedType -> R.string.verification_problem_type
        Problem.Unreadable -> R.string.verification_problem_unreadable
    }

    private fun applyWindowInsets() {
        val header = findViewById<View>(R.id.verificationHeader)
        val headerTop = header.paddingTop
        val scrollBottom = scroll.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.verificationRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            header.updatePadding(top = headerTop + bars.top)
            scroll.updatePadding(bottom = scrollBottom + bars.bottom)
            insets
        }
    }

    companion object {
        fun createIntent(context: Context): Intent = Intent(context, VerificationActivity::class.java)
    }
}