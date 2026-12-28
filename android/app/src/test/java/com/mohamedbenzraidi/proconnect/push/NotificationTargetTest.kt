package com.mohamedbenzraidi.proconnect.push

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val ID = "3f2b8c1e-9a4d-4e6f-8b7a-0123456789ab"

class NotificationTargetTest {

    private fun target(vararg data: Pair<String, String>) = NotificationTarget.from(mapOf(*data)::get)

    @Test
    fun messageOpensTheChatWithItsSender() {
        assertEquals(NotificationTarget.Chat(ID, "Sara Amrani"),
            target("type" to "NEW_MESSAGE", "senderId" to ID, "senderName" to "Sara Amrani", "conversationId" to "c"))
        assertEquals("sans nom, la discussion s'ouvre quand même", NotificationTarget.Chat(ID, ""),
            target("type" to "NEW_MESSAGE", "senderId" to ID))
    }

    @Test
    fun contactNotificationsOpenTheNetwork() {
        assertEquals(NotificationTarget.Network, target("type" to "CONNECTION_REQUEST", "connectionId" to ID))
        assertEquals(NotificationTarget.Network, target("type" to "CONNECTION_ACCEPTED"))
    }

    @Test
    fun applicationNotificationsOpenTheApplicantsOrTheOffer() {
        assertEquals(NotificationTarget.Applicants(ID), target("type" to "NEW_APPLICATION", "opportunityId" to ID))
        for (type in listOf("APPLICATION_ACCEPTED", "APPLICATION_REJECTED")) {
            assertEquals(type, NotificationTarget.Offer(ID), target("type" to type, "opportunityId" to ID, "applicationId" to "a"))
        }
    }

    @Test
    fun missingOrMalformedIdsOpenNothing() {
        val bad = listOf(null, "", "42", "$ID/../me", " $ID", ID.dropLast(1), "${ID}0", ID.replace('3', 'z'), "$ID\n")
        for ((type, key) in listOf("NEW_MESSAGE" to "senderId", "NEW_APPLICATION" to "opportunityId",
            "APPLICATION_ACCEPTED" to "opportunityId", "APPLICATION_REJECTED" to "opportunityId")) {
            for (id in bad) assertNull("$type $id", NotificationTarget.from { if (it == "type") type else if (it == key) id else null })
        }
        assertNull("mauvaise clé", target("type" to "NEW_APPLICATION", "applicationId" to ID))
    }

    @Test
    fun unknownTypeOpensNothing() {
        assertNull(target())
        assertNull(target("type" to "PROMO", "senderId" to ID, "opportunityId" to ID))
        assertNull(target("type" to "new_message", "senderId" to ID))
    }
}
