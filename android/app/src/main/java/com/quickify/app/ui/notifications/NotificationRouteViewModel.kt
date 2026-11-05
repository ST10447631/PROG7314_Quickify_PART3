package com.quickify.app.ui.notifications

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quickify.app.data.LoadError
import com.quickify.app.data.toLoadError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface RouteState {
    data object Loading : RouteState
    data class Failed(val error: LoadError) : RouteState
    data class Ready(val destination: NotificationDestination) : RouteState
}

@HiltViewModel
class NotificationRouteViewModel @Inject constructor(
    private val router: NotificationRouter,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val requestId: String? = savedStateHandle[NotificationRouteActivity.EXTRA_REQUEST_ID]
    private val unlocked: Boolean = savedStateHandle[NotificationRouteActivity.EXTRA_UNLOCKED] ?: false

    private val _state = MutableStateFlow<RouteState>(RouteState.Loading)
    val state: StateFlow<RouteState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.value = RouteState.Loading
        viewModelScope.launch {
            _state.value = router.resolve(requestId, unlocked).fold(
                onSuccess = { RouteState.Ready(it) },
                onFailure = { RouteState.Failed(it.toLoadError()) }
            )
        }
    }
}
