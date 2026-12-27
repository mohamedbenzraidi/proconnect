package com.mohamedbenzraidi.proconnect.ui

import com.mohamedbenzraidi.proconnect.data.messages.MessageSocket
import com.mohamedbenzraidi.proconnect.data.messages.MessagesRepository
import com.mohamedbenzraidi.proconnect.data.network.NetworkRepository
import com.mohamedbenzraidi.proconnect.data.session.Session
import com.mohamedbenzraidi.proconnect.ui.messages.MessagesViewModel
import com.mohamedbenzraidi.proconnect.ui.network.NetworkUiState
import com.mohamedbenzraidi.proconnect.ui.network.NetworkViewModel
import com.mohamedbenzraidi.proconnect.ui.network.Relation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Une liste demandée avant une action, mais reçue après, ne doit pas effacer cette action. */
class StaleResponseTest {

    @get:Rule val main = MainThreadRule()
    @get:Rule val backend = FakeBackend()

    private fun connection(status: String, from: String, to: String) =
        """{"id":"c-1","senderId":"$from","senderName":"Nom $from","receiverId":"$to","receiverName":"Nom $to","status":"$status"}"""

    /** Lance [action] pendant qu'une actualisation attend encore la liste [before], puis laisse arriver cette liste. */
    private suspend fun networkAfter(before: String, after: String, action: (NetworkViewModel) -> Unit): NetworkUiState {
        backend.reply("GET /connections", before)
        backend.reply("GET /recommendations/connections", "[]")
        val viewModel = NetworkViewModel("me", NetworkRepository(backend.api))
        viewModel.uiState.await { !it.isLoading }
        val slow = backend.replyLater("GET /connections", before)
        viewModel.refresh()
        eventually("actualisation demandée") { backend.calls("GET /connections").size == 2 }
        // Le serveur connaît l'action dès qu'il y a répondu : un nouvel appel renvoie la liste à jour.
        backend.reply("GET /connections", after)

        action(viewModel)
        viewModel.uiState.await { it.message != null }
        slow.countDown()
        viewModel.uiState.await { !it.isRefreshing }
        delay(100)
        return viewModel.uiState.value
    }

    @Test
    fun sentRequestIsKept() = main.run {
        backend.reply("POST /connections/request", connection("PENDING", "me", "adam"))

        val state = networkAfter("[]", "[${connection("PENDING", "me", "adam")}]") { it.connect("adam") }

        assertEquals(Relation.Sent("c-1"), state.relation("adam"))
        assertEquals(1, state.connections.size)
    }

    @Test
    fun acceptedRequestStaysAContact() = main.run {
        backend.reply("POST /connections/c-1/accept", connection("ACCEPTED", "omar", "me"))

        val state = networkAfter("[${connection("PENDING", "omar", "me")}]", "[${connection("ACCEPTED", "omar", "me")}]") {
            it.accept("c-1")
        }

        assertEquals(Relation.Contact("c-1"), state.relation("omar"))
    }

    @Test
    fun removedContactDoesNotComeBack() = main.run {
        backend.reply("DELETE /connections/c-1", "", 204)

        val state = networkAfter("[${connection("ACCEPTED", "omar", "me")}]", "[]") { it.remove("c-1", "Contact retiré.") }

        assertEquals(Relation.None, state.relation("omar"))
    }

    @Test
    fun sentMessageStaysInTheConversationList() = main.run {
        val before = """[{"id":"c","userId":"omar","firstName":"o","lastName":"t","lastMessage":"Ancien","lastMessageAt":"2026-12-20T08:00:00Z"}]"""
        backend.reply("GET /conversations", before)
        val viewModel = MessagesViewModel("me", MessagesRepository(backend.api, MessageSocket(backend.baseUrl, backend.sessionStore)))
        viewModel.load()
        viewModel.uiState.await { !it.isLoading }
        val slow = backend.replyLater("GET /conversations", before)
        backend.reply("POST /messages", """{"id":"m","conversationId":"c","senderId":"me","recipientId":"omar","content":"Nouveau","createdAt":"2026-12-20T10:00:00Z"}""")
        viewModel.refresh()
        eventually("actualisation demandée") { backend.calls("GET /conversations").size == 2 }
        backend.reply("GET /conversations", before.replace("Ancien", "Nouveau"))

        viewModel.type("omar", "Nouveau")
        viewModel.send("omar")
        viewModel.uiState.await { it.conversations.first().lastMessage == "Nouveau" }
        slow.countDown()
        viewModel.uiState.await { !it.isRefreshing }
        delay(100)

        assertEquals("Nouveau", viewModel.uiState.value.conversations.first().lastMessage)
    }

    @Test
    fun messageReceivedInTheOpenChatStaysInTheListAndIsRead() = main.run {
        val history = "GET /conversations/c/messages"
        val before = """[{"id":"c","userId":"omar","firstName":"o","lastName":"t","lastMessage":"Ancien","lastMessageAt":"2026-12-20T08:00:00Z"}]"""
        val message = """{"id":"m","conversationId":"c","senderId":"omar","recipientId":"me","content":"Nouveau","createdAt":"2026-12-20T10:00:00Z"}"""
        backend.sessionStore.save(Session("jwt", "me", "me@example.com", "Sara", "Test"))
        backend.reply("GET /conversations", before)
        backend.reply(history, "[]")
        val viewModel = MessagesViewModel("me", MessagesRepository(backend.api, MessageSocket(backend.baseUrl, backend.sessionStore)))
        val listening = launch { viewModel.listen() }
        viewModel.uiState.await { !it.isLoading }
        viewModel.open("omar")
        viewModel.uiState.await { it.threads["omar"]?.isLoading == false }
        val loads = backend.calls("GET /conversations").size
        val reads = backend.calls(history).size
        val slow = backend.replyLater("GET /conversations", before)
        viewModel.refresh()
        eventually("actualisation demandée") { backend.calls("GET /conversations").size == loads + 1 }
        backend.reply("GET /conversations", before.replace("Ancien", "Nouveau"))
        backend.reply(history, "[$message]")

        backend.stomp.push(message)
        viewModel.uiState.await { it.conversations.first().lastMessage == "Nouveau" }
        slow.countDown()
        viewModel.uiState.await { !it.isRefreshing }
        eventually("historique relu, donc message marqué comme lu") { backend.calls(history).size > reads }
        delay(100)
        listening.cancelAndJoin()

        val state = viewModel.uiState.value
        assertEquals("Nouveau", state.conversations.first().lastMessage)
        assertEquals(0L, state.unreadCount)
        assertEquals(listOf("m"), state.threads.getValue("omar").messages.map { it.id })
    }
}
