package com.mohamedbenzraidi.proconnect.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.data.remote.ProfileDto
import com.mohamedbenzraidi.proconnect.ui.common.StatusBarOverDarkContent
import com.mohamedbenzraidi.proconnect.ui.network.ConnectionBar
import com.mohamedbenzraidi.proconnect.ui.network.NetworkViewModel

/** Profil d'un autre membre (un candidat, par exemple) : même mise en page que le vôtre, sans modification. */
@Composable
fun MemberProfileScreen(
    viewModel: MemberProfileViewModel,
    network: NetworkViewModel,
    onBack: () -> Unit,
    onMessage: (userId: String, name: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsState()
    val networkState by network.uiState.collectAsState()

    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val profile = state.profile
        when {
            profile != null -> Column {
                Box(Modifier.weight(1f)) { MemberContent(profile, onBack) }
                ConnectionBar(networkState, network, profile.userId, profile.firstName,
                    onMessage = { onMessage(profile.userId, "${profile.firstName} ${profile.lastName}") })
            }
            state.isLoading -> {
                StatusBarOverDarkContent(overDark = false)
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
            else -> LoadError(state.loadError ?: "Ce profil n'a pas pu être chargé.", viewModel::load,
                Modifier.align(Alignment.Center))
        }
    }
}

@Composable
private fun MemberContent(profile: ProfileDto, onBack: () -> Unit) {
    val listState = rememberLazyListState()
    val headerGone by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    StatusBarOverDarkContent(overDark = !headerGone)
    val empty = profile.bio.isNullOrBlank() && profile.skills.isEmpty() && profile.experiences.isEmpty() &&
        profile.education.isEmpty()

    Box {
        LazyColumn(Modifier.fillMaxSize(), state = listState) {
            item {
                ProfileBand(profile, onAddHeadline = null) {
                    IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).offset(x = (-12).dp)) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Retour", tint = Color.White)
                    }
                }
            }
            if (empty) {
                item {
                    Text("${profile.firstName} n'a pas encore rempli son profil.", style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
                }
            }
            profile.bio?.takeIf { it.isNotBlank() }?.let { bio ->
                item { Section("À propos") { Text(bio, style = MaterialTheme.typography.bodyLarge) } }
            }
            if (profile.skills.isNotEmpty()) item { Section("Compétences") { SkillTags(profile.skills) } }
            if (profile.experiences.isNotEmpty()) {
                item { Section("Expériences") { ExperienceTimeline(profile.experiences, onClick = null) } }
            }
            if (profile.education.isNotEmpty()) {
                item { Section("Formation", showDivider = false) { EducationTimeline(profile.education, onClick = null) } }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
        if (headerGone) {
            Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
                .background(MaterialTheme.colorScheme.background))
        }
    }
}
