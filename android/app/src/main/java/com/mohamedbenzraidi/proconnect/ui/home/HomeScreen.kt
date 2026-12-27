package com.mohamedbenzraidi.proconnect.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.data.remote.ProfileDto
import com.mohamedbenzraidi.proconnect.ui.common.StatusBarOverDarkContent
import com.mohamedbenzraidi.proconnect.data.remote.RecommendationDto
import com.mohamedbenzraidi.proconnect.ui.jobs.JobsUiState
import com.mohamedbenzraidi.proconnect.ui.jobs.MatchLine
import com.mohamedbenzraidi.proconnect.ui.jobs.RecommendationsUiState
import com.mohamedbenzraidi.proconnect.ui.network.NetworkUiState
import com.mohamedbenzraidi.proconnect.ui.profile.LoadError
import com.mohamedbenzraidi.proconnect.ui.profile.ProfileEditor
import com.mohamedbenzraidi.proconnect.ui.profile.ProfileViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class ProfileStep(val label: String, val done: Boolean, val editor: ProfileEditor)

/** Ce qu'il reste à remplir pour que le profil soit utile aux recruteurs (ou aux candidats). */
private fun profileSteps(profile: ProfileDto): List<ProfileStep> {
    val common = listOf(
        ProfileStep("Un titre qui dit ce que vous faites", !profile.headline.isNullOrBlank(), ProfileEditor.About),
        ProfileStep("Quelques phrases de présentation", !profile.bio.isNullOrBlank(), ProfileEditor.About),
    )
    return if (profile.role == "RECRUITER") {
        common + listOf(
            ProfileStep("Votre ville", !profile.location.isNullOrBlank(), ProfileEditor.About),
            ProfileStep("Votre poste actuel", profile.experiences.isNotEmpty(), ProfileEditor.Experience(null)),
        )
    } else {
        common + listOf(
            ProfileStep("Au moins trois compétences", profile.skills.size >= 3, ProfileEditor.Skill),
            ProfileStep("Une expérience, même courte", profile.experiences.isNotEmpty(), ProfileEditor.Experience(null)),
            ProfileStep("Votre formation", profile.education.isNotEmpty(), ProfileEditor.Education(null)),
        )
    }
}

@Composable
fun HomeScreen(
    viewModel: ProfileViewModel,
    jobs: JobsUiState,
    recommendations: RecommendationsUiState,
    network: NetworkUiState,
    unreadMessages: Long,
    onEditProfile: (ProfileEditor) -> Unit,
    onRefresh: () -> Unit,
    onOpenOffer: (String) -> Unit,
    onOpenJobs: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenMessages: () -> Unit,
    onAnalyze: () -> Unit,
    onOpenCoach: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StatusBarOverDarkContent(overDark = false)
    LaunchedEffect(Unit) { onRefresh() }
    val state by viewModel.uiState.collectAsState()
    val today = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)).replaceFirstChar { it.uppercase() }
    }

    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val profile = state.profile
        when {
            profile != null -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(today, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Bonjour ${profile.firstName}", style = MaterialTheme.typography.headlineMedium)
                val isRecruiter = profile.role == "RECRUITER"
                Waiting(unreadMessages, network.received.size, if (isRecruiter) jobs.myOffers.sumOf { it.pendingCount ?: 0L }.toInt() else 0,
                    onOpenMessages, onOpenNetwork, onOpenJobs)
                val steps = profileSteps(profile)
                if (steps.any { !it.done }) Checklist(steps, isRecruiter, onEditProfile)
                if (!isRecruiter) {
                    TopOffers(recommendations.items.take(3), onOpenOffer, onOpenJobs)
                    Preparation(onAnalyze, onOpenCoach)
                }
            }
            state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            else -> LoadError(state.loadError, viewModel::load, Modifier.align(Alignment.Center).statusBarsPadding())
        }
    }
}

@Composable
private fun Checklist(steps: List<ProfileStep>, isRecruiter: Boolean, onEditProfile: (ProfileEditor) -> Unit) {
    Text(
        if (isRecruiter) "Complétez votre profil pour que les candidats sachent qui les contacte."
        else "Complétez votre profil pour que les recruteurs vous trouvent.",
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(top = 18.dp, bottom = 10.dp),
    )
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            steps.forEachIndexed { index, step ->
                Row(
                    Modifier.fillMaxWidth()
                        .then(if (step.done) Modifier else Modifier.clickable(onClickLabel = "Compléter") { onEditProfile(step.editor) })
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (step.done) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                        contentDescription = if (step.done) "Fait" else "À faire",
                        tint = if (step.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        step.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (step.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f).padding(start = 14.dp),
                    )
                    if (!step.done) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (index < steps.lastIndex) {
                    HorizontalDivider(Modifier.padding(start = 52.dp), color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

/** Ce qui attend une réponse. Rien n'est affiché quand tout est à jour. */
@Composable
private fun Waiting(
    messages: Long,
    requests: Int,
    applications: Int,
    onOpenMessages: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenJobs: () -> Unit,
) {
    Column(Modifier.padding(top = 8.dp)) {
        if (messages > 0) {
            WaitingLine(if (messages == 1L) "1 message non lu" else "$messages messages non lus", onOpenMessages)
        }
        if (requests > 0) {
            WaitingLine(if (requests == 1) "1 demande de contact à traiter" else "$requests demandes de contact à traiter", onOpenNetwork)
        }
        if (applications > 0) {
            WaitingLine(if (applications == 1) "1 candidature à traiter" else "$applications candidatures à traiter", onOpenJobs)
        }
    }
}

@Composable
private fun WaitingLine(text: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}

/** Les offres les plus compatibles avec le profil. */
@Composable
private fun TopOffers(offers: List<RecommendationDto>, onOpenOffer: (String) -> Unit, onOpenJobs: () -> Unit) {
    if (offers.isEmpty()) return
    Row(Modifier.padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Offres pour vous", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = onOpenJobs) { Text("Tout voir") }
    }
    offers.forEachIndexed { index, item ->
        val offer = item.opportunity
        Column(Modifier.fillMaxWidth().clickable { onOpenOffer(offer.id) }.padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(offer.title, style = MaterialTheme.typography.titleMedium)
            Text("${offer.organization}, ${offer.location}", style = MaterialTheme.typography.bodyMedium)
            MatchLine(item)
        }
        if (index < offers.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Les deux aides à la carrière. */
@Composable
private fun Preparation(onAnalyze: () -> Unit, onOpenCoach: () -> Unit) {
    Text("Vous préparer", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 24.dp, bottom = 4.dp))
    PreparationRow("Analyser mon profil", "Vos points forts, ce qu'il faut améliorer et un titre proposé.", onAnalyze)
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    PreparationRow("Coach carrière", "Vos questions sur les entretiens et les candidatures.", onOpenCoach)
}

@Composable
private fun PreparationRow(title: String, text: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
