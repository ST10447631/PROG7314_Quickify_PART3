package com.quickify.app.ui.requests

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quickify.app.data.LoadError
import com.quickify.app.data.QuoteRepository
import com.quickify.app.data.RatingRepository
import com.quickify.app.data.RequestRepository
import com.quickify.app.data.toLoadError
import com.quickify.app.ui.quotes.Quote
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface DetailUiState {
    data object Loading : DetailUiState
    data class Loaded(
        val detail: RequestDetail,
        val alreadyRated: Boolean = false,
        val quote: Quote? = null
    ) : DetailUiState
    data class Failed(val error: LoadError) : DetailUiState
}

sealed interface OpenState {
    data object Idle : OpenState
    data object Opening : OpenState
    data class Failed(val error: LoadError) : OpenState
    data object NoQuote : OpenState
    data class Ready(val route: RequestRoute, val quote: Quote?) : OpenState
}

@HiltViewModel
class RequestDetailViewModel @Inject constructor(
    private val requestRepository: RequestRepository,
    private val quoteRepository: QuoteRepository,
    private val ratingRepository: RatingRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val requestId: String = savedStateHandle.get<String>(RequestDetailActivity.EXTRA_REQUEST_ID).orEmpty()

    private val _state = MutableStateFlow<DetailUiState>(DetailUiState.Loading)
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    private val _openState = MutableStateFlow<OpenState>(OpenState.Idle)
    val openState: StateFlow<OpenState> = _openState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun load() {
        loadJob?.cancel()
        _state.value = DetailUiState.Loading
        loadJob = viewModelScope.launch {
            _state.value = requestRepository.getRequestDetail(requestId).fold(
                onSuccess = { DetailUiState.Loaded(it, hasRated(it, known = false), acceptedQuote(it, null)) },
                onFailure = { DetailUiState.Failed(it.toLoadError()) }
            )
        }
    }

    fun refresh() {
        val current = _state.value as? DetailUiState.Loaded
        if (current == null) {
            load()
            return
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            requestRepository.getRequestDetail(requestId).onSuccess {
                _state.value = DetailUiState.Loaded(
                    it,
                    hasRated(it, known = current.alreadyRated),
                    acceptedQuote(it, current.quote)
                )
            }
        }
    }

    fun open() {
        val loaded = _state.value as? DetailUiState.Loaded ?: return
        if (loaded.alreadyRated) return
        val detail = loaded.detail
        val route = detail.progress.route() ?: return
        if (_openState.value is OpenState.Opening) return

        if (!route.needsAcceptedQuote) {
            _openState.value = OpenState.Ready(route, null)
            return
        }
        loaded.quote?.let {
            _openState.value = OpenState.Ready(route, it)
            return
        }
        _openState.value = OpenState.Opening
        viewModelScope.launch {
            _openState.value = quoteRepository.getAcceptedQuote(detail.id).fold(
                onSuccess = { quote -> if (quote == null) OpenState.NoQuote else OpenState.Ready(route, quote) },
                onFailure = { OpenState.Failed(it.toLoadError()) }
            )
        }
    }

    fun onOpened() {
        _openState.value = OpenState.Idle
    }

    private suspend fun acceptedQuote(detail: RequestDetail, known: Quote?): Quote? {
        if (detail.progress.route()?.needsAcceptedQuote != true) return null
        return known ?: quoteRepository.getAcceptedQuote(detail.id).getOrNull()
    }

    private suspend fun hasRated(detail: RequestDetail, known: Boolean): Boolean {
        if (known) return true
        if (detail.progress.route() != RequestRoute.RATE_JOB) return false
        return ratingRepository.getRating(detail.id).getOrNull()?.hasRated == true
    }
}
