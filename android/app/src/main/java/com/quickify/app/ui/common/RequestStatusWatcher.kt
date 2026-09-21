package com.quickify.app.ui.common

import android.view.View
import android.widget.TextView
import com.quickify.app.R
import com.quickify.app.data.RequestRepository
import kotlinx.coroutines.delay

sealed interface RequestProgress {
    data class Step(val status: RequestStatus) : RequestProgress

    data object Cancelled : RequestProgress
    data object Expired : RequestProgress
}

class RequestStatusWatcher(
    private val repository: RequestRepository,
    private val requestId: String,
    private val timeline: StatusTimelineView,
    private val notice: TextView,
    private val onProgress: (RequestProgress) -> Unit = {}
) {
    private var loaded = false

    init {
        timeline.visibility = View.INVISIBLE
        notice.visibility = View.GONE
    }

    suspend fun run() {
        while (true) {
            var finished = false
            repository.getRequestProgress(requestId)
                .onSuccess { progress ->
                    loaded = true
                    show(progress)
                    onProgress(progress)
                    finished = progress.isFinal()
                }
                .onFailure { if (!loaded) showUnavailable() }
            if (finished) return
            delay(POLL_INTERVAL_MS)
        }
    }

    private fun RequestProgress.isFinal() = when (this) {
        is RequestProgress.Step -> status == RequestStatus.COMPLETED
        RequestProgress.Cancelled, RequestProgress.Expired -> true
    }

    private fun show(progress: RequestProgress) {
        when (progress) {
            is RequestProgress.Step -> {
                timeline.currentState = progress.status
                timeline.visibility = View.VISIBLE
                notice.visibility = View.GONE
            }
            RequestProgress.Cancelled -> showNotice(R.string.status_notice_cancelled)
            RequestProgress.Expired -> showNotice(R.string.status_notice_expired)
        }
    }

    private fun showUnavailable() = showNotice(R.string.status_notice_unavailable)

    private fun showNotice(messageRes: Int) {
        timeline.visibility = View.GONE
        notice.setText(messageRes)
        notice.visibility = View.VISIBLE
    }

    private companion object {
        const val POLL_INTERVAL_MS = 10_000L
    }
}
