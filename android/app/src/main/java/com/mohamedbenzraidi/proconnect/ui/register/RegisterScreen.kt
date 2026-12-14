package com.mohamedbenzraidi.proconnect.ui.register

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mohamedbenzraidi.proconnect.data.Role
import com.mohamedbenzraidi.proconnect.ui.common.ErrorText
import com.mohamedbenzraidi.proconnect.ui.common.FormField
import com.mohamedbenzraidi.proconnect.ui.common.SubmitButton
import com.mohamedbenzraidi.proconnect.ui.common.roleLabel

@Composable
fun RegisterScreen(
    onNavigateToLogin: () -> Unit,
    viewModel: RegisterViewModel = viewModel(factory = RegisterViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsState()
    val enabled = !state.isLoading

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Créer un compte", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FormField(state.firstName, viewModel::onFirstNameChange, "Prénom", state.fieldErrors["firstName"],
                modifier = Modifier.weight(1f), enabled = enabled)
            FormField(state.lastName, viewModel::onLastNameChange, "Nom", state.fieldErrors["lastName"],
                modifier = Modifier.weight(1f), enabled = enabled)
        }
        FormField(state.email, viewModel::onEmailChange, "Email", state.fieldErrors["email"],
            keyboardType = KeyboardType.Email, enabled = enabled)
        FormField(state.password, viewModel::onPasswordChange, "Mot de passe (8 caractères min.)",
            state.fieldErrors["password"], isPassword = true, enabled = enabled)

        Text("Je suis :", style = MaterialTheme.typography.titleSmall, modifier = Modifier.align(Alignment.Start))
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Role.entries.forEach { role ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.selectable(
                        selected = state.role == role,
                        onClick = { viewModel.onRoleChange(role) },
                        enabled = enabled,
                        role = SemanticsRole.RadioButton,
                    ),
                ) {
                    RadioButton(selected = state.role == role, onClick = null, enabled = enabled)
                    Text(roleLabel(role.name), modifier = Modifier.padding(start = 4.dp))
                }
            }
        }

        ErrorText(state.error)
        SubmitButton("Créer mon compte", state.isLoading, viewModel::submit)

        TextButton(onClick = onNavigateToLogin, enabled = enabled) {
            Text("Déjà un compte ? Se connecter")
        }
    }
}
