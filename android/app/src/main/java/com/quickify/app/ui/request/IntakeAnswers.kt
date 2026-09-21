package com.quickify.app.ui.request

import android.content.Intent
import com.quickify.app.network.dto.IntakeAnswerDto
import com.quickify.app.ui.common.getSerializableCompat

fun Intent.putIntakeAnswersExtra(name: String, answers: List<IntakeAnswerDto>): Intent =
    putExtra(name, ArrayList(answers))

fun Intent.getIntakeAnswersExtra(name: String): List<IntakeAnswerDto> =
    getSerializableCompat<ArrayList<IntakeAnswerDto>>(name).orEmpty()
