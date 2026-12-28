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

@Serializable
data class SkillDto(val id: String? = null, val name: String)

@Serializable
data class ExperienceDto(
    val id: String? = null,
    val company: String,
    val position: String,
    val startDate: String? = null,
    val endDate: String? = null,
    val isCurrent: Boolean = false,
    val description: String? = null,
)

@Serializable
data class EducationDto(
    val id: String? = null,
    val institution: String,
    val degree: String,
    val fieldOfStudy: String? = null,
    val startDate: String? = null,
    val endDate: String? = null,
)

/** `ProfileDto` complet du backend. */
@Serializable
data class ProfileDto(
    val id: String,
    val userId: String,
    val firstName: String,
    val lastName: String,
    val email: String,
    val role: String,
    val headline: String? = null,
    val bio: String? = null,
    val location: String? = null,
    val avatarUrl: String? = null,
    val skills: List<SkillDto> = emptyList(),
    val experiences: List<ExperienceDto> = emptyList(),
    val education: List<EducationDto> = emptyList(),
)

/** Champs modifiables de `PUT /profile/me` (le backend ignore les autres). */
@Serializable
data class ProfileUpdateRequest(
    val headline: String?,
    val bio: String?,
    val location: String?,
    val avatarUrl: String?,
)

/**
 * Offre d'emploi ou de stage. `applicationCount` et `pendingCount` ne sont renseignés que dans
 * `GET /opportunities/mine` (offres du recruteur connecté).
 */
@Serializable
data class OpportunityDto(
    val id: String,
    val title: String,
    val organization: String,
    val description: String,
    val location: String,
    val employmentType: String,
    val requiredSkills: String? = null,
    val recruiterId: String? = null,
    val recruiterName: String? = null,
    val createdAt: String? = null,
    val minExperienceMonths: Int? = null,
    val requiredEducationLevel: String? = null,
    val requiredFieldOfStudy: String? = null,
    val workArrangement: String? = null,
    val preferredSkills: String? = null,
    val expiresAt: String? = null,
    val closedAt: String? = null,
    val applicationCount: Long? = null,
    val pendingCount: Long? = null,
)

/** Corps de `POST /opportunities` et `PUT /opportunities/{id}`. Le PUT remplace tout : un critère absent est effacé. */
@Serializable
data class OpportunityRequest(
    val title: String,
    val organization: String,
    val description: String,
    val location: String,
    val employmentType: String,
    val requiredSkills: String?,
    val minExperienceMonths: Int? = null,
    val requiredEducationLevel: String? = null,
    val requiredFieldOfStudy: String? = null,
    val workArrangement: String? = null,
    val preferredSkills: String? = null,
    val expiresAt: String? = null,
)

/** Candidature. `status` vaut PENDING, ACCEPTED ou REJECTED. */
@Serializable
data class ApplicationDto(
    val id: String,
    val opportunityId: String,
    val opportunityTitle: String,
    val organization: String,
    val applicantId: String,
    val applicantName: String,
    val applicantEmail: String? = null,
    val status: String,
    val appliedAt: String? = null,
)

@Serializable
data class ApplicationStatusRequest(val status: String)

/** Page de `GET /recommendations/opportunities`, de la plus compatible à la moins compatible. */
@Serializable
data class RecommendationPageDto(val items: List<RecommendationDto>, val page: Int, val hasNext: Boolean)

/** Une offre comparée au profil connecté. `reasons` est déjà rédigé en français par le backend. */
@Serializable
data class RecommendationDto(val opportunity: OpportunityDto, val match: MatchDto, val reasons: List<String> = emptyList())

/** Notes de 0 à 100. `null` = critère non évalué ; `coveragePercentage` = part des critères évalués. */
@Serializable
data class MatchDto(
    val score: Double? = null,
    val coveragePercentage: Double = 0.0,
    val skills: CriterionDto? = null,
    val experience: CriterionDto? = null,
    val education: CriterionDto? = null,
    val preferences: CriterionDto? = null,
)

@Serializable
data class CriterionDto(val score: Double? = null)

@Serializable
data class SimilarOpportunityDto(val opportunity: OpportunityDto)

/** Préférences de recherche. Le PUT remplace les cinq listes, vides comprises. */
@Serializable
data class CareerPreferencesDto(
    val preferredLocations: List<String>,
    val preferredEmploymentTypes: List<String>,
    val preferredWorkArrangements: List<String>,
    val targetRoles: List<String>,
    val areasOfInterest: List<String>,
)

/** Mise en relation, en attente (PENDING) ou acceptée (ACCEPTED). */
@Serializable
data class ConnectionDto(
    val id: String,
    val senderId: String,
    val senderName: String,
    val receiverId: String,
    val receiverName: String,
    val status: String,
    val createdAt: String? = null,
)

@Serializable
data class ConnectionRequest(val receiverId: String)

/** Résultat de `GET /users/search`. */
@Serializable
data class MemberDto(
    val id: String,
    val firstName: String,
    val lastName: String,
    val role: String,
    val headline: String? = null,
    val location: String? = null,
)

@Serializable
data class SuggestedMemberDto(
    val userId: String,
    val firstName: String,
    val lastName: String,
    val headline: String? = null,
    val location: String? = null,
    val reasons: List<String> = emptyList(),
)

/** Conversation vue par l'utilisateur connecté : `userId` et le nom désignent l'autre personne. */
@Serializable
data class ConversationDto(
    val id: String,
    val userId: String,
    val firstName: String,
    val lastName: String,
    val lastMessage: String? = null,
    val lastMessageAt: String? = null,
    val unreadCount: Long = 0,
)

@Serializable
data class MessageDto(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val recipientId: String,
    val content: String,
    val createdAt: String,
)

@Serializable
data class SendMessageRequest(val recipientId: String, val content: String)

/** Analyse du profil par Gemini. */
@Serializable
data class ProfileAnalysisDto(
    val profileScore: Int,
    val strengths: List<String> = emptyList(),
    val improvements: List<String> = emptyList(),
    val suggestedHeadline: String? = null,
    val missingSkills: List<String> = emptyList(),
)

/** Avis de Gemini sur une offre. Sa note n'est pas lue : l'app affiche déjà celle du moteur de recommandations. */
@Serializable
data class OfferOpinionDto(val summary: String? = null, val recommendation: String? = null)

@Serializable
data class CoachExchange(val question: String, val reply: String)

/** `history` donne le contexte au coach : le backend ne garde rien. */
@Serializable
data class CoachRequest(val message: String, val history: List<CoachExchange>)

@Serializable
data class CoachReply(val reply: String)

@Serializable
data class DeviceTokenRequest(val token: String)

@Serializable
data class ChangePasswordRequest(val currentPassword: String, val newPassword: String)

@Serializable
data class DeleteAccountRequest(val password: String)
