package com.mohamedbenzraidi.proconnect.ui.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.data.remote.ProfileAnalysisDto
import com.mohamedbenzraidi.proconnect.data.remote.ProfileDto
import com.mohamedbenzraidi.proconnect.data.remote.SkillDto
import com.mohamedbenzraidi.proconnect.ui.common.ErrorBanner
import com.mohamedbenzraidi.proconnect.ui.common.PrimaryButton
import com.mohamedbenzraidi.proconnect.ui.common.StatusBarOverDarkContent
import com.mohamedbenzraidi.proconnect.ui.profile.ProfileViewModel
import com.mohamedbenzraidi.proconnect.ui.profile.SkillTags

private const val HEADLINE_MAX = 255

/** Lecture du profil par Gemini : note, points forts, améliorations et titre proposé. */
@Composable
fun ProfileAnalysisScreen(viewModel: AiViewModel, profileViewModel: ProfileViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    StatusBarOverDarkContent(overDark = false)
    val answer = viewModel.uiState.collectAsState().value.analysis
    val profileState by profileViewModel.uiState.collectAsState()

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.statusBarsPadding().padding(start = 8.dp, top = 4.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour") }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Analyse de votre profil", style = MaterialTheme.typography.headlineMedium)
            val analysis = answer.value
            if (analysis == null) {
                Text("Gemini lit votre profil comme le ferait un recruteur, et vous dit quoi améliorer.",
                    style = MaterialTheme.typography.bodyLarge)
                Text("Votre titre, votre présentation, vos compétences, vos expériences et votre formation sont envoyés à Google pour cette analyse.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ErrorBanner(answer.error)
            when {
                answer.isLoading -> AiWaiting("Lecture de votre profil. Cela peut prendre une minute.")
                analysis == null -> PrimaryButton("Analyser mon profil", isLoading = false, onClick = viewModel::analyzeProfile)
            }
            if (analysis != null) {
                Analysis(analysis, profileState.profile, profileState.isSaving, onUseHeadline = { headline ->
                    profileState.profile?.let { profileViewModel.saveAbout(headline, it.bio.orEmpty(), it.location.orEmpty()) }
                })
                if (!answer.isLoading) {
                    Text("Le résultat change quand vous modifiez votre profil.", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = viewModel::analyzeProfile, modifier = Modifier.offset(x = (-12).dp)) {
                        Text("Analyser à nouveau")
                    }
                }
            }
        }
    }
}

@Composable
private fun Analysis(analysis: ProfileAnalysisDto, profile: ProfileDto?, isSaving: Boolean, onUseHeadline: (String) -> Unit) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text("${analysis.profileScore}", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
        Text(" sur 100", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp))
    }
    Points("Ce qui fonctionne", analysis.strengths)
    Points("À améliorer", analysis.improvements)

    analysis.suggestedHeadline?.trim()?.takeIf { it.isNotEmpty() && it.length <= HEADLINE_MAX }?.let { headline ->
        Block("Un titre plus parlant") {
            Text(headline, style = MaterialTheme.typography.bodyLarge)
            if (profile?.headline == headline) {
                Text("C'est votre titre actuel.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            } else {
                TextButton(onClick = { onUseHeadline(headline) }, enabled = profile != null && !isSaving,
                    modifier = Modifier.offset(x = (-12).dp)) { Text("Utiliser ce titre") }
            }
        }
    }
    if (analysis.missingSkills.isNotEmpty()) {
        Block("Compétences à apprendre") { SkillTags(analysis.missingSkills.map { SkillDto(name = it) }) }
    }
}

@Composable
private fun Points(title: String, points: List<String>) {
    if (points.isEmpty()) return
    Block(title) { points.forEach { Text(formatAnswer(it), style = MaterialTheme.typography.bodyLarge) } }
}

@Composable
private fun Block(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalDivider(Modifier.padding(bottom = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text(title, style = MaterialTheme.typography.titleLarge)
        content()
    }
}
