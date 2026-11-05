package com.quickify.app.ui.request

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.quickify.app.R
import com.quickify.app.network.dto.IntakeAnswerDto
import com.quickify.app.network.dto.IntakeQuestionDto
import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.ui.category.displayName
import com.quickify.app.ui.category.getCategoryExtra
import com.quickify.app.ui.category.intakeOptionLabel
import com.quickify.app.ui.category.intakeQuestionLabel
import com.quickify.app.ui.category.label
import com.quickify.app.ui.common.applySelectedStyle
import com.quickify.app.ui.location.ConfirmLocationActivity
import com.quickify.app.ui.common.setupBackButton

class RequestIntakeActivity : AppCompatActivity() {

    private val tag = "RequestIntakeActivity"

    private data class UrgencyOption(
        val urgency: Urgency,
        @StringRes val titleRes: Int,
        @StringRes val descRes: Int,
        @StringRes val badgeRes: Int? = null
    )

    private val urgencyOptions = listOf(
        UrgencyOption(
            Urgency.EMERGENCY, R.string.urgency_emergency, R.string.urgency_emergency_desc,
            R.string.urgency_emergency_badge
        ),
        UrgencyOption(Urgency.SAME_DAY, R.string.urgency_same_day, R.string.urgency_same_day_desc),
        UrgencyOption(Urgency.FLEXIBLE, R.string.urgency_flexible, R.string.urgency_flexible_desc)
    )

    private var selectedUrgency: Urgency? = null

    // TODO: track the chosen photos once the picker exists; for now no photo can be added.
    private var photoCount = 0

    private val urgencyCards = mutableMapOf<Urgency, MaterialCardView>()

    private val renderedQuestions = mutableListOf<IntakeQuestionDto>()
    private val answers = LinkedHashMap<String, String>()
    private lateinit var btnContinue: MaterialButton
    private lateinit var etDescription: TextInputEditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_request_intake)
        setupBackButton()
        Log.d(tag, "onCreate")

        val category = intent.getCategoryExtra(EXTRA_CATEGORY)
        if (category == null) {
            Log.e(tag, "Opened without a valid category, finishing")
            finish()
            return
        }
        findViewById<TextView>(R.id.tvIntakeCategory).text = category.label(this)

        selectedUrgency = savedInstanceState?.getString(STATE_URGENCY)?.let { Urgency.valueOf(it) }
        val restoredAnswers = savedInstanceState?.getBundle(STATE_ANSWERS)
            ?.let { saved -> saved.keySet().associateWith { saved.getString(it).orEmpty() } }
            .orEmpty()

        applyWindowInsets()
        populatePhotoSlots()
        populateUrgencyCards()

        btnContinue = findViewById(R.id.btnIntakeContinue)
        etDescription = findViewById(R.id.etDescription)
        findViewById<TextInputLayout>(R.id.layoutDescription).helperText =
            getString(R.string.intake_description_helper, MIN_DESCRIPTION_LENGTH)
        // Prefill from the home screen problem box. Only on a fresh launch: after rotation the
        // view restores what the user has since edited, and we must not overwrite it.
        // Set before the text watcher is attached so it does not fire early.
        if (savedInstanceState == null) {
            intent.getStringExtra(EXTRA_PROBLEM)?.trim()?.takeIf { it.isNotEmpty() }?.let {
                etDescription.setText(it)
                etDescription.setSelection(etDescription.length())
            }
        }
        etDescription.doAfterTextChanged { updateContinueEnabled() }
        populateQuestions(category.intakeQuestions.orEmpty(), restoredAnswers)
        updateContinueEnabled()
        btnContinue.setOnClickListener {
            val urgency = selectedUrgency ?: return@setOnClickListener
            if (!isValidDescription(etDescription.text)) return@setOnClickListener
            val description = etDescription.text?.toString()?.trim().orEmpty()
            val intakeAnswers = buildIntakeAnswers()
            Log.d(
                tag,
                "Continue tapped: category=${category.displayName}, " +
                    "description=\"$description\", photos=$photoCount, urgency=$urgency, " +
                    "intakeAnswers=$intakeAnswers"
            )
            startActivity(
                ConfirmLocationActivity.createIntent(this, category, description, photoCount, urgency, intakeAnswers)
            )
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        selectedUrgency?.let { outState.putString(STATE_URGENCY, it.name) }
        outState.putBundle(STATE_ANSWERS, Bundle().apply { answers.forEach { (key, value) -> putString(key, value) } })
    }

    private fun applyWindowInsets() {
        val header = findViewById<View>(R.id.intakeHeader)
        val footer = findViewById<View>(R.id.intakeFooter)
        val headerTop = header.paddingTop
        val footerBottom = footer.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.intakeRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            header.updatePadding(top = headerTop + bars.top)
            footer.updatePadding(bottom = footerBottom + maxOf(bars.bottom, ime.bottom))
            insets
        }
    }

    private fun populatePhotoSlots() {
        val container = findViewById<LinearLayout>(R.id.photoSlots)
        repeat(MAX_PHOTOS) { index ->
            val slot = layoutInflater.inflate(R.layout.item_photo_slot, container, false)
            slot.setOnClickListener {
                Log.d(tag, "Photo slot ${index + 1} tapped (picker not implemented yet)")
                // TODO: launch the image picker / camera and show the chosen photo in this slot.
            }
            container.addView(slot)
        }
    }

    private fun populateUrgencyCards() {
        val container = findViewById<LinearLayout>(R.id.urgencyOptions)
        urgencyOptions.forEach { option ->
            val card = layoutInflater.inflate(R.layout.item_urgency_card, container, false) as MaterialCardView
            card.findViewById<TextView>(R.id.tvUrgencyTitle).setText(option.titleRes)
            card.findViewById<TextView>(R.id.tvUrgencyDesc).setText(option.descRes)
            option.badgeRes?.let {
                card.findViewById<TextView>(R.id.badgeUrgency).apply {
                    setText(it)
                    visibility = View.VISIBLE
                }
            }
            card.applySelectedStyle(option.urgency == selectedUrgency)
            card.setOnClickListener { selectUrgency(option.urgency) }
            urgencyCards[option.urgency] = card
            container.addView(card)
        }
    }

    private fun selectUrgency(urgency: Urgency) {
        selectedUrgency = urgency
        urgencyCards.forEach { (option, card) -> card.applySelectedStyle(option == urgency) }
        updateContinueEnabled()
    }

    private fun updateContinueEnabled() {
        val requiredAnswered = renderedQuestions
            .filter { it.required }
            .all { !answers[it.key.orEmpty()].isNullOrBlank() }
        btnContinue.isEnabled =
            selectedUrgency != null && requiredAnswered && isValidDescription(etDescription.text)
    }

    private fun populateQuestions(questions: List<IntakeQuestionDto>, restored: Map<String, String>) {
        val container = findViewById<LinearLayout>(R.id.intakeQuestionsContainer)
        questions.forEach { question ->
            val key = question.key
            val apiLabel = question.label
            if (key.isNullOrBlank() || apiLabel.isNullOrBlank()) return@forEach
            val label = intakeQuestionLabel(key, apiLabel)

            val view = when (question.type) {
                TYPE_YES_NO -> createYesNoQuestion(container, key, restored[key])
                TYPE_SELECT -> question.options?.takeIf { it.isNotEmpty() }
                    ?.let { createSelectQuestion(container, key, it, restored[key]) }
                TYPE_TEXT -> createTextQuestion(container, key, restored[key])
                else -> null
            }
            if (view == null) {
                Log.w(tag, "Skipping intake question \"$key\" (unsupported type \"${question.type}\")")
                return@forEach
            }
            view.findViewById<TextView>(R.id.tvQuestionLabel).text =
                if (question.required) label else getString(R.string.question_label_optional, label)
            container.addView(view)
            renderedQuestions.add(question)
        }
        findViewById<View>(R.id.intakeQuestionsSection).visibility =
            if (renderedQuestions.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun createYesNoQuestion(parent: ViewGroup, key: String, restored: String?): View {
        val view = layoutInflater.inflate(R.layout.item_question_yesno, parent, false)
        val toggle = view.findViewById<MaterialButtonToggleGroup>(R.id.toggleYesNo)
        restored?.takeIf { it == ANSWER_YES || it == ANSWER_NO }?.let {
            answers[key] = it
            toggle.check(if (it == ANSWER_YES) R.id.btnYes else R.id.btnNo)
        }
        toggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                answers[key] = if (checkedId == R.id.btnYes) ANSWER_YES else ANSWER_NO
                updateContinueEnabled()
            }
        }
        return view
    }

    private fun createSelectQuestion(parent: ViewGroup, key: String, options: List<String>, restored: String?): View {
        val view = layoutInflater.inflate(R.layout.item_question_select, parent, false)
        val dropdown = view.findViewById<MaterialAutoCompleteTextView>(R.id.dropdownAnswer)
        val optionLabels = options.map { intakeOptionLabel(it) }
        dropdown.setAdapter(ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, optionLabels))
        restored?.takeIf { it in options }?.let {
            answers[key] = it
            dropdown.setText(intakeOptionLabel(it), false)
        }
        dropdown.setOnItemClickListener { _, _, position, _ ->
            answers[key] = options[position]
            updateContinueEnabled()
        }
        return view
    }

    private fun createTextQuestion(parent: ViewGroup, key: String, restored: String?): View {
        val view = layoutInflater.inflate(R.layout.item_question_text, parent, false)
        val field = view.findViewById<TextInputEditText>(R.id.etAnswer)
        restored?.let {
            field.setText(it)
            if (it.isNotBlank()) answers[key] = it
        }
        field.doAfterTextChanged { text ->
            val value = text?.toString().orEmpty().trim()
            if (value.isEmpty()) answers.remove(key) else answers[key] = value
            updateContinueEnabled()
        }
        return view
    }

    private fun buildIntakeAnswers(): List<IntakeAnswerDto> = renderedQuestions.mapNotNull { question ->
        val key = question.key ?: return@mapNotNull null
        answers[key]?.takeIf { it.isNotBlank() }?.let { IntakeAnswerDto(questionKey = key, answerValue = it) }
    }

    companion object {
        private const val EXTRA_CATEGORY = "extra_category"
        private const val STATE_URGENCY = "state_selected_urgency"
        private const val STATE_ANSWERS = "state_intake_answers"
        private const val TYPE_YES_NO = "yesno"
        private const val TYPE_SELECT = "select"
        private const val TYPE_TEXT = "text"
        private const val ANSWER_YES = "yes"
        private const val ANSWER_NO = "no"
        private const val MAX_PHOTOS = 3

        private const val EXTRA_PROBLEM = "extra_problem"

        fun createIntent(context: Context, category: CategoryDto, problem: String? = null): Intent =
            Intent(context, RequestIntakeActivity::class.java).apply {
                putExtra(EXTRA_CATEGORY, category)
                problem?.let { putExtra(EXTRA_PROBLEM, it) }
            }
    }
}
