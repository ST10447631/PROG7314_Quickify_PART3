package com.quickify.app.ui.location

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quickify.app.data.CreateRequestOutcome
import com.quickify.app.data.LoadError
import com.quickify.app.data.RequestRepository
import com.quickify.app.data.UserRepository
import com.quickify.app.data.toLoadError
import com.quickify.app.network.dto.CreateServiceRequestBody
import com.quickify.app.ui.map.GeoPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SendState {
    data object Idle : SendState
    data object Sending : SendState
    data class Failed(val error: LoadError) : SendState
    data class Sent(val requestId: String) : SendState

    /** Saved on the device with no network; it will be sent when one returns. */
    data object Queued : SendState
}

sealed interface AddressState {
    data object Loading : AddressState
    data class Saved(val label: String, val address: String, val location: GeoPoint?) : AddressState

    data object Placeholder : AddressState
}

@HiltViewModel
class ConfirmLocationViewModel @Inject constructor(
    private val requestRepository: RequestRepository,
    userRepository: UserRepository
) : ViewModel() {

    private val _sendState = MutableStateFlow<SendState>(SendState.Idle)
    val sendState: StateFlow<SendState> = _sendState.asStateFlow()

    private val _address = MutableStateFlow<AddressState>(AddressState.Loading)
    val address: StateFlow<AddressState> = _address.asStateFlow()

    init {
        viewModelScope.launch {
            _address.value = userRepository.getDefaultAddress()
                ?.let { AddressState.Saved(it.label, it.address, it.location) }
                ?: AddressState.Placeholder
        }
    }

    fun submit(body: CreateServiceRequestBody, categoryName: String) {
        if (_sendState.value is SendState.Sending ||
            _sendState.value is SendState.Sent ||
            _sendState.value is SendState.Queued
        ) return

        _sendState.value = SendState.Sending
        viewModelScope.launch {
            _sendState.value = requestRepository.createRequest(body, categoryName).fold(
                onSuccess = { outcome ->
                    when (outcome) {
                        is CreateRequestOutcome.Sent -> SendState.Sent(outcome.requestId)
                        is CreateRequestOutcome.Queued -> SendState.Queued
                    }
                },
                onFailure = { SendState.Failed(it.toLoadError()) }
            )
        }
    }
}
