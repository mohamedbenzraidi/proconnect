package com.mohamedbenzraidi.proconnect.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mohamedbenzraidi.proconnect.data.remote.EducationDto
import com.mohamedbenzraidi.proconnect.data.remote.ExperienceDto
import com.mohamedbenzraidi.proconnect.data.remote.ProfileDto
import com.mohamedbenzraidi.proconnect.data.remote.SkillDto
import com.mohamedbenzraidi.proconnect.ui.common.Avatar
import com.mohamedbenzraidi.proconnect.ui.common.ErrorBanner
import kotlinx.coroutines.launch
import com.mohamedbenzraidi.proconnect.ui.common.StatusBarOverDarkContent
import com.mohamedbenzraidi.proconnect.ui.common.roleLabel
import com.mohamedbenzraidi.proconnect.ui.theme.Ink
import com.mohamedbenzraidi.proconnect.ui.theme.Safran
import com.mohamedbenzraidi.proconnect.ui.theme.Zellige
import com.mohamedbenzraidi.proconnect.ui.theme.ZelligePattern

@Composable
fun ProfileScreen(viewModel: ProfileViewModel, onAnalyze: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }

    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val profile = state.profile
        when {
            profile != null -> ProfileContent(profile, state.isSaving, viewModel, onAnalyze)
            state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            else -> LoadError(state.loadError, viewModel::load, Modifier.align(Alignment.Center))
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    state.profile?.let { profile ->
        ProfileEditorSheet(state, profile, viewModel)
    }
}

@Composable
fun LoadError(message: String?, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    StatusBarOverDarkContent(overDark = false)
    Column(modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ErrorBanner(message ?: "Le profil n'a pas pu être chargé.")
        TextButton(onClick = onRetry) { Text("Réessayer") }
    }
}

@Composable
private fun ProfileContent(profile: ProfileDto, isSaving: Boolean, viewModel: ProfileViewModel, onAnalyze: () -> Unit) {
    val listState = rememberLazyListState()
    // Une fois le bandeau vert sorti de l'écran, la barre d'état passe sur fond papier.
    val headerGone by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    StatusBarOverDarkContent(overDark = !headerGone)

    Box {
    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        item { ProfileHeader(profile, viewModel, onAnalyze) }

        item {
            Section("À propos", actionLabel = "Modifier la présentation", actionIcon = Icons.Outlined.Edit,
                onAction = { viewModel.openEditor(ProfileEditor.About) }) {
                val bio = profile.bio
                if (bio.isNullOrBlank()) {
                    EmptyHint("Présentez-vous en quelques phrases : ce que vous faites, ce que vous cherchez.")
                } else {
                    Text(bio, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        item {
            Section("Compétences", actionLabel = "Ajouter une compétence", actionIcon = Icons.Outlined.Add,
                onAction = { viewModel.openEditor(ProfileEditor.Skill) }) {
                if (profile.skills.isEmpty()) {
                    EmptyHint("Ajoutez les outils et savoir-faire que vous maîtrisez.")
                } else {
                    SkillChips(profile, enabled = !isSaving, onRemove = viewModel::removeSkill)
                }
            }
        }

        item {
            Section("Expériences", actionLabel = "Ajouter une expérience", actionIcon = Icons.Outlined.Add,
                onAction = { viewModel.openEditor(ProfileEditor.Experience(null)) }) {
                if (profile.experiences.isEmpty()) {
                    EmptyHint("Stages, emplois, missions : ajoutez votre première expérience.")
                } else {
                    ExperienceTimeline(profile.experiences) { viewModel.openEditor(ProfileEditor.Experience(it)) }
                }
            }
        }

        item {
            Section("Formation", actionLabel = "Ajouter une formation", actionIcon = Icons.Outlined.Add,
                onAction = { viewModel.openEditor(ProfileEditor.Education(null)) }, showDivider = false) {
                if (profile.education.isEmpty()) {
                    EmptyHint("Ajoutez votre école ou votre diplôme en cours.")
                } else {
                    EducationTimeline(profile.education) { viewModel.openEditor(ProfileEditor.Education(it)) }
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
    }
    if (headerGone) {
        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
            .background(MaterialTheme.colorScheme.background))
    }
    }
}

@Composable
private fun ProfileHeader(profile: ProfileDto, viewModel: ProfileViewModel, onAnalyze: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { viewModel.savePhoto(readPhoto(context, uri)) }
    }
    val choosePhoto = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val hasPhoto = profile.avatarUrl != null

    ProfileBand(profile, onAddHeadline = { viewModel.openEditor(ProfileEditor.About) }, onPhoto = choosePhoto) {
                Box(Modifier.align(Alignment.TopEnd)) {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "Plus d'options", tint = Color.White)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Modifier la présentation") },
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            onClick = { menuOpen = false; viewModel.openEditor(ProfileEditor.About) },
                        )
                        DropdownMenuItem(
                            text = { Text(if (hasPhoto) "Changer la photo" else "Ajouter une photo") },
                            leadingIcon = { Icon(Icons.Outlined.PhotoCamera, contentDescription = null) },
                            onClick = { menuOpen = false; choosePhoto() },
                        )
                        if (hasPhoto) {
                            DropdownMenuItem(
                                text = { Text("Retirer la photo") },
                                leadingIcon = { Icon(Icons.Outlined.Close, contentDescription = null) },
                                onClick = { menuOpen = false; viewModel.removePhoto() },
                            )
                        }
                        if (profile.role == "STUDENT") {
                            DropdownMenuItem(
                                text = { Text("Analyser mon profil") },
                                leadingIcon = { Icon(Icons.Outlined.Insights, contentDescription = null) },
                                onClick = { menuOpen = false; onAnalyze() },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Changer le mot de passe") },
                            leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                            onClick = { menuOpen = false; viewModel.openEditor(ProfileEditor.Password) },
                        )
                        DropdownMenuItem(
                            text = { Text("Se déconnecter") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null) },
                            onClick = { menuOpen = false; viewModel.logout() },
                        )
                        DropdownMenuItem(
                            text = { Text("Supprimer mon compte", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            },
                            onClick = { menuOpen = false; viewModel.openEditor(ProfileEditor.DeleteAccount) },
                        )
                    }
                }
    }
}

/**
 * Bandeau vert du profil : nom, titre, rôle et ville. [topBar] place les boutons du haut
 * (menu ou retour) ; sans [onAddHeadline], un titre vide n'affiche rien.
 */
@Composable
internal fun ProfileBand(
    profile: ProfileDto,
    onAddHeadline: (() -> Unit)?,
    onPhoto: (() -> Unit)? = null,
    topBar: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    Box(Modifier.fillMaxWidth().background(Zellige)) {
        ZelligePattern(Modifier.matchParentSize())
        Column(Modifier.statusBarsPadding().padding(start = 24.dp, end = 8.dp, bottom = 28.dp)) {
            Box(Modifier.fillMaxWidth().padding(end = 0.dp).height(48.dp), content = topBar)

            Column(Modifier.padding(end = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val name = "${profile.firstName} ${profile.lastName}"
                Avatar(profile.userId, name, size = 84.dp,
                    modifier = if (onPhoto == null) Modifier else Modifier.clip(MaterialTheme.shapes.medium)
                        .clickable(onClickLabel = "Changer la photo", onClick = onPhoto))
                Text(name, style = MaterialTheme.typography.headlineMedium, color = Color.White,
                    modifier = Modifier.padding(top = 4.dp))
                val headline = profile.headline
                if (headline.isNullOrBlank()) {
                    if (onAddHeadline != null) Text(
                        if (profile.role == "RECRUITER") "Ajouter un titre, par exemple « Recruteur chez Atlas Digital »"
                        else "Ajouter un titre, par exemple « Étudiante en génie logiciel »",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.clickable(onClick = onAddHeadline),
                    )
                } else {
                    Text(headline, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.9f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Surface(color = Safran, contentColor = Ink, shape = MaterialTheme.shapes.extraSmall) {
                        Text(roleLabel(profile.role), style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                    profile.location?.takeIf { it.isNotBlank() }?.let { location ->
                        Spacer(Modifier.width(14.dp))
                        Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp))
                        Text(location, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun Section(
    title: String,
    actionLabel: String? = null,
    actionIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onAction: (() -> Unit)? = null,
    showDivider: Boolean = true,
    content: @Composable () -> Unit,
) {
    Column(Modifier.padding(start = 24.dp, end = 12.dp, top = 20.dp)) {
        Row(Modifier.height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (onAction != null && actionIcon != null) {
                IconButton(onClick = onAction) {
                    Icon(actionIcon, contentDescription = actionLabel, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Box(Modifier.padding(end = 12.dp, top = 4.dp, bottom = 20.dp)) { content() }
        if (showDivider) HorizontalDivider(Modifier.padding(end = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
internal fun EmptyHint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SkillChips(profile: ProfileDto, enabled: Boolean, onRemove: (String) -> Unit) {
    var pending by remember { mutableStateOf<SkillDto?>(null) }
    pending?.let { skill ->
        AlertDialog(
            onDismissRequest = { pending = null },
            text = { Text("Retirer « ${skill.name} » de vos compétences ?") },
            confirmButton = {
                TextButton(onClick = { pending = null; skill.id?.let(onRemove) }) { Text("Retirer") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Annuler") } },
        )
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        profile.skills.forEach { skill ->
            InputChip(
                selected = false,
                enabled = enabled,
                onClick = { pending = skill },
                label = { Text(skill.name) },
                trailingIcon = {
                    Icon(Icons.Outlined.Close, contentDescription = "Retirer ${skill.name}",
                        modifier = Modifier.size(InputChipDefaults.IconSize))
                },
                shape = MaterialTheme.shapes.small,
            )
        }
    }
}

/** Compétences d'un autre membre : étiquettes sans action. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SkillTags(skills: List<SkillDto>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        skills.forEach { skill ->
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Text(skill.name, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
            }
        }
    }
}

/** Expériences, poste actuel d'abord puis de la plus récente à la plus ancienne. */
@Composable
internal fun ExperienceTimeline(experiences: List<ExperienceDto>, onClick: ((ExperienceDto) -> Unit)?) {
    Timeline(
        experiences.sortedWith(compareByDescending<ExperienceDto> { it.isCurrent }.thenByDescending { it.startDate.orEmpty() }),
        isCurrent = { it.isCurrent },
    ) { experience ->
        TimelineEntry(
            title = experience.position,
            subtitle = experience.company,
            period = displayPeriod(experience.startDate, experience.endDate, experience.isCurrent),
            description = experience.description,
            onClick = onClick?.let { { it(experience) } },
        )
    }
}

@Composable
internal fun EducationTimeline(education: List<EducationDto>, onClick: ((EducationDto) -> Unit)?) {
    Timeline(education.sortedByDescending { it.startDate.orEmpty() }, isCurrent = { false }) { item: EducationDto ->
        TimelineEntry(
            title = listOfNotNull(item.degree, item.fieldOfStudy?.takeIf { it.isNotBlank() }).joinToString(", "),
            subtitle = item.institution,
            period = displayPeriod(item.startDate, item.endDate, isCurrent = false),
            description = null,
            onClick = onClick?.let { { it(item) } },
        )
    }
}

/** Parcours chronologique : un trait vertical, un point par étape, safran pour l'étape en cours. */
@Composable
private fun <T> Timeline(items: List<T>, isCurrent: (T) -> Boolean, entry: @Composable (T) -> Unit) {
    Column {
        items.forEachIndexed { index, item ->
            Row(Modifier.height(IntrinsicSize.Min)) {
                Box(Modifier.width(20.dp).fillMaxHeight()) {
                    if (index < items.lastIndex) {
                        Box(
                            Modifier.align(Alignment.TopCenter).padding(top = 14.dp).width(1.5.dp).fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outlineVariant),
                        )
                    }
                    val current = isCurrent(item)
                    Box(
                        Modifier.align(Alignment.TopCenter).padding(top = 6.dp).size(if (current) 11.dp else 9.dp)
                            .background(if (current) Safran else MaterialTheme.colorScheme.outline, CircleShape),
                    )
                }
                Box(Modifier.weight(1f).padding(start = 10.dp, bottom = if (index < items.lastIndex) 18.dp else 0.dp)) {
                    entry(item)
                }
            }
        }
    }
}

@Composable
private fun TimelineEntry(title: String, subtitle: String, period: String?, description: String?, onClick: (() -> Unit)?) {
    Column(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClickLabel = "Modifier", onClick = onClick) else Modifier),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        period?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        description?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp))
        }
    }
}
