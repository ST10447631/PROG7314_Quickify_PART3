package com.quickify.app.ui.requests

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quickify.app.data.LoadError
import com.quickify.app.data.RequestRepository
import com.quickify.app.data.toLoadError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface RequestsUiState {
    data object Loading : RequestsUiState
    data class Loaded(val requests: List<RequestSummary>) : RequestsUiState
    data class Failed(val error: LoadError) : RequestsUiState
}

@HiltViewModel
class RequestsViewModel @Inject constructor(
    private val repository: RequestRepository
) : ViewModel() {

    private val _state = MutableStateFlow<RequestsUiState>(RequestsUiState.Loading)
    val state: StateFlow<RequestsUiState> = _state.asStateFlow()

    private var job: Job? = null

    init {
        load()
    }

    fun load() {
        job?.cancel()
        _state.value = RequestsUiState.Loading
        job = viewModelScope.launch {
            _state.value = repository.getMyRequests().fold(
                onSuccess = { RequestsUiState.Loaded(it) },
                onFailure = { RequestsUiState.Failed(it.toLoadError()) }
            )
        }
    }

    fun refresh() {
        if (_state.value !is RequestsUiState.Loaded) {
            load()
            return
        }
        job?.cancel()
        job = viewModelScope.launch {
            repository.getMyRequests().onSuccess { _state.value = RequestsUiState.Loaded(it) }
        }
    }
}
