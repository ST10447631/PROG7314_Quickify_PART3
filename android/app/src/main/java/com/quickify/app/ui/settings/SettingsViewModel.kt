package com.quickify.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quickify.app.data.SettingsRepository
import com.quickify.app.network.dto.UserProfileResponse
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the Settings screen is currently showing. */
sealed interface SettingsUiState {
    data object Loading : SettingsUiState
    data class Ready(val profile: UserProfileResponse) : SettingsUiState
    data class Error(val message: String) : SettingsUiState
}

/** One-off events the screen reacts to (toast / snackbar), separate from the screen state. */
sealed interface SettingsEvent {
    data class Saved(val message: String) : SettingsEvent
    data class SaveFailed(val message: String) : SettingsEvent
}

/**
 * Settings screen logic: loads the signed-in user's profile and saves changes
 * through the API (PUT /users/me and PUT /users/me/address).
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository
) : ViewModel() {

    private val _state = MutableStateFlow<SettingsUiState>(SettingsUiState.Loading)
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    private val _events = MutableStateFlow<SettingsEvent?>(null)
    val events: StateFlow<SettingsEvent?> = _events.asStateFlow()

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.value = SettingsUiState.Loading
        viewModelScope.launch {
            repository.getProfile()
                .onSuccess { _state.value = SettingsUiState.Ready(it) }
                .onFailure {
                    _state.value = SettingsUiState.Error(
                        "Couldn't load your settings. Check your connection and try again."
                    )
                }
        }
    }

    /** Saves the profile fields (name, phone, language). */
    fun saveProfile(displayName: String, phone: String?, language: String) {
        _saving.value = true
        viewModelScope.launch {
            repository.updateProfile(
                displayName = displayName,
                phone = phone?.takeIf { it.isNotBlank() },
                language = language
            ).onSuccess {
                _state.value = SettingsUiState.Ready(it)
                _events.value = SettingsEvent.Saved("Settings saved")
            }.onFailure {
                _events.value = SettingsEvent.SaveFailed(friendlyMessage(it))
            }
            _saving.value = false
        }
    }

    /** Saves a toggle immediately, so switches feel instant. */
    fun saveToggle(jobAlerts: Boolean? = null, marketing: Boolean? = null, biometric: Boolean? = null) {
        viewModelScope.launch {
            repository.updateProfile(
                jobAlertsEnabled = jobAlerts,
                marketingNotificationsEnabled = marketing,
                biometricEnabled = biometric
            ).onSuccess {
                _state.value = SettingsUiState.Ready(it)
            }.onFailure {
                _events.value = SettingsEvent.SaveFailed("Couldn't save that change.")
            }
        }
    }

    /** Saves the default address; the API geocodes it to a suburb + coordinates. */
    fun saveAddress(address: String, label: String) {
        if (address.isBlank()) {
            _events.value = SettingsEvent.SaveFailed("Enter an address first.")
            return
        }

        _saving.value = true
        viewModelScope.launch {
            repository.setAddress(address, label)
                .onSuccess {
                    _state.value = SettingsUiState.Ready(it)
                    val suburb = it.defaultAddress?.suburb
                    _events.value = SettingsEvent.Saved(
                        if (suburb.isNullOrBlank()) "Address saved" else "Address saved - $suburb"
                    )
                }
                .onFailure {
                    _events.value = SettingsEvent.SaveFailed(
                        "We couldn't find that address. Try adding the suburb and city."
                    )
                }
            _saving.value = false
        }
    }

    fun consumeEvent() {
        _events.value = null
    }

    /** Turns an API failure into something worth showing the user. */
    private fun friendlyMessage(error: Throwable): String = when {
        error.message?.contains("400") == true -> "Check the details you entered and try again."
        error.message?.contains("401") == true -> "Please sign in again."
        else -> "Couldn't save your settings. Check your connection and try again."
    }
}