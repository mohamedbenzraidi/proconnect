package com.mohamedbenzraidi.proconnect.ui.jobs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mohamedbenzraidi.proconnect.appContainer
import com.mohamedbenzraidi.proconnect.data.ApiResult
import com.mohamedbenzraidi.proconnect.data.jobs.RecommendationsRepository
import com.mohamedbenzraidi.proconnect.data.remote.CareerPreferencesDto
import com.mohamedbenzraidi.proconnect.data.remote.RecommendationDto
import com.mohamedbenzraidi.proconnect.data.remote.RecommendationPageDto
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RecommendationsUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val loadError: String? = null,
    /** Offres qui ont au moins un point commun avec le profil, la plus compatible d'abord. */
    val items: List<RecommendationDto> = emptyList(),
    val nextPage: Int? = null,
    val isLoadingMore: Boolean = false,
    val preferences: CareerPreferencesDto? = null,
    val isEditingPreferences: Boolean = false,
    val isSaving: Boolean = false,
    val editError: String? = null,
    val editFieldErrors: Map<String, String> = emptyMap(),
    val message: String? = null,
)

/** Offres « Pour vous » et préférences de recherche de l'étudiant connecté. */
class RecommendationsViewModel(private val recommendations: RecommendationsRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(RecommendationsUiState())
    val uiState: StateFlow<RecommendationsUiState> = _uiState.asStateFlow()
    private var loading: Job? = null

    /** Appelé à chaque affichage : le classement change avec le profil et les candidatures. L'ancienne liste reste visible. */
    fun load() {
        loading?.cancel()
        _uiState.update { it.copy(isLoading = it.items.isEmpty(), isLoadingMore = false) }
        loading = viewModelScope.launch {
            val page = async { recommendations.page(0) }
            val preferences = async { recommendations.preferences() }
            val pageResult = page.await()
            val preferencesResult = preferences.await()
            _uiState.update { state ->
                val loaded = when (pageResult) {
                    is ApiResult.Success -> state.with(pageResult.value, previous = emptyList()).copy(loadError = null)
                    is ApiResult.Failure -> state.copy(loadError = pageResult.message)
                }
                loaded.copy(isLoading = false, isRefreshing = false,
                    preferences = (preferencesResult as? ApiResult.Success)?.value ?: state.preferences)
            }
        }
    }

    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        load()
    }

    fun loadMore() {
        val page = _uiState.value.nextPage ?: return
        if (_uiState.value.isLoadingMore) return
        _uiState.update { it.copy(isLoadingMore = true) }
        loading = viewModelScope.launch {
            when (val result = recommendations.page(page)) {
                is ApiResult.Success -> _uiState.update { it.with(result.value, previous = it.items).copy(isLoadingMore = false) }
                is ApiResult.Failure -> _uiState.update { it.copy(isLoadingMore = false, message = result.message) }
            }
        }
    }

    fun editPreferences() = _uiState.update { it.copy(isEditingPreferences = true, editError = null, editFieldErrors = emptyMap()) }

    fun closePreferences() = _uiState.update { it.copy(isEditingPreferences = false) }

    fun showFieldErrors(errors: Map<String, String>) = _uiState.update { it.copy(editFieldErrors = errors, editError = null) }

    fun clearFieldError(field: String) = _uiState.update { it.copy(editFieldErrors = it.editFieldErrors - field) }

    fun savePreferences(preferences: CareerPreferencesDto) {
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, editError = null, editFieldErrors = emptyMap()) }
        viewModelScope.launch {
            when (val result = recommendations.savePreferences(preferences)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(isSaving = false, isEditingPreferences = false, preferences = result.value,
                            message = "Critères enregistrés.")
                    }
                    load()
                }
                is ApiResult.Failure -> _uiState.update { it.copy(isSaving = false, editError = result.message) }
            }
        }
    }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    /** Les offres arrivent triées : dès qu'une note tombe à zéro, la suite n'a plus rien en commun avec le profil. */
    private fun RecommendationsUiState.with(page: RecommendationPageDto, previous: List<RecommendationDto>): RecommendationsUiState {
        val relevant = page.items.filter { (it.match.score ?: 0.0) > 0.0 }
        return copy(
            items = (previous + relevant).distinctBy { it.opportunity.id },
            nextPage = (page.page + 1).takeIf { page.hasNext && relevant.size == page.items.size },
        )
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { RecommendationsViewModel(appContainer.recommendationsRepository) }
        }
    }
}
