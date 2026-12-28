package com.mohamedbenzraidi.proconnect

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.mohamedbenzraidi.proconnect.data.ai.AiRepository
import com.mohamedbenzraidi.proconnect.data.auth.AuthRepository
import com.mohamedbenzraidi.proconnect.data.auth.DefaultAuthRepository
import com.mohamedbenzraidi.proconnect.data.jobs.JobsRepository
import com.mohamedbenzraidi.proconnect.data.jobs.RecommendationsRepository
import com.mohamedbenzraidi.proconnect.data.messages.MessageSocket
import com.mohamedbenzraidi.proconnect.data.messages.MessagesRepository
import com.mohamedbenzraidi.proconnect.data.network.NetworkRepository
import com.mohamedbenzraidi.proconnect.data.profile.ProfileRepository
import com.mohamedbenzraidi.proconnect.data.remote.createApiService
import com.mohamedbenzraidi.proconnect.data.session.SessionStore
import com.mohamedbenzraidi.proconnect.push.PushNotifications

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "session")

/** Injection de dépendances manuelle : une seule instance de chaque service pour toute l'app. */
class AppContainer(context: Context) {
    val sessionStore = SessionStore(context.applicationContext.sessionDataStore)
    private val api = createApiService(BuildConfig.API_BASE_URL, sessionStore)
    val authRepository: AuthRepository = DefaultAuthRepository(api, sessionStore)
    val profileRepository = ProfileRepository(api)
    val jobsRepository = JobsRepository(api)
    val recommendationsRepository = RecommendationsRepository(api)
    val networkRepository = NetworkRepository(api)
    val aiRepository = AiRepository(api)
    val push = PushNotifications(api, sessionStore)
    val messagesRepository = MessagesRepository(api, MessageSocket(BuildConfig.API_BASE_URL, sessionStore))
}
