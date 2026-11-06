package com.quickify.app.ui.provider

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quickify.app.R
import com.quickify.app.data.QuoteRepository
import com.quickify.app.network.dto.FeedItemResponse
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject
import com.quickify.app.data.ProviderOnboardingRepository

/** What the provider's job feed is showing. */
sealed interface FeedUiState {
    data object Loading : FeedUiState
    data class Loaded(val jobs: List<FeedItemResponse>) : FeedUiState
    data class Empty(@StringRes val messageRes: Int) : FeedUiState
    data class Error(@StringRes val messageRes: Int) : FeedUiState
}

/**
 * Provider job feed: open requests in the provider's categories and travel radius
 * (GET /api/v1/provider/feed). The API does the matching (haversine distance,
 * verified categories, not expired); this only presents the result.
 */
@HiltViewModel
class ProviderFeedViewModel @Inject constructor(
    private val repository: QuoteRepository,
    // Only used to read isVerified + category statuses for the "get verified" banner.
    private val onboardingRepository: ProviderOnboardingRepository
) : ViewModel() {

    private val _state = MutableStateFlow<FeedUiState>(FeedUiState.Loading)
    val state: StateFlow<FeedUiState> = _state.asStateFlow()


    // True while the provider can't receive jobs yet: not verified, or a regulated
    // category is still PendingVerification. The API hides jobs in both cases but says nothing.
    private val _needsVerification = MutableStateFlow(false)
    val needsVerification: StateFlow<Boolean> = _needsVerification.asStateFlow()

    fun load() {
        _state.value = FeedUiState.Loading
        loadVerificationStatus()
        viewModelScope.launch {
            repository.getFeed()
                .onSuccess { jobs ->
                    _state.value = if (jobs.isEmpty()) {
                        FeedUiState.Empty(R.string.feed_empty)
                    } else {
                        FeedUiState.Loaded(jobs)
                    }
                }
                .onFailure { _state.value = FeedUiState.Error(messageResFor(it)) }
        }
    }

    /**
     * Separate from the feed call so a failure here never breaks the feed. If the profile can't
     * be read we leave the banner as it was instead of guessing.
     */
    private fun loadVerificationStatus() {
        viewModelScope.launch {
            onboardingRepository.getProfile().onSuccess { profile ->
                _needsVerification.value = !profile.isVerified ||
                        profile.categories.any { it.status == "PendingVerification" }
            }
        }
    }

    /** Turns an API failure into something the provider can act on. */
    @StringRes
    private fun messageResFor(error: Throwable): Int = when ((error as? HttpException)?.code()) {
        400 -> R.string.feed_error_setup
        403 -> R.string.feed_error_not_provider
        401 -> R.string.feed_error_sign_in
        else -> R.string.feed_error_generic
    }
}
