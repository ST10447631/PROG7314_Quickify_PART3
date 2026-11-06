package com.quickify.app.ui.quotes

import androidx.lifecycle.SavedStateHandle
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

sealed interface ConfirmState {
    data object Idle : ConfirmState
    data object Confirming : ConfirmState
    data class Failed(val error: LoadError) : ConfirmState

    data class Rejected(val message: String?) : ConfirmState

    data class Confirmed(val details: BookingDetails) : ConfirmState
}

@HiltViewModel
class ConfirmCalloutTimeViewModel @Inject constructor(
    private val lifecycleRepository: LifecycleRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _state = MutableStateFlow<ConfirmState>(ConfirmState.Idle)
    val state: StateFlow<ConfirmState> = _state.asStateFlow()

    fun proposedTime(window: ArrivalWindow): LocalDateTime {
        val now = LocalDateTime.now()
        val saved = savedStateHandle.get<String>(KEY_PROPOSED_AT)?.let(LocalDateTime::parse)
        if (saved != null && !saved.isBefore(now)) return saved
        return window.proposedCalloutTime(now).also { savedStateHandle[KEY_PROPOSED_AT] = it.toString() }
    }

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

    private companion object {
        const val KEY_PROPOSED_AT = "proposed_at"
    }
}
