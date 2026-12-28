package com.mohamedbenzraidi.proconnect.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.data.remote.EducationDto
import com.mohamedbenzraidi.proconnect.data.remote.ExperienceDto
import com.mohamedbenzraidi.proconnect.data.remote.ProfileDto
import com.mohamedbenzraidi.proconnect.ui.common.ErrorBanner
import com.mohamedbenzraidi.proconnect.ui.common.FormField
import com.mohamedbenzraidi.proconnect.ui.common.PrimaryButton

/** Feuille qui monte du bas avec le formulaire demandé. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileEditorSheet(state: ProfileUiState, profile: ProfileDto, viewModel: ProfileViewModel) {
    val editor = state.editor ?: return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = viewModel::closeEditor,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (editor) {
                ProfileEditor.About -> AboutForm(profile, state, viewModel)
                ProfileEditor.Skill -> SkillForm(state, viewModel)
                ProfileEditor.Password -> PasswordForm(state, viewModel)
                ProfileEditor.DeleteAccount -> DeleteAccountForm(profile, state, viewModel)
                is ProfileEditor.Experience -> ExperienceForm(editor.existing, state, viewModel)
                is ProfileEditor.Education -> EducationForm(editor.existing, state, viewModel)
            }
        }
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun AboutForm(profile: ProfileDto, state: ProfileUiState, viewModel: ProfileViewModel) {
    var headline by rememberSaveable { mutableStateOf(profile.headline.orEmpty()) }
    var location by rememberSaveable { mutableStateOf(profile.location.orEmpty()) }
    var bio by rememberSaveable { mutableStateOf(profile.bio.orEmpty()) }
    val errors = state.editFieldErrors

    SheetTitle("Présentation")
    FormField(headline, { headline = it }, "Titre", errors["headline"],
        placeholder = "Étudiante en génie logiciel", capitalization = KeyboardCapitalization.Sentences)
    FormField(location, { location = it }, "Ville", errors["location"],
        placeholder = "Casablanca", capitalization = KeyboardCapitalization.Words)
    FormField(bio, { bio = it }, "À propos", errors["bio"], singleLine = false, minLines = 4,
        capitalization = KeyboardCapitalization.Sentences)
    ErrorBanner(state.editError)
    PrimaryButton("Enregistrer", state.isSaving, { viewModel.saveAbout(headline, bio, location) })
}

@Composable
private fun PasswordForm(state: ProfileUiState, viewModel: ProfileViewModel) {
    // Pas de rememberSaveable : un mot de passe ne doit pas être écrit dans l'état sauvegardé par Android.
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val errors = state.editFieldErrors
    val submit = { viewModel.changePassword(current, new, confirmation) }

    SheetTitle("Changer le mot de passe")
    FormField(current, { current = it }, "Mot de passe actuel", errors["currentPassword"], isPassword = true)
    FormField(new, { new = it }, "Nouveau mot de passe", errors["newPassword"], isPassword = true)
    FormField(confirmation, { confirmation = it }, "Nouveau mot de passe, encore une fois", errors["confirmation"],
        isPassword = true, imeAction = ImeAction.Done, onImeAction = submit)
    ErrorBanner(state.editError)
    PrimaryButton("Changer le mot de passe", state.isSaving, submit)
}

@Composable
private fun DeleteAccountForm(profile: ProfileDto, state: ProfileUiState, viewModel: ProfileViewModel) {
    var password by remember { mutableStateOf("") }

    SheetTitle("Supprimer mon compte")
    Text(
        "Votre profil, vos contacts, vos messages et " +
            (if (profile.role == "RECRUITER") "vos offres, avec les candidatures reçues," else "vos candidatures") +
            " seront effacés. Il n'y a pas de retour en arrière.",
        style = MaterialTheme.typography.bodyLarge,
    )
    FormField(password, { password = it }, "Mot de passe", state.editFieldErrors["password"], isPassword = true,
        imeAction = ImeAction.Done)
    ErrorBanner(state.editError)
    DeleteButton("Supprimer mon compte", state.isSaving) { viewModel.deleteAccount(password) }
}

@Composable
private fun SkillForm(state: ProfileUiState, viewModel: ProfileViewModel) {
    var name by rememberSaveable { mutableStateOf("") }
    // Une seule question dans ce formulaire : le clavier s'ouvre directement.
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    SheetTitle("Nouvelle compétence")
    FormField(name, { name = it }, "Compétence", state.editFieldErrors["name"], placeholder = "Kotlin, SQL, gestion de projet…",
        capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done, onImeAction = { viewModel.addSkill(name) },
        modifier = Modifier.focusRequester(focus))
    ErrorBanner(state.editError)
    PrimaryButton("Ajouter", state.isSaving, { viewModel.addSkill(name) })
}

@Composable
private fun ExperienceForm(existing: ExperienceDto?, state: ProfileUiState, viewModel: ProfileViewModel) {
    var position by rememberSaveable { mutableStateOf(existing?.position.orEmpty()) }
    var company by rememberSaveable { mutableStateOf(existing?.company.orEmpty()) }
    var start by rememberSaveable { mutableStateOf(toTypedMonth(existing?.startDate)) }
    var end by rememberSaveable { mutableStateOf(toTypedMonth(existing?.endDate)) }
    var current by rememberSaveable { mutableStateOf(existing?.isCurrent ?: false) }
    var description by rememberSaveable { mutableStateOf(existing?.description.orEmpty()) }
    val errors = state.editFieldErrors

    SheetTitle(if (existing == null) "Nouvelle expérience" else "Modifier l'expérience")
    FormField(position, { position = it }, "Poste", errors["position"], placeholder = "Stagiaire développeur mobile",
        capitalization = KeyboardCapitalization.Sentences)
    FormField(company, { company = it }, "Entreprise", errors["company"], capitalization = KeyboardCapitalization.Words)
    MonthRange(start, { start = it }, end, { end = it }, errors, endEnabled = !current)
    Row(
        Modifier.toggleable(value = current, role = Role.Checkbox, onValueChange = { current = it }),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = current, onCheckedChange = null)
        Text("J'occupe ce poste actuellement", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp))
    }
    FormField(description, { description = it }, "Missions", errors["description"], singleLine = false, minLines = 3,
        capitalization = KeyboardCapitalization.Sentences)
    ErrorBanner(state.editError)
    PrimaryButton("Enregistrer", state.isSaving, {
        val dates = validateRange(start, if (current) "" else end)
        val required = buildMap {
            if (position.isBlank()) put("position", "Indiquez le poste.")
            if (company.isBlank()) put("company", "Indiquez l'entreprise.")
        }
        val fieldErrors = required + dates.errors
        if (fieldErrors.isNotEmpty()) {
            viewModel.showFieldErrors(fieldErrors)
        } else {
            viewModel.saveExperience(
                ExperienceDto(existing?.id, company.trim(), position.trim(), dates.start, dates.end, current,
                    description.trim().ifEmpty { null }),
            )
        }
    })
    existing?.id?.let { id -> DeleteButton("Supprimer cette expérience", state.isSaving) { viewModel.removeExperience(id) } }
}

@Composable
private fun EducationForm(existing: EducationDto?, state: ProfileUiState, viewModel: ProfileViewModel) {
    var degree by rememberSaveable { mutableStateOf(existing?.degree.orEmpty()) }
    var field by rememberSaveable { mutableStateOf(existing?.fieldOfStudy.orEmpty()) }
    var institution by rememberSaveable { mutableStateOf(existing?.institution.orEmpty()) }
    var start by rememberSaveable { mutableStateOf(toTypedMonth(existing?.startDate)) }
    var end by rememberSaveable { mutableStateOf(toTypedMonth(existing?.endDate)) }
    val errors = state.editFieldErrors

    SheetTitle(if (existing == null) "Nouvelle formation" else "Modifier la formation")
    FormField(degree, { degree = it }, "Diplôme", errors["degree"], placeholder = "Licence, Master, cycle ingénieur…",
        capitalization = KeyboardCapitalization.Sentences)
    FormField(field, { field = it }, "Domaine", errors["fieldOfStudy"], placeholder = "Informatique",
        capitalization = KeyboardCapitalization.Sentences)
    FormField(institution, { institution = it }, "École ou université", errors["institution"],
        capitalization = KeyboardCapitalization.Words)
    MonthRange(start, { start = it }, end, { end = it }, errors, endEnabled = true, endLabel = "Fin (ou prévue)")
    ErrorBanner(state.editError)
    PrimaryButton("Enregistrer", state.isSaving, {
        val dates = validateRange(start, end)
        val required = buildMap {
            if (degree.isBlank()) put("degree", "Indiquez le diplôme.")
            if (institution.isBlank()) put("institution", "Indiquez l'établissement.")
        }
        val fieldErrors = required + dates.errors
        if (fieldErrors.isNotEmpty()) {
            viewModel.showFieldErrors(fieldErrors)
        } else {
            viewModel.saveEducation(
                EducationDto(existing?.id, institution.trim(), degree.trim(), field.trim().ifEmpty { null }, dates.start, dates.end),
            )
        }
    })
    existing?.id?.let { id -> DeleteButton("Supprimer cette formation", state.isSaving) { viewModel.removeEducation(id) } }
}

@Composable
private fun MonthRange(
    start: String,
    onStart: (String) -> Unit,
    end: String,
    onEnd: (String) -> Unit,
    errors: Map<String, String>,
    endEnabled: Boolean,
    endLabel: String = "Fin",
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FormField(start, onStart, "Début", errors["startDate"], placeholder = "MM/AAAA",
            keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
        FormField(if (endEnabled) end else "", onEnd, endLabel, errors["endDate"], placeholder = "MM/AAAA",
            keyboardType = KeyboardType.Number, enabled = endEnabled, modifier = Modifier.weight(1f))
    }
}

private class DateCheck(val start: String?, val end: String?, val errors: Map<String, String>)

private fun validateRange(start: String, end: String): DateCheck {
    val parsedStart = parseTypedMonth(start)
    val parsedEnd = parseTypedMonth(end)
    val errors = buildMap {
        parsedStart.exceptionOrNull()?.let { put("startDate", it.message.orEmpty()) }
        parsedEnd.exceptionOrNull()?.let { put("endDate", it.message.orEmpty()) }
        if (isEmpty() && !isBefore(parsedStart.getOrNull(), parsedEnd.getOrNull())) {
            put("endDate", "La fin doit suivre le début.")
        }
    }
    return DateCheck(parsedStart.getOrNull(), parsedEnd.getOrNull(), errors)
}

/** Suppression en deux temps : le premier appui demande confirmation. */
@Composable
private fun DeleteButton(label: String, isSaving: Boolean, onConfirm: () -> Unit) {
    var armed by rememberSaveable { mutableStateOf(false) }
    TextButton(
        onClick = { if (armed) onConfirm() else armed = true },
        enabled = !isSaving,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (armed) "Confirmer la suppression" else label, color = MaterialTheme.colorScheme.error)
    }
}
