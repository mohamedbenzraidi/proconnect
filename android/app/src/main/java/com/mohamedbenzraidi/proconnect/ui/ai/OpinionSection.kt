package com.mohamedbenzraidi.proconnect.ui.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.data.remote.OfferOpinionDto
import com.mohamedbenzraidi.proconnect.ui.common.ErrorBanner

/** Avis rédigé par Gemini sur l'offre, à la demande. Complète la note de compatibilité, sans en afficher une seconde. */
@Composable
fun OpinionSection(answer: AiAnswer<OfferOpinionDto>, onAsk: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("L'avis de Gemini", style = MaterialTheme.typography.titleLarge)
        val opinion = answer.value
        if (opinion != null) {
            opinion.summary?.takeIf { it.isNotBlank() }?.let { Text(formatAnswer(it), style = MaterialTheme.typography.bodyLarge) }
            opinion.recommendation?.takeIf { it.isNotBlank() }?.let {
                Text("Son conseil", style = MaterialTheme.typography.titleMedium)
                Text(formatAnswer(it), style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            Text("Vos atouts pour ce poste et comment préparer votre candidature. Votre titre, vos compétences et vos expériences sont envoyés à Google.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ErrorBanner(answer.error)
            if (answer.isLoading) AiWaiting("Comparaison en cours. Cela peut prendre une minute.")
            else OutlinedButton(onClick = onAsk, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                Text("Demander un avis")
            }
        }
        HorizontalDivider(Modifier.padding(top = 12.dp, bottom = 24.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}
