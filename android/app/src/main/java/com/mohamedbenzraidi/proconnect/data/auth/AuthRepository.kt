package com.mohamedbenzraidi.proconnect.data.auth

import com.mohamedbenzraidi.proconnect.data.ApiResult
import com.mohamedbenzraidi.proconnect.data.Role
import com.mohamedbenzraidi.proconnect.data.remote.ApiService
import com.mohamedbenzraidi.proconnect.data.remote.AuthResponse
import com.mohamedbenzraidi.proconnect.data.remote.ErrorResponse
import com.mohamedbenzraidi.proconnect.data.remote.LoginRequest
import com.mohamedbenzraidi.proconnect.data.remote.RegisterRequest
import com.mohamedbenzraidi.proconnect.data.remote.apiJson
import com.mohamedbenzraidi.proconnect.data.session.Session
import com.mohamedbenzraidi.proconnect.data.session.SessionStore
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

data class ProfileSummary(val firstName: String, val lastName: String, val role: String)

interface AuthRepository {
    suspend fun login(email: String, password: String): ApiResult<Unit>
    suspend fun register(firstName: String, lastName: String, email: String, password: String, role: Role): ApiResult<Unit>
    suspend fun currentProfile(): ApiResult<ProfileSummary>
    suspend fun logout()
}

class DefaultAuthRepository(
    private val api: ApiService,
    private val sessionStore: SessionStore,
) : AuthRepository {

    override suspend fun login(email: String, password: String): ApiResult<Unit> = call {
        saveSession(api.login(LoginRequest(normalizeEmail(email), password)))
    }

    override suspend fun register(
        firstName: String,
        lastName: String,
        email: String,
        password: String,
        role: Role,
    ): ApiResult<Unit> = call {
        saveSession(
            api.register(RegisterRequest(firstName.trim(), lastName.trim(), normalizeEmail(email), role.name, password))
        )
    }

    override suspend fun currentProfile(): ApiResult<ProfileSummary> = call {
        api.myProfile().let { ProfileSummary(it.firstName, it.lastName, it.role) }
    }

    override suspend fun logout() = sessionStore.clear()

    private suspend fun saveSession(response: AuthResponse) {
        sessionStore.save(Session(response.token, response.userId, response.email, response.firstName, response.lastName))
    }

    private fun normalizeEmail(email: String) = email.trim().lowercase()

    private suspend fun <T> call(block: suspend () -> T): ApiResult<T> =
        try {
            ApiResult.Success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            httpFailure(e)
        } catch (e: IOException) {
            ApiResult.Failure(NETWORK_ERROR)
        } catch (e: SerializationException) {
            ApiResult.Failure("Réponse inattendue du serveur.")
        }

    private fun httpFailure(e: HttpException): ApiResult.Failure {
        val error = runCatching {
            e.response()?.errorBody()?.string()?.let { apiJson.decodeFromString<ErrorResponse>(it) }
        }.getOrNull()

        val message = error?.message ?: when (e.code()) {
            401 -> "Votre session a expiré. Reconnectez-vous."
            else -> "Erreur du serveur (${e.code()})."
        }
        return ApiResult.Failure(message, error?.fieldErrors.orEmpty())
    }

    private companion object {
        const val NETWORK_ERROR = "Impossible de joindre le serveur. Vérifiez votre connexion."
    }
}
