package com.mohamedbenzraidi.proconnect.ui.jobs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.data.remote.OpportunityDto
import com.mohamedbenzraidi.proconnect.ui.ai.AiAnswer
import com.mohamedbenzraidi.proconnect.ui.ai.AiViewModel
import com.mohamedbenzraidi.proconnect.ui.ai.OpinionSection
import com.mohamedbenzraidi.proconnect.ui.common.PrimaryButton
import com.mohamedbenzraidi.proconnect.ui.common.StatusBarOverDarkContent

/** Une offre en entier, avec l'action qui correspond à la personne qui la regarde. */
@Composable
fun JobDetailScreen(
    viewModel: JobsViewModel,
    matchViewModel: OfferMatchViewModel?,
    aiViewModel: AiViewModel?,
    offerId: String,
    userId: String,
    isRecruiter: Boolean,
    onBack: () -> Unit,
    onOpenApplicants: (String) -> Unit,
    onOpenOffer: (String) -> Unit,
    onOpenMember: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    StatusBarOverDarkContent(overDark = false)
    val state by viewModel.uiState.collectAsState()
    val offer = state.offer(offerId)
    LaunchedEffect(offerId) { viewModel.ensureOffer(offerId) }

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.statusBarsPadding().padding(start = 8.dp, top = 4.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour") }
        }
        if (offer == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            val extra = matchViewModel?.uiState?.collectAsState()?.value
            val opinion = aiViewModel?.uiState?.collectAsState()?.value?.opinions?.get(offer.id)
            OfferBody(offer, extra, onOpenOffer, onOpenRecruiter = offer.recruiterId?.takeIf { it != userId }?.let { { onOpenMember(it) } }) {
                aiViewModel?.let { ai -> OpinionSection(opinion ?: AiAnswer(), onAsk = { ai.askOpinion(offer.id) }) }
            }
        }

        val isOwner = offer.recruiterId == userId
        when {
            isOwner -> OwnerActions(offer, onEdit = { viewModel.openEditor(JobEditor.Edit(offer)) },
                onOpenApplicants = { onOpenApplicants(offer.id) })
            !isRecruiter -> ApplyBar(offer, state, onApply = { viewModel.apply(offer.id) })
        }
    }
}

@Composable
private fun OfferBody(offer: OpportunityDto, extra: OfferMatchUiState?, onOpenOffer: (String) -> Unit, onOpenRecruiter: (() -> Unit)?,
                      opinion: @Composable () -> Unit) {
    Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp)) {
        Text(offer.title, style = MaterialTheme.typography.headlineMedium)
        Text(offer.organization, style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
        OfferFacts(offer)
        if (onOpenRecruiter != null && offer.recruiterName != null) {
            TextButton(onClick = onOpenRecruiter, modifier = Modifier.padding(top = 6.dp).offset(x = (-12).dp)) {
                Text("Publiée par ${offer.recruiterName}")
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 24.dp), color = MaterialTheme.colorScheme.outlineVariant)

        extra?.match?.let { MatchSection(it) }
        opinion()

        Text("Le poste", style = MaterialTheme.typography.titleLarge)
        Text(offer.description, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 10.dp))

        SkillSection("Compétences demandées", skillList(offer.requiredSkills))
        SkillSection("Compétences appréciées", skillList(offer.preferredSkills))
        Requirements(offer)
        SimilarOffers(extra?.similar.orEmpty(), onOpenOffer)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SkillSection(title: String, skills: List<String>) {
    if (skills.isEmpty()) return
    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 28.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 12.dp),
    ) {
        skills.forEach { skill ->
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Text(skill, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
            }
        }
    }
}

/** Critères facultatifs renseignés par le recruteur. */
@Composable
private fun Requirements(offer: OpportunityDto) {
    val rows = listOfNotNull(
        offer.workArrangement?.let { "Mode de travail" to arrangementLabel(it) },
        offer.minExperienceMonths?.let { "Expérience" to monthsLabel(it) },
        offer.requiredEducationLevel?.let { "Niveau d'études" to educationLabel(it) },
        offer.requiredFieldOfStudy?.takeIf { it.isNotBlank() }?.let { "Domaine d'études" to it },
        deadlineLabel(offer.expiresAt)?.let { "Date limite" to it },
    )
    if (rows.isEmpty()) return
    Text("Critères", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 28.dp, bottom = 8.dp))
    rows.forEach { (label, value) ->
        Row(Modifier.padding(vertical = 4.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(140.dp))
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun BottomBar(content: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
        }
    }
}

@Composable
private fun ApplyBar(offer: OpportunityDto, state: JobsUiState, onApply: () -> Unit) {
    val application = state.applicationFor(offer.id)
    var confirming by rememberSaveable { mutableStateOf(false) }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("Postuler à cette offre ?") },
            text = { Text("${offer.organization} verra votre profil et pourra accepter ou refuser votre candidature.") },
            confirmButton = { TextButton(onClick = { confirming = false; onApply() }) { Text("Postuler") } },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text("Annuler") } },
        )
    }

    BottomBar {
        if (application == null && !offer.isOpen()) {
            Text("Cette offre n'accepte plus de candidatures.", style = MaterialTheme.typography.bodyLarge)
        } else if (application == null) {
            PrimaryButton("Postuler", isLoading = state.applyingTo == offer.id, onClick = { confirming = true })
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Candidature envoyée", style = MaterialTheme.typography.titleMedium)
                    relativeDay(application.appliedAt)?.let {
                        Text(it.replaceFirstChar(Char::titlecase), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                StatusTag(application.status)
            }
        }
    }
}

@Composable
private fun OwnerActions(offer: OpportunityDto, onEdit: () -> Unit, onOpenApplicants: () -> Unit) {
    BottomBar {
        val total = offer.applicationCount ?: 0L
        PrimaryButton(
            if (total == 0L) "Voir les candidatures" else "Voir les candidatures ($total)",
            isLoading = false, onClick = onOpenApplicants,
        )
        OutlinedButton(onClick = onEdit, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
            Text("Modifier l'offre")
        }
    }
}
