package com.mohamedbenzraidi.proconnect.ui.jobs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.data.remote.CareerPreferencesDto
import com.mohamedbenzraidi.proconnect.ui.common.ErrorBanner
import com.mohamedbenzraidi.proconnect.ui.common.FormField
import com.mohamedbenzraidi.proconnect.ui.common.PrimaryButton

private const val ITEM_MAX = 100

/** Critères de recherche de l'étudiant. Tous sont facultatifs. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreferencesSheet(state: RecommendationsUiState, viewModel: RecommendationsViewModel) {
    if (!state.isEditingPreferences) return
    val current = state.preferences ?: return

    ModalBottomSheet(
        onDismissRequest = viewModel::closePreferences,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        var contracts by rememberSaveable { mutableStateOf(current.preferredEmploymentTypes) }
        var arrangements by rememberSaveable { mutableStateOf(current.preferredWorkArrangements) }
        var locations by rememberSaveable { mutableStateOf(current.preferredLocations.joinToString(", ")) }
        var roles by rememberSaveable { mutableStateOf(current.targetRoles.joinToString(", ")) }
        var interests by rememberSaveable { mutableStateOf(current.areasOfInterest.joinToString(", ")) }
        val errors = state.editFieldErrors

        fun submit() {
            val local = buildMap {
                fun check(field: String, text: String, max: Int) {
                    val items = skillList(text)
                    if (items.size > max) put(field, "$max au maximum.")
                    else if (items.any { it.length > ITEM_MAX }) put(field, "$ITEM_MAX caractères au maximum par élément.")
                }
                check("locations", locations, max = 20)
                check("roles", roles, max = 20)
                check("interests", interests, max = 30)
            }
            if (local.isNotEmpty()) return viewModel.showFieldErrors(local)
            viewModel.savePreferences(CareerPreferencesDto(
                preferredLocations = skillList(locations), preferredEmploymentTypes = contracts,
                preferredWorkArrangements = arrangements, targetRoles = skillList(roles), areasOfInterest = skillList(interests),
            ))
        }

        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Vos critères de recherche", style = MaterialTheme.typography.titleLarge)
                Text("Ils classent les offres « Pour vous ». Séparez plusieurs réponses par des virgules.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ChipChoice("Type de contrat", CONTRACT_TYPES, contracts, ::contractLabel) { contracts = it }
            ChipChoice("Mode de travail", WORK_ARRANGEMENTS, arrangements, ::arrangementLabel) { arrangements = it }
            FormField(locations, { locations = it; viewModel.clearFieldError("locations") }, "Villes", errors["locations"],
                capitalization = KeyboardCapitalization.Words, placeholder = "Rabat, Casablanca")
            FormField(roles, { roles = it; viewModel.clearFieldError("roles") }, "Métiers visés", errors["roles"],
                capitalization = KeyboardCapitalization.Sentences, placeholder = "Développeur Android, Data analyst")
            FormField(interests, { interests = it; viewModel.clearFieldError("interests") }, "Domaines qui vous intéressent",
                errors["interests"], capitalization = KeyboardCapitalization.Sentences, placeholder = "Mobile, Santé, Finance")
            ErrorBanner(state.editError)
            PrimaryButton("Enregistrer", isLoading = state.isSaving, onClick = ::submit)
        }
    }
}

@Composable
private fun ChipChoice(title: String, options: List<String>, selected: List<String>, label: (String) -> String, onChange: (List<String>) -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                FilterChip(
                    selected = option in selected,
                    onClick = { onChange(if (option in selected) selected - option else selected + option) },
                    label = { Text(label(option)) },
                    shape = MaterialTheme.shapes.small,
                )
            }
        }
    }
}
