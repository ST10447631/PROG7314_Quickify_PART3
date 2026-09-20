package com.quickify.app.ui.request

import android.content.Intent
import com.quickify.app.network.dto.IntakeAnswerDto
import com.quickify.app.ui.common.getSerializableCompat

/** Puts the intake answers in an Intent extra (an ArrayList, which is Serializable). */
fun Intent.putIntakeAnswersExtra(name: String, answers: List<IntakeAnswerDto>): Intent =
    putExtra(name, ArrayList(answers))

/** Reads the intake answers passed with [putIntakeAnswersExtra]; empty when there are none. */
fun Intent.getIntakeAnswersExtra(name: String): List<IntakeAnswerDto> =
    getSerializableCompat<ArrayList<IntakeAnswerDto>>(name).orEmpty()
