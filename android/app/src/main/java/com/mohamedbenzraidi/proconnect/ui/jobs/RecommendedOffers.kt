package com.mohamedbenzraidi.proconnect.ui.jobs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.data.remote.CareerPreferencesDto
import com.mohamedbenzraidi.proconnect.data.remote.RecommendationDto
import com.mohamedbenzraidi.proconnect.ui.common.ErrorBanner
import kotlin.math.roundToInt

/** Onglet « Pour vous » : les critères de recherche, puis les offres de la plus à la moins compatible. */
@Composable
fun RecommendedOffers(state: RecommendationsUiState, viewModel: RecommendationsViewModel, onOpenOffer: (String) -> Unit) {
    if (state.isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        state.preferences?.let { item { PreferencesSummary(it, viewModel::editPreferences) } }
        state.loadError?.let { item { ErrorBanner(it, Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) } }

        if (state.items.isEmpty() && state.loadError == null) {
            item {
                EmptyState("Aucune offre proche de votre profil",
                    "Ajoutez vos compétences dans votre profil ou précisez vos critères : le classement se met à jour aussitôt.")
            }
        }
        items(state.items, key = { it.opportunity.id }) { item ->
            OfferRow(item.opportunity, onClick = { onOpenOffer(item.opportunity.id) }, status = { MatchLine(item) })
        }
        if (state.nextPage != null) {
            item {
                TextButton(onClick = viewModel::loadMore, enabled = !state.isLoadingMore,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(if (state.isLoadingMore) "Chargement…" else "Voir plus d'offres")
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

/** « 84 % compatible » et la première raison donnée par le backend. */
@Composable
fun MatchLine(item: RecommendationDto) {
    val score = item.match.score ?: return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("${score.roundToInt()} % compatible", style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary)
        item.reasons.firstOrNull()?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PreferencesSummary(preferences: CareerPreferencesDto, onEdit: () -> Unit) {
    val criteria = preferences.preferredEmploymentTypes.map(::contractLabel) + preferences.preferredLocations +
        preferences.preferredWorkArrangements.map(::arrangementLabel) + preferences.targetRoles + preferences.areasOfInterest
    Column {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (criteria.isEmpty()) "Que cherchez-vous ?" else "Vos critères", style = MaterialTheme.typography.titleSmall)
                Text(
                    if (criteria.isEmpty()) "Ville, contrat, métier : précisez-les pour un meilleur classement."
                    else criteria.joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onEdit) { Text(if (criteria.isEmpty()) "Préciser" else "Modifier") }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
