package com.mohamedbenzraidi.proconnect.data.remote

import com.mohamedbenzraidi.proconnect.data.session.SessionStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Ajoute le JWT aux appels authentifiés. Si le backend répond 401 à un appel qui portait un token
 * (token expiré après 24 h ou invalide), la session est effacée : l'interface revient à la connexion.
 */
class AuthInterceptor(private val sessionStore: SessionStore) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.url.encodedPath.contains("/auth/")) {
            return chain.proceed(request)
        }

        // Exécuté sur un thread d'OkHttp, jamais sur le thread principal.
        val token = runBlocking { sessionStore.session.first()?.token }
            ?: return chain.proceed(request)

        val response = chain.proceed(
            request.newBuilder().header("Authorization", "Bearer $token").build()
        )
        if (response.code == 401) {
            runBlocking { sessionStore.clear() }
        }
        return response
    }
}
