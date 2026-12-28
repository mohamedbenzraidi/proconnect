package com.mohamedbenzraidi.proconnect.push

/** Écran à ouvrir quand on touche une notification. */
sealed interface NotificationTarget {
    data class Chat(val userId: String, val name: String) : NotificationTarget
    data object Network : NotificationTarget
    data class Offer(val offerId: String) : NotificationTarget
    data class Applicants(val offerId: String) : NotificationTarget

    companion object {
        private val uuid = Regex("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")

        /** Les données viennent du backend, ou de n'importe quelle app par l'intent de lancement : les identifiants sont vérifiés. */
        fun from(data: (String) -> String?): NotificationTarget? {
            fun id(key: String) = data(key)?.takeIf(uuid::matches)
            return when (data("type")) {
                "NEW_MESSAGE" -> id("senderId")?.let { Chat(it, data("senderName").orEmpty()) }
                "CONNECTION_REQUEST", "CONNECTION_ACCEPTED" -> Network
                "NEW_APPLICATION" -> id("opportunityId")?.let(::Applicants)
                "APPLICATION_ACCEPTED", "APPLICATION_REJECTED" -> id("opportunityId")?.let(::Offer)
                else -> null
            }
        }
    }
}
