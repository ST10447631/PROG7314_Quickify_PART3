package com.quickify.app.ui.provider.verification

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quickify.app.data.DocumentFileValidator.Problem
import com.quickify.app.data.DocumentRepository
import com.quickify.app.data.DocumentUploadOutcome
import com.quickify.app.data.LoadError
import com.quickify.app.data.ProviderOnboardingRepository
import com.quickify.app.data.toLoadError
import com.quickify.app.network.dto.VerificationDocumentDto
import com.quickify.app.network.dto.VerificationDocumentType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One entry in the trade-certificate category picker. */
data class CategoryOption(val id: String, val label: String)

/** What the upload area is doing right now. Kept apart from the document list so a failed upload never hides the list. */
sealed interface UploadState {
    data object Idle : UploadState
    data object Uploading : UploadState
    data object Done : UploadState
    data class Invalid(val problem: Problem) : UploadState
    data class Rejected(val message: String?) : UploadState
    data class Failed(val error: LoadError) : UploadState
}

sealed interface VerificationUiState {
    data object Loading : VerificationUiState

    data class Failed(val error: LoadError) : VerificationUiState

    data class Loaded(
        val documents: List<VerificationDocumentDto>,
        val categories: List<CategoryOption>,
        val upload: UploadState = UploadState.Idle
    ) : VerificationUiState
}

@HiltViewModel
class VerificationViewModel @Inject constructor(
    private val documentRepository: DocumentRepository,
    private val profileRepository: ProviderOnboardingRepository
) : ViewModel() {

    private val _state = MutableStateFlow<VerificationUiState>(VerificationUiState.Loading)
    val state: StateFlow<VerificationUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.value = VerificationUiState.Loading
        viewModelScope.launch {
            val documents = documentRepository.getDocuments()
            // A failed profile load only costs the category picker, not the whole screen.
            val categories = profileRepository.getProfile().getOrNull()
                ?.categories.orEmpty()
                // Only categories still waiting on a certificate need one uploaded.
                .filter { it.status == "PendingVerification" && !it.categoryId.isNullOrBlank() }
                .map { CategoryOption(it.categoryId!!, it.name?.takeIf { n -> n.isNotBlank() } ?: it.categoryId) }

            _state.value = documents.fold(
                onSuccess = { VerificationUiState.Loaded(it, categories) },
                onFailure = { VerificationUiState.Failed(it.toLoadError()) }
            )
        }
    }

    /** Quiet re-fetch of the list (a review may have changed a status). Keeps the screen as it is on failure. */
    fun refresh() {
        if (_state.value !is VerificationUiState.Loaded) return
        viewModelScope.launch {
            documentRepository.getDocuments().onSuccess { docs ->
                _state.update { s -> if (s is VerificationUiState.Loaded) s.copy(documents = docs) else s }
            }
        }
    }

    fun upload(uri: Uri, type: VerificationDocumentType, categoryId: String?) {
        val current = _state.value as? VerificationUiState.Loaded ?: return
        if (current.upload == UploadState.Uploading) return
        setUpload(UploadState.Uploading)

        viewModelScope.launch {
            when (val outcome = documentRepository.upload(uri, type, categoryId)) {
                is DocumentUploadOutcome.Done -> _state.update { s ->
                    if (s !is VerificationUiState.Loaded) return@update s
                    // The API returns the new row, so put it at the top without another round trip.
                    s.copy(documents = listOf(outcome.document) + s.documents, upload = UploadState.Done)
                }
                is DocumentUploadOutcome.Invalid -> setUpload(UploadState.Invalid(outcome.problem))
                is DocumentUploadOutcome.Rejected -> setUpload(UploadState.Rejected(outcome.message))
                is DocumentUploadOutcome.Failed -> setUpload(UploadState.Failed(outcome.error))
            }
        }
    }

    private fun setUpload(upload: UploadState) {
        _state.update { s -> if (s is VerificationUiState.Loaded) s.copy(upload = upload) else s }
    }
}