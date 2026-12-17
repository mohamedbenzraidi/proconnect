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
    val createdAt: String? = null,
    val applicationCount: Long? = null,
    val pendingCount: Long? = null,
)

/** Corps de `POST /opportunities` et `PUT /opportunities/{id}`. */
@Serializable
data class OpportunityRequest(
    val title: String,
    val organization: String,
    val description: String,
    val location: String,
    val employmentType: String,
    val requiredSkills: String?,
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
