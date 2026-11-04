package com.quickify.app.ui.provider.jobs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quickify.app.data.LifecycleOutcome
import com.quickify.app.data.LifecycleRepository
import com.quickify.app.data.LoadError
import com.quickify.app.data.ProviderJobRepository
import com.quickify.app.data.toLoadError
import com.quickify.app.ui.common.RequestStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface JobActionState {
    data object Working : JobActionState

    data class Rejected(val message: String?) : JobActionState

    data class Failed(val error: LoadError) : JobActionState
}

sealed interface ProviderJobsUiState {
    data object Loading : ProviderJobsUiState

    data class Loaded(
        val jobs: List<ProviderJob>,
        val actions: Map<String, JobActionState> = emptyMap()
    ) : ProviderJobsUiState {
        /** Jobs still needing the provider to do something. */
        val active: List<ProviderJob> get() = jobs.filter { it.status != RequestStatus.COMPLETED }

        /** Finished work, kept as history and as the way in to rating the customer. */
        val completed: List<ProviderJob> get() = jobs.filter { it.status == RequestStatus.COMPLETED }
    }

    data class Failed(val error: LoadError) : ProviderJobsUiState
}

@HiltViewModel
class ProviderJobsViewModel @Inject constructor(
    private val jobRepository: ProviderJobRepository,
    private val lifecycleRepository: LifecycleRepository
) : ViewModel() {

    private val _state = MutableStateFlow<ProviderJobsUiState>(ProviderJobsUiState.Loading)
    val state: StateFlow<ProviderJobsUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun load() {
        loadJob?.cancel()
        _state.value = ProviderJobsUiState.Loading
        loadJob = viewModelScope.launch {
            _state.value = jobRepository.getProviderJobs().fold(
                onSuccess = { ProviderJobsUiState.Loaded(it) },
                onFailure = { ProviderJobsUiState.Failed(it.toLoadError()) }
            )
        }
    }

    fun refresh() {
        if (_state.value !is ProviderJobsUiState.Loaded) {
            load()
            return
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            jobRepository.getProviderJobs().onSuccess { jobs ->
                _state.update { state ->
                    if (state !is ProviderJobsUiState.Loaded) return@update state
                    state.copy(jobs = jobs, actions = state.actions.filterKeys { id -> jobs.any { it.id == id } })
                }
            }
        }
    }

    fun advance(job: ProviderJob) {
        val current = _state.value as? ProviderJobsUiState.Loaded ?: return
        if (current.actions[job.id] == JobActionState.Working) return
        if (job.status != RequestStatus.CONFIRMED && job.status != RequestStatus.EN_ROUTE) return
        setAction(job.id, JobActionState.Working)

        viewModelScope.launch {
            val outcome = if (job.status == RequestStatus.CONFIRMED) {
                lifecycleRepository.markEnRoute(job.id)
            } else {
                lifecycleRepository.markComplete(job.id)
            }
            when (outcome) {
                is LifecycleOutcome.Done -> applyDone(job)
                is LifecycleOutcome.Rejected -> setAction(job.id, JobActionState.Rejected(outcome.message))
                is LifecycleOutcome.Failed -> setAction(job.id, JobActionState.Failed(outcome.error))
            }
        }
    }

    /**
     * Moves the job on in place. A completed job is kept rather than dropped: the
     * provider needs it as history, and needs a way back to it to rate the customer.
     */
    private fun applyDone(job: ProviderJob) {
        val next = if (job.status == RequestStatus.CONFIRMED) RequestStatus.EN_ROUTE else RequestStatus.COMPLETED
        _state.update { state ->
            if (state !is ProviderJobsUiState.Loaded) return@update state
            state.copy(
                jobs = state.jobs.map { if (it.id == job.id) it.copy(status = next) else it },
                actions = state.actions - job.id
            )
        }
    }

    private fun setAction(jobId: String, action: JobActionState) {
        _state.update { state ->
            if (state !is ProviderJobsUiState.Loaded) return@update state
            state.copy(actions = state.actions + (jobId to action))
        }
    }
}
