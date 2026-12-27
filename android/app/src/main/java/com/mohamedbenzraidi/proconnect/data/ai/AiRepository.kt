package com.mohamedbenzraidi.proconnect.data.ai

import com.mohamedbenzraidi.proconnect.data.remote.ApiService
import com.mohamedbenzraidi.proconnect.data.remote.CoachExchange
import com.mohamedbenzraidi.proconnect.data.remote.CoachRequest
import com.mohamedbenzraidi.proconnect.data.safeApiCall

/** Aide à la carrière par Gemini, à travers notre backend. Une réponse peut prendre jusqu'à une minute. */
class AiRepository(private val api: ApiService) {

    suspend fun analyzeProfile() = safeApiCall { api.analyzeProfile() }

    suspend fun offerOpinion(offerId: String) = safeApiCall { api.offerOpinion(offerId) }

    suspend fun askCoach(question: String, history: List<CoachExchange>) = safeApiCall {
        api.askCoach(CoachRequest(question, history)).reply
    }
}
