package com.mohamedbenzraidi.proconnect.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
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

    @GET("profile/{userId}")
    suspend fun memberProfile(@Path("userId") userId: String): ProfileDto

    @GET("opportunities")
    suspend fun opportunities(): List<OpportunityDto>

    @GET("opportunities/{id}")
    suspend fun opportunity(@Path("id") id: String): OpportunityDto

    @GET("opportunities/mine")
    suspend fun myOpportunities(): List<OpportunityDto>

    @POST("opportunities")
    suspend fun createOpportunity(@Body request: OpportunityRequest): OpportunityDto

    @PUT("opportunities/{id}")
    suspend fun updateOpportunity(@Path("id") id: String, @Body request: OpportunityRequest): OpportunityDto

    @DELETE("opportunities/{id}")
    suspend fun deleteOpportunity(@Path("id") id: String)

    @POST("opportunities/{id}/apply")
    suspend fun apply(@Path("id") opportunityId: String): ApplicationDto

    @GET("opportunities/my-applications")
    suspend fun myApplications(): List<ApplicationDto>

    @GET("opportunities/{id}/applications")
    suspend fun applicants(@Path("id") opportunityId: String): List<ApplicationDto>

    @PATCH("opportunities/applications/{id}/status")
    suspend fun setApplicationStatus(@Path("id") applicationId: String, @Body request: ApplicationStatusRequest): ApplicationDto
}
