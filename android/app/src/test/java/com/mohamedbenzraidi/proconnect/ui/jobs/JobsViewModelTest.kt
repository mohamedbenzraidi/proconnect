package com.mohamedbenzraidi.proconnect.ui.jobs

import com.mohamedbenzraidi.proconnect.data.jobs.JobsRepository
import com.mohamedbenzraidi.proconnect.data.remote.OpportunityRequest
import com.mohamedbenzraidi.proconnect.ui.FakeBackend
import com.mohamedbenzraidi.proconnect.ui.MainDispatcherRule
import com.mohamedbenzraidi.proconnect.ui.await
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class JobsViewModelTest {

    @get:Rule val mainRule = MainDispatcherRule(UnconfinedTestDispatcher())
    @get:Rule val backend = FakeBackend()

    private val request = OpportunityRequest(
        title = "Stage SQL", organization = "ACME", description = "Données", location = "Rabat",
        employmentType = "STAGE", requiredSkills = "SQL",
    )

    private fun offerJson(id: String, title: String, type: String = "STAGE", extra: String = "") =
        """{"id":"$id","title":"$title","organization":"ACME","description":"d","location":"Rabat","employmentType":"$type"$extra}"""

    private fun applicationJson(id: String, offerId: String) =
        """{"id":"$id","opportunityId":"$offerId","opportunityTitle":"t","organization":"ACME","applicantId":"u-1","applicantName":"Sara Test","status":"PENDING"}"""

    @Before
    fun defaultReplies() {
        backend.reply("GET /opportunities", "[${offerJson("o-1", "Stage Kotlin")},${offerJson("o-2", "Développeur Java", "CDI")}]")
        backend.reply("GET /opportunities/my-applications", "[${applicationJson("a-1", "o-1")}]")
        backend.reply("GET /opportunities/mine", "[]")
    }

    private suspend fun loadedViewModel() =
        JobsViewModel(JobsRepository(backend.api)).also { vm -> vm.uiState.await { !it.isLoading } }

    private fun JobsUiState.offerIds() = offers.map { it.id }

    @Test
    fun offersAndApplicationsAreLoadedAtStart() = runBlocking {
        val state = loadedViewModel().uiState.value

        assertEquals(listOf("o-1", "o-2"), state.offerIds())
        assertEquals("a-1", state.applicationFor("o-1")?.id)
        assertNull(state.applicationFor("o-2"))
        assertNull(state.loadError)
    }

    @Test
    fun searchAndContractFilterAreCombined() = runBlocking {
        val viewModel = loadedViewModel()
        fun visible() = viewModel.uiState.value.visibleOffers.map { it.id }

        viewModel.search("developpeur")
        assertEquals(listOf("o-2"), visible())
        viewModel.filterContract("STAGE")
        assertEquals(emptyList<String>(), visible())
        viewModel.search("")
        assertEquals(listOf("o-1"), visible())
        viewModel.filterContract(null)
        assertEquals(listOf("o-1", "o-2"), visible())
    }

    @Test
    fun oneFailedCallDoesNotHideTheOthers() = runBlocking {
        backend.fail("GET /opportunities", 500, "Panne")

        val state = loadedViewModel().uiState.value

        assertEquals("Panne", state.loadError)
        assertTrue(state.offers.isEmpty())
        assertEquals(1, state.applications.size)
    }

    @Test
    fun failedRefreshKeepsTheOffersAlreadyShown() = runBlocking {
        val viewModel = loadedViewModel()
        backend.fail("GET /opportunities", 500, "Panne")

        viewModel.refresh()

        val state = viewModel.uiState.await { it.loadError != null }
        assertEquals("Panne", state.loadError)
        assertEquals(listOf("o-1", "o-2"), state.offerIds())
        assertFalse(state.isRefreshing)
    }

    @Test
    fun applyingAddsTheApplication() = runBlocking {
        val viewModel = loadedViewModel()
        backend.reply("POST /opportunities/o-2/apply", applicationJson("a-2", "o-2"), 201)

        viewModel.apply("o-2")

        val state = viewModel.uiState.await { it.message != null }
        assertEquals("Candidature envoyée.", state.message)
        assertEquals("a-2", state.applicationFor("o-2")?.id)
        assertEquals("a-1", state.applicationFor("o-1")?.id)
        assertNull(state.applyingTo)
    }

    @Test
    fun refusedApplicationShowsTheReason() = runBlocking {
        val viewModel = loadedViewModel()
        backend.fail("POST /opportunities/o-2/apply", 409, "Cette opportunité n'est plus disponible")

        viewModel.apply("o-2")

        val state = viewModel.uiState.await { it.message != null }
        assertEquals("Cette opportunité n'est plus disponible", state.message)
        assertNull(state.applicationFor("o-2"))
        assertNull(state.applyingTo)
    }

    @Test
    fun secondApplicationIsIgnoredWhileTheFirstIsRunning() = runBlocking {
        val viewModel = loadedViewModel()
        val gate = backend.replyLater("POST /opportunities/o-2/apply", applicationJson("a-2", "o-2"))

        viewModel.apply("o-2")
        assertEquals("o-2", viewModel.uiState.value.applyingTo)
        viewModel.apply("o-2")
        gate.countDown()

        viewModel.uiState.await { it.applyingTo == null }
        assertEquals(1, backend.calls("POST /opportunities/o-2/apply").size)
    }

    @Test
    fun unlistedOfferIsFetchedOnce() = runBlocking {
        val viewModel = loadedViewModel()
        backend.reply("GET /opportunities/o-9", offerJson("o-9", "Ancienne offre"))

        viewModel.ensureOffer("o-1")
        viewModel.ensureOffer("o-9")
        assertEquals("Ancienne offre", viewModel.uiState.await { it.offer("o-9") != null }.offer("o-9")?.title)
        viewModel.ensureOffer("o-9")

        assertEquals(1, backend.calls("GET /opportunities/o-9").size)
        assertTrue(backend.calls("GET /opportunities/o-1").isEmpty())
    }

    @Test
    fun deletedOfferGivesAMessage() = runBlocking {
        val viewModel = loadedViewModel()
        backend.fail("GET /opportunities/o-9", 404, "Opportunité introuvable")

        viewModel.ensureOffer("o-9")

        assertEquals("Opportunité introuvable", viewModel.uiState.await { it.message != null }.message)
    }

    @Test
    fun publishedOfferAppearsInTheReloadedLists() = runBlocking {
        val viewModel = loadedViewModel()
        backend.reply("POST /opportunities", offerJson("o-3", "Stage SQL"), 201)
        backend.reply("GET /opportunities/mine", "[${offerJson("o-3", "Stage SQL", extra = ""","applicationCount":0,"pendingCount":0""")}]")
        viewModel.openEditor(JobEditor.New)

        viewModel.saveOffer(null, request)

        val state = viewModel.uiState.await { it.myOffers.isNotEmpty() }
        assertEquals("Offre publiée.", state.message)
        assertNull(state.editor)
        assertFalse(state.isSaving)
        assertEquals(0L, state.offer("o-3")?.applicationCount)
        assertTrue(backend.calls("POST /opportunities").single().body.contains("\"title\":\"Stage SQL\""))
    }

    @Test
    fun existingOfferIsReplaced() = runBlocking {
        val viewModel = loadedViewModel()
        backend.reply("PUT /opportunities/o-1", offerJson("o-1", "Stage SQL"))

        viewModel.saveOffer("o-1", request)

        assertEquals("Offre modifiée.", viewModel.uiState.await { it.message != null }.message)
        assertEquals(1, backend.calls("PUT /opportunities/o-1").size)
        assertTrue(backend.calls("POST /opportunities").isEmpty())
    }

    @Test
    fun refusedOfferKeepsTheEditorAndClearsErrorsFieldByField() = runBlocking {
        val viewModel = loadedViewModel()
        backend.fail("POST /opportunities", 400, "Données invalides", """{"title":"trop long","location":"vide"}""")
        viewModel.openEditor(JobEditor.New)

        viewModel.saveOffer(null, request)

        val state = viewModel.uiState.await { it.editError != null }
        assertEquals("Données invalides", state.editError)
        assertEquals(JobEditor.New, state.editor)
        assertFalse(state.isSaving)
        viewModel.clearFieldError("title")
        assertEquals(mapOf("location" to "vide"), viewModel.uiState.value.editFieldErrors)
        viewModel.closeEditor()
        assertTrue(viewModel.uiState.value.editFieldErrors.isEmpty())
    }

    @Test
    fun deletedOfferLeavesTheListsAndTheScreen() = runBlocking {
        backend.reply("GET /opportunities/mine", "[${offerJson("o-1", "Stage Kotlin")}]")
        val viewModel = loadedViewModel()
        backend.reply("DELETE /opportunities/o-1", "", 204)
        val left = CompletableDeferred<Unit>()

        viewModel.deleteOffer("o-1") { left.complete(Unit) }

        withTimeout(5_000) { left.await() }
        val state = viewModel.uiState.value
        assertEquals("Offre supprimée.", state.message)
        assertEquals(listOf("o-2"), state.offerIds())
        assertNull(state.offer("o-1"))
        assertFalse(state.isSaving)
    }

    @Test
    fun failedDeletionStaysOnTheOffer() = runBlocking {
        val viewModel = loadedViewModel()
        backend.fail("DELETE /opportunities/o-1", 403, "Vous ne pouvez pas supprimer cette opportunité")

        viewModel.deleteOffer("o-1") { fail("l'écran ne doit pas se fermer") }

        val state = viewModel.uiState.await { it.editError != null }
        assertEquals("Vous ne pouvez pas supprimer cette opportunité", state.editError)
        assertEquals(listOf("o-1", "o-2"), state.offerIds())
        assertFalse(state.isSaving)
    }
}
