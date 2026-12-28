package com.mohamedbenzraidi.proconnect.ui.jobs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.data.remote.ApplicationDto
import com.mohamedbenzraidi.proconnect.data.remote.OpportunityDto
import com.mohamedbenzraidi.proconnect.ui.common.Avatar
import com.mohamedbenzraidi.proconnect.ui.common.ErrorBanner
import com.mohamedbenzraidi.proconnect.ui.common.StatusBarOverDarkContent

/** Les personnes qui ont postulé à une offre, avec la réponse à leur donner. */
@Composable
fun ApplicantsScreen(
    viewModel: ApplicantsViewModel,
    offer: OpportunityDto?,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onDecided: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StatusBarOverDarkContent(overDark = false)
    val state by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var pending by remember { mutableStateOf<Pair<ApplicationDto, Boolean>?>(null) }

    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it); viewModel.messageShown() }
    }

    pending?.let { (application, accept) ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(if (accept) "Accepter la candidature ?" else "Refuser la candidature ?") },
            text = { Text("${application.applicantName} recevra une notification. Cette réponse ne pourra plus être changée.") },
            confirmButton = {
                TextButton(onClick = { pending = null; viewModel.decide(application.id, accept, onDecided) }) {
                    Text(if (accept) "Accepter" else "Refuser")
                }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Annuler") } },
        )
    }

    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.statusBarsPadding().padding(start = 8.dp, top = 4.dp)) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour") }
            }
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 16.dp)) {
                Text("Candidatures", style = MaterialTheme.typography.headlineMedium)
                offer?.let {
                    Text("${it.title}, ${it.organization}", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                state.loadError != null -> Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ErrorBanner(state.loadError)
                    TextButton(onClick = viewModel::load) { Text("Réessayer") }
                }
                state.applicants.isEmpty() -> EmptyState("Personne n'a encore postulé",
                    "Les candidatures à cette offre apparaîtront ici, avec le profil de chaque personne.")
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    items(state.applicants, key = { it.id }) { application ->
                        ApplicantRow(
                            application,
                            isDeciding = state.deciding == application.id,
                            onOpenProfile = { onOpenProfile(application.applicantId) },
                            onDecide = { accept -> pending = application to accept },
                        )
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun ApplicantRow(
    application: ApplicationDto,
    isDeciding: Boolean,
    onOpenProfile: () -> Unit,
    onDecide: (accept: Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.clickable(onClickLabel = "Voir le profil", onClick = onOpenProfile)
            .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = if (application.status == "PENDING") 8.dp else 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(application.applicantId, application.applicantName)
                Text(application.applicantName, style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                StatusTag(application.status)
            }
            relativeDay(application.appliedAt)?.let {
                Text("A postulé $it", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
            }
            Text("Voir le profil", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp))
        }
        if (application.status == "PENDING") {
            Row(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp)) {
                OutlinedButton(onClick = { onDecide(false) }, enabled = !isDeciding, shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)) { Text("Refuser") }
                Spacer(Modifier.width(12.dp))
                FilledTonalButton(onClick = { onDecide(true) }, enabled = !isDeciding, shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)) { Text("Accepter") }
            }
        }
        HorizontalDivider(Modifier.padding(start = 24.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}
