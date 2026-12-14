package com.mohamedbenzraidi.proconnect.data.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/** Routes relatives à `/api/v1/`. */
interface ApiService {

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): AuthResponse

    @GET("profile/me")
    suspend fun myProfile(): ProfileResponse
}
