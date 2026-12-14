package com.mohamedbenzraidi.proconnect.ui

import com.mohamedbenzraidi.proconnect.data.ApiResult
import com.mohamedbenzraidi.proconnect.data.Role
import com.mohamedbenzraidi.proconnect.data.auth.AuthRepository
import com.mohamedbenzraidi.proconnect.data.auth.ProfileSummary
import kotlinx.coroutines.CompletableDeferred

class FakeAuthRepository : AuthRepository {
    var loginResult: ApiResult<Unit> = ApiResult.Success(Unit)
    var registerResult: ApiResult<Unit> = ApiResult.Success(Unit)
    var profileResult: ApiResult<ProfileSummary> = ApiResult.Success(ProfileSummary("Sara", "Test", "STUDENT"))

    /** Si défini, login attend sa complétion : simule une requête en cours. */
    var loginGate: CompletableDeferred<Unit>? = null

    var loginCalls = 0
    var lastRegisterRole: Role? = null
    var registerCalls = 0
    var logoutCalls = 0

    override suspend fun login(email: String, password: String): ApiResult<Unit> {
        loginCalls++
        loginGate?.await()
        return loginResult
    }

    override suspend fun register(firstName: String, lastName: String, email: String, password: String, role: Role): ApiResult<Unit> {
        registerCalls++
        lastRegisterRole = role
        return registerResult
    }

    override suspend fun currentProfile(): ApiResult<ProfileSummary> = profileResult

    override suspend fun logout() {
        logoutCalls++
    }
}
