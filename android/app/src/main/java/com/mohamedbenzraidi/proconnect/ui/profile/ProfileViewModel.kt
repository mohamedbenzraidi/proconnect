package com.mohamedbenzraidi.proconnect.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mohamedbenzraidi.proconnect.appContainer
import com.mohamedbenzraidi.proconnect.data.ApiResult
import com.mohamedbenzraidi.proconnect.data.auth.AuthRepository
import com.mohamedbenzraidi.proconnect.data.profile.ProfileRepository
import com.mohamedbenzraidi.proconnect.data.remote.EducationDto
import com.mohamedbenzraidi.proconnect.data.remote.ExperienceDto
import com.mohamedbenzraidi.proconnect.data.remote.ProfileDto
import com.mohamedbenzraidi.proconnect.ui.common.refreshPhotos
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Formulaire ouvert en bas de l'écran. `null` dans Experience/Education = ajout. */
sealed interface ProfileEditor {
    data object About : ProfileEditor
    data object Skill : ProfileEditor
    data object Password : ProfileEditor
    data object DeleteAccount : ProfileEditor
    data class Experience(val existing: ExperienceDto?) : ProfileEditor
    data class Education(val existing: EducationDto?) : ProfileEditor
}

data class ProfileUiState(
    val isLoading: Boolean = true,
    val profile: ProfileDto? = null,
    val loadError: String? = null,
    val editor: ProfileEditor? = null,
    val isSaving: Boolean = false,
    val editError: String? = null,
    val editFieldErrors: Map<String, String> = emptyMap(),
    /** Confirmation brève affichée en bas de l'écran, consommée par [ProfileViewModel.messageShown]. */
    val message: String? = null,
)

/** Partagé par les onglets Accueil et Profil : le profil n'est chargé qu'une fois. */
class ProfileViewModel(
    private val profiles: ProfileRepository,
    private val auth: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            when (val result = profiles.load()) {
                is ApiResult.Success -> _uiState.update { it.copy(isLoading = false, profile = result.value) }
                is ApiResult.Failure -> _uiState.update { it.copy(isLoading = false, loadError = result.message) }
            }
        }
    }

    fun openEditor(editor: ProfileEditor) =
        _uiState.update { it.copy(editor = editor, editError = null, editFieldErrors = emptyMap()) }

    fun closeEditor() = _uiState.update { it.copy(editor = null, editError = null, editFieldErrors = emptyMap()) }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    fun saveAbout(headline: String, bio: String, location: String) {
        val profile = _uiState.value.profile ?: return
        write("Profil mis à jour.") { profiles.updateAbout(profile, headline, bio, location) }
    }

    fun addSkill(name: String) {
        if (name.isBlank()) {
            _uiState.update { it.copy(editFieldErrors = mapOf("name" to "Saisissez une compétence.")) }
            return
        }
        val exists = _uiState.value.profile?.skills.orEmpty().any { it.name.equals(name.trim(), ignoreCase = true) }
        if (exists) {
            _uiState.update { it.copy(editFieldErrors = mapOf("name" to "Cette compétence est déjà dans votre profil.")) }
            return
        }
        write("Compétence ajoutée.") { profiles.addSkill(name) }
    }

    /** [jpeg] vaut `null` quand l'image choisie n'a pas pu être lue. */
    fun savePhoto(jpeg: ByteArray?) {
        if (jpeg == null) _uiState.update { it.copy(message = "Cette image n'a pas pu être lue. Choisissez-en une autre.") }
        else write("Photo mise à jour.", onSuccess = ::refreshPhotos) { profiles.savePhoto(jpeg) }
    }

    fun removePhoto() = write("Photo retirée.", onSuccess = ::refreshPhotos) { profiles.removePhoto() }

    fun changePassword(current: String, new: String, confirmation: String) {
        val errors = buildMap {
            if (current.isEmpty()) put("currentPassword", "Saisissez votre mot de passe actuel.")
            if (new.length < 8) put("newPassword", "8 caractères minimum.")
            else if (new.length > 72) put("newPassword", "72 caractères au maximum.")
            else if (new == current) put("newPassword", "Choisissez un mot de passe différent de l'actuel.")
            if (confirmation != new) put("confirmation", "Les deux mots de passe ne sont pas identiques.")
        }
        if (errors.isNotEmpty()) return showFieldErrors(errors)
        val profile = _uiState.value.profile ?: return
        write("Mot de passe changé.") {
            when (val result = profiles.changePassword(current, new)) {
                is ApiResult.Success -> ApiResult.Success(profile)
                is ApiResult.Failure -> result
            }
        }
    }

    /** Une fois le compte supprimé, la session est effacée : l'app revient à la connexion. */
    fun deleteAccount(password: String) {
        if (password.isEmpty()) return showFieldErrors(mapOf("password" to "Saisissez votre mot de passe."))
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, editError = null, editFieldErrors = emptyMap()) }
        viewModelScope.launch {
            when (val result = profiles.deleteAccount(password)) {
                is ApiResult.Success -> auth.logout()
                is ApiResult.Failure -> _uiState.update { it.copy(isSaving = false, editError = result.message) }
            }
        }
    }

    fun removeSkill(id: String) = write("Compétence retirée.") { profiles.removeSkill(id) }

    fun saveExperience(experience: ExperienceDto) =
        write(if (experience.id == null) "Expérience ajoutée." else "Expérience modifiée.") { profiles.saveExperience(experience) }

    fun removeExperience(id: String) = write("Expérience supprimée.") { profiles.removeExperience(id) }

    fun saveEducation(education: EducationDto) =
        write(if (education.id == null) "Formation ajoutée." else "Formation modifiée.") { profiles.saveEducation(education) }

    fun removeEducation(id: String) = write("Formation supprimée.") { profiles.removeEducation(id) }

    /** Les erreurs de champ détectées dans le formulaire, avant tout envoi. */
    fun showFieldErrors(errors: Map<String, String>) = _uiState.update { it.copy(editFieldErrors = errors, editError = null) }

    fun logout() {
        viewModelScope.launch { auth.logout() }
    }

    private fun write(successMessage: String, onSuccess: () -> Unit = {}, call: suspend () -> ApiResult<ProfileDto>) {
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, editError = null, editFieldErrors = emptyMap()) }
        viewModelScope.launch {
            when (val result = call()) {
                is ApiResult.Success -> {
                    onSuccess()
                    _uiState.update { it.copy(isSaving = false, profile = result.value, editor = null, message = successMessage) }
                }
                is ApiResult.Failure -> _uiState.update {
                    // Sans formulaire ouvert (suppression d'une compétence), l'erreur passe par le message du bas.
                    if (it.editor == null) it.copy(isSaving = false, message = result.message)
                    else it.copy(isSaving = false, editError = result.message, editFieldErrors = result.fieldErrors)
                }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { ProfileViewModel(appContainer.profileRepository, appContainer.authRepository) }
        }
    }
}
