package com.mohamedbenzraidi.proconnect.data.jobs

import com.mohamedbenzraidi.proconnect.data.remote.ApiService
import com.mohamedbenzraidi.proconnect.data.remote.CareerPreferencesDto
import com.mohamedbenzraidi.proconnect.data.safeApiCall

/** Offres classées selon le profil, et les préférences de recherche qui influencent ce classement. */
class RecommendationsRepository(private val api: ApiService) {

    suspend fun page(page: Int) = safeApiCall { api.recommendedOpportunities(page, PAGE_SIZE) }

    suspend fun match(offerId: String) = safeApiCall { api.opportunityMatch(offerId) }

    suspend fun similar(offerId: String) = safeApiCall { api.similarOpportunities(offerId, limit = 3).map { it.opportunity } }

    suspend fun preferences() = safeApiCall { api.preferences() }

    suspend fun savePreferences(preferences: CareerPreferencesDto) = safeApiCall { api.updatePreferences(preferences) }

    private companion object {
        const val PAGE_SIZE = 20
    }
}
