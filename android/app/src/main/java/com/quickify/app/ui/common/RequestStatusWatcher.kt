package com.quickify.app.ui.common

import android.view.View
import android.widget.TextView
import com.quickify.app.R
import com.quickify.app.data.RequestRepository
import kotlinx.coroutines.delay

/** Where a request is in its life, as the timeline needs it. */
sealed interface RequestProgress {
    /** One of the six timeline steps. */
    data class Step(val status: RequestStatus) : RequestProgress

    /** Terminal side-exits: not steps in the timeline, so they're shown as a notice instead. */
    data object Cancelled : RequestProgress
    data object Expired : RequestProgress
}

/**
 * Keeps a [StatusTimelineView] in step with the request's real status (GET /api/v1/requests/{id}).
 * The timeline stays hidden until the first answer, so it never shows a made-up step. A failed check
 * is retried on the next tick: before the first answer it shows [notice] saying the status couldn't be
 * loaded, afterwards the last known step simply stays. Cancelled and Expired hide the timeline and show
 * [notice] instead. Polling stops once the request reaches a final state.
 *
 * Call [run] from a coroutine inside repeatOnLifecycle(STARTED); [onProgress] sees every answer.
 */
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
