package com.mohamedbenzraidi.proconnect.ui.register

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mohamedbenzraidi.proconnect.data.Role
import com.mohamedbenzraidi.proconnect.ui.auth.AuthHeader
import com.mohamedbenzraidi.proconnect.ui.common.ErrorBanner
import com.mohamedbenzraidi.proconnect.ui.common.FormField
import com.mohamedbenzraidi.proconnect.ui.common.PrimaryButton
import com.mohamedbenzraidi.proconnect.ui.common.roleLabel

@Composable
fun RegisterScreen(
    onNavigateToLogin: () -> Unit,
    viewModel: RegisterViewModel = viewModel(factory = RegisterViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsState()
    val enabled = !state.isLoading

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        AuthHeader(tagline = null, height = 132.dp, onBack = onNavigateToLogin)

        Column(
            Modifier.padding(horizontal = 24.dp, vertical = 28.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Créer un compte", style = MaterialTheme.typography.headlineSmall)

            Text("Vous êtes", style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                Modifier.selectableGroup().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RoleTile(Role.STUDENT, "Je cherche un stage ou un emploi", state.role, enabled, viewModel::onRoleChange,
                    Modifier.weight(1f).fillMaxHeight())
                RoleTile(Role.RECRUITER, "Je publie des offres et je rencontre des candidats", state.role, enabled,
                    viewModel::onRoleChange, Modifier.weight(1f).fillMaxHeight())
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 6.dp)) {
                FormField(state.firstName, viewModel::onFirstNameChange, "Prénom", state.fieldErrors["firstName"],
                    capitalization = KeyboardCapitalization.Words, modifier = Modifier.weight(1f), enabled = enabled)
                FormField(state.lastName, viewModel::onLastNameChange, "Nom", state.fieldErrors["lastName"],
                    capitalization = KeyboardCapitalization.Words, modifier = Modifier.weight(1f), enabled = enabled)
            }
            FormField(state.email, viewModel::onEmailChange, "Email", state.fieldErrors["email"],
                keyboardType = KeyboardType.Email, enabled = enabled)
            FormField(state.password, viewModel::onPasswordChange, "Mot de passe", state.fieldErrors["password"],
                isPassword = true, enabled = enabled,
                imeAction = ImeAction.Done, onImeAction = viewModel::submit)
            if (state.fieldErrors["password"] == null) {
                Text("8 caractères minimum.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
            }

            ErrorBanner(state.error)
            PrimaryButton("Créer mon compte", state.isLoading, viewModel::submit, Modifier.padding(top = 4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Déjà inscrit ?", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onNavigateToLogin, enabled = enabled) { Text("Se connecter") }
            }
        }
    }
}

@Composable
private fun RoleTile(
    role: Role,
    description: String,
    selected: Role,
    enabled: Boolean,
    onSelect: (Role) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSelected = role == selected
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isSelected) colors.primaryContainer else colors.surfaceContainerLowest,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) colors.primary else colors.outlineVariant),
        modifier = modifier.selectable(
            selected = isSelected,
            enabled = enabled,
            role = SemanticsRole.RadioButton,
            onClick = { onSelect(role) },
        ),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(roleLabel(role.name), style = MaterialTheme.typography.titleMedium,
                color = if (isSelected) colors.onPrimaryContainer else colors.onSurface)
            Text(description, style = MaterialTheme.typography.bodySmall,
                color = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant)
        }
    }
}
