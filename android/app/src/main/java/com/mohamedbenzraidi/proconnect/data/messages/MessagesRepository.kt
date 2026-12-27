package com.mohamedbenzraidi.proconnect.data.messages

import com.mohamedbenzraidi.proconnect.data.remote.ApiService
import com.mohamedbenzraidi.proconnect.data.remote.SendMessageRequest
import com.mohamedbenzraidi.proconnect.data.safeApiCall

/** Conversations et messages : lecture et envoi par l'API REST, réception en direct par [events]. */
class MessagesRepository(private val api: ApiService, private val socket: MessageSocket) {

    fun events() = socket.events()

    suspend fun conversations() = safeApiCall { api.conversations() }

    /** Historique complet, du plus ancien au plus récent. Les messages reçus deviennent lus. */
    suspend fun history(conversationId: String) = safeApiCall { api.messages(conversationId) }

    /** Crée la conversation au premier message. */
    suspend fun send(recipientId: String, content: String) = safeApiCall { api.sendMessage(SendMessageRequest(recipientId, content)) }
}
