package com.mohamedbenzraidi.proconnect.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.messaging.FirebaseMessaging
import com.mohamedbenzraidi.proconnect.data.remote.ApiService
import com.mohamedbenzraidi.proconnect.data.remote.DeviceTokenRequest
import com.mohamedbenzraidi.proconnect.data.safeApiCall
import com.mohamedbenzraidi.proconnect.data.session.SessionStore
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume

/** Lien entre ce téléphone, Firebase et le compte connecté. */
class PushNotifications(private val api: ApiService, private val sessionStore: SessionStore) {

    /** Notification touchée, en attente que l'écran principal soit prêt. */
    val opened = MutableStateFlow<NotificationTarget?>(null)

    /** Notification reçue pendant que l'app est à l'écran : les listes concernées se rechargent. */
    val received = MutableSharedFlow<NotificationTarget>(extraBufferCapacity = 8)

    /** Personne dont la discussion est à l'écran : ses messages n'ont pas besoin de notification. */
    @Volatile var visibleChat: String? = null

    // Une déconnexion suivie d'une connexion rapide : l'effacement se termine avant le nouvel enregistrement.
    private val mutex = Mutex()

    /** Associe ce téléphone au compte connecté. Sans réseau ni services Google, l'app fonctionne sans notification. */
    suspend fun register() = mutex.withLock {
        val token = FirebaseMessaging.getInstance().token.awaitOrNull() ?: return@withLock
        send(token)
    }

    /** Firebase a changé l'identifiant du téléphone. */
    suspend fun onNewToken(token: String) = mutex.withLock { send(token) }

    /**
     * Après une déconnexion ou une session expirée, plus rien ne doit arriver sur ce téléphone.
     * Le backend oublie l'ancien identifiant au premier envoi que Firebase refuse.
     */
    suspend fun forget() = mutex.withLock { FirebaseMessaging.getInstance().deleteToken().awaitOrNull() }

    private suspend fun send(token: String) {
        if (sessionStore.session.first() == null) return
        safeApiCall { api.registerDevice(DeviceTokenRequest(token)) }
    }

    companion object {
        const val MESSAGES = "messages"
        const val NETWORK = "network"
        const val APPLICATIONS = "applications"

        /** Mêmes identifiants que le backend. Chaque canal se règle séparément dans Android. */
        fun createChannels(context: Context) {
            fun channel(id: String, name: String, importance: Int) = NotificationChannel(id, name, importance)
            context.getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(
                channel(MESSAGES, "Messages", NotificationManager.IMPORTANCE_HIGH),
                channel(APPLICATIONS, "Candidatures", NotificationManager.IMPORTANCE_HIGH),
                channel(NETWORK, "Réseau", NotificationManager.IMPORTANCE_DEFAULT),
            ))
        }
    }
}

private suspend fun <T> Task<T>.awaitOrNull(): T? = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task -> continuation.resume(if (task.isSuccessful) task.result else null) }
}
