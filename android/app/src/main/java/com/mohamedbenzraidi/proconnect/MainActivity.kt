package com.mohamedbenzraidi.proconnect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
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
import com.mohamedbenzraidi.proconnect.ui.home.HomeScreen
import com.mohamedbenzraidi.proconnect.ui.home.HomeViewModel
import com.mohamedbenzraidi.proconnect.ui.theme.ProConnectTheme
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val sessionStore = (application as ProConnectApplication).container.sessionStore
        setContent {
            ProConnectTheme {
                RequestLocalNetworkPermissionInDebug()
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    ProConnectRoot(sessionStore, Modifier.padding(innerPadding))
                }
            }
        }
    }
}

private sealed interface SessionState {
    data object Loading : SessionState
    data object LoggedOut : SessionState
    data class LoggedIn(val session: Session) : SessionState
}

/** Se connecter ou s'inscrire enregistre la session ; se déconnecter ou un 401 l'efface : l'écran suit. */
@Composable
private fun ProConnectRoot(sessionStore: SessionStore, modifier: Modifier = Modifier) {
    val sessionFlow = remember(sessionStore) {
        sessionStore.session.map { session -> session?.let { SessionState.LoggedIn(it) } ?: SessionState.LoggedOut }
    }
    val state by sessionFlow.collectAsState(initial = SessionState.Loading)

    when (val current = state) {
        SessionState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        SessionState.LoggedOut -> AuthNavHost(modifier)
        is SessionState.LoggedIn -> HomeScreen(
            // Clé par utilisateur : un autre compte connecté ensuite ne réutilise pas l'ancien profil.
            viewModel = viewModel(key = "home-${current.session.userId}", factory = HomeViewModel.Factory),
            modifier = modifier,
        )
    }
}
