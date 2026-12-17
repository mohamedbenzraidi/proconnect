package com.mohamedbenzraidi.proconnect.ui.main

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.WorkOutline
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mohamedbenzraidi.proconnect.ui.jobs.ApplicantsScreen
import com.mohamedbenzraidi.proconnect.ui.jobs.ApplicantsViewModel
import com.mohamedbenzraidi.proconnect.ui.jobs.JobDetailScreen
import com.mohamedbenzraidi.proconnect.ui.jobs.JobEditorSheet
import com.mohamedbenzraidi.proconnect.ui.jobs.JobsScreen
import com.mohamedbenzraidi.proconnect.ui.jobs.JobsViewModel
import com.mohamedbenzraidi.proconnect.ui.profile.MemberProfileScreen
import com.mohamedbenzraidi.proconnect.ui.profile.MemberProfileViewModel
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

/** Écran principal après connexion : barre du bas et un onglet par grande partie de l'app. */
@Composable
fun MainShell(userId: String, profileViewModel: ProfileViewModel, jobsViewModel: JobsViewModel) {
    val navController = rememberNavController()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    // Les écrans ouverts depuis les offres (détail, candidatures, profil d'un candidat) gardent l'onglet Offres actif.
    val selectedRoute = if (currentRoute?.startsWith("job") == true || currentRoute?.startsWith("member") == true)
        Tab.Jobs.route else currentRoute
    val isRecruiter = profileViewModel.uiState.collectAsState().value.profile?.role == "RECRUITER"
    val jobsState by jobsViewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(jobsState.message) {
        jobsState.message?.let { snackbar.showSnackbar(it); jobsViewModel.messageShown() }
    }

    fun open(tab: Tab) = navController.navigate(tab.route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedRoute == tab.route,
                        onClick = { open(tab) },
                        icon = { Icon(tab.icon, contentDescription = null) },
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
                HomeScreen(profileViewModel, onEditProfile = { editor ->
                    open(Tab.Profile)
                    profileViewModel.openEditor(editor)
                })
            }
            composable(Tab.Jobs.route) {
                JobsScreen(jobsViewModel, isRecruiter, onOpenOffer = { navController.navigate("job/$it") })
            }
            composable("job/{id}") { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                JobDetailScreen(jobsViewModel, id, userId, isRecruiter,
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
                    onBack = { navController.popBackStack() })
            }
            composable(Tab.Network.route) {
                ComingSoonScreen("Réseau", "La recherche de profils, vos contacts et vos demandes de mise en relation.",
                    Tab.Network.icon)
            }
            composable(Tab.Messages.route) {
                ComingSoonScreen("Messages", "Vos conversations privées avec les étudiants et les recruteurs.",
                    Tab.Messages.icon)
            }
            composable(Tab.Profile.route) { ProfileScreen(profileViewModel) }
        }
    }

    JobEditorSheet(jobsViewModel, onDeleted = { navController.popBackStack(Tab.Jobs.route, inclusive = false) })
}
