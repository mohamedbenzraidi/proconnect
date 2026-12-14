package com.mohamedbenzraidi.proconnect.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/** Routes relatives à `/api/v1/`. */
interface ApiService {

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): AuthResponse

    @GET("profile/me")
    suspend fun myProfile(): ProfileResponse

    @GET("profile/me")
    suspend fun fullProfile(): ProfileDto

    @PUT("profile/me")
    suspend fun updateProfile(@Body request: ProfileUpdateRequest): ProfileDto

    @POST("profile/skills")
    suspend fun addSkill(@Body skill: SkillDto): ProfileDto

    @DELETE("profile/skills/{id}")
    suspend fun removeSkill(@Path("id") id: String): ProfileDto

    @POST("profile/experiences")
    suspend fun addExperience(@Body experience: ExperienceDto): ProfileDto

    @PUT("profile/experiences/{id}")
    suspend fun updateExperience(@Path("id") id: String, @Body experience: ExperienceDto): ProfileDto

    @DELETE("profile/experiences/{id}")
    suspend fun removeExperience(@Path("id") id: String): ProfileDto

    @POST("profile/education")
    suspend fun addEducation(@Body education: EducationDto): ProfileDto

    @PUT("profile/education/{id}")
    suspend fun updateEducation(@Path("id") id: String, @Body education: EducationDto): ProfileDto

    @DELETE("profile/education/{id}")
    suspend fun removeEducation(@Path("id") id: String): ProfileDto
}
