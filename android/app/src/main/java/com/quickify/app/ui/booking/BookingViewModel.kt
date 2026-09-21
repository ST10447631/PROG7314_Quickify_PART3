package com.quickify.app.ui.booking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quickify.app.data.LifecycleOutcome
import com.quickify.app.data.LifecycleRepository
import com.quickify.app.data.LoadError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface CancelState {
    data object Idle : CancelState
    data object Cancelling : CancelState
    data class Failed(val error: LoadError) : CancelState

    data class Rejected(val message: String?) : CancelState
    data object Cancelled : CancelState
}

@HiltViewModel
class BookingViewModel @Inject constructor(
    private val lifecycleRepository: LifecycleRepository
) : ViewModel() {

    private val _cancelState = MutableStateFlow<CancelState>(CancelState.Idle)
    val cancelState: StateFlow<CancelState> = _cancelState.asStateFlow()

    var lastReason: String? = null
        private set

    fun cancel(requestId: String, reason: String) {
        if (_cancelState.value is CancelState.Cancelling || _cancelState.value is CancelState.Cancelled) return
        lastReason = reason
        _cancelState.value = CancelState.Cancelling
        viewModelScope.launch {
            _cancelState.value = when (val outcome = lifecycleRepository.cancel(requestId, reason)) {
                is LifecycleOutcome.Done -> CancelState.Cancelled
                is LifecycleOutcome.Rejected -> CancelState.Rejected(outcome.message)
                is LifecycleOutcome.Failed -> CancelState.Failed(outcome.error)
            }
        }
    }
}
