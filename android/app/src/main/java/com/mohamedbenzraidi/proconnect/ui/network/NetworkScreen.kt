package com.mohamedbenzraidi.proconnect.ui.network

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.ui.common.ErrorBanner
import com.mohamedbenzraidi.proconnect.ui.common.StatusBarOverDarkContent
import com.mohamedbenzraidi.proconnect.ui.common.roleLabel
import com.mohamedbenzraidi.proconnect.ui.jobs.EmptyState
import com.mohamedbenzraidi.proconnect.ui.jobs.relativeDay

/** Onglet Réseau : demandes reçues, suggestions, contacts ; la recherche remplace ces listes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetworkScreen(viewModel: NetworkViewModel, onOpenMember: (String) -> Unit, modifier: Modifier = Modifier) {
    StatusBarOverDarkContent(overDark = false)
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { viewModel.load() }

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 12.dp)) {
            Text("Réseau", style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::search,
                placeholder = { Text("Nom, titre ou email") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = if (state.query.isNotEmpty()) {
                    { IconButton(onClick = { viewModel.search("") }) { Icon(Icons.Outlined.Close, "Effacer la recherche") } }
                } else null,
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            )
        }
        when {
            state.query.isNotBlank() -> SearchResults(state, viewModel, onOpenMember)
            state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else -> PullToRefreshBox(state.isRefreshing, viewModel::refresh, Modifier.weight(1f)) {
                NetworkLists(state, viewModel, onOpenMember)
            }
        }
    }
}

@Composable
private fun SearchResults(state: NetworkUiState, viewModel: NetworkViewModel, onOpenMember: (String) -> Unit) {
    val results = state.results
    LazyColumn(Modifier.fillMaxSize()) {
        when {
            state.query.trim().length < NetworkViewModel.MIN_QUERY -> item { Hint("Saisissez au moins deux lettres.") }
            state.searchError != null -> item { ErrorBanner(state.searchError, Modifier.padding(24.dp)) }
            results == null -> item { Hint("Recherche…") }
            results.isEmpty() -> item {
                EmptyState("Personne ne correspond", "Vérifiez l'orthographe ou essayez le métier de la personne.")
            }
            else -> items(results, key = { it.id }) { member ->
                PersonRow(
                    name = "${member.firstName} ${member.lastName}",
                    line = member.headline?.takeIf { it.isNotBlank() } ?: roleLabel(member.role),
                    detail = member.location,
                    onClick = { onOpenMember(member.id) },
                ) { RelationButton(state, viewModel, member.id) }
            }
        }
    }
}

@Composable
private fun NetworkLists(state: NetworkUiState, viewModel: NetworkViewModel, onOpenMember: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        state.loadError?.let { item { ErrorBanner(it, Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) } }

        if (state.received.isNotEmpty()) {
            section("Demandes reçues")
            items(state.received, key = { it.id }) { request ->
                Column {
                    PersonRow(request.senderName, relativeDay(request.createdAt)?.let { "Demande reçue $it" }, null,
                        onClick = { onOpenMember(request.senderId) }, showDivider = false)
                    val enabled = request.id !in state.busy
                    Row(Modifier.padding(start = 80.dp, end = 24.dp, bottom = 14.dp)) {
                        FilledTonalButton(onClick = { viewModel.accept(request.id) }, enabled = enabled,
                            shape = MaterialTheme.shapes.medium) { Text("Accepter") }
                        TextButton(onClick = { viewModel.remove(request.id, "Demande refusée.") }, enabled = enabled,
                            modifier = Modifier.padding(start = 8.dp)) { Text("Refuser") }
                    }
                    HorizontalDivider(Modifier.padding(start = 80.dp), color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }

        if (state.suggestions.isNotEmpty()) {
            section("Vous pourriez connaître")
            items(state.suggestions, key = { "s-${it.userId}" }) { member ->
                PersonRow(
                    name = "${member.firstName} ${member.lastName}",
                    line = member.headline,
                    detail = member.reasons.joinToString("\n").ifEmpty { null },
                    onClick = { onOpenMember(member.userId) },
                ) { RelationButton(state, viewModel, member.userId) }
            }
        }

        section("Vos contacts")
        if (state.contacts.isEmpty()) {
            item { Hint("Vos contacts apparaîtront ici une fois une demande acceptée.") }
        }
        items(state.contacts, key = { it.id }) { contact ->
            PersonRow(contact.otherName(state.userId), null, null, onClick = { onOpenMember(contact.otherId(state.userId)) })
        }

        if (state.sent.isNotEmpty()) {
            section("Demandes envoyées")
            items(state.sent, key = { it.id }) { request ->
                PersonRow(request.receiverName, relativeDay(request.createdAt)?.let { "Envoyée $it" }, null,
                    onClick = { onOpenMember(request.receiverId) }) {
                    TextButton(onClick = { viewModel.remove(request.id, "Demande annulée.") }, enabled = request.id !in state.busy) {
                        Text("Annuler")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

private fun LazyListScope.section(title: String) = item {
    Text(title, style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 4.dp))
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
}

@Composable
private fun RelationButton(state: NetworkUiState, viewModel: NetworkViewModel, memberId: String) {
    when (val relation = state.relation(memberId)) {
        Relation.None -> OutlinedButton(onClick = { viewModel.connect(memberId) }, enabled = memberId !in state.busy,
            shape = MaterialTheme.shapes.medium) { Text("Ajouter") }
        is Relation.Received -> FilledTonalButton(onClick = { viewModel.accept(relation.connectionId) },
            enabled = relation.connectionId !in state.busy, shape = MaterialTheme.shapes.medium) { Text("Accepter") }
        is Relation.Sent -> RelationLabel("Envoyée")
        is Relation.Contact -> RelationLabel("Contact")
    }
}

@Composable
private fun RelationLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PersonRow(
    name: String,
    line: String?,
    detail: String?,
    onClick: () -> Unit,
    showDivider: Boolean = true,
    action: @Composable (() -> Unit)? = null,
) {
    Column(Modifier.clickable(onClickLabel = "Voir le profil", onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Initials(name)
            Column(Modifier.weight(1f).padding(start = 14.dp, end = 12.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                line?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                detail?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            action?.invoke()
        }
        if (showDivider) HorizontalDivider(Modifier.padding(start = 80.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun Initials(name: String) {
    val initials = name.split(' ').filter { it.isNotBlank() }.let { parts ->
        listOfNotNull(parts.firstOrNull(), parts.drop(1).lastOrNull()).joinToString("") { it.take(1).uppercase() }
    }
    Box(
        Modifier.size(42.dp).background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.medium)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}
