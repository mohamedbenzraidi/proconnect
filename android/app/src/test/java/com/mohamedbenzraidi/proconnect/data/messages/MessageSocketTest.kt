package com.mohamedbenzraidi.proconnect.data.messages

import com.mohamedbenzraidi.proconnect.data.remote.MessageDto
import com.mohamedbenzraidi.proconnect.data.session.Session
import com.mohamedbenzraidi.proconnect.ui.FakeBackend
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

/**
 * Le réseau est réel mais les délais de reconnexion sont virtuels : `currentTime` donne l'attente
 * cumulée entre les tentatives, sans la subir.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MessageSocketTest {

    @get:Rule val backend = FakeBackend()

    private val stomp get() = backend.stomp
    private val socket by lazy { MessageSocket(backend.baseUrl, backend.sessionStore) }
    private val session = Session("jwt-123", "u-1", "sara@example.com", "Sara", "Test")

    private fun json(id: String, content: String = "Bonjour") =
        """{"id":"$id","conversationId":"c-1","senderId":"u-2","recipientId":"u-1","content":"$content","createdAt":"2026-12-20T10:00:00Z","lu":false}"""

    private fun received(id: String, content: String = "Bonjour") =
        SocketEvent.Received(MessageDto(id, "c-1", "u-2", "u-1", content, "2026-12-20T10:00:00Z"))

    private fun socketTest(block: suspend TestScope.() -> Unit) = runTest(timeout = 15.seconds, testBody = block)

    @Before
    fun signIn() = runBlocking { backend.sessionStore.save(session) }

    @Test
    fun connectsWithTheTokenThenSubscribes() = socketTest {
        assertEquals(SocketEvent.Connected, socket.events().first())
        stomp.subscriptions.first { it == 1 }

        assertEquals(1, backend.calls("GET /ws").size)
        val (connect, subscribe) = stomp.frames
        assertTrue(connect, connect.startsWith("CONNECT\n"))
        assertTrue(connect, connect.contains("\nAuthorization:Bearer jwt-123\n"))
        assertTrue(connect, connect.contains("\naccept-version:1.2\n"))
        assertTrue(subscribe, subscribe.startsWith("SUBSCRIBE\n"))
        assertTrue(subscribe, subscribe.contains("\ndestination:/user/queue/messages\n"))
    }

    @Test
    fun subscribesOnlyOnceTheServerAccepted() = socketTest {
        stomp.acceptsConnect = false
        val event = async { socket.events().first() }
        while (stomp.frames.isEmpty()) kotlinx.coroutines.yield()

        assertEquals(listOf("CONNECT"), stomp.frames.map { it.substringBefore('\n') })
        stomp.acceptConnect()

        assertEquals(SocketEvent.Connected, event.await())
        stomp.subscriptions.first { it == 1 }
    }

    @Test
    fun messagesAreDecodedAndNoiseIsIgnored() = socketTest {
        val events = async { socket.events().take(3).toList() }
        stomp.subscriptions.first { it == 1 }

        stomp.sendRaw("\n")
        stomp.push("""{"incomplet":true}""")
        stomp.push(json("m-1", "Été à Fès"))
        stomp.sendRaw("RECEIPT\nreceipt-id:1\n\n\u0000")
        stomp.sendRaw("\r\nMESSAGE\r\nid:1\r\n\r\n${json("m-2")}\u0000\n")

        assertEquals(listOf(SocketEvent.Connected, received("m-1", "Été à Fès"), received("m-2")), events.await())
        assertEquals("aucune reconnexion", 1, backend.calls("GET /ws").size)
    }

    @Test
    fun waitsLongerAfterEachFailureUpTo30Seconds() = socketTest {
        stomp.refusals.set(7)

        socket.events().first()

        assertEquals((1 + 2 + 4 + 8 + 16 + 30 + 30) * 1_000L, currentTime)
        assertEquals(8, backend.calls("GET /ws").size)
    }

    @Test
    fun errorFrameTriggersAReconnection() = socketTest {
        stomp.errors.set(2)

        assertEquals(SocketEvent.Connected, socket.events().first())

        assertEquals(3_000L, currentTime)
        assertEquals(3, backend.calls("GET /ws").size)
    }

    @Test
    fun reconnectsAfterAClosureOrACutAndStartsTheDelaysAgain() = socketTest {
        stomp.refusals.set(2)
        val connectedAt = mutableListOf<Long>()
        val events = async { socket.events().onEach { connectedAt += currentTime }.take(3).toList() }

        stomp.subscriptions.first { it == 1 }
        stomp.close(1001)
        stomp.subscriptions.first { it == 2 }
        backend.cutNetwork()

        assertEquals(List(3) { SocketEvent.Connected }, events.await())
        // 1 s + 2 s pour la première connexion, puis de nouveau 1 s à chaque coupure
        assertEquals(listOf(3_000L, 4_000L, 5_000L), connectedAt)
    }

    @Test
    fun stoppingTheCollectionClosesTheSocket() = socketTest {
        val collecting = async { socket.events().collect {} }
        stomp.subscriptions.first { it == 1 }
        assertNull(stomp.closeCode.value)

        collecting.cancel()

        assertEquals(1000, stomp.closeCode.first { it != null })
        assertEquals(1, backend.calls("GET /ws").size)
    }

    @Test
    fun withoutSessionNothingIsSentUntilSignIn() = socketTest {
        backend.sessionStore.clear()
        val event = async { socket.events().first() }
        while (currentTime < 3_000) kotlinx.coroutines.delay(500)
        assertTrue(backend.calls("GET /ws").isEmpty())

        backend.sessionStore.save(session.copy(token = "jwt-456"))

        assertEquals(SocketEvent.Connected, event.await())
        assertTrue(stomp.frames.first().contains("Authorization:Bearer jwt-456"))
    }

    // --- Trames ---

    @Test
    fun frameIsWrittenWithHeadersThenABlankLineAndANull() {
        assertEquals("SUBSCRIBE\nid:messages\ndestination:/q\n\n\u0000",
            stompFrame("SUBSCRIBE", "id" to "messages", "destination" to "/q"))
        assertEquals("DISCONNECT\n\n\u0000", stompFrame("DISCONNECT"))
    }

    @Test
    fun heartbeatsAreNotFrames() {
        for (text in listOf("", "\n", "\r\n", "\n\n", "\u0000")) assertNull(parseStompFrame(text))
    }

    @Test
    fun frameIsReadWithEitherLineEnding() {
        val expected = StompFrame("MESSAGE", "{\"a\":1}")

        assertEquals(expected, parseStompFrame("MESSAGE\nid:1\n\n{\"a\":1}\u0000"))
        assertEquals(expected, parseStompFrame("MESSAGE\r\nid:1\r\n\r\n{\"a\":1}\u0000"))
        assertEquals("après un maintien", expected, parseStompFrame("\r\n\nMESSAGE\nid:1\n\n{\"a\":1}\u0000\n"))
    }

    @Test
    fun bodyKeepsItsBlankLinesAndMayBeEmpty() {
        assertEquals("un\n\ndeux", parseStompFrame("MESSAGE\nid:1\n\nun\n\ndeux\u0000")?.body)
        assertEquals(StompFrame("CONNECTED", ""), parseStompFrame("CONNECTED\nversion:1.2\n\n\u0000"))
    }
}
