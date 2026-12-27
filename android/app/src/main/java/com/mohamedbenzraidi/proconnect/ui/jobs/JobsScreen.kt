package com.mohamedbenzraidi.proconnect.ui.jobs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.data.remote.ApplicationDto
import com.mohamedbenzraidi.proconnect.ui.common.ErrorBanner
import com.mohamedbenzraidi.proconnect.ui.common.StatusBarOverDarkContent

/** Onglet Offres : les offres et vos candidatures pour un étudiant, vos offres publiées pour un recruteur. */
@Composable
fun JobsScreen(
    viewModel: JobsViewModel,
    recommendations: RecommendationsViewModel,
    isRecruiter: Boolean,
    onOpenOffer: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    StatusBarOverDarkContent(overDark = false)
    val state by viewModel.uiState.collectAsState()

    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when {
            state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            isRecruiter -> RecruiterOffers(state, viewModel, onOpenOffer)
            else -> StudentOffers(state, viewModel, recommendations, onOpenOffer)
        }
    }
}

@Composable
private fun ScreenTitle(title: String, subtitle: String?) {
    Column(Modifier.statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        subtitle?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudentOffers(
    state: JobsUiState,
    viewModel: JobsViewModel,
    recommendations: RecommendationsViewModel,
    onOpenOffer: (String) -> Unit,
) {
    val recommended by recommendations.uiState.collectAsState()
    LaunchedEffect(Unit) { recommendations.load() }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Offres", null)
        PrimaryTabRow(
            selectedTabIndex = tab,
            containerColor = MaterialTheme.colorScheme.background,
            divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) },
        ) {
            listOf(
                "Pour vous",
                "Toutes",
                if (state.applications.isEmpty()) "Candidatures" else "Candidatures (${state.applications.size})",
            ).forEachIndexed { index, label ->
                Tab(selected = tab == index, onClick = { tab = index }, text = { Text(label, maxLines = 1) },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        PullToRefreshBox(
            isRefreshing = if (tab == 0) recommended.isRefreshing else state.isRefreshing,
            onRefresh = { if (tab == 0) recommendations.refresh() else viewModel.refresh() },
            modifier = Modifier.weight(1f),
        ) {
            when (tab) {
                0 -> RecommendedOffers(recommended, recommendations, onOpenOffer)
                1 -> OfferList(state, viewModel, onOpenOffer)
                else -> ApplicationList(state.applications, onOpenOffer) { tab = 1 }
            }
        }
    }
    PreferencesSheet(recommended, recommendations)
}

@Composable
private fun OfferList(state: JobsUiState, viewModel: JobsViewModel, onOpenOffer: (String) -> Unit) {
    val offers = state.visibleOffers
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp)) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::search,
                    placeholder = { Text("Poste, entreprise, ville ou compétence") },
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
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            ) {
                items(CONTRACT_TYPES) { type ->
                    FilterChip(
                        selected = state.contractFilter == type,
                        onClick = { viewModel.filterContract(if (state.contractFilter == type) null else type) },
                        label = { Text(contractLabel(type)) },
                        shape = MaterialTheme.shapes.small,
                    )
                }
            }
            state.loadError?.let { ErrorBanner(it, Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) }
        }

        if (offers.isEmpty()) {
            item {
                if (state.offers.isEmpty()) {
                    EmptyState("Aucune offre pour l'instant",
                        "Les stages et emplois publiés par les recruteurs apparaîtront ici. Tirez vers le bas pour actualiser.")
                } else {
                    EmptyState("Aucune offre ne correspond", "Essayez un autre mot ou retirez le filtre.") {
                        TextButton(onClick = { viewModel.search(""); viewModel.filterContract(null) }) {
                            Text("Voir toutes les offres")
                        }
                    }
                }
            }
        } else {
            item {
                Text(
                    if (offers.size == 1) "1 offre" else "${offers.size} offres",
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 4.dp),
                )
            }
            items(offers, key = { it.id }) { offer ->
                OfferRow(offer, onClick = { onOpenOffer(offer.id) },
                    status = state.applicationFor(offer.id)?.let { application -> { AppliedLine(application) } })
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ApplicationList(applications: List<ApplicationDto>, onOpenOffer: (String) -> Unit, onBrowse: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        if (applications.isEmpty()) {
            item {
                EmptyState("Pas encore de candidature",
                    "Quand vous postulez à une offre, vous suivez ici la réponse du recruteur.") {
                    TextButton(onClick = onBrowse) { Text("Parcourir les offres") }
                }
            }
        }
        items(applications, key = { it.id }) { application ->
            Column(Modifier.fillMaxWidth().clickable { onOpenOffer(application.opportunityId) }) {
                Row(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(application.opportunityTitle, style = MaterialTheme.typography.titleMedium)
                        Text(application.organization, style = MaterialTheme.typography.bodyMedium)
                        relativeDay(application.appliedAt)?.let {
                            Text("Envoyée $it", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.padding(start = 12.dp))
                    StatusTag(application.status)
                }
                HorizontalDivider(Modifier.padding(start = 24.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecruiterOffers(state: JobsUiState, viewModel: JobsViewModel, onOpenOffer: (String) -> Unit) {
    val pending = state.myOffers.sumOf { it.pendingCount ?: 0L }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ScreenTitle(
                "Vos offres",
                when {
                    state.myOffers.isEmpty() -> null
                    pending == 0L -> "Aucune candidature en attente."
                    pending == 1L -> "1 candidature attend votre réponse."
                    else -> "$pending candidatures attendent votre réponse."
                },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            PullToRefreshBox(isRefreshing = state.isRefreshing, onRefresh = viewModel::refresh, modifier = Modifier.weight(1f)) {
                LazyColumn(Modifier.fillMaxSize()) {
                    state.loadError?.let { item { ErrorBanner(it, Modifier.padding(24.dp)) } }
                    if (state.myOffers.isEmpty()) {
                        item {
                            EmptyState("Vous n'avez pas encore publié d'offre",
                                "Décrivez le poste, le lieu et les compétences recherchées. Les étudiants pourront postuler directement.")
                        }
                    }
                    items(state.myOffers, key = { it.id }) { offer ->
                        OfferRow(offer, onClick = { onOpenOffer(offer.id) }, status = {
                            val total = offer.applicationCount ?: 0L
                            val waiting = offer.pendingCount ?: 0L
                            Text(
                                applicantCountLabel(total, waiting),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (waiting > 0) FontWeight.SemiBold else FontWeight.Normal),
                                color = if (waiting > 0) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        })
                    }
                    item { Spacer(Modifier.height(96.dp)) }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { viewModel.openEditor(JobEditor.New) },
            icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
            text = { Text("Publier une offre") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        )
    }
}
