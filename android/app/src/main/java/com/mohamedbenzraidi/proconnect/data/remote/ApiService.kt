package com.mohamedbenzraidi.proconnect.data.remote

import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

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

    @GET("recommendations/opportunities")
    suspend fun recommendedOpportunities(@Query("page") page: Int, @Query("size") size: Int): RecommendationPageDto

    @GET("recommendations/opportunities/{id}/match")
    suspend fun opportunityMatch(@Path("id") id: String): RecommendationDto

    @GET("recommendations/opportunities/{id}/similar")
    suspend fun similarOpportunities(@Path("id") id: String, @Query("limit") limit: Int): List<SimilarOpportunityDto>

    @GET("recommendations/connections")
    suspend fun suggestedMembers(@Query("limit") limit: Int): List<SuggestedMemberDto>

    @GET("preferences/me")
    suspend fun preferences(): CareerPreferencesDto

    @PUT("preferences/me")
    suspend fun updatePreferences(@Body preferences: CareerPreferencesDto): CareerPreferencesDto

    @GET("users/search")
    suspend fun searchMembers(@Query("query") query: String): List<MemberDto>

    @GET("connections")
    suspend fun connections(): List<ConnectionDto>

    @POST("connections/request")
    suspend fun requestConnection(@Body request: ConnectionRequest): ConnectionDto

    @POST("connections/{id}/accept")
    suspend fun acceptConnection(@Path("id") id: String): ConnectionDto

    @DELETE("connections/{id}")
    suspend fun removeConnection(@Path("id") id: String)

    @GET("conversations")
    suspend fun conversations(): List<ConversationDto>

    /** Marque aussi les messages reçus comme lus. */
    @GET("conversations/{id}/messages")
    suspend fun messages(@Path("id") conversationId: String): List<MessageDto>

    @POST("messages")
    suspend fun sendMessage(@Body request: SendMessageRequest): MessageDto

    @POST("ai/analyze-profile")
    suspend fun analyzeProfile(): ProfileAnalysisDto

    @GET("ai/match/{id}")
    suspend fun offerOpinion(@Path("id") offerId: String): OfferOpinionDto

    @POST("ai/chat")
    suspend fun askCoach(@Body request: CoachRequest): CoachReply

    /** Associe ce téléphone au compte connecté, même s'il appartenait à un autre compte. */
    @POST("devices/register")
    suspend fun registerDevice(@Body request: DeviceTokenRequest)

    @Multipart
    @POST("profile/me/avatar")
    suspend fun uploadPhoto(@Part photo: MultipartBody.Part): ProfileDto

    @DELETE("profile/me/avatar")
    suspend fun removePhoto(): ProfileDto

    @PUT("account/password")
    suspend fun changePassword(@Body request: ChangePasswordRequest)

    @POST("account/delete")
    suspend fun deleteAccount(@Body request: DeleteAccountRequest)
}
