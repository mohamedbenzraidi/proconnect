package com.mohamedbenzraidi.proconnect.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mohamedbenzraidi.proconnect.appContainer
import com.mohamedbenzraidi.proconnect.data.ApiResult
import com.mohamedbenzraidi.proconnect.data.profile.ProfileRepository
import com.mohamedbenzraidi.proconnect.data.remote.ProfileDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MemberProfileUiState(val isLoading: Boolean = true, val profile: ProfileDto? = null, val loadError: String? = null)

/** Profil d'un autre membre, en lecture seule. */
class MemberProfileViewModel(private val userId: String, private val profiles: ProfileRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(MemberProfileUiState())
    val uiState: StateFlow<MemberProfileUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            when (val result = profiles.loadMember(userId)) {
                is ApiResult.Success -> _uiState.update { it.copy(isLoading = false, profile = result.value) }
                is ApiResult.Failure -> _uiState.update { it.copy(isLoading = false, loadError = result.message) }
            }
        }
    }

    companion object {
        fun factory(userId: String) = viewModelFactory {
            initializer { MemberProfileViewModel(userId, appContainer.profileRepository) }
        }
    }
}
