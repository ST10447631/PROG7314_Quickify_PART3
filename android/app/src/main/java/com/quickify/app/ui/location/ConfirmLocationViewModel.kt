package com.quickify.app.ui.location

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quickify.app.data.LoadError
import com.quickify.app.data.RequestRepository
import com.quickify.app.data.UserRepository
import com.quickify.app.data.toLoadError
import com.quickify.app.network.dto.CreateServiceRequestBody
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Where sending the request has got to. */
sealed interface SendState {
    data object Idle : SendState
    data object Sending : SendState
    data class Failed(val error: LoadError) : SendState
    data class Sent(val requestId: String) : SendState
}

/** The customer's address as shown on the confirm-location screen. */
sealed interface AddressState {
    data object Loading : AddressState
    data class Saved(val label: String, val address: String) : AddressState

    /** The saved address couldn't be read, so the screen shows its placeholder. */
    data object Placeholder : AddressState
}

/**
 * Holds the in-flight "send request" call and the address lookup across configuration changes, so a
 * rotation can't cancel a request that already reached the server or make the user send it twice.
 */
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
                ?.let { AddressState.Saved(it.label, it.address) }
                ?: AddressState.Placeholder
        }
    }

    /** Sends the request; ignored while a send is in flight or already succeeded. */
    fun submit(body: CreateServiceRequestBody) {
        if (_sendState.value is SendState.Sending || _sendState.value is SendState.Sent) return
        _sendState.value = SendState.Sending
        viewModelScope.launch {
            _sendState.value = requestRepository.createRequest(body).fold(
                onSuccess = { SendState.Sent(it) },
                onFailure = { SendState.Failed(it.toLoadError()) }
            )
        }
    }
}
