package com.mohamedbenzraidi.proconnect.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.ui.common.ErrorText
import com.mohamedbenzraidi.proconnect.ui.common.roleLabel

/** Accueil provisoire : sera remplacé par la navigation principale (profil, offres, réseau…). */
@Composable
fun HomeScreen(viewModel: HomeViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val profile = state.profile
        when {
            state.isLoading -> CircularProgressIndicator()
            profile != null -> {
                Text("Bonjour ${profile.firstName} 👋", style = MaterialTheme.typography.headlineMedium)
                Text(roleLabel(profile.role), style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary)
            }
            else -> {
                ErrorText(state.error)
                TextButton(onClick = viewModel::loadProfile) { Text("Réessayer") }
            }
        }

        OutlinedButton(onClick = viewModel::logout) { Text("Se déconnecter") }
    }
}
