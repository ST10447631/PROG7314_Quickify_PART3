package com.quickify.app.ui.provider

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quickify.app.data.QuoteRepository
import com.quickify.app.network.dto.FeedItemResponse
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

/** What the provider's job feed is showing. */
sealed interface FeedUiState {
    data object Loading : FeedUiState
    data class Loaded(val jobs: List<FeedItemResponse>) : FeedUiState
    data class Empty(val message: String) : FeedUiState
    data class Error(val message: String) : FeedUiState
}

/**
 * Provider job feed: open requests in the provider's categories and travel radius
 * (GET /api/v1/provider/feed). The API does the matching (haversine distance,
 * verified categories, not expired); this only presents the result.
 */
@HiltViewModel
class ProviderFeedViewModel @Inject constructor(
    private val repository: QuoteRepository
) : ViewModel() {

    private val _state = MutableStateFlow<FeedUiState>(FeedUiState.Loading)
    val state: StateFlow<FeedUiState> = _state.asStateFlow()

    fun load() {
        _state.value = FeedUiState.Loading
        viewModelScope.launch {
            repository.getFeed()
                .onSuccess { jobs ->
                    _state.value = if (jobs.isEmpty()) {
                        FeedUiState.Empty("No open jobs near you right now. Tap Refresh to check again.")
                    } else {
                        FeedUiState.Loaded(jobs)
                    }
                }
                .onFailure { _state.value = FeedUiState.Error(messageFor(it)) }
        }
    }

    /** Turns an API failure into something the provider can act on. */
    private fun messageFor(error: Throwable): String = when ((error as? HttpException)?.code()) {
        400 -> "Finish setting up your provider profile (base address and categories) to see nearby jobs."
        403 -> "Only provider accounts have a job feed."
        401 -> "Please sign in again."
        else -> "Couldn't load nearby jobs. Check your connection and tap Refresh."
    }
}
