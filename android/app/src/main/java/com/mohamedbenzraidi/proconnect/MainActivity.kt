package com.mohamedbenzraidi.proconnect

import android.content.Intent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.mohamedbenzraidi.proconnect.push.NotificationTarget
import com.mohamedbenzraidi.proconnect.push.PushNotifications
import com.mohamedbenzraidi.proconnect.ui.common.RequestNotificationPermission
import kotlinx.coroutines.launch
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mohamedbenzraidi.proconnect.data.session.Session
import com.mohamedbenzraidi.proconnect.data.session.SessionStore
import com.mohamedbenzraidi.proconnect.ui.auth.AuthNavHost
import com.mohamedbenzraidi.proconnect.ui.common.RequestLocalNetworkPermissionInDebug
import com.mohamedbenzraidi.proconnect.ui.ai.AiViewModel
import com.mohamedbenzraidi.proconnect.ui.jobs.JobsViewModel
import com.mohamedbenzraidi.proconnect.ui.jobs.RecommendationsViewModel
import com.mohamedbenzraidi.proconnect.ui.messages.MessagesViewModel
import com.mohamedbenzraidi.proconnect.ui.network.NetworkViewModel
import com.mohamedbenzraidi.proconnect.ui.main.MainShell
import com.mohamedbenzraidi.proconnect.ui.profile.ProfileViewModel
import com.mohamedbenzraidi.proconnect.ui.theme.ProConnectTheme
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Après une rotation, l'intent est le même : la notification a déjà été ouverte.
        if (savedInstanceState == null) openFrom(intent)
        val container = (application as ProConnectApplication).container
        setContent {
            ProConnectTheme {
                RequestLocalNetworkPermissionInDebug()
                // La surface fournit la couleur de texte par défaut (claire en thème sombre).
                Surface(color = MaterialTheme.colorScheme.background) {
                    ProConnectRoot(container.sessionStore, container.push)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFrom(intent)
    }

    private fun openFrom(intent: Intent) {
        NotificationTarget.from(intent::getStringExtra)?.let { (application as ProConnectApplication).container.push.opened.value = it }
    }
}

private sealed interface SessionState {
    data object Loading : SessionState
    data object LoggedOut : SessionState
    data class LoggedIn(val session: Session) : SessionState
}

/** Se connecter ou s'inscrire enregistre la session ; se déconnecter ou un 401 l'efface : l'écran suit. */
@Composable
private fun ProConnectRoot(sessionStore: SessionStore, push: PushNotifications) {
    val sessionFlow = remember(sessionStore) {
        sessionStore.session.map { session -> session?.let { SessionState.LoggedIn(it) } ?: SessionState.LoggedOut }
    }
    val state by sessionFlow.collectAsState(initial = SessionState.Loading)
    val scope = rememberCoroutineScope()
    var wasLoggedIn by rememberSaveable { mutableStateOf(false) }
    val token = (state as? SessionState.LoggedIn)?.session?.token
    LaunchedEffect(state is SessionState.Loading, token) {
        if (state is SessionState.Loading) return@LaunchedEffect
        // Lancé hors de l'effet : un changement de compte n'interrompt pas un enregistrement en cours.
        if (token != null) scope.launch { push.register() } else if (wasLoggedIn) scope.launch { push.forget() }
        wasLoggedIn = token != null
    }

    when (val current = state) {
        SessionState.Loading -> Box(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) { CircularProgressIndicator() }
        SessionState.LoggedOut -> AuthNavHost()
        is SessionState.LoggedIn -> {
            val userId = current.session.userId
            // Clé par connexion, pas seulement par utilisateur : après une session expirée, la même personne
            // qui se reconnecte repart de données neuves au lieu de retrouver l'erreur précédente.
            val login = "$userId-${current.session.token.hashCode()}"
            RequestNotificationPermission()
            MainShell(
                userId = userId,
                push = push,
                profileViewModel = viewModel(key = "profile-$login", factory = ProfileViewModel.Factory),
                jobsViewModel = viewModel(key = "jobs-$login", factory = JobsViewModel.Factory),
                recommendationsViewModel = viewModel(key = "recommendations-$login", factory = RecommendationsViewModel.Factory),
                networkViewModel = viewModel(key = "network-$login", factory = NetworkViewModel.factory(userId)),
                messagesViewModel = viewModel(key = "messages-$login", factory = MessagesViewModel.factory(userId)),
                aiViewModel = viewModel(key = "ai-$login", factory = AiViewModel.Factory),
            )
        }
    }
}
