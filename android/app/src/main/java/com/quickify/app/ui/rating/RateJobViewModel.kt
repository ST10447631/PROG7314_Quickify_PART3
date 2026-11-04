package com.quickify.app.ui.rating

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quickify.app.data.LoadError
import com.quickify.app.data.RatingOutcome
import com.quickify.app.data.RatingRepository
import com.quickify.app.network.dto.RatingResponse
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface RateJobState {
    data object Idle : RateJobState
    data object Submitting : RateJobState
    data class Failed(val error: LoadError) : RateJobState
    data class Rejected(val message: String?) : RateJobState
    data class Submitted(val rating: RatingResponse) : RateJobState
}

@HiltViewModel
class RateJobViewModel @Inject constructor(
    private val ratingRepository: RatingRepository
) : ViewModel() {

    private val _state = MutableStateFlow<RateJobState>(RateJobState.Idle)
    val state: StateFlow<RateJobState> = _state.asStateFlow()

    fun submit(requestId: String, stars: Int, review: String?) {
        // Guard against a double tap and against re-submitting after success:
        // the API rejects a second rating, and the user would see an error for
        // something that actually worked.
        if (_state.value is RateJobState.Submitting || _state.value is RateJobState.Submitted) return

        _state.value = RateJobState.Submitting
        viewModelScope.launch {
            _state.value = when (val outcome = ratingRepository.submit(requestId, stars, review)) {
                is RatingOutcome.Done -> RateJobState.Submitted(outcome.rating)
                is RatingOutcome.Rejected -> RateJobState.Rejected(outcome.message)
                is RatingOutcome.Failed -> RateJobState.Failed(outcome.error)
            }
        }
    }
}
