package com.mohamedbenzraidi.proconnect.ui.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mohamedbenzraidi.proconnect.appContainer
import com.mohamedbenzraidi.proconnect.data.ApiResult
import com.mohamedbenzraidi.proconnect.data.Role
import com.mohamedbenzraidi.proconnect.data.auth.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RegisterUiState(
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val password: String = "",
    val role: Role = Role.STUDENT,
    val isLoading: Boolean = false,
    val error: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
)

class RegisterViewModel(private val repository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    // Les clés d'erreur reprennent les noms de champs du backend, pour afficher ses fieldErrors au même endroit.
    fun onFirstNameChange(value: String) = _uiState.update { it.copy(firstName = value, fieldErrors = it.fieldErrors - "firstName") }
    fun onLastNameChange(value: String) = _uiState.update { it.copy(lastName = value, fieldErrors = it.fieldErrors - "lastName") }
    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value, fieldErrors = it.fieldErrors - "email") }
    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, fieldErrors = it.fieldErrors - "password") }
    fun onRoleChange(value: Role) = _uiState.update { it.copy(role = value) }

    fun submit() {
        val state = _uiState.value
        if (state.isLoading) return

        val errors = validate(state)
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(fieldErrors = errors, error = null) }
            return
        }

        _uiState.update { it.copy(isLoading = true, error = null, fieldErrors = emptyMap()) }
        viewModelScope.launch {
            val result = repository.register(state.firstName, state.lastName, state.email, state.password, state.role)
            _uiState.update {
                when (result) {
                    is ApiResult.Success -> it.copy(isLoading = false)
                    is ApiResult.Failure -> it.copy(isLoading = false, error = result.message, fieldErrors = result.fieldErrors)
                }
            }
        }
    }

    /** Mêmes limites que `RegisterRequest` côté backend. */
    private fun validate(state: RegisterUiState): Map<String, String> = buildMap {
        if (state.firstName.isBlank()) put("firstName", "Saisissez votre prénom.")
        else if (state.firstName.trim().length > MAX_NAME) put("firstName", "$MAX_NAME caractères maximum.")
        if (state.lastName.isBlank()) put("lastName", "Saisissez votre nom.")
        else if (state.lastName.trim().length > MAX_NAME) put("lastName", "$MAX_NAME caractères maximum.")
        if (state.email.isBlank()) put("email", "Saisissez votre email.")
        if (state.password.length < MIN_PASSWORD) put("password", "$MIN_PASSWORD caractères minimum.")
        else if (state.password.length > MAX_PASSWORD) put("password", "$MAX_PASSWORD caractères maximum.")
    }

    companion object {
        private const val MAX_NAME = 100
        private const val MIN_PASSWORD = 8
        private const val MAX_PASSWORD = 72

        val Factory = viewModelFactory {
            initializer { RegisterViewModel(appContainer.authRepository) }
        }
    }
}
