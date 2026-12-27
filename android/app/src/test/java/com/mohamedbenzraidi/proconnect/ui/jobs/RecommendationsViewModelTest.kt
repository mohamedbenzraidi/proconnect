package com.mohamedbenzraidi.proconnect.ui.jobs

import com.mohamedbenzraidi.proconnect.data.jobs.RecommendationsRepository
import com.mohamedbenzraidi.proconnect.data.remote.CareerPreferencesDto
import com.mohamedbenzraidi.proconnect.ui.FakeBackend
import com.mohamedbenzraidi.proconnect.ui.MainThreadRule
import com.mohamedbenzraidi.proconnect.ui.await
import com.mohamedbenzraidi.proconnect.ui.eventually
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

private const val FEED = "GET /recommendations/opportunities"

class RecommendationsViewModelTest {

    @get:Rule val main = MainThreadRule()
    @get:Rule val backend = FakeBackend()

    private val preferences = CareerPreferencesDto(listOf("Rabat"), listOf("STAGE"), listOf("REMOTE"), emptyList(), emptyList())
    private val preferencesJson =
        """{"preferredLocations":["Rabat"],"preferredEmploymentTypes":["STAGE"],"preferredWorkArrangements":["REMOTE"],"targetRoles":[],"areasOfInterest":[]}"""
    private val emptyPreferencesJson =
        """{"preferredLocations":[],"preferredEmploymentTypes":[],"preferredWorkArrangements":[],"targetRoles":[],"areasOfInterest":[]}"""

    private fun offerJson(id: String) =
        """{"id":"$id","title":"Offre $id","organization":"ACME","description":"d","location":"Rabat","employmentType":"STAGE"}"""

    private fun page(number: Int, hasNext: Boolean, vararg scores: Pair<String, Double?>) = backend.reply(
        "$FEED?page=$number&size=20",
        scores.joinToString(",", """{"page":$number,"hasNext":$hasNext,"items":[""", "]}") { (id, score) ->
            """{"opportunity":${offerJson(id)},"match":{"score":$score,"coveragePercentage":50.0,"skills":{"score":$score}},"reasons":["r"]}"""
        },
    )

    @Before
    fun defaultReplies() = backend.reply("GET /preferences/me", emptyPreferencesJson)

    private suspend fun loadedViewModel() = RecommendationsViewModel(RecommendationsRepository(backend.api)).also { vm ->
        vm.load()
        vm.uiState.await { !it.isLoading }
    }

    private fun RecommendationsUiState.ids() = items.map { it.opportunity.id }

    @Test
    fun offersWithNothingInCommonAreLeftOutAndEndTheList() = main.run {
        page(0, hasNext = true, "o-1" to 80.0, "o-2" to 0.5, "o-3" to 0.0, "o-4" to null)

        val state = loadedViewModel().uiState.value

        assertEquals(listOf("o-1", "o-2"), state.ids())
        assertNull("les pages suivantes n'ont plus rien en commun", state.nextPage)
        assertEquals(emptyList<String>(), state.preferences?.targetRoles)
        assertNull(state.loadError)
    }

    @Test
    fun nextPageIsAddedWithoutDuplicates() = main.run {
        page(0, hasNext = true, "o-1" to 90.0, "o-2" to 80.0)
        page(1, hasNext = false, "o-2" to 80.0, "o-3" to 70.0)
        val viewModel = loadedViewModel()
        assertEquals(1, viewModel.uiState.value.nextPage)

        viewModel.loadMore()
        viewModel.loadMore()
        assertTrue(viewModel.uiState.value.isLoadingMore)

        val state = viewModel.uiState.await { !it.isLoadingMore }
        assertEquals(listOf("o-1", "o-2", "o-3"), state.ids())
        assertNull(state.nextPage)
        viewModel.loadMore()
        assertFalse(viewModel.uiState.value.isLoadingMore)
        assertEquals(listOf("page=0&size=20", "page=1&size=20"), backend.calls(FEED).map { it.query })
    }

    @Test
    fun failedNextPageCanBeRetried() = main.run {
        page(0, hasNext = true, "o-1" to 90.0)
        backend.fail("$FEED?page=1&size=20", 500, "Panne")
        val viewModel = loadedViewModel()

        viewModel.loadMore()

        val failed = viewModel.uiState.await { it.message != null }
        assertEquals("Panne", failed.message)
        assertEquals(listOf("o-1"), failed.ids())
        assertFalse(failed.isLoadingMore)
        assertEquals(1, failed.nextPage)

        page(1, hasNext = false, "o-2" to 10.0)
        viewModel.loadMore()
        assertEquals(listOf("o-1", "o-2"), viewModel.uiState.await { it.items.size == 2 }.ids())
    }

    @Test
    fun reloadingReplacesTheListAndDropsThePageBeingLoaded() = main.run {
        page(0, hasNext = true, "o-1" to 90.0)
        val viewModel = loadedViewModel()
        val slowPage = backend.replyLater("$FEED?page=1&size=20", """{"page":1,"hasNext":true,"items":[]}""")
        viewModel.loadMore()
        eventually("page 1 demandée") { backend.calls(FEED).size == 2 }
        page(0, hasNext = false, "o-5" to 95.0)

        viewModel.load()
        assertFalse(viewModel.uiState.value.isLoading)
        viewModel.uiState.await { it.ids() == listOf("o-5") }
        slowPage.countDown()
        kotlinx.coroutines.delay(100)

        val state = viewModel.uiState.value
        assertEquals(listOf("o-5"), state.ids())
        assertNull(state.nextPage)
        assertFalse(state.isLoadingMore)
    }

    @Test
    fun failedRefreshKeepsTheListThenRecovers() = main.run {
        page(0, hasNext = false, "o-1" to 90.0)
        val viewModel = loadedViewModel()
        backend.fail("$FEED?page=0&size=20", 500, "Panne")

        viewModel.refresh()
        val failed = viewModel.uiState.await { !it.isRefreshing }
        assertEquals("Panne", failed.loadError)
        assertEquals(listOf("o-1"), failed.ids())

        page(0, hasNext = false, "o-2" to 90.0)
        viewModel.load()
        assertNull(viewModel.uiState.await { it.ids() == listOf("o-2") }.loadError)
    }

    @Test
    fun savedPreferencesCloseTheFormAndReloadTheRanking() = main.run {
        page(0, hasNext = false, "o-1" to 50.0)
        val viewModel = loadedViewModel()
        viewModel.editPreferences()
        backend.reply("PUT /preferences/me", preferencesJson)
        backend.reply("GET /preferences/me", preferencesJson)
        page(0, hasNext = false, "o-2" to 95.0, "o-1" to 50.0)

        viewModel.savePreferences(preferences)
        assertTrue(viewModel.uiState.value.isSaving)
        viewModel.savePreferences(preferences)

        val state = viewModel.uiState.await { it.items.size == 2 }
        assertEquals("Critères enregistrés.", state.message)
        assertEquals(preferences, state.preferences)
        assertFalse(state.isEditingPreferences)
        assertFalse(state.isSaving)
        val body = backend.calls("PUT /preferences/me").single().body
        assertTrue("les listes vides sont envoyées : $body", body.contains("\"targetRoles\":[]"))
    }

    @Test
    fun failedSaveKeepsTheFormAndThePreviousPreferences() = main.run {
        page(0, hasNext = false, "o-1" to 50.0)
        val viewModel = loadedViewModel()
        viewModel.editPreferences()
        backend.fail("PUT /preferences/me", 400, "Données invalides")

        viewModel.savePreferences(preferences)

        val state = viewModel.uiState.await { it.editError != null }
        assertEquals("Données invalides", state.editError)
        assertTrue(state.isEditingPreferences)
        assertFalse(state.isSaving)
        assertEquals(emptyList<String>(), state.preferences?.preferredLocations)
        assertEquals("pas de rechargement", 1, backend.calls(FEED).size)

        viewModel.closePreferences()
        viewModel.editPreferences()
        assertNull(viewModel.uiState.value.editError)
    }

    @Test
    fun fieldErrorsAreClearedOneByOne() = main.run {
        val viewModel = RecommendationsViewModel(RecommendationsRepository(backend.api))
        viewModel.showFieldErrors(mapOf("targetRoles" to "trop long", "preferredLocations" to "trop long"))

        viewModel.clearFieldError("targetRoles")

        assertEquals(setOf("preferredLocations"), viewModel.uiState.value.editFieldErrors.keys)
    }

    // --- Compatibilité et offres proches, sur le détail d'une offre ---

    @Test
    fun matchAndSimilarOffersAreLoadedTogether() = main.run {
        backend.reply("$FEED/o-1/match", """{"opportunity":${offerJson("o-1")},"match":{"score":72.4},"reasons":["Compétences"]}""")
        backend.reply("$FEED/o-1/similar", """[{"opportunity":${offerJson("o-2")},"similarityScore":50.0}]""")

        val state = OfferMatchViewModel("o-1", RecommendationsRepository(backend.api)).uiState
            .await { it.match != null && it.similar.isNotEmpty() }

        assertEquals(72.4, state.match?.match?.score!!, 0.0)
        assertEquals(listOf("Compétences"), state.match?.reasons)
        assertEquals(listOf("o-2"), state.similar.map { it.id })
        assertEquals("limit=3", backend.calls("$FEED/o-1/similar").single().query)
    }

    @Test
    fun oneSectionDoesNotDependOnTheOther() = main.run {
        backend.fail("$FEED/o-1/match", 500, "Panne")
        backend.reply("$FEED/o-1/similar", """[{"opportunity":${offerJson("o-2")}}]""")

        val state = OfferMatchViewModel("o-1", RecommendationsRepository(backend.api)).uiState.await { it.similar.isNotEmpty() }

        assertNull(state.match)
        assertEquals(1, state.similar.size)
    }
}
