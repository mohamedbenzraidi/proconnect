package com.mohamedbenzraidi.proconnect.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mohamedbenzraidi.proconnect.appContainer
import com.mohamedbenzraidi.proconnect.data.ApiResult
import com.mohamedbenzraidi.proconnect.data.auth.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
)

class LoginViewModel(private val repository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value, fieldErrors = it.fieldErrors - "email") }

    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, fieldErrors = it.fieldErrors - "password") }

    /** En cas de succès, la session est enregistrée et l'app bascule d'elle-même vers l'accueil. */
    fun submit() {
        val state = _uiState.value
        if (state.isLoading) return

        val errors = buildMap {
            if (state.email.isBlank()) put("email", "Saisissez votre email.")
            if (state.password.isBlank()) put("password", "Saisissez votre mot de passe.")
        }
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(fieldErrors = errors, error = null) }
            return
        }

        _uiState.update { it.copy(isLoading = true, error = null, fieldErrors = emptyMap()) }
        viewModelScope.launch {
            val result = repository.login(state.email, state.password)
            _uiState.update {
                when (result) {
                    is ApiResult.Success -> it.copy(isLoading = false)
                    is ApiResult.Failure -> it.copy(isLoading = false, error = result.message, fieldErrors = result.fieldErrors)
                }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { LoginViewModel(appContainer.authRepository) }
        }
    }
}
