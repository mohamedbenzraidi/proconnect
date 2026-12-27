package com.mohamedbenzraidi.proconnect.ui.network

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.ui.common.PrimaryButton

/** En bas du profil d'un membre : lui écrire, et l'action possible selon le lien existant. */
@Composable
fun ConnectionBar(
    state: NetworkUiState,
    viewModel: NetworkViewModel,
    memberId: String,
    firstName: String,
    onMessage: () -> Unit,
) {
    if (memberId == state.userId || state.isLoading) return
    var confirmRemoval by rememberSaveable { mutableStateOf(false) }

    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                when (val relation = state.relation(memberId)) {
                    Relation.None -> {
                        PrimaryButton("Ajouter à mon réseau", isLoading = memberId in state.busy,
                            onClick = { viewModel.connect(memberId) })
                        MessageButton(onMessage)
                    }
                    is Relation.Received -> {
                        PrimaryButton("Accepter la demande", isLoading = relation.connectionId in state.busy,
                            onClick = { viewModel.accept(relation.connectionId) })
                        TextButton(onClick = { viewModel.remove(relation.connectionId, "Demande refusée.") },
                            enabled = relation.connectionId !in state.busy, modifier = Modifier.fillMaxWidth()) { Text("Refuser") }
                        MessageButton(onMessage)
                    }
                    is Relation.Sent -> {
                        MessageButton(onMessage)
                        StatusRow("Demande envoyée", "Annuler", relation.connectionId !in state.busy) {
                            viewModel.remove(relation.connectionId, "Demande annulée.")
                        }
                    }
                    is Relation.Contact -> {
                        PrimaryButton("Envoyer un message", isLoading = false, onClick = onMessage)
                        StatusRow("Dans vos contacts", "Retirer", relation.connectionId !in state.busy) { confirmRemoval = true }
                        if (confirmRemoval) {
                            AlertDialog(
                                onDismissRequest = { confirmRemoval = false },
                                title = { Text("Retirer $firstName de vos contacts ?") },
                                text = { Text("Vous pourrez lui envoyer une nouvelle demande plus tard.") },
                                confirmButton = {
                                    TextButton(onClick = {
                                        confirmRemoval = false
                                        viewModel.remove(relation.connectionId, "Contact retiré.")
                                    }) { Text("Retirer") }
                                },
                                dismissButton = { TextButton(onClick = { confirmRemoval = false }) { Text("Annuler") } },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageButton(onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Text("Envoyer un message")
    }
}

@Composable
private fun StatusRow(status: String, action: String, enabled: Boolean, onAction: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(status, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = onAction, enabled = enabled) { Text(action) }
    }
}
