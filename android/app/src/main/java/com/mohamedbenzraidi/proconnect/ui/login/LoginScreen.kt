package com.mohamedbenzraidi.proconnect.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mohamedbenzraidi.proconnect.ui.common.ErrorText
import com.mohamedbenzraidi.proconnect.ui.common.FormField
import com.mohamedbenzraidi.proconnect.ui.common.SubmitButton

@Composable
fun LoginScreen(
    onNavigateToRegister: () -> Unit,
    viewModel: LoginViewModel = viewModel(factory = LoginViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("ProConnect", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
        Text("Connectez-vous à votre compte", style = MaterialTheme.typography.bodyLarge)

        FormField(state.email, viewModel::onEmailChange, "Email", state.fieldErrors["email"],
            keyboardType = KeyboardType.Email, enabled = !state.isLoading)
        FormField(state.password, viewModel::onPasswordChange, "Mot de passe", state.fieldErrors["password"],
            isPassword = true, enabled = !state.isLoading)

        ErrorText(state.error)
        SubmitButton("Se connecter", state.isLoading, viewModel::submit)

        TextButton(onClick = onNavigateToRegister, enabled = !state.isLoading) {
            Text("Pas de compte ? S'inscrire")
        }
    }
}
