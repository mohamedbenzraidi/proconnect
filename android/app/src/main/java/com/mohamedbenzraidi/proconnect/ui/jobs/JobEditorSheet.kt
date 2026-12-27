package com.mohamedbenzraidi.proconnect.ui.jobs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.data.remote.OpportunityRequest
import com.mohamedbenzraidi.proconnect.ui.common.ErrorBanner
import com.mohamedbenzraidi.proconnect.ui.common.FormField
import com.mohamedbenzraidi.proconnect.ui.common.PrimaryButton
import java.time.Instant

private const val DESCRIPTION_MAX = 1000
private const val FIELD_MAX = 255
private val CRITERIA_FIELDS = setOf("preferredSkills", "minExperienceMonths", "requiredFieldOfStudy", "expiresAt")

/** Publication ou modification d'une offre. [onDeleted] quitte l'écran de l'offre supprimée. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobEditorSheet(viewModel: JobsViewModel, onDeleted: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    val editor = state.editor ?: return
    val existing = (editor as? JobEditor.Edit)?.offer

    ModalBottomSheet(
        onDismissRequest = viewModel::closeEditor,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        var title by rememberSaveable { mutableStateOf(existing?.title.orEmpty()) }
        var organization by rememberSaveable { mutableStateOf(existing?.organization.orEmpty()) }
        var location by rememberSaveable { mutableStateOf(existing?.location.orEmpty()) }
        var type by rememberSaveable { mutableStateOf(existing?.employmentType?.uppercase() ?: "STAGE") }
        var description by rememberSaveable { mutableStateOf(existing?.description.orEmpty()) }
        var skills by rememberSaveable { mutableStateOf(existing?.requiredSkills.orEmpty()) }
        var arrangement by rememberSaveable { mutableStateOf(existing?.workArrangement) }
        var preferredSkills by rememberSaveable { mutableStateOf(existing?.preferredSkills.orEmpty()) }
        var experience by rememberSaveable { mutableStateOf(existing?.minExperienceMonths?.toString().orEmpty()) }
        var education by rememberSaveable { mutableStateOf(existing?.requiredEducationLevel) }
        var field by rememberSaveable { mutableStateOf(existing?.requiredFieldOfStudy.orEmpty()) }
        var deadline by rememberSaveable { mutableStateOf(typedDeadline(existing?.expiresAt)) }
        var showCriteria by rememberSaveable {
            mutableStateOf(existing != null && listOf(existing.workArrangement, existing.preferredSkills, existing.minExperienceMonths,
                existing.requiredEducationLevel, existing.requiredFieldOfStudy, existing.expiresAt).any { it != null })
        }
        var deleteArmed by rememberSaveable { mutableStateOf(false) }
        val errors = state.editFieldErrors

        fun submit() {
            val local = buildMap {
                if (title.isBlank()) put("title", "Indiquez l'intitulé du poste.")
                if (organization.isBlank()) put("organization", "Indiquez l'entreprise.")
                if (location.isBlank()) put("location", "Indiquez la ville, ou « À distance ».")
                if (description.isBlank()) put("description", "Décrivez le poste et les missions.")
                if (description.length > DESCRIPTION_MAX) put("description", "$DESCRIPTION_MAX caractères au maximum.")
                if (skills.length > FIELD_MAX) put("requiredSkills", "$FIELD_MAX caractères au maximum.")
                if (preferredSkills.length > DESCRIPTION_MAX) put("preferredSkills", "$DESCRIPTION_MAX caractères au maximum.")
                if (experience.isNotBlank() && experience.trim().toIntOrNull()?.takeIf { it >= 0 } == null)
                    put("minExperienceMonths", "Indiquez un nombre de mois, par exemple 6.")
                if (field.length > FIELD_MAX) put("requiredFieldOfStudy", "$FIELD_MAX caractères au maximum.")
                if (deadline.isNotBlank()) {
                    val end = parseDeadline(deadline)
                    if (end == null) put("expiresAt", "Format attendu : JJ/MM/AAAA, par exemple 31/01/2027.")
                    else if (!end.isAfter(Instant.now())) put("expiresAt", "Choisissez une date à venir.")
                }
                listOf("title" to title, "organization" to organization, "location" to location).forEach { (key, value) ->
                    if (value.length > FIELD_MAX) put(key, "$FIELD_MAX caractères au maximum.")
                }
            }
            if (local.isNotEmpty()) {
                if (local.keys.any { it in CRITERIA_FIELDS }) showCriteria = true
                return viewModel.showFieldErrors(local)
            }
            viewModel.saveOffer(existing?.id, OpportunityRequest(
                title = title.trim(), organization = organization.trim(), description = description.trim(),
                location = location.trim(), employmentType = type,
                requiredSkills = skillList(skills).joinToString(", ").ifEmpty { null },
                minExperienceMonths = experience.trim().toIntOrNull(), requiredEducationLevel = education,
                requiredFieldOfStudy = field.trim().ifEmpty { null }, workArrangement = arrangement,
                preferredSkills = skillList(preferredSkills).joinToString(", ").ifEmpty { null },
                expiresAt = parseDeadline(deadline)?.toString(),
            ))
        }

        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(if (existing == null) "Publier une offre" else "Modifier l'offre", style = MaterialTheme.typography.titleLarge)

            FormField(title, { title = it; viewModel.clearFieldError("title") }, "Intitulé du poste", errors["title"],
                capitalization = KeyboardCapitalization.Sentences, placeholder = "Développeur Android en stage")
            FormField(organization, { organization = it; viewModel.clearFieldError("organization") }, "Entreprise", errors["organization"],
                capitalization = KeyboardCapitalization.Words)
            FormField(location, { location = it; viewModel.clearFieldError("location") }, "Ville", errors["location"],
                capitalization = KeyboardCapitalization.Words, placeholder = "Casablanca")

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Type de contrat", style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    CONTRACT_TYPES.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = type == option,
                            onClick = { type = option },
                            shape = SegmentedButtonDefaults.itemShape(index, CONTRACT_TYPES.size),
                        ) { Text(contractLabel(option)) }
                    }
                }
            }

            FormField(description, { description = it; viewModel.clearFieldError("description") }, "Le poste", errors["description"],
                singleLine = false, minLines = 5, capitalization = KeyboardCapitalization.Sentences,
                placeholder = "Missions, équipe, durée, date de début…")
            FormField(skills, { skills = it; viewModel.clearFieldError("requiredSkills") }, "Compétences demandées (facultatif)",
                errors["requiredSkills"] ?: errors["employmentType"],
                placeholder = "Kotlin, SQL, Git", capitalization = KeyboardCapitalization.Words)

            if (showCriteria) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mode de travail", style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        WORK_ARRANGEMENTS.forEachIndexed { index, option ->
                            SegmentedButton(
                                selected = arrangement == option,
                                onClick = { arrangement = if (arrangement == option) null else option },
                                shape = SegmentedButtonDefaults.itemShape(index, WORK_ARRANGEMENTS.size),
                                icon = {},
                            ) { Text(arrangementLabel(option), maxLines = 1) }
                        }
                    }
                }
                FormField(preferredSkills, { preferredSkills = it; viewModel.clearFieldError("preferredSkills") },
                    "Compétences appréciées", errors["preferredSkills"], capitalization = KeyboardCapitalization.Words,
                    placeholder = "Docker, Figma")
                EducationField(education, errors["requiredEducationLevel"]) { education = it }
                FormField(field, { field = it; viewModel.clearFieldError("requiredFieldOfStudy") }, "Domaine d'études",
                    errors["requiredFieldOfStudy"], capitalization = KeyboardCapitalization.Sentences, placeholder = "Génie logiciel")
                FormField(experience, { experience = it; viewModel.clearFieldError("minExperienceMonths") },
                    "Expérience minimale, en mois", errors["minExperienceMonths"], keyboardType = KeyboardType.Number)
                FormField(deadline, { deadline = it; viewModel.clearFieldError("expiresAt") }, "Date limite",
                    errors["expiresAt"], placeholder = "JJ/MM/AAAA")
            } else {
                TextButton(onClick = { showCriteria = true }, modifier = Modifier.offset(x = (-12).dp)) {
                    Text("Ajouter des critères pour mieux cibler")
                }
            }

            ErrorBanner(state.editError)
            PrimaryButton(if (existing == null) "Publier l'offre" else "Enregistrer", isLoading = state.isSaving,
                onClick = ::submit)

            if (existing != null) {
                TextButton(
                    onClick = { if (deleteArmed) viewModel.deleteOffer(existing.id, onDeleted) else deleteArmed = true },
                    enabled = !state.isSaving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (deleteArmed) "Confirmer la suppression" else "Supprimer l'offre",
                        color = MaterialTheme.colorScheme.error)
                }
                if (deleteArmed) {
                    Text("Les candidatures reçues pour cette offre seront supprimées aussi.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EducationField(level: String?, error: String?, onChange: (String?) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = level?.let(::educationLabel) ?: "Sans exigence",
            onValueChange = {},
            readOnly = true,
            label = { Text("Niveau d'études") },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            (listOf<String?>(null) + EDUCATION_LEVELS).forEach { option ->
                DropdownMenuItem(
                    text = { Text(option?.let(::educationLabel) ?: "Sans exigence") },
                    onClick = { onChange(option); expanded = false },
                )
            }
        }
    }
}
