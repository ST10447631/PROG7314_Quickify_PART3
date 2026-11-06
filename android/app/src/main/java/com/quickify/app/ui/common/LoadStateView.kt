package com.quickify.app.ui.common

import android.view.View
import android.widget.TextView
import androidx.annotation.StringRes
import com.quickify.app.R
import com.quickify.app.data.LoadError

class LoadStateView(private val root: View, onRetry: () -> Unit) {

    private val loadingGroup: View = root.findViewById(R.id.loadingGroup)
    private val loadingMessage: TextView = root.findViewById(R.id.tvLoadingMessage)
    private val slowHint: View = root.findViewById(R.id.tvLoadingSlowHint)
    private val errorGroup: View = root.findViewById(R.id.errorGroup)
    private val errorTitle: TextView = root.findViewById(R.id.tvErrorTitle)
    private val errorMessage: TextView = root.findViewById(R.id.tvErrorMessage)

    private val revealSlowHint = Runnable { slowHint.visibility = View.VISIBLE }

    init {
        root.findViewById<View>(R.id.btnRetry).setOnClickListener { onRetry() }
    }

    fun showLoading(@StringRes messageRes: Int) {
        root.removeCallbacks(revealSlowHint)
        root.visibility = View.VISIBLE
        errorGroup.visibility = View.GONE
        loadingGroup.visibility = View.VISIBLE
        slowHint.visibility = View.GONE
        loadingMessage.setText(messageRes)
        root.postDelayed(revealSlowHint, SLOW_HINT_DELAY_MS)
    }

    fun showMessage(@StringRes titleRes: Int, @StringRes messageRes: Int) {
        root.removeCallbacks(revealSlowHint)
        root.visibility = View.VISIBLE
        loadingGroup.visibility = View.GONE
        errorGroup.visibility = View.VISIBLE
        errorTitle.setText(titleRes)
        errorMessage.setText(messageRes)
    }

    fun showError(error: LoadError) {
        root.removeCallbacks(revealSlowHint)
        root.visibility = View.VISIBLE
        loadingGroup.visibility = View.GONE
        errorGroup.visibility = View.VISIBLE
        when (error) {
            LoadError.NO_INTERNET -> {
                errorTitle.setText(R.string.load_error_no_internet_title)
                errorMessage.setText(R.string.load_error_no_internet_message)
            }
            LoadError.SERVER -> {
                errorTitle.setText(R.string.load_error_server_title)
                errorMessage.setText(R.string.load_error_server_message)
            }
            LoadError.UNAUTHORIZED -> {
                errorTitle.setText(R.string.load_error_unauthorized_title)
                errorMessage.setText(R.string.load_error_unauthorized_message)
            }
        }
    }

    fun hide() {
        root.removeCallbacks(revealSlowHint)
        root.visibility = View.GONE
    }

    private companion object {
        const val SLOW_HINT_DELAY_MS = 6_000L
    }
}
