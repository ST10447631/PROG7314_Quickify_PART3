package com.quickify.app.ui.customer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quickify.app.data.LoadError
import com.quickify.app.data.RequestRepository
import com.quickify.app.data.toLoadError
import com.quickify.app.ui.requests.RequestSummary
import com.quickify.app.ui.requests.isActive
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * What the home screen's "Active request" card is showing.
 *
 * [None] is a real answer, not an error: the customer has no request in flight,
 * which is what the empty state is for.
 */
sealed interface ActiveRequestState {
    data object Loading : ActiveRequestState
    data class Active(val request: RequestSummary) : ActiveRequestState
    data object None : ActiveRequestState
    data class Failed(val error: LoadError) : ActiveRequestState
}

/**
 * Backs the active-request card on the customer home screen.
 *
 * The screen previously hardcoded "No active requests" because GET /requests did not
 * exist when it was written. It does now, so the card reads the customer's own requests
 * and surfaces the one still in flight.
 */
@HiltViewModel
class CustomerHomeViewModel @Inject constructor(
    private val repository: RequestRepository
) : ViewModel() {

    private val _activeRequest = MutableStateFlow<ActiveRequestState>(ActiveRequestState.Loading)
    val activeRequest: StateFlow<ActiveRequestState> = _activeRequest.asStateFlow()

    private var job: Job? = null

    init {
        load()
    }

    /** Full load, showing the loading state. Used on first open and on retry. */
    fun load() {
        job?.cancel()
        _activeRequest.value = ActiveRequestState.Loading
        job = viewModelScope.launch { fetch() }
    }

    /**
     * Re-reads without flashing the loading state, for returning to the screen after
     * raising or progressing a request. A card that blanks every time you come back
     * reads as a bug even though it is only reloading.
     */
    fun refresh() {
        if (_activeRequest.value is ActiveRequestState.Loading) return
        job?.cancel()
        job = viewModelScope.launch { fetch() }
    }

    private suspend fun fetch() {
        _activeRequest.value = repository.getMyRequests().fold(
            onSuccess = { requests ->
                // getMyRequests() is already sorted newest first, so the first active
                // one is the request the customer is most likely asking about.
                requests.firstOrNull { it.progress.isActive }
                    ?.let { ActiveRequestState.Active(it) }
                    ?: ActiveRequestState.None
            },
            onFailure = { ActiveRequestState.Failed(it.toLoadError()) }
        )
    }
}