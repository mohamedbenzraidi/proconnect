package com.mohamedbenzraidi.proconnect.ui.ai

import com.mohamedbenzraidi.proconnect.data.ai.AiRepository
import com.mohamedbenzraidi.proconnect.data.remote.CoachExchange
import com.mohamedbenzraidi.proconnect.data.remote.CoachRequest
import com.mohamedbenzraidi.proconnect.data.remote.apiJson
import com.mohamedbenzraidi.proconnect.ui.FakeBackend
import com.mohamedbenzraidi.proconnect.ui.MainThreadRule
import com.mohamedbenzraidi.proconnect.ui.await
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val ANALYZE = "POST /ai/analyze-profile"
private const val CHAT = "POST /ai/chat"

class AiViewModelTest {

    @get:Rule val main = MainThreadRule()
    @get:Rule val backend = FakeBackend()

    private val viewModel by lazy { AiViewModel(AiRepository(backend.api)) }
    private val state get() = viewModel.uiState.value

    private fun analysis(score: Int) =
        """{"profileScore":$score,"strengths":["Kotlin"],"improvements":[],"suggestedHeadline":null,"missingSkills":[]}"""

    private fun opinion(summary: String) = """{"matchPercentage":80.0,"summary":"$summary","recommendation":"Postulez"}"""

    private suspend fun ask(question: String, reply: String) {
        backend.reply(CHAT, """{"reply":"$reply"}""")
        viewModel.type(question)
        viewModel.ask()
        viewModel.uiState.await { it.coach.pending == null }
    }

    private fun sent() = backend.calls(CHAT).map { apiJson.decodeFromString<CoachRequest>(it.body) }

    // --- Analyse du profil ---

    @Test
    fun nothingIsRequestedBeforeAsking() = main.run {
        assertFalse(state.analysis.isLoading)
        kotlinx.coroutines.delay(50)
        assertTrue(backend.calls(ANALYZE).isEmpty() && backend.calls(CHAT).isEmpty())
    }

    @Test
    fun analysisIsRequestedOnceAtATime() = main.run {
        val response = backend.replyLater(ANALYZE, analysis(70))

        viewModel.analyzeProfile()
        viewModel.analyzeProfile()
        assertTrue(state.analysis.isLoading)
        response.countDown()

        val answer = viewModel.uiState.await { !it.analysis.isLoading }.analysis
        assertEquals(70, answer.value?.profileScore)
        assertEquals(listOf("Kotlin"), answer.value?.strengths)
        assertEquals(1, backend.calls(ANALYZE).size)
    }

    @Test
    fun previousAnalysisStaysWhileReloadingAndAfterAFailure() = main.run {
        backend.reply(ANALYZE, analysis(70))
        viewModel.analyzeProfile()
        viewModel.uiState.await { it.analysis.value != null }

        backend.fail(ANALYZE, 429, "Trop de demandes")
        viewModel.analyzeProfile()
        assertEquals(70, state.analysis.value?.profileScore)
        assertTrue(state.analysis.isLoading)
        val failed = viewModel.uiState.await { !it.analysis.isLoading }.analysis
        assertEquals("Trop de demandes", failed.error)
        assertEquals(70, failed.value?.profileScore)

        backend.reply(ANALYZE, analysis(85))
        viewModel.analyzeProfile()
        assertNull("l'erreur disparaît dès la nouvelle demande", state.analysis.error)
        assertEquals(AiAnswer(viewModel.uiState.await { it.analysis.value?.profileScore == 85 }.analysis.value), state.analysis)
    }

    // --- Avis sur les offres ---

    @Test
    fun opinionsAreSeparateForEachOffer() = main.run {
        val slow = backend.replyLater("GET /ai/match/o-1", opinion("Avis 1"))
        backend.fail("GET /ai/match/o-2", 503, "Indisponible")
        backend.reply("GET /ai/match/o-3", opinion("Avis 3"))

        viewModel.askOpinion("o-1")
        viewModel.askOpinion("o-1")
        viewModel.askOpinion("o-2")
        viewModel.askOpinion("o-3")
        val before = viewModel.uiState.await { it.opinions["o-2"]?.error != null && it.opinions["o-3"]?.value != null }
        assertEquals(AiAnswer<Nothing>(isLoading = true), before.opinions["o-1"])
        assertNull(before.opinions["o-2"]?.value)
        slow.countDown()

        val after = viewModel.uiState.await { it.opinions["o-1"]?.isLoading == false }
        assertEquals("Avis 1", after.opinions["o-1"]?.value?.summary)
        assertEquals("Avis 3", after.opinions["o-3"]?.value?.summary)
        assertEquals("Indisponible", after.opinions["o-2"]?.error)
        assertEquals(1, backend.calls("GET /ai/match/o-1").size)
        assertFalse(after.analysis.isLoading)
    }

    // --- Coach ---

    @Test
    fun questionIsTrimmedAndAddedWithItsReply() = main.run {
        val response = backend.replyLater(CHAT, """{"reply":"Souriez"}""")
        viewModel.type("  Un conseil ? ")

        viewModel.ask()
        assertEquals("Un conseil ?", state.coach.pending)
        assertEquals("", state.coach.draft)
        viewModel.ask("Autre question")
        response.countDown()

        val coach = viewModel.uiState.await { it.coach.pending == null }.coach
        assertEquals(listOf(CoachExchange("Un conseil ?", "Souriez")), coach.exchanges)
        assertEquals(listOf(CoachRequest("Un conseil ?", emptyList())), sent())
    }

    @Test
    fun onlyTheLastSixExchangesAreSentInOrder() = main.run {
        for (i in 1..8) ask("Q$i", "R$i")

        assertEquals(8, state.coach.exchanges.size)
        assertEquals(listOf(CoachExchange("Q1", "R1")), sent()[1].history)
        assertEquals((1..6).map { CoachExchange("Q$it", "R$it") }, sent()[6].history)
        assertEquals((2..7).map { CoachExchange("Q$it", "R$it") }, sent()[7].history)
    }

    @Test
    fun failedQuestionComesBackInTheEmptyField() = main.run {
        ask("Q1", "R1")
        backend.fail(CHAT, 429, "Trop de demandes")
        viewModel.type("Q2")

        viewModel.ask()

        val coach = viewModel.uiState.await { it.coach.error != null }.coach
        assertEquals("Trop de demandes", coach.error)
        assertEquals("Q2", coach.draft)
        assertNull(coach.pending)
        assertEquals("l'échec n'entre pas dans l'historique", 1, coach.exchanges.size)

        viewModel.type("Q2 ?")
        assertNull(state.coach.error)
    }

    @Test
    fun textTypedWhileWaitingIsKeptAfterAFailureAndASuccess() = main.run {
        val failure = backend.replyLater(CHAT, "pas du JSON")
        viewModel.type("Q1")
        viewModel.ask()
        viewModel.type("Suite")
        failure.countDown()
        val failed = viewModel.uiState.await { it.coach.pending == null }.coach
        assertEquals("Suite", failed.draft)
        assertEquals("Réponse inattendue du serveur.", failed.error)

        val success = backend.replyLater(CHAT, """{"reply":"R2"}""")
        viewModel.ask("Q2")
        viewModel.type("Encore")
        success.countDown()
        assertEquals("Encore", viewModel.uiState.await { it.coach.exchanges.isNotEmpty() }.coach.draft)
    }

    @Test
    fun blankQuestionIsNotSentAndLongOneIsCut() = main.run {
        viewModel.type(" \n ")
        viewModel.ask()
        assertNull(state.coach.pending)

        viewModel.type("a".repeat(5001))
        assertEquals(5000, state.coach.draft.length)
        assertTrue(backend.calls(CHAT).isEmpty())
    }

    @Test
    fun suggestedQuestionKeepsTheDraft() = main.run {
        backend.reply(CHAT, """{"reply":"R"}""")
        viewModel.type("Mon brouillon")
        viewModel.ask("Suggestion")
        viewModel.uiState.await { it.coach.pending == null }

        assertEquals("Suggestion", sent().single().message)
        assertEquals("Mon brouillon", state.coach.draft)
    }

    /** Au-delà de 10 000 caractères, le backend refuserait l'historique et toutes les questions suivantes. */
    @Test
    fun veryLongReplyIsShortenedOnlyInTheHistory() = main.run {
        ask("Q1", "a".repeat(10_001))
        ask("Q2", "R2")

        assertEquals(10_000, sent().last().history.single().reply.length)
        assertEquals(10_001, state.coach.exchanges.first().reply.length)
    }
}
