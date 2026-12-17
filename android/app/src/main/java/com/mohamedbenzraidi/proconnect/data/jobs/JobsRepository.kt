package com.mohamedbenzraidi.proconnect.data.jobs

import com.mohamedbenzraidi.proconnect.data.remote.ApiService
import com.mohamedbenzraidi.proconnect.data.remote.ApplicationStatusRequest
import com.mohamedbenzraidi.proconnect.data.remote.OpportunityRequest
import com.mohamedbenzraidi.proconnect.data.safeApiCall

/** Offres et candidatures. Comme les autres dépôts, ne lance jamais d'exception. */
class JobsRepository(private val api: ApiService) {

    suspend fun offers() = safeApiCall { api.opportunities() }

    suspend fun offer(id: String) = safeApiCall { api.opportunity(id) }

    suspend fun myOffers() = safeApiCall { api.myOpportunities() }

    /** Crée l'offre sans `id`, la remplace sinon. */
    suspend fun saveOffer(id: String?, request: OpportunityRequest) = safeApiCall {
        id?.let { api.updateOpportunity(it, request) } ?: api.createOpportunity(request)
    }

    suspend fun deleteOffer(id: String) = safeApiCall { api.deleteOpportunity(id) }

    suspend fun apply(offerId: String) = safeApiCall { api.apply(offerId) }

    suspend fun myApplications() = safeApiCall { api.myApplications() }

    suspend fun applicants(offerId: String) = safeApiCall { api.applicants(offerId) }

    suspend fun decide(applicationId: String, accept: Boolean) = safeApiCall {
        api.setApplicationStatus(applicationId, ApplicationStatusRequest(if (accept) "ACCEPTED" else "REJECTED"))
    }
}
