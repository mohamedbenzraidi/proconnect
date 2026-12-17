package com.mohamedbenzraidi.proconnect.ui.jobs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.data.remote.OpportunityRequest
import com.mohamedbenzraidi.proconnect.ui.common.ErrorBanner
import com.mohamedbenzraidi.proconnect.ui.common.FormField
import com.mohamedbenzraidi.proconnect.ui.common.PrimaryButton

private const val DESCRIPTION_MAX = 1000
private const val FIELD_MAX = 255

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
                listOf("title" to title, "organization" to organization, "location" to location).forEach { (key, value) ->
                    if (value.length > FIELD_MAX) put(key, "$FIELD_MAX caractères au maximum.")
                }
            }
            if (local.isNotEmpty()) return viewModel.showFieldErrors(local)
            viewModel.saveOffer(existing?.id, OpportunityRequest(
                title = title.trim(), organization = organization.trim(), description = description.trim(),
                location = location.trim(), employmentType = type,
                requiredSkills = skillList(skills).joinToString(", ").ifEmpty { null },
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
