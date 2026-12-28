package com.mohamedbenzraidi.proconnect.push

import com.mohamedbenzraidi.proconnect.data.session.Session
import com.mohamedbenzraidi.proconnect.ui.FakeBackend
import com.mohamedbenzraidi.proconnect.ui.MainThreadRule
import com.mohamedbenzraidi.proconnect.ui.eventually
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val REGISTER = "POST /devices/register"

/** Ce qui ne dépend pas de Firebase : l'envoi de l'identifiant au backend et les événements reçus. */
class PushNotificationsTest {

    @get:Rule val main = MainThreadRule()
    @get:Rule val backend = FakeBackend()

    private val push by lazy { PushNotifications(backend.api, backend.sessionStore) }

    private suspend fun signIn() = backend.sessionStore.save(Session("jwt", "u-1", "sara@example.com", "Sara", "Test"))

    @Test
    fun newTokenIsSentForTheSignedInAccount() = main.run {
        signIn()
        backend.reply(REGISTER, "", 204)

        push.onNewToken("phone-1")

        assertEquals("""{"token":"phone-1"}""", backend.calls(REGISTER).single().body)
    }

    @Test
    fun newTokenIsNotSentWhenSignedOut() = main.run {
        push.onNewToken("phone-1")

        assertTrue(backend.calls(REGISTER).isEmpty())
    }

    @Test
    fun failedRegistrationIsSilentAndTheNextOneWorks() = main.run {
        signIn()
        backend.fail(REGISTER, 500, "Panne")
        push.onNewToken("phone-1")
        backend.reply(REGISTER, "", 204)
        push.onNewToken("phone-2")

        assertEquals(2, backend.calls(REGISTER).size)
    }

    @Test
    fun registrationsAreSentOneAfterTheOther() = main.run {
        signIn()
        val first = backend.replyLater(REGISTER, "")
        val sending = launch { push.onNewToken("phone-1") }
        eventually("premier envoi") { backend.calls(REGISTER).size == 1 }
        val next = launch { push.onNewToken("phone-2") }
        delay(100)
        assertEquals("le second attend la fin du premier", 1, backend.calls(REGISTER).size)

        first.countDown()
        sending.join()
        next.join()

        assertEquals(listOf("phone-1", "phone-2"), backend.calls(REGISTER).map { it.body.substringAfter(":\"").substringBefore('"') })
    }

    @Test
    fun eventsReceivedInABurstAreAllDelivered() = main.run {
        assertNull(push.opened.value)
        val offers = (1..8).map { NotificationTarget.Offer("o-$it") }
        val received = async(start = CoroutineStart.UNDISPATCHED) { push.received.take(8).toList() }

        for (offer in offers) assertTrue(push.received.tryEmit(offer))

        assertEquals(offers, received.await())
    }

    @Test
    fun channelsHaveTheSameNamesAsTheBackend() {
        assertEquals(listOf("messages", "network", "applications"),
            listOf(PushNotifications.MESSAGES, PushNotifications.NETWORK, PushNotifications.APPLICATIONS))
    }
}
