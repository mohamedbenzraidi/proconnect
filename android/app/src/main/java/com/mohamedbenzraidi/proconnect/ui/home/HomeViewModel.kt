package com.mohamedbenzraidi.proconnect.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mohamedbenzraidi.proconnect.appContainer
import com.mohamedbenzraidi.proconnect.data.ApiResult
import com.mohamedbenzraidi.proconnect.data.auth.AuthRepository
import com.mohamedbenzraidi.proconnect.data.auth.ProfileSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val profile: ProfileSummary? = null,
    val error: String? = null,
)

class HomeViewModel(private val repository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadProfile()
    }

    /** Un 401 ici efface la session (voir AuthInterceptor) : l'app revient alors à la connexion. */
    fun loadProfile() {
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = repository.currentProfile()
            _uiState.update {
                when (result) {
                    is ApiResult.Success -> it.copy(isLoading = false, profile = result.value)
                    is ApiResult.Failure -> it.copy(isLoading = false, error = result.message)
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch { repository.logout() }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { HomeViewModel(appContainer.authRepository) }
        }
    }
}
