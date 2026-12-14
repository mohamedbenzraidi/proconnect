package com.mohamedbenzraidi.proconnect.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mohamedbenzraidi.proconnect.ui.auth.AuthHeader
import com.mohamedbenzraidi.proconnect.ui.common.ErrorBanner
import com.mohamedbenzraidi.proconnect.ui.common.FormField
import com.mohamedbenzraidi.proconnect.ui.common.PrimaryButton

@Composable
fun LoginScreen(
    onNavigateToRegister: () -> Unit,
    viewModel: LoginViewModel = viewModel(factory = LoginViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        AuthHeader(tagline = "Stages, emplois et contacts entre étudiants et recruteurs.", height = 220.dp)

        Column(
            Modifier.padding(horizontal = 24.dp, vertical = 28.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Connexion", style = MaterialTheme.typography.headlineSmall)

            FormField(state.email, viewModel::onEmailChange, "Email", state.fieldErrors["email"],
                keyboardType = KeyboardType.Email, enabled = !state.isLoading)
            FormField(state.password, viewModel::onPasswordChange, "Mot de passe", state.fieldErrors["password"],
                isPassword = true, enabled = !state.isLoading, imeAction = ImeAction.Done, onImeAction = viewModel::submit)

            ErrorBanner(state.error)
            PrimaryButton("Se connecter", state.isLoading, viewModel::submit, Modifier.padding(top = 4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Pas encore de compte ?", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onNavigateToRegister, enabled = !state.isLoading) { Text("Créer un compte") }
            }
        }
    }
}
