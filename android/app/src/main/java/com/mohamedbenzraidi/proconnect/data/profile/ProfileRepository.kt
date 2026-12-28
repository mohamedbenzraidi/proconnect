package com.mohamedbenzraidi.proconnect.data.profile

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import com.mohamedbenzraidi.proconnect.data.ApiResult
import com.mohamedbenzraidi.proconnect.data.remote.ApiService
import com.mohamedbenzraidi.proconnect.data.remote.ChangePasswordRequest
import com.mohamedbenzraidi.proconnect.data.remote.DeleteAccountRequest
import com.mohamedbenzraidi.proconnect.data.remote.EducationDto
import com.mohamedbenzraidi.proconnect.data.remote.ExperienceDto
import com.mohamedbenzraidi.proconnect.data.remote.ProfileDto
import com.mohamedbenzraidi.proconnect.data.remote.ProfileUpdateRequest
import com.mohamedbenzraidi.proconnect.data.remote.SkillDto
import com.mohamedbenzraidi.proconnect.data.safeApiCall

/** Profil de l'utilisateur connecté. Chaque écriture renvoie le profil complet à jour. */
class ProfileRepository(private val api: ApiService) {

    suspend fun load(): ApiResult<ProfileDto> = safeApiCall { api.fullProfile() }

    /** Profil d'un autre membre, en lecture seule. */
    suspend fun loadMember(userId: String): ApiResult<ProfileDto> = safeApiCall { api.memberProfile(userId) }

    suspend fun updateAbout(current: ProfileDto, headline: String, bio: String, location: String): ApiResult<ProfileDto> =
        safeApiCall {
            api.updateProfile(ProfileUpdateRequest(headline.trim().ifEmpty { null }, bio.trim().ifEmpty { null },
                location.trim().ifEmpty { null }, current.avatarUrl))
        }

    suspend fun addSkill(name: String) = safeApiCall { api.addSkill(SkillDto(name = name.trim())) }

    suspend fun removeSkill(id: String) = safeApiCall { api.removeSkill(id) }

    /** Crée l'expérience si elle n'a pas d'`id`, la remplace sinon. */
    suspend fun saveExperience(experience: ExperienceDto) = safeApiCall {
        experience.id?.let { api.updateExperience(it, experience) } ?: api.addExperience(experience)
    }

    suspend fun removeExperience(id: String) = safeApiCall { api.removeExperience(id) }

    suspend fun saveEducation(education: EducationDto) = safeApiCall {
        education.id?.let { api.updateEducation(it, education) } ?: api.addEducation(education)
    }

    suspend fun removeEducation(id: String) = safeApiCall { api.removeEducation(id) }

    suspend fun savePhoto(jpeg: ByteArray) = safeApiCall {
        api.uploadPhoto(MultipartBody.Part.createFormData("photo", "photo.jpg", jpeg.toRequestBody("image/jpeg".toMediaType())))
    }

    suspend fun removePhoto() = safeApiCall { api.removePhoto() }

    suspend fun changePassword(current: String, new: String) = safeApiCall { api.changePassword(ChangePasswordRequest(current, new)) }

    /** Définitif : le compte, le profil, les offres, les candidatures, les contacts et les messages. */
    suspend fun deleteAccount(password: String) = safeApiCall { api.deleteAccount(DeleteAccountRequest(password)) }
}
