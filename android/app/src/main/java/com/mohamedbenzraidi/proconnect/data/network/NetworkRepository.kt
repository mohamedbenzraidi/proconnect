package com.mohamedbenzraidi.proconnect.data.network

import com.mohamedbenzraidi.proconnect.data.remote.ApiService
import com.mohamedbenzraidi.proconnect.data.remote.ConnectionRequest
import com.mohamedbenzraidi.proconnect.data.safeApiCall

/** Contacts, demandes de mise en relation, recherche et suggestions de membres. */
class NetworkRepository(private val api: ApiService) {

    suspend fun connections() = safeApiCall { api.connections() }

    suspend fun suggestions() = safeApiCall { api.suggestedMembers(limit = 5) }

    suspend fun search(query: String) = safeApiCall { api.searchMembers(query) }

    suspend fun request(userId: String) = safeApiCall { api.requestConnection(ConnectionRequest(userId)) }

    suspend fun accept(connectionId: String) = safeApiCall { api.acceptConnection(connectionId) }

    /** Refuse une demande reçue, annule une demande envoyée ou retire un contact. */
    suspend fun remove(connectionId: String) = safeApiCall { api.removeConnection(connectionId) }
}
