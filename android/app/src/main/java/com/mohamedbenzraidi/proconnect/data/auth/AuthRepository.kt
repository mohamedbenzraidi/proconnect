package com.mohamedbenzraidi.proconnect.data.auth

import com.mohamedbenzraidi.proconnect.data.ApiResult
import com.mohamedbenzraidi.proconnect.data.Role
import com.mohamedbenzraidi.proconnect.data.safeApiCall
import com.mohamedbenzraidi.proconnect.data.remote.ApiService
import com.mohamedbenzraidi.proconnect.data.remote.AuthResponse
import com.mohamedbenzraidi.proconnect.data.remote.LoginRequest
import com.mohamedbenzraidi.proconnect.data.remote.RegisterRequest
import com.mohamedbenzraidi.proconnect.data.session.Session
import com.mohamedbenzraidi.proconnect.data.session.SessionStore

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

    override suspend fun login(email: String, password: String): ApiResult<Unit> = safeApiCall {
        saveSession(api.login(LoginRequest(normalizeEmail(email), password)))
    }

    override suspend fun register(
        firstName: String,
        lastName: String,
        email: String,
        password: String,
        role: Role,
    ): ApiResult<Unit> = safeApiCall {
        saveSession(
            api.register(RegisterRequest(firstName.trim(), lastName.trim(), normalizeEmail(email), role.name, password))
        )
    }

    override suspend fun currentProfile(): ApiResult<ProfileSummary> = safeApiCall {
        api.myProfile().let { ProfileSummary(it.firstName, it.lastName, it.role) }
    }

    override suspend fun logout() = sessionStore.clear()

    private suspend fun saveSession(response: AuthResponse) {
        sessionStore.save(Session(response.token, response.userId, response.email, response.firstName, response.lastName))
    }

    private fun normalizeEmail(email: String) = email.trim().lowercase()
}
