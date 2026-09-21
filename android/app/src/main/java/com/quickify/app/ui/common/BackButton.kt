package com.quickify.app.ui.common

import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.quickify.app.R

/** Wires the `view_back_button` include (R.id.btnBack) to behave like the system back gesture. */
fun AppCompatActivity.setupBackButton() {
    findViewById<View>(R.id.btnBack).setOnClickListener {
        onBackPressedDispatcher.onBackPressed()
    }
}
