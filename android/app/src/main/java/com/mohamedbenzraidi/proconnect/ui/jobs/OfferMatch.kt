package com.mohamedbenzraidi.proconnect.ui.jobs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mohamedbenzraidi.proconnect.appContainer
import com.mohamedbenzraidi.proconnect.data.ApiResult
import com.mohamedbenzraidi.proconnect.data.jobs.RecommendationsRepository
import com.mohamedbenzraidi.proconnect.data.remote.OpportunityDto
import com.mohamedbenzraidi.proconnect.data.remote.RecommendationDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class OfferMatchUiState(val match: RecommendationDto? = null, val similar: List<OpportunityDto> = emptyList())

/** Compatibilité et offres proches. Complément du détail : en cas d'échec, l'offre reste lisible sans ces sections. */
class OfferMatchViewModel(offerId: String, recommendations: RecommendationsRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(OfferMatchUiState())
    val uiState: StateFlow<OfferMatchUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            (recommendations.match(offerId) as? ApiResult.Success)?.let { r -> _uiState.update { it.copy(match = r.value) } }
        }
        viewModelScope.launch {
            (recommendations.similar(offerId) as? ApiResult.Success)?.let { r -> _uiState.update { it.copy(similar = r.value) } }
        }
    }

    companion object {
        fun factory(offerId: String) = viewModelFactory {
            initializer { OfferMatchViewModel(offerId, appContainer.recommendationsRepository) }
        }
    }
}

/** Note globale, note de chaque critère évalué, puis les raisons. */
@Composable
fun MatchSection(item: RecommendationDto) {
    val score = item.match.score ?: return
    val criteria = listOf(
        "Compétences" to item.match.skills, "Expérience" to item.match.experience,
        "Formation" to item.match.education, "Vos critères" to item.match.preferences,
    ).mapNotNull { (label, criterion) -> criterion?.score?.let { label to it } }

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Votre compatibilité", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Text("${score.roundToInt()} %", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        }
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            criteria.forEach { (label, value) -> CriterionBar(label, value) }
        }
        Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item.reasons.forEach {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 24.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun CriterionBar(label: String, value: Double) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(108.dp))
        LinearProgressIndicator(
            progress = { (value / 100).toFloat() },
            modifier = Modifier.weight(1f).height(6.dp),
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            strokeCap = StrokeCap.Butt,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        Text("${value.roundToInt()} %", style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(start = 12.dp).width(44.dp))
    }
}

@Composable
fun SimilarOffers(offers: List<OpportunityDto>, onOpenOffer: (String) -> Unit) {
    if (offers.isEmpty()) return
    Column {
        HorizontalDivider(Modifier.padding(top = 28.dp, bottom = 24.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text("Offres proches", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 4.dp))
        offers.forEach { offer ->
            Column(Modifier.fillMaxWidth().clickable { onOpenOffer(offer.id) }.padding(vertical = 10.dp)) {
                Text(offer.title, style = MaterialTheme.typography.titleMedium)
                Text("${offer.organization}, ${offer.location}", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
