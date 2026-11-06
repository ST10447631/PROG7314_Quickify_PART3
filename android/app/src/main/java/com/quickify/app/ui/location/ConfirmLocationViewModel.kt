package com.quickify.app.ui.location

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quickify.app.data.CreateRequestOutcome
import com.quickify.app.data.LoadError
import com.quickify.app.data.RequestPhotoRepository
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
    /** [photosFailed] counts photos that could not be attached; the request itself was created. */
    data class Sent(val requestId: String, val photosFailed: Int = 0) : SendState


    /** Saved on the device with no network; it will be sent when one returns. */
    data object Queued : SendState
}

sealed interface AddressState {
    data object Loading : AddressState
    data class Saved(val label: String, val address: String, val location: GeoPoint?) : AddressState

    /** The call worked, but the user has not saved an address yet. */
    data object NotSet : AddressState

    /** The call itself failed (no network, server error). */
    data object Failed : AddressState
}

@HiltViewModel
class ConfirmLocationViewModel @Inject constructor(
    private val requestRepository: RequestRepository,
    private val userRepository: UserRepository,
    private val photoRepository: RequestPhotoRepository
) : ViewModel() {

    private val _sendState = MutableStateFlow<SendState>(SendState.Idle)
    val sendState: StateFlow<SendState> = _sendState.asStateFlow()

    private val _address = MutableStateFlow<AddressState>(AddressState.Loading)
    val address: StateFlow<AddressState> = _address.asStateFlow()

    init {
        loadAddress()
    }

    private fun loadAddress() {
        _address.value = AddressState.Loading
        viewModelScope.launch {
            _address.value = userRepository.getDefaultAddress().fold(
                onSuccess = { saved ->
                    if (saved == null) AddressState.NotSet
                    else AddressState.Saved(saved.label, saved.address, saved.location)
                },
                onFailure = { AddressState.Failed }
            )
        }
    }

    /**
     * Reload only when there is nothing real on screen yet. Called from onResume (so coming back
     * from Settings after adding an address works) and from tapping the card after a failure.
     * Does nothing while loading or when an address is already showing.
     */
    fun refreshAddress() {
        val current = _address.value
        if (current is AddressState.NotSet || current is AddressState.Failed) loadAddress()
    }

    fun submit(body: CreateServiceRequestBody, categoryName: String, photoPaths: List<String> = emptyList()) {
        // The server has confirmed there is no address, so a request could not be matched to providers.
        if (_address.value is AddressState.NotSet) return
        if (_sendState.value is SendState.Sending ||
            _sendState.value is SendState.Sent ||
            _sendState.value is SendState.Queued
        ) return
        _sendState.value = SendState.Sending
        viewModelScope.launch {
            _sendState.value = requestRepository.createRequest(body, categoryName).fold(
                onSuccess = { outcome ->
                    when (outcome) {
                        is CreateRequestOutcome.Sent ->
                            SendState.Sent(outcome.requestId, attachPhotos(outcome.requestId, photoPaths))
                        is CreateRequestOutcome.Queued -> {
                            // Photos can't ride in the offline outbox, so drop the staged copies
                            photoRepository.discard(photoPaths)
                            SendState.Queued
                        }
                    }
                },
                // Failure keeps the staged files so the customer can tap Retry
                onFailure = { SendState.Failed(it.toLoadError()) }
            )
        }
    }

    /** Uploads one by one (the request exists now). Returns how many failed; the files are deleted either way. */
    private suspend fun attachPhotos(requestId: String, paths: List<String>): Int {
        var failed = 0
        paths.forEach { path -> if (!photoRepository.upload(requestId, path)) failed++ }
        photoRepository.discard(paths)
        return failed
    }
}