package com.mohamedbenzraidi.proconnect.data.remote

import com.mohamedbenzraidi.proconnect.data.session.SessionStore
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/** Le backend renvoie plus de champs que l'app n'en lit : on ignore les inconnus. */
val apiJson = Json { ignoreUnknownKeys = true }

fun createApiService(baseUrl: String, sessionStore: SessionStore): ApiService {
    val client = OkHttpClient.Builder()
        .addInterceptor(AuthInterceptor(sessionStore))
        .connectTimeout(10, TimeUnit.SECONDS)
        // Les appels IA (Gemini) peuvent prendre jusqu'à ~1 min côté backend, retries compris.
        .readTimeout(70, TimeUnit.SECONDS)
        .build()

    return Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(apiJson.asConverterFactory("application/json; charset=utf-8".toMediaType()))
        .build()
        .create(ApiService::class.java)
}
