package com.mohamedbenzraidi.proconnect.data.remote

import kotlinx.serialization.Serializable

// Contrats JSON du backend (voir les records Java des packages auth, profile et common.exception).

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class RegisterRequest(
    val firstName: String,
    val lastName: String,
    val email: String,
    val role: String,
    val password: String,
)

@Serializable
data class AuthResponse(
    val token: String,
    val userId: String,
    val email: String,
    val firstName: String,
    val lastName: String,
)

/** Sous-ensemble de `ProfileDto` utile à l'app pour l'instant. */
@Serializable
data class ProfileResponse(
    val firstName: String,
    val lastName: String,
    val role: String,
)

@Serializable
data class ErrorResponse(
    val status: Int? = null,
    val message: String? = null,
    val fieldErrors: Map<String, String>? = null,
)
