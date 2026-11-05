package com.quickify.app.ui.quote

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quickify.app.data.QuoteRepository
import com.quickify.app.network.dto.QuoteResponse
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the Send Quote screen is doing right now. */
sealed interface SendQuoteUiState {
    data object Ready : SendQuoteUiState
    data object Sending : SendQuoteUiState
    data class Sent(val quote: QuoteResponse) : SendQuoteUiState
    data class Failed(@StringRes val messageRes: Int) : SendQuoteUiState
}

/**
 * Send Quote screen logic (UD2 - Structured Quoting).
 * The API owns the rules (max 5 quotes per request, one quote per provider,
 * category and travel-radius checks); this surfaces the outcome to the provider.
 */
@HiltViewModel
class SendQuoteViewModel @Inject constructor(
    private val repository: QuoteRepository
) : ViewModel() {

    private val _state = MutableStateFlow<SendQuoteUiState>(SendQuoteUiState.Ready)
    val state: StateFlow<SendQuoteUiState> = _state.asStateFlow()

    /**
     * Sends the quote. The typed amount is authoritative - it is what the
     * customer compares and accepts.
     */
    fun submit(requestId: String, amount: Double, arrivalWindow: String, note: String?) {
        if (_state.value is SendQuoteUiState.Sending) return  // ignore double taps

        _state.value = SendQuoteUiState.Sending
        viewModelScope.launch {
            repository.submitQuote(requestId, amount, arrivalWindow, note)
                .onSuccess { _state.value = SendQuoteUiState.Sent(it) }
                .onFailure { _state.value = SendQuoteUiState.Failed(repository.messageResFor(it)) }
        }
    }

    /** Lets the provider correct the price and try again after a failure. */
    fun reset() {
        _state.value = SendQuoteUiState.Ready
    }
}
