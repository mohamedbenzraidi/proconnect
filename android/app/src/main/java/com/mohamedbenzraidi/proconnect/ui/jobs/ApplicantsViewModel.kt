package com.mohamedbenzraidi.proconnect.ui.jobs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mohamedbenzraidi.proconnect.appContainer
import com.mohamedbenzraidi.proconnect.data.ApiResult
import com.mohamedbenzraidi.proconnect.data.jobs.JobsRepository
import com.mohamedbenzraidi.proconnect.data.remote.ApplicationDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ApplicantsUiState(
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val applicants: List<ApplicationDto> = emptyList(),
    /** Candidature dont la réponse est en cours d'envoi. */
    val deciding: String? = null,
    val message: String? = null,
)

/** Candidatures reçues pour une offre du recruteur connecté. */
class ApplicantsViewModel(private val offerId: String, private val jobs: JobsRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ApplicantsUiState())
    val uiState: StateFlow<ApplicantsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            when (val result = jobs.applicants(offerId)) {
                is ApiResult.Success -> _uiState.update { it.copy(isLoading = false, applicants = result.value) }
                is ApiResult.Failure -> _uiState.update { it.copy(isLoading = false, loadError = result.message) }
            }
        }
    }

    /** Accepte ou refuse ; [onDecided] permet de rafraîchir les compteurs de la liste des offres. */
    fun decide(applicationId: String, accept: Boolean, onDecided: () -> Unit) {
        if (_uiState.value.deciding != null) return
        _uiState.update { it.copy(deciding = applicationId) }
        viewModelScope.launch {
            when (val result = jobs.decide(applicationId, accept)) {
                is ApiResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            deciding = null,
                            applicants = state.applicants.map { if (it.id == applicationId) result.value else it },
                            message = if (accept) "Candidature acceptée." else "Candidature refusée.",
                        )
                    }
                    onDecided()
                }
                is ApiResult.Failure -> _uiState.update { it.copy(deciding = null, message = result.message) }
            }
        }
    }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    companion object {
        fun factory(offerId: String) = viewModelFactory {
            initializer { ApplicantsViewModel(offerId, appContainer.jobsRepository) }
        }
    }
}
