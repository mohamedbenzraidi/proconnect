package com.mohamedbenzraidi.proconnect.ui.jobs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.data.remote.ApplicationDto
import com.mohamedbenzraidi.proconnect.data.remote.OpportunityDto

/** Étiquette du type de contrat : discrète, contour fin. */
@Composable
fun ContractTag(type: String) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Text(contractLabel(type), style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
    }
}

/** Statut d'une candidature : vert si acceptée, rouge si refusée, neutre en attente. */
@Composable
fun StatusTag(status: String) {
    val (container, content) = when (status) {
        "ACCEPTED" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        "REJECTED" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = MaterialTheme.shapes.extraSmall, color = container, contentColor = content) {
        Text(statusLabel(status), style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
    }
}

/** Lieu, type de contrat et date, sur une ligne. */
@Composable
fun OfferFacts(offer: OpportunityDto, datePrefix: String = "Publiée") {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp))
            Text(offer.location, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 3.dp, end = 10.dp).weight(1f, fill = false))
            ContractTag(offer.employmentType)
        }
        relativeDay(offer.createdAt)?.let {
            Text("$datePrefix $it", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp))
        }
    }
}

/** Une offre dans une liste : poste, entreprise, faits, et une ligne d'état facultative. */
@Composable
fun OfferRow(offer: OpportunityDto, onClick: () -> Unit, status: @Composable (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(offer.title, style = MaterialTheme.typography.titleMedium)
            Text(offer.organization, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.size(2.dp))
            OfferFacts(offer)
            status?.let { Spacer(Modifier.size(2.dp)); it() }
        }
        HorizontalDivider(Modifier.padding(start = 24.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
fun AppliedLine(application: ApplicationDto) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Vous avez postulé", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        StatusTag(application.status)
    }
}

@Composable
fun EmptyState(title: String, text: String, modifier: Modifier = Modifier, action: @Composable (() -> Unit)? = null) {
    Column(modifier.padding(horizontal = 24.dp, vertical = 40.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Le texte du bouton s'aligne sur le paragraphe au-dessus.
        action?.let { Spacer(Modifier.size(4.dp)); Box(Modifier.offset(x = (-12).dp)) { it() } }
    }
}
