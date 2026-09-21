package com.quickify.app.ui.quotes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quickify.app.data.LifecycleOutcome
import com.quickify.app.data.LifecycleRepository
import com.quickify.app.data.LoadError
import com.quickify.app.ui.booking.BookingDetails
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import javax.inject.Inject

/** Where confirming the callout time has got to. */
sealed interface ConfirmState {
    data object Idle : ConfirmState
    data object Confirming : ConfirmState
    data class Failed(val error: LoadError) : ConfirmState

    /** The API refused the time (in the past, wrong request status, not the caller's request). */
    data class Rejected(val message: String?) : ConfirmState

    /** Confirmed: [details] is what the API disclosed with it (address and provider phone, when sent). */
    data class Confirmed(val details: BookingDetails) : ConfirmState
}

/**
 * Holds the in-flight confirm-time call across configuration changes, so a rotation can't cancel a
 * confirmation that already reached the server or make the user send it twice.
 */
@HiltViewModel
class ConfirmCalloutTimeViewModel @Inject constructor(
    private val lifecycleRepository: LifecycleRepository
) : ViewModel() {

    private val _state = MutableStateFlow<ConfirmState>(ConfirmState.Idle)
    val state: StateFlow<ConfirmState> = _state.asStateFlow()

    /** Confirms [calloutTime]; ignored while a confirmation is in flight or already succeeded. */
    fun confirm(requestId: String, calloutTime: LocalDateTime) {
        if (_state.value is ConfirmState.Confirming || _state.value is ConfirmState.Confirmed) return
        _state.value = ConfirmState.Confirming
        viewModelScope.launch {
            _state.value = when (val outcome = lifecycleRepository.confirmTime(requestId, calloutTime)) {
                is LifecycleOutcome.Done -> ConfirmState.Confirmed(outcome.value)
                is LifecycleOutcome.Rejected -> ConfirmState.Rejected(outcome.message)
                is LifecycleOutcome.Failed -> ConfirmState.Failed(outcome.error)
            }
        }
    }
}
