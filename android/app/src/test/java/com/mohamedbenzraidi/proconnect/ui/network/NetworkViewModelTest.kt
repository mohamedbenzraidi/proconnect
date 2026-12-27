package com.mohamedbenzraidi.proconnect.ui.network

import com.mohamedbenzraidi.proconnect.data.network.NetworkRepository
import com.mohamedbenzraidi.proconnect.data.remote.ConnectionDto
import com.mohamedbenzraidi.proconnect.ui.FakeBackend
import com.mohamedbenzraidi.proconnect.ui.MainThreadRule
import com.mohamedbenzraidi.proconnect.ui.await
import com.mohamedbenzraidi.proconnect.ui.eventually
import kotlinx.coroutines.delay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

private const val ME = "me"
private const val SEARCH = "GET /users/search"

class NetworkViewModelTest {

    @get:Rule val main = MainThreadRule()
    @get:Rule val backend = FakeBackend()

    private fun connection(id: String, from: String, to: String, status: String = "PENDING") =
        """{"id":"$id","senderId":"$from","senderName":"Nom $from","receiverId":"$to","receiverName":"Nom $to","status":"$status"}"""

    private fun suggestion(id: String) = """{"userId":"$id","firstName":"Nom","lastName":"$id","reasons":["Kotlin"]}"""

    private fun member(id: String) = """[{"id":"$id","firstName":"Nom","lastName":"$id","role":"STUDENT"}]"""

    private fun connections(vararg items: String) = backend.reply("GET /connections", items.joinToString(",", "[", "]"))

    @Before
    fun defaultReplies() {
        connections(connection("c-1", "omar", ME), connection("c-2", ME, "lina"), connection("c-3", "yto", ME, "ACCEPTED"))
        backend.reply("GET /recommendations/connections", "[${suggestion("adam")},${suggestion("nora")}]")
    }

    private suspend fun loadedViewModel() =
        NetworkViewModel(ME, NetworkRepository(backend.api)).also { vm -> vm.uiState.await { !it.isLoading } }

    // --- État ---

    @Test
    fun relationDependsOnTheStatusAndTheDirection() = main.run {
        val state = loadedViewModel().uiState.value

        assertEquals(Relation.Received("c-1"), state.relation("omar"))
        assertEquals(Relation.Sent("c-2"), state.relation("lina"))
        assertEquals(Relation.Contact("c-3"), state.relation("yto"))
        assertEquals(Relation.None, state.relation("adam"))
        assertEquals(listOf("c-1"), state.received.map { it.id })
        assertEquals(listOf("c-2"), state.sent.map { it.id })
        assertEquals(listOf("adam", "nora"), state.suggestions.map { it.userId })
    }

    @Test
    fun contactsAreSortedByTheOtherPersonsName() {
        fun contact(id: String, sender: String, receiver: String) = ConnectionDto(id, sender, sender, receiver, receiver, "ACCEPTED")
        val state = NetworkUiState(ME, connections = listOf(contact("1", "zineb", ME), contact("2", ME, "Badr"), contact("3", "amine", ME)))

        assertEquals(listOf("amine", "Badr", "zineb"), state.contacts.map { it.otherName(ME) })
        assertEquals(listOf("amine", "Badr", "zineb"), state.contacts.map { it.otherId(ME) })
    }

    @Test
    fun failedSuggestionsDoNotHideTheConnections() = main.run {
        backend.fail("GET /recommendations/connections", 500, "Panne")

        val state = loadedViewModel().uiState.value

        assertEquals("Panne", state.loadError)
        assertEquals(3, state.connections.size)
    }

    @Test
    fun failedRefreshKeepsWhatIsShown() = main.run {
        val viewModel = loadedViewModel()
        backend.fail("GET /connections", 500, "Panne")

        viewModel.refresh()

        val state = viewModel.uiState.await { !it.isRefreshing }
        assertEquals("Panne", state.loadError)
        assertEquals(3, state.connections.size)
    }

    // --- Recherche ---

    @Test
    fun searchWaitsForAPauseAndTwoCharacters() = main.run {
        val viewModel = loadedViewModel()
        backend.reply(SEARCH, member("sara"))

        viewModel.search("s")
        viewModel.search(" s ")
        delay(400)
        assertTrue(backend.calls(SEARCH).isEmpty())
        assertNull(viewModel.uiState.value.results)

        viewModel.search("sa")
        viewModel.search("sar")
        viewModel.search(" sara ")
        assertEquals(" sara ", viewModel.uiState.value.query)

        assertEquals(listOf("sara"), viewModel.uiState.await { it.results != null }.results?.map { it.id })
        assertEquals(listOf("query=sara"), backend.calls(SEARCH).map { it.query })
    }

    @Test
    fun answerToAnOlderSearchIsDropped() = main.run {
        val viewModel = loadedViewModel()
        val slow = backend.replyLater("$SEARCH?query=sara", member("sara"))
        backend.reply("$SEARCH?query=omar", member("omar"))
        viewModel.search("sara")
        eventually("recherche de sara") { backend.calls(SEARCH).size == 1 }

        viewModel.search("omar")
        viewModel.uiState.await { it.results != null }
        slow.countDown()
        delay(100)

        assertEquals(listOf("omar"), viewModel.uiState.value.results?.map { it.id })
    }

    @Test
    fun clearingTheSearchDropsTheAnswerOnItsWay() = main.run {
        val viewModel = loadedViewModel()
        val slow = backend.replyLater(SEARCH, member("sara"))
        viewModel.search("sara")
        eventually("recherche de sara") { backend.calls(SEARCH).size == 1 }

        viewModel.search("")
        slow.countDown()
        delay(100)

        assertNull(viewModel.uiState.value.results)
    }

    @Test
    fun failedSearchShowsAnErrorUntilTheNextOne() = main.run {
        val viewModel = loadedViewModel()
        backend.fail(SEARCH, 500, "Panne")

        viewModel.search("sara")
        val failed = viewModel.uiState.await { it.searchError != null }
        assertEquals("Panne", failed.searchError)
        assertNull(failed.results)

        backend.reply(SEARCH, "[]")
        viewModel.search("sarah")
        assertNull(viewModel.uiState.value.searchError)
        assertEquals(0, viewModel.uiState.await { it.results != null }.results?.size)
    }

    // --- Actions ---

    @Test
    fun connectingSendsOneRequestAndRemovesTheSuggestion() = main.run {
        val viewModel = loadedViewModel()
        val response = backend.replyLater("POST /connections/request", connection("c-9", ME, "adam"))

        viewModel.connect("adam")
        assertEquals(setOf("adam"), viewModel.uiState.value.busy)
        viewModel.connect("adam")
        response.countDown()

        val state = viewModel.uiState.await { it.busy.isEmpty() }
        assertEquals("Demande envoyée.", state.message)
        assertEquals(Relation.Sent("c-9"), state.relation("adam"))
        assertEquals(listOf("nora"), state.suggestions.map { it.userId })
        assertTrue(backend.calls("POST /connections/request").single().body.contains("\"receiverId\":\"adam\""))
        viewModel.messageShown()
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun acceptingTurnsTheRequestIntoAContact() = main.run {
        val viewModel = loadedViewModel()
        backend.reply("POST /connections/c-1/accept", connection("c-1", "omar", ME, "ACCEPTED"))

        viewModel.accept("c-1")

        val state = viewModel.uiState.await { it.message != null }
        assertEquals("Nom omar fait partie de vos contacts.", state.message)
        assertEquals(Relation.Contact("c-1"), state.relation("omar"))
        assertTrue(state.received.isEmpty())
        assertTrue(state.busy.isEmpty())
    }

    @Test
    fun removingForgetsTheConnection() = main.run {
        val viewModel = loadedViewModel()
        backend.reply("DELETE /connections/c-3", "", 204)

        viewModel.remove("c-3", "Contact retiré.")

        val state = viewModel.uiState.await { it.message != null }
        assertEquals("Contact retiré.", state.message)
        assertEquals(Relation.None, state.relation("yto"))
        assertEquals(2, state.connections.size)
    }

    @Test
    fun actionsOnDifferentPeopleRunTogether() = main.run {
        val viewModel = loadedViewModel()
        val slow = backend.replyLater("POST /connections/c-1/accept", connection("c-1", "omar", ME, "ACCEPTED"))
        backend.reply("DELETE /connections/c-2", "", 204)

        viewModel.accept("c-1")
        viewModel.remove("c-2", "Demande annulée.")

        assertEquals(setOf("c-1"), viewModel.uiState.await { it.message == "Demande annulée." }.busy)
        slow.countDown()
        val state = viewModel.uiState.await { it.busy.isEmpty() }
        assertEquals(Relation.Contact("c-1"), state.relation("omar"))
        assertEquals(Relation.None, state.relation("lina"))
    }

    @Test
    fun failedActionReloadsTheRealState() = main.run {
        val viewModel = loadedViewModel()
        backend.fail("POST /connections/c-1/accept", 404, "Demande introuvable")
        connections(connection("c-2", ME, "lina", "ACCEPTED"))

        viewModel.accept("c-1")

        val state = viewModel.uiState.await { it.connections.size == 1 }
        assertEquals("Demande introuvable", state.message)
        assertEquals(Relation.None, state.relation("omar"))
        assertEquals(Relation.Contact("c-2"), state.relation("lina"))
        assertFalse("c-1" in state.busy)
    }
}
