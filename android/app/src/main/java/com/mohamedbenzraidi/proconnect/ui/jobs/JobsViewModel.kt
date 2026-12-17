package com.mohamedbenzraidi.proconnect.ui.jobs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mohamedbenzraidi.proconnect.appContainer
import com.mohamedbenzraidi.proconnect.data.ApiResult
import com.mohamedbenzraidi.proconnect.data.jobs.JobsRepository
import com.mohamedbenzraidi.proconnect.data.remote.ApplicationDto
import com.mohamedbenzraidi.proconnect.data.remote.OpportunityDto
import com.mohamedbenzraidi.proconnect.data.remote.OpportunityRequest
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Formulaire de publication ouvert en bas de l'écran. */
sealed interface JobEditor {
    data object New : JobEditor
    data class Edit(val offer: OpportunityDto) : JobEditor
}

data class JobsUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val loadError: String? = null,
    /** Toutes les offres publiées, les plus récentes d'abord. */
    val offers: List<OpportunityDto> = emptyList(),
    /** Candidatures de l'utilisateur connecté (vide pour un recruteur). */
    val applications: List<ApplicationDto> = emptyList(),
    /** Offres publiées par l'utilisateur connecté, avec le nombre de candidatures (vide pour un étudiant). */
    val myOffers: List<OpportunityDto> = emptyList(),
    /** Offres ouvertes en détail qui ne sont dans aucune liste. */
    val details: Map<String, OpportunityDto> = emptyMap(),
    val query: String = "",
    val contractFilter: String? = null,
    val applyingTo: String? = null,
    val editor: JobEditor? = null,
    val isSaving: Boolean = false,
    val editError: String? = null,
    val editFieldErrors: Map<String, String> = emptyMap(),
    val message: String? = null,
) {
    val visibleOffers: List<OpportunityDto>
        get() = offers.filter { (contractFilter == null || it.employmentType.equals(contractFilter, true)) && it.matches(query) }

    fun offer(id: String): OpportunityDto? =
        myOffers.firstOrNull { it.id == id } ?: offers.firstOrNull { it.id == id } ?: details[id]

    fun applicationFor(offerId: String): ApplicationDto? = applications.firstOrNull { it.opportunityId == offerId }
}

/** Offres et candidatures de l'utilisateur connecté, partagées par la liste, le détail et le formulaire. */
class JobsViewModel(private val jobs: JobsRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(JobsUiState())
    val uiState: StateFlow<JobsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(isLoading = it.offers.isEmpty() && it.myOffers.isEmpty(), loadError = null) }
        fetchAll()
    }

    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        fetchAll()
    }

    private fun fetchAll() {
        viewModelScope.launch {
            val offers = async { jobs.offers() }
            val applications = async { jobs.myApplications() }
            val mine = async { jobs.myOffers() }
            val results = listOf(offers.await(), applications.await(), mine.await())
            val error = results.filterIsInstance<ApiResult.Failure>().firstOrNull()?.message
            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    isRefreshing = false,
                    loadError = error,
                    offers = (offers.await() as? ApiResult.Success)?.value ?: state.offers,
                    applications = (applications.await() as? ApiResult.Success)?.value ?: state.applications,
                    myOffers = (mine.await() as? ApiResult.Success)?.value ?: state.myOffers,
                )
            }
        }
    }

    /** Charge une offre absente des listes (ouverte depuis une candidature ancienne, par exemple). */
    fun ensureOffer(id: String) {
        if (_uiState.value.offer(id) != null) return
        viewModelScope.launch {
            when (val result = jobs.offer(id)) {
                is ApiResult.Success -> _uiState.update { it.copy(details = it.details + (id to result.value)) }
                is ApiResult.Failure -> _uiState.update { it.copy(message = result.message) }
            }
        }
    }

    fun search(query: String) = _uiState.update { it.copy(query = query) }

    fun filterContract(type: String?) = _uiState.update { it.copy(contractFilter = type) }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    fun apply(offerId: String) {
        if (_uiState.value.applyingTo != null) return
        _uiState.update { it.copy(applyingTo = offerId) }
        viewModelScope.launch {
            when (val result = jobs.apply(offerId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(applyingTo = null, applications = listOf(result.value) + it.applications,
                        message = "Candidature envoyée.")
                }
                is ApiResult.Failure -> _uiState.update { it.copy(applyingTo = null, message = result.message) }
            }
        }
    }

    fun openEditor(editor: JobEditor) =
        _uiState.update { it.copy(editor = editor, editError = null, editFieldErrors = emptyMap()) }

    fun closeEditor() = _uiState.update { it.copy(editor = null, editError = null, editFieldErrors = emptyMap()) }

    fun showFieldErrors(errors: Map<String, String>) = _uiState.update { it.copy(editFieldErrors = errors, editError = null) }

    /** Efface l'erreur d'un champ dès qu'on le corrige. */
    fun clearFieldError(field: String) {
        if (field in _uiState.value.editFieldErrors) _uiState.update { it.copy(editFieldErrors = it.editFieldErrors - field) }
    }

    fun saveOffer(id: String?, request: OpportunityRequest) {
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, editError = null, editFieldErrors = emptyMap()) }
        viewModelScope.launch {
            when (val result = jobs.saveOffer(id, request)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(isSaving = false, editor = null,
                            message = if (id == null) "Offre publiée." else "Offre modifiée.")
                    }
                    fetchAll() // recharge les compteurs de candidatures et la liste publique
                }
                is ApiResult.Failure -> _uiState.update {
                    it.copy(isSaving = false, editError = result.message, editFieldErrors = result.fieldErrors)
                }
            }
        }
    }

    /** Supprime l'offre et ses candidatures ; [onDeleted] sert à quitter l'écran de l'offre. */
    fun deleteOffer(id: String, onDeleted: () -> Unit) {
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, editError = null) }
        viewModelScope.launch {
            when (val result = jobs.deleteOffer(id)) {
                is ApiResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            isSaving = false, editor = null, message = "Offre supprimée.",
                            offers = state.offers.filterNot { it.id == id },
                            myOffers = state.myOffers.filterNot { it.id == id },
                            details = state.details - id,
                        )
                    }
                    onDeleted()
                }
                is ApiResult.Failure -> _uiState.update { it.copy(isSaving = false, editError = result.message) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { JobsViewModel(appContainer.jobsRepository) }
        }
    }
}
