package com.mohamedbenzraidi.proconnect.ui.profile

import com.mohamedbenzraidi.proconnect.data.profile.ProfileRepository
import com.mohamedbenzraidi.proconnect.data.remote.EducationDto
import com.mohamedbenzraidi.proconnect.data.remote.ExperienceDto
import com.mohamedbenzraidi.proconnect.ui.FakeAuthRepository
import com.mohamedbenzraidi.proconnect.ui.FakeBackend
import com.mohamedbenzraidi.proconnect.ui.MainDispatcherRule
import com.mohamedbenzraidi.proconnect.ui.await
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    @get:Rule val mainRule = MainDispatcherRule(UnconfinedTestDispatcher())
    @get:Rule val backend = FakeBackend()

    private val auth = FakeAuthRepository()

    private fun profileJson(headline: String = "Étudiante", skills: String = """{"id":"s-1","name":"Kotlin"}""") = """
        {"id":"p-1","userId":"u-1","firstName":"Sara","lastName":"Test","email":"sara@example.com","role":"STUDENT",
         "headline":"$headline","avatarUrl":"https://example.com/a.png","skills":[$skills],"experiences":[],"education":[]}
    """.trimIndent()

    private suspend fun loadedViewModel(): ProfileViewModel {
        backend.reply("GET /profile/me", profileJson())
        return ProfileViewModel(ProfileRepository(backend.api), auth).also { vm -> vm.uiState.await { !it.isLoading } }
    }

    @Test
    fun profileIsLoadedAtStart() = runBlocking {
        val state = loadedViewModel().uiState.value

        assertEquals("Sara", state.profile?.firstName)
        assertNull(state.loadError)
    }

    @Test
    fun failedLoadCanBeRetried() = runBlocking {
        backend.fail("GET /profile/me", 500, "Panne")
        val viewModel = ProfileViewModel(ProfileRepository(backend.api), auth)
        assertEquals("Panne", viewModel.uiState.await { !it.isLoading }.loadError)

        backend.reply("GET /profile/me", profileJson())
        viewModel.load()

        val state = viewModel.uiState.await { it.profile != null }
        assertNull(state.loadError)
        assertFalse(state.isLoading)
    }

    @Test
    fun savingAboutUpdatesTheProfileAndClosesTheEditor() = runBlocking {
        val viewModel = loadedViewModel()
        backend.reply("PUT /profile/me", profileJson(headline = "Développeuse"))
        viewModel.openEditor(ProfileEditor.About)

        viewModel.saveAbout(" Développeuse ", " ", "Rabat")

        val state = viewModel.uiState.await { it.message != null }
        assertEquals("Profil mis à jour.", state.message)
        assertEquals("Développeuse", state.profile?.headline)
        assertNull(state.editor)
        assertFalse(state.isSaving)
        val body = backend.calls("PUT /profile/me").single().body
        assertTrue(body, body.contains("\"headline\":\"Développeuse\""))
        assertTrue(body, body.contains("\"bio\":null"))
        assertTrue("la photo est conservée", body.contains("https://example.com/a.png"))

        viewModel.messageShown()
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun blankOrKnownSkillIsRefusedWithoutCall() = runBlocking {
        val viewModel = loadedViewModel()
        viewModel.openEditor(ProfileEditor.Skill)

        viewModel.addSkill("  ")
        assertEquals("Saisissez une compétence.", viewModel.uiState.value.editFieldErrors["name"])
        viewModel.addSkill(" kotlin ")
        assertEquals("Cette compétence est déjà dans votre profil.", viewModel.uiState.value.editFieldErrors["name"])

        assertTrue(backend.calls("POST /profile/skills").isEmpty())
        assertNotNull(viewModel.uiState.value.editor)
    }

    @Test
    fun newSkillIsTrimmedAndAdded() = runBlocking {
        val viewModel = loadedViewModel()
        backend.reply("POST /profile/skills", profileJson(skills = """{"id":"s-1","name":"Kotlin"},{"id":"s-2","name":"SQL"}"""))

        viewModel.addSkill(" SQL ")

        val state = viewModel.uiState.await { it.message != null }
        assertEquals("Compétence ajoutée.", state.message)
        assertEquals(listOf("Kotlin", "SQL"), state.profile?.skills?.map { it.name })
        assertTrue(backend.calls("POST /profile/skills").single().body.contains("\"name\":\"SQL\""))
    }

    @Test
    fun errorKeepsTheOpenEditorWithItsFieldErrors() = runBlocking {
        val viewModel = loadedViewModel()
        backend.fail("POST /profile/experiences", 400, "Données invalides", """{"company":"ne doit pas être vide"}""")
        viewModel.openEditor(ProfileEditor.Experience(null))

        viewModel.saveExperience(ExperienceDto(company = "", position = "Dev"))

        val state = viewModel.uiState.await { it.editError != null }
        assertEquals("Données invalides", state.editError)
        assertEquals("ne doit pas être vide", state.editFieldErrors["company"])
        assertEquals(ProfileEditor.Experience(null), state.editor)
        assertNull(state.message)
        assertFalse(state.isSaving)

        viewModel.closeEditor()
        assertNull(viewModel.uiState.value.editError)
        assertTrue(viewModel.uiState.value.editFieldErrors.isEmpty())
    }

    @Test
    fun errorWithoutEditorIsShownAsAMessage() = runBlocking {
        val viewModel = loadedViewModel()
        backend.fail("DELETE /profile/skills/s-1", 404, "Compétence introuvable")

        viewModel.removeSkill("s-1")

        val state = viewModel.uiState.await { it.message != null }
        assertEquals("Compétence introuvable", state.message)
        assertNull(state.editError)
        assertEquals(1, state.profile?.skills?.size)
    }

    @Test
    fun existingItemsAreReplacedAndNewOnesCreated() = runBlocking {
        val viewModel = loadedViewModel()
        for (route in listOf("POST /profile/experiences", "PUT /profile/experiences/e-1", "DELETE /profile/experiences/e-1",
            "POST /profile/education", "PUT /profile/education/f-1", "DELETE /profile/education/f-1")) {
            backend.reply(route, profileJson())
        }
        val experience = ExperienceDto(company = "ACME", position = "Dev")
        val education = EducationDto(institution = "ENSA", degree = "Master")

        suspend fun check(route: String, message: String, action: () -> Unit) {
            action()
            assertEquals(message, viewModel.uiState.await { it.message != null }.message)
            assertEquals(route, 1, backend.calls(route).size)
            viewModel.messageShown()
        }
        check("POST /profile/experiences", "Expérience ajoutée.") { viewModel.saveExperience(experience) }
        check("PUT /profile/experiences/e-1", "Expérience modifiée.") { viewModel.saveExperience(experience.copy(id = "e-1")) }
        check("DELETE /profile/experiences/e-1", "Expérience supprimée.") { viewModel.removeExperience("e-1") }
        check("POST /profile/education", "Formation ajoutée.") { viewModel.saveEducation(education) }
        check("PUT /profile/education/f-1", "Formation modifiée.") { viewModel.saveEducation(education.copy(id = "f-1")) }
        check("DELETE /profile/education/f-1", "Formation supprimée.") { viewModel.removeEducation("f-1") }
    }

    @Test
    fun secondSaveIsIgnoredWhileTheFirstIsRunning() = runBlocking {
        val viewModel = loadedViewModel()
        val gate = backend.replyLater("POST /profile/skills", profileJson())

        viewModel.addSkill("SQL")
        assertTrue(viewModel.uiState.value.isSaving)
        viewModel.addSkill("Git")
        gate.countDown()

        viewModel.uiState.await { !it.isSaving }
        assertEquals(1, backend.calls("POST /profile/skills").size)
    }

    @Test
    fun logoutGoesThroughTheAuthRepository() = runBlocking {
        loadedViewModel().logout()

        assertEquals(1, auth.logoutCalls)
    }
}
