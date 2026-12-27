package com.mohamedbenzraidi.proconnect.ui.jobs

import com.mohamedbenzraidi.proconnect.data.jobs.JobsRepository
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
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ApplicantsViewModelTest {

    @get:Rule val mainRule = MainDispatcherRule(UnconfinedTestDispatcher())
    @get:Rule val backend = FakeBackend()

    private val listRoute = "GET /opportunities/o-1/applications"
    private val decideRoute = "PATCH /opportunities/applications/a-1/status"

    private fun applicationJson(id: String, status: String = "PENDING") =
        """{"id":"$id","opportunityId":"o-1","opportunityTitle":"t","organization":"ACME","applicantId":"u-$id","applicantName":"Sara Test","status":"$status"}"""

    private suspend fun loadedViewModel(): ApplicantsViewModel {
        backend.reply(listRoute, "[${applicationJson("a-1")},${applicationJson("a-2")}]")
        return ApplicantsViewModel("o-1", JobsRepository(backend.api)).also { vm -> vm.uiState.await { !it.isLoading } }
    }

    private fun ApplicantsViewModel.statuses() = uiState.value.applicants.map { it.status }

    @Test
    fun failedLoadCanBeRetried() = runBlocking {
        backend.fail(listRoute, 403, "Vous ne pouvez pas consulter ces candidatures")
        val viewModel = ApplicantsViewModel("o-1", JobsRepository(backend.api))
        assertEquals("Vous ne pouvez pas consulter ces candidatures", viewModel.uiState.await { !it.isLoading }.loadError)

        backend.reply(listRoute, "[${applicationJson("a-1")}]")
        viewModel.load()

        val state = viewModel.uiState.await { it.applicants.isNotEmpty() }
        assertNull(state.loadError)
        assertFalse(state.isLoading)
    }

    @Test
    fun acceptingUpdatesOnlyThatApplicant() = runBlocking {
        val viewModel = loadedViewModel()
        backend.reply(decideRoute, applicationJson("a-1", "ACCEPTED"))
        val decided = CompletableDeferred<Unit>()

        viewModel.decide("a-1", accept = true) { decided.complete(Unit) }

        withTimeout(5_000) { decided.await() }
        assertEquals(listOf("ACCEPTED", "PENDING"), viewModel.statuses())
        assertEquals("Candidature acceptée.", viewModel.uiState.value.message)
        assertNull(viewModel.uiState.value.deciding)
        assertTrue(backend.calls(decideRoute).single().body.contains("\"ACCEPTED\""))
        viewModel.messageShown()
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun refusingSendsRejected() = runBlocking {
        val viewModel = loadedViewModel()
        backend.reply(decideRoute, applicationJson("a-1", "REJECTED"))

        viewModel.decide("a-1", accept = false) {}

        assertEquals("Candidature refusée.", viewModel.uiState.await { it.message != null }.message)
        assertEquals(listOf("REJECTED", "PENDING"), viewModel.statuses())
        assertTrue(backend.calls(decideRoute).single().body.contains("\"REJECTED\""))
    }

    @Test
    fun failedDecisionKeepsTheStatus() = runBlocking {
        val viewModel = loadedViewModel()
        backend.fail(decideRoute, 409, "Cette candidature a déjà été traitée")

        viewModel.decide("a-1", accept = true) { fail("les compteurs ne doivent pas être rafraîchis") }

        val state = viewModel.uiState.await { it.message != null }
        assertEquals("Cette candidature a déjà été traitée", state.message)
        assertEquals(listOf("PENDING", "PENDING"), viewModel.statuses())
        assertNull(state.deciding)
    }

    @Test
    fun secondDecisionIsIgnoredWhileTheFirstIsRunning() = runBlocking {
        val viewModel = loadedViewModel()
        val gate = backend.replyLater(decideRoute, applicationJson("a-1", "ACCEPTED"))

        viewModel.decide("a-1", accept = true) {}
        assertEquals("a-1", viewModel.uiState.value.deciding)
        viewModel.decide("a-2", accept = false) {}
        gate.countDown()

        viewModel.uiState.await { it.deciding == null }
        assertTrue(backend.calls("PATCH /opportunities/applications/a-2/status").isEmpty())
        assertEquals(listOf("ACCEPTED", "PENDING"), viewModel.statuses())
    }
}
