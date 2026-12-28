package com.mohamedbenzraidi.proconnect.ui.main

import android.net.Uri
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.first
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mohamedbenzraidi.proconnect.ui.jobs.ApplicantsScreen
import com.mohamedbenzraidi.proconnect.ui.jobs.ApplicantsViewModel
import com.mohamedbenzraidi.proconnect.ui.jobs.JobDetailScreen
import com.mohamedbenzraidi.proconnect.ui.jobs.JobEditorSheet
import com.mohamedbenzraidi.proconnect.ui.jobs.JobsScreen
import com.mohamedbenzraidi.proconnect.ui.jobs.JobsViewModel
import com.mohamedbenzraidi.proconnect.ui.jobs.OfferMatchViewModel
import com.mohamedbenzraidi.proconnect.ui.jobs.RecommendationsViewModel
import com.mohamedbenzraidi.proconnect.ui.messages.ChatScreen
import com.mohamedbenzraidi.proconnect.ui.messages.ConversationsScreen
import com.mohamedbenzraidi.proconnect.ui.messages.MessagesViewModel
import com.mohamedbenzraidi.proconnect.ui.messages.unreadLabel
import com.mohamedbenzraidi.proconnect.ui.network.NetworkScreen
import com.mohamedbenzraidi.proconnect.ui.network.NetworkViewModel
import com.mohamedbenzraidi.proconnect.ui.profile.MemberProfileScreen
import com.mohamedbenzraidi.proconnect.ui.profile.MemberProfileViewModel
import com.mohamedbenzraidi.proconnect.push.NotificationTarget
import com.mohamedbenzraidi.proconnect.push.PushNotifications
import com.mohamedbenzraidi.proconnect.ui.ai.AiViewModel
import com.mohamedbenzraidi.proconnect.ui.ai.CoachScreen
import com.mohamedbenzraidi.proconnect.ui.ai.ProfileAnalysisScreen
import com.mohamedbenzraidi.proconnect.ui.home.HomeScreen
import com.mohamedbenzraidi.proconnect.ui.profile.ProfileScreen
import com.mohamedbenzraidi.proconnect.ui.profile.ProfileViewModel

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    Home("home", "Accueil", Icons.Outlined.Home),
    Jobs("jobs", "Offres", Icons.Outlined.WorkOutline),
    Network("network", "Réseau", Icons.Outlined.Group),
    Messages("messages", "Messages", Icons.AutoMirrored.Outlined.Chat),
    Profile("profile", "Profil", Icons.Outlined.Person),
}

private const val CHAT_ROUTE = "chat/{userId}?name={name}"
private const val COACH_ROUTE = "coach"
private const val ANALYSIS_ROUTE = "analysis"

/** Écran principal après connexion : barre du bas et un onglet par grande partie de l'app. */
@Composable
fun MainShell(
    userId: String,
    push: PushNotifications,
    profileViewModel: ProfileViewModel,
    jobsViewModel: JobsViewModel,
    recommendationsViewModel: RecommendationsViewModel,
    networkViewModel: NetworkViewModel,
    messagesViewModel: MessagesViewModel,
    aiViewModel: AiViewModel,
) {
    val navController = rememberNavController()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    // Un écran ouvert depuis un onglet (détail d'une offre, profil d'un membre) garde cet onglet actif.
    var selectedRoute by rememberSaveable { mutableStateOf(Tab.Home.route) }
    LaunchedEffect(currentRoute) {
        if (Tab.entries.any { it.route == currentRoute }) selectedRoute = currentRoute!!
    }
    val isRecruiter = profileViewModel.uiState.collectAsState().value.profile?.role == "RECRUITER"
    val jobsState by jobsViewModel.uiState.collectAsState()
    val recommendationsState by recommendationsViewModel.uiState.collectAsState()
    val networkState by networkViewModel.uiState.collectAsState()
    val messagesState by messagesViewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    // Messages en direct tant que l'app est au premier plan.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, messagesViewModel) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { messagesViewModel.listen() }
    }

    LaunchedEffect(jobsState.message) {
        jobsState.message?.let { snackbar.showSnackbar(it); jobsViewModel.messageShown() }
    }
    LaunchedEffect(recommendationsState.message) {
        recommendationsState.message?.let { snackbar.showSnackbar(it); recommendationsViewModel.messageShown() }
    }
    LaunchedEffect(networkState.message) {
        networkState.message?.let { snackbar.showSnackbar(it); networkViewModel.messageShown() }
    }

    fun open(tab: Tab) {
        // Un onglet peut se rouvrir sur un détail resté ouvert : la route affichée ne suffit pas pour savoir où on est.
        selectedRoute = tab.route
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openChat(userId: String, name: String) =
        navController.navigate("chat/$userId?name=${Uri.encode(name)}") { launchSingleTop = true }

    // Notification touchée : l'onglet d'abord, puis l'écran, pour que « retour » mène au bon endroit.
    val target by push.opened.collectAsState()
    LaunchedEffect(target) {
        val to = target ?: return@LaunchedEffect
        navController.currentBackStackEntryFlow.first() // au démarrage, la navigation n'est pas encore prête
        when (to) {
            is NotificationTarget.Chat -> { open(Tab.Messages); openChat(to.userId, to.name) }
            NotificationTarget.Network -> open(Tab.Network)
            is NotificationTarget.Offer -> {
                jobsViewModel.load()
                open(Tab.Jobs)
                navController.navigate("job/${to.offerId}") { launchSingleTop = true }
            }
            is NotificationTarget.Applicants -> {
                jobsViewModel.load()
                open(Tab.Jobs)
                navController.navigate("job/${to.offerId}/applicants")
            }
        }
        push.opened.value = null
    }
    LaunchedEffect(push) {
        push.received.collect {
            when (it) {
                is NotificationTarget.Chat -> Unit // déjà reçu par le WebSocket
                NotificationTarget.Network -> networkViewModel.load()
                is NotificationTarget.Offer, is NotificationTarget.Applicants -> jobsViewModel.load()
            }
        }
    }
    val context = LocalContext.current
    val openConversation = messagesState.conversations.firstOrNull { it.userId == messagesState.openWith }?.id
    LaunchedEffect(messagesState.openWith, openConversation) {
        push.visibleChat = messagesState.openWith
        // Discussion ouverte sans passer par la notification : celle-ci n'a plus lieu d'être.
        openConversation?.let { NotificationManagerCompat.from(context).cancel(it, 0) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            // Une discussion occupe tout l'écran, pour laisser la place au clavier.
            if (currentRoute != CHAT_ROUTE && currentRoute != COACH_ROUTE) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedRoute == tab.route,
                        onClick = {
                            // Toucher l'onglet déjà actif ramène à son premier écran.
                            if (selectedRoute == tab.route) navController.popBackStack(tab.route, inclusive = false) else open(tab)
                        },
                        icon = {
                            BadgedBox(badge = {
                                if (tab == Tab.Messages && messagesState.unreadCount > 0) {
                                    Badge(containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary) { Text(unreadLabel(messagesState.unreadCount)) }
                                }
                            }) { Icon(tab.icon, contentDescription = null) }
                        },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        NavHost(navController, startDestination = Tab.Home.route, modifier = Modifier.padding(padding)) {
            composable(Tab.Home.route) {
                HomeScreen(
                    profileViewModel, jobsState, recommendationsState, networkState, messagesState.unreadCount,
                    onEditProfile = { editor ->
                        open(Tab.Profile)
                        profileViewModel.openEditor(editor)
                    },
                    onRefresh = {
                        recommendationsViewModel.load()
                        networkViewModel.load()
                        jobsViewModel.load()
                    },
                    onOpenOffer = { navController.navigate("job/$it") },
                    onOpenJobs = { open(Tab.Jobs) },
                    onOpenNetwork = { open(Tab.Network) },
                    onOpenMessages = { open(Tab.Messages) },
                    onAnalyze = { navController.navigate(ANALYSIS_ROUTE) },
                    onOpenCoach = { navController.navigate(COACH_ROUTE) },
                )
            }
            composable(Tab.Jobs.route) {
                JobsScreen(jobsViewModel, recommendationsViewModel, isRecruiter, onOpenOffer = { navController.navigate("job/$it") })
            }
            composable("job/{id}") { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                val matchViewModel: OfferMatchViewModel? =
                    if (isRecruiter) null else viewModel(key = "match-$id", factory = OfferMatchViewModel.factory(id))
                JobDetailScreen(jobsViewModel, matchViewModel, aiViewModel.takeUnless { isRecruiter }, id, userId, isRecruiter,
                    onOpenOffer = { navController.navigate("job/$it") },
                    onOpenMember = { navController.navigate("member/$it") },
                    onBack = { navController.popBackStack() },
                    onOpenApplicants = { navController.navigate("job/$it/applicants") })
            }
            composable("job/{id}/applicants") { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                ApplicantsScreen(
                    viewModel(key = "applicants-$id", factory = ApplicantsViewModel.factory(id)),
                    offer = jobsState.offer(id),
                    onBack = { navController.popBackStack() },
                    onOpenProfile = { navController.navigate("member/$it") },
                    onDecided = jobsViewModel::refresh,
                )
            }
            composable("member/{userId}") { entry ->
                val memberId = entry.arguments?.getString("userId").orEmpty()
                MemberProfileScreen(viewModel(key = "member-$memberId", factory = MemberProfileViewModel.factory(memberId)),
                    networkViewModel,
                    onBack = { navController.popBackStack() },
                    onMessage = ::openChat)
            }
            composable(Tab.Network.route) {
                NetworkScreen(networkViewModel, onOpenMember = { navController.navigate("member/$it") })
            }
            composable(Tab.Messages.route) {
                ConversationsScreen(messagesViewModel, onOpenChat = ::openChat, onOpenNetwork = { open(Tab.Network) })
            }
            composable(CHAT_ROUTE) { entry ->
                val peerId = entry.arguments?.getString("userId").orEmpty()
                ChatScreen(messagesViewModel, peerId, peerName = entry.arguments?.getString("name").orEmpty(),
                    onBack = { navController.popBackStack() },
                    onOpenProfile = { navController.navigate("member/$peerId") { launchSingleTop = true } })
            }
            composable(ANALYSIS_ROUTE) {
                ProfileAnalysisScreen(aiViewModel, profileViewModel, onBack = { navController.popBackStack() })
            }
            composable(COACH_ROUTE) { CoachScreen(aiViewModel, onBack = { navController.popBackStack() }) }
            composable(Tab.Profile.route) {
                ProfileScreen(profileViewModel, onAnalyze = { navController.navigate(ANALYSIS_ROUTE) })
            }
        }
    }

    JobEditorSheet(jobsViewModel, onDeleted = { navController.popBackStack(Tab.Jobs.route, inclusive = false) })
}
