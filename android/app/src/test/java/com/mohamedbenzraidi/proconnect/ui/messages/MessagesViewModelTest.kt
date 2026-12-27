package com.mohamedbenzraidi.proconnect.ui.messages

import com.mohamedbenzraidi.proconnect.data.messages.MessageSocket
import com.mohamedbenzraidi.proconnect.data.messages.MessagesRepository
import com.mohamedbenzraidi.proconnect.data.session.Session
import com.mohamedbenzraidi.proconnect.ui.FakeBackend
import com.mohamedbenzraidi.proconnect.ui.MainThreadRule
import com.mohamedbenzraidi.proconnect.ui.await
import com.mohamedbenzraidi.proconnect.ui.eventually
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val ME = "me"
private const val OMAR = "omar"
private const val LINA = "lina"

class MessagesViewModelTest {

    @get:Rule val main = MainThreadRule()
    @get:Rule val backend = FakeBackend()

    private val omarHistory = "GET /conversations/c-omar/messages"
    private val linaHistory = "GET /conversations/c-lina/messages"

    private fun conversation(peer: String, last: String? = "Salut", unread: Int = 0) =
        """{"id":"c-$peer","userId":"$peer","firstName":"$peer","lastName":"Test","lastMessage":${last?.let { "\"$it\"" }},"lastMessageAt":"2026-12-20T08:00:00Z","unreadCount":$unread}"""

    private fun message(id: String, from: String, to: String, content: String = "Texte $id", at: String = "2026-12-20T10:00:00Z") =
        """{"id":"$id","conversationId":"c","senderId":"$from","recipientId":"$to","content":"$content","createdAt":"$at"}"""

    private fun conversations(vararg items: String) = backend.reply("GET /conversations", items.joinToString(",", "[", "]"))

    private fun viewModel() = MessagesViewModel(ME, MessagesRepository(backend.api, MessageSocket(backend.baseUrl, backend.sessionStore)))

    private suspend fun loadedViewModel() = viewModel().also { vm ->
        vm.load()
        vm.uiState.await { !it.isLoading }
    }

    /** ViewModel connecté au direct pendant [block]. */
    private suspend fun CoroutineScope.live(block: suspend (MessagesViewModel) -> Unit) {
        backend.sessionStore.save(Session("jwt", ME, "me@example.com", "Sara", "Test"))
        val viewModel = viewModel()
        val listening = launch { viewModel.listen() }
        backend.stomp.subscriptions.await { it == 1 }
        viewModel.uiState.await { !it.isLoading }
        block(viewModel)
        listening.cancelAndJoin()
    }

    private suspend fun MessagesViewModel.openLoaded(peer: String) {
        open(peer)
        uiState.await { it.threads[peer]?.isLoading == false }
    }

    private fun MessagesUiState.ids(peer: String) = threads[peer]?.messages.orEmpty().map { it.id }

    // --- Liste des conversations ---

    @Test
    fun emptyConversationsAreHiddenAndUnreadCountsAdded() = main.run {
        conversations(conversation(OMAR, unread = 2), conversation("vide", last = null), conversation(LINA, unread = 1))

        val state = loadedViewModel().uiState.value

        assertEquals(listOf(OMAR, LINA), state.conversations.map { it.userId })
        assertEquals(3L, state.unreadCount)
    }

    @Test
    fun failedRefreshKeepsTheConversations() = main.run {
        conversations(conversation(OMAR))
        val viewModel = loadedViewModel()
        backend.fail("GET /conversations", 500, "Panne")

        viewModel.refresh()
        assertTrue(viewModel.uiState.value.isRefreshing)

        val state = viewModel.uiState.await { !it.isRefreshing }
        assertEquals("Panne", state.loadError)
        assertEquals(1, state.conversations.size)
    }

    @Test
    fun theLastLoadWins() = main.run {
        val slow = backend.replyLater("GET /conversations", "[${conversation(OMAR, "Ancien")}]")
        val viewModel = viewModel()
        viewModel.load()
        eventually("premier chargement") { backend.calls("GET /conversations").size == 1 }
        conversations(conversation(OMAR, "Nouveau"))

        viewModel.load()
        viewModel.uiState.await { !it.isLoading }
        slow.countDown()
        kotlinx.coroutines.delay(100)

        assertEquals("Nouveau", viewModel.uiState.value.conversations.single().lastMessage)
    }

    // --- Discussion ouverte ---

    @Test
    fun openingLoadsTheHistoryInOrderAndClearsTheUnreadCount() = main.run {
        conversations(conversation(OMAR, unread = 2), conversation(LINA, unread = 1))
        backend.reply(omarHistory, "[${message("m-2", OMAR, ME, at = "2026-12-20T09:00:00.5Z")},${message("m-1", ME, OMAR, at = "2026-12-20T09:00:00Z")}]")
        val viewModel = loadedViewModel()

        viewModel.open(OMAR)
        assertEquals(1L, viewModel.uiState.value.unreadCount)
        assertTrue(viewModel.uiState.value.threads.getValue(OMAR).isLoading)

        val state = viewModel.uiState.await { it.threads[OMAR]?.isLoading == false }
        assertEquals(listOf("m-1", "m-2"), state.ids(OMAR))
        assertEquals("le serveur n'a pas encore tout marqué comme lu", 1L, state.unreadCount)
        assertTrue(backend.calls(linaHistory).isEmpty())
    }

    @Test
    fun historyErrorIsShownInTheChatOnlyAndCanBeRetried() = main.run {
        conversations(conversation(OMAR))
        backend.fail(omarHistory, 500, "Panne")
        val viewModel = loadedViewModel()

        viewModel.openLoaded(OMAR)
        assertEquals("Panne", viewModel.uiState.value.threads.getValue(OMAR).loadError)
        assertNull(viewModel.uiState.value.loadError)

        backend.reply(omarHistory, "[${message("m-1", OMAR, ME)}]")
        viewModel.open(OMAR)
        val state = viewModel.uiState.await { it.ids(OMAR).isNotEmpty() }
        assertNull(state.threads.getValue(OMAR).loadError)
    }

    @Test
    fun closingAnotherChatChangesNothing() = main.run {
        conversations(conversation(OMAR))
        backend.reply(omarHistory, "[]")
        val viewModel = loadedViewModel()
        viewModel.openLoaded(OMAR)

        viewModel.close(LINA)
        assertEquals(OMAR, viewModel.uiState.value.openWith)
        viewModel.close(OMAR)
        assertNull(viewModel.uiState.value.openWith)
    }

    // --- Envoi ---

    @Test
    fun sentMessageThenReceivedLiveAppearsOnce() = main.run {
        conversations(conversation(LINA), conversation(OMAR))
        backend.reply(omarHistory, "[]")
        backend.reply("POST /messages", message("m-1", ME, OMAR, "Bonjour"), 201)
        live { viewModel ->
            viewModel.openLoaded(OMAR)
            viewModel.type(OMAR, "  Bonjour ")

            viewModel.send(OMAR)
            val sent = viewModel.uiState.await { it.ids(OMAR).isNotEmpty() }
            assertEquals("", sent.threads.getValue(OMAR).draft)
            assertEquals("Bonjour", sent.conversations.first().lastMessage)
            assertEquals("la conversation remonte", OMAR, sent.conversations.first().userId)
            assertTrue(backend.calls("POST /messages").single().body.contains("\"content\":\"Bonjour\""))

            backend.stomp.push(message("m-1", ME, OMAR, "Bonjour"))
            backend.stomp.push(message("m-2", ME, OMAR, "Depuis un autre appareil", at = "2026-12-20T11:00:00Z"))

            assertEquals(listOf("m-1", "m-2"), viewModel.uiState.await { "m-2" in it.ids(OMAR) }.ids(OMAR))
        }
    }

    @Test
    fun sentMessageReceivedLiveBeforeTheResponseAppearsOnce() = main.run {
        conversations(conversation(OMAR))
        backend.reply(omarHistory, "[]")
        val response = backend.replyLater("POST /messages", message("m-1", ME, OMAR, "Bonjour"))
        live { viewModel ->
            viewModel.openLoaded(OMAR)
            viewModel.type(OMAR, "Bonjour")
            viewModel.send(OMAR)

            backend.stomp.push(message("m-1", ME, OMAR, "Bonjour"))
            val before = viewModel.uiState.await { it.ids(OMAR).isNotEmpty() }
            assertTrue(before.threads.getValue(OMAR).isSending)
            response.countDown()

            val after = viewModel.uiState.await { !it.threads.getValue(OMAR).isSending }
            assertEquals(listOf("m-1"), after.ids(OMAR))
            assertEquals("", after.threads.getValue(OMAR).draft)
        }
    }

    @Test
    fun failedSendKeepsTheDraftAndCanBeRetried() = main.run {
        conversations(conversation(OMAR))
        backend.reply(omarHistory, "[]")
        backend.fail("POST /messages", 500, "Panne")
        val viewModel = loadedViewModel()
        viewModel.openLoaded(OMAR)
        viewModel.type(OMAR, "Bonjour")

        viewModel.send(OMAR)

        val failed = viewModel.uiState.await { it.threads.getValue(OMAR).sendError != null }.threads.getValue(OMAR)
        assertEquals("Panne", failed.sendError)
        assertEquals("Bonjour", failed.draft)
        assertFalse(failed.isSending)
        assertTrue(failed.messages.isEmpty())

        backend.reply("POST /messages", message("m-1", ME, OMAR, "Bonjour"))
        viewModel.send(OMAR)
        val sent = viewModel.uiState.await { it.ids(OMAR).isNotEmpty() }.threads.getValue(OMAR)
        assertNull(sent.sendError)
        assertEquals("", sent.draft)
    }

    @Test
    fun textTypedDuringASendIsKeptAndASecondSendIsIgnored() = main.run {
        conversations(conversation(OMAR))
        backend.reply(omarHistory, "[]")
        val response = backend.replyLater("POST /messages", message("m-1", ME, OMAR, "Bonjour"))
        val viewModel = loadedViewModel()
        viewModel.openLoaded(OMAR)
        viewModel.type(OMAR, "Bonjour")
        viewModel.send(OMAR)

        viewModel.type(OMAR, "Autre chose")
        viewModel.send(OMAR)
        response.countDown()

        val state = viewModel.uiState.await { it.ids(OMAR).isNotEmpty() }
        assertEquals("Autre chose", state.threads.getValue(OMAR).draft)
        assertFalse(state.threads.getValue(OMAR).isSending)
        assertEquals(1, backend.calls("POST /messages").size)
    }

    @Test
    fun blankTextIsNotSentAndLongTextIsCut() = main.run {
        conversations()
        val viewModel = loadedViewModel()

        viewModel.send(OMAR)
        viewModel.type(OMAR, "  \n ")
        viewModel.send(OMAR)
        assertFalse(viewModel.uiState.value.threads.getValue(OMAR).isSending)

        viewModel.type(OMAR, "a".repeat(5001))
        assertEquals(5000, viewModel.uiState.value.threads.getValue(OMAR).draft.length)
        assertTrue(backend.calls("POST /messages").isEmpty())
    }

    @Test
    fun firstMessageCreatesTheConversation() = main.run {
        conversations(conversation(LINA))
        val viewModel = loadedViewModel()
        viewModel.openLoaded(OMAR)
        val empty = viewModel.uiState.value.threads.getValue(OMAR)
        assertTrue(empty.messages.isEmpty())
        assertNull(empty.loadError)

        backend.reply("POST /messages", message("m-1", ME, OMAR, "Bonjour"), 201)
        conversations(conversation(OMAR, "Bonjour"), conversation(LINA))
        backend.reply(omarHistory, "[${message("m-1", ME, OMAR, "Bonjour")}]")
        viewModel.type(OMAR, "Bonjour")
        viewModel.send(OMAR)

        val state = viewModel.uiState.await { it.conversations.size == 2 }
        assertEquals(OMAR, state.conversations.first().userId)
        assertEquals(listOf("m-1"), state.ids(OMAR))
        eventually("lecture de la nouvelle discussion") { backend.calls(omarHistory).size == 1 }
    }

    // --- Réception en direct ---

    @Test
    fun messageReceivedInTheOpenChatIsReadAtOnce() = main.run {
        conversations(conversation(LINA), conversation(OMAR))
        backend.reply(omarHistory, "[]")
        live { viewModel ->
            viewModel.openLoaded(OMAR)
            val reads = backend.calls(omarHistory).size
            val loads = backend.calls("GET /conversations").size

            backend.stomp.push(message("m-1", OMAR, ME, "Ça va ?"))

            val state = viewModel.uiState.await { it.ids(OMAR) == listOf("m-1") }
            assertEquals(OMAR, state.conversations.first().userId)
            assertEquals("Ça va ?", state.conversations.first().lastMessage)
            assertEquals(0L, state.unreadCount)
            eventually("relecture de l'historique") { backend.calls(omarHistory).size == reads + 1 }
            assertEquals(loads, backend.calls("GET /conversations").size)
        }
    }

    @Test
    fun messageReceivedElsewhereUpdatesTheUnreadCount() = main.run {
        conversations(conversation(OMAR), conversation(LINA))
        backend.reply(omarHistory, "[]")
        live { viewModel ->
            viewModel.openLoaded(OMAR)
            conversations(conversation(LINA, "Coucou", unread = 1), conversation(OMAR))

            backend.stomp.push(message("m-1", LINA, ME, "Coucou"))

            val state = viewModel.uiState.await { it.unreadCount == 1L }
            assertEquals(LINA, state.conversations.first().userId)
            assertEquals(listOf("m-1"), state.ids(LINA))
            assertTrue("l'autre discussion n'est pas marquée comme lue", backend.calls(linaHistory).isEmpty())
        }
    }

    @Test
    fun unknownSenderAppearsAfterAReload() = main.run {
        conversations()
        live { viewModel ->
            conversations(conversation(OMAR, "Bonjour", unread = 1))

            backend.stomp.push(message("m-1", OMAR, ME, "Bonjour"))

            val state = viewModel.uiState.await { it.conversations.isNotEmpty() }
            assertEquals(OMAR, state.conversations.single().firstName)
            assertEquals(1L, state.unreadCount)
        }
    }

    @Test
    fun reconnectionCatchesUpTheOpenChat() = main.run {
        conversations(conversation(OMAR))
        backend.reply(omarHistory, "[${message("m-1", OMAR, ME)}]")
        live { viewModel ->
            viewModel.openLoaded(OMAR)
            backend.reply(omarHistory, "[${message("m-1", OMAR, ME)},${message("m-2", OMAR, ME, at = "2026-12-20T11:00:00Z")}]")

            backend.cutNetwork()

            assertEquals(listOf("m-1", "m-2"), viewModel.uiState.await { it.ids(OMAR).size == 2 }.ids(OMAR))
            assertEquals(2, backend.stomp.subscriptions.value)
        }
    }
}
