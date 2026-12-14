package com.mohamedbenzraidi.proconnect.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.mohamedbenzraidi.proconnect.data.auth.DefaultAuthRepository
import com.mohamedbenzraidi.proconnect.data.auth.ProfileSummary
import com.mohamedbenzraidi.proconnect.data.remote.createApiService
import com.mohamedbenzraidi.proconnect.data.session.Session
import com.mohamedbenzraidi.proconnect.data.session.SessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AuthRepositoryTest {

    @get:Rule val tmp = TemporaryFolder()

    private val server = MockWebServer()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var sessionStore: SessionStore
    private lateinit var repository: DefaultAuthRepository

    private val authJson = """
        {"token":"jwt-123","userId":"u-1","email":"sara@example.com","firstName":"Sara","lastName":"Test"}
    """.trimIndent()

    @Before
    fun setUp() {
        server.start()
        sessionStore = SessionStore(
            PreferenceDataStoreFactory.create(scope = scope) { tmp.newFile("session.preferences_pb").also { it.delete() } }
        )
        repository = DefaultAuthRepository(
            createApiService(server.url("/api/v1/").toString(), sessionStore),
            sessionStore
        )
    }

    @After
    fun tearDown() {
        server.close()
        scope.cancel()
    }

    private fun respond(code: Int, body: String) =
        server.enqueue(MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build())

    @Test
    fun loginSavesSession() = runBlocking {
        respond(200, authJson)

        val result = repository.login("sara@example.com", "password1")

        assertEquals(ApiResult.Success(Unit), result)
        assertEquals(Session("jwt-123", "u-1", "sara@example.com", "Sara", "Test"), sessionStore.session.first())
    }

    @Test
    fun loginTrimsEmail() = runBlocking {
        respond(200, authJson)

        repository.login("  Sara@Example.com ", "password1")

        val request = server.takeRequest()
        assertEquals("/api/v1/auth/login", request.url.encodedPath)
        assertTrue(request.body!!.utf8().contains("\"email\":\"sara@example.com\""))
    }

    @Test
    fun loginErrorShowsBackendMessage() = runBlocking {
        respond(401, """{"status":401,"message":"Email ou mot de passe incorrect","fieldErrors":null,"timestamp":"2026-12-14T10:00:00Z"}""")

        val result = repository.login("sara@example.com", "wrong-pass")

        assertEquals(ApiResult.Failure("Email ou mot de passe incorrect"), result)
        assertNull(sessionStore.session.first())
    }

    @Test
    fun registerFieldErrorsAreMapped() = runBlocking {
        respond(400, """{"status":400,"message":"Données invalides","fieldErrors":{"email":"doit être une adresse électronique syntaxiquement correcte"},"timestamp":"2026-12-14T10:00:00Z"}""")

        val result = repository.register("Sara", "Test", "pas-un-email", "password1", Role.STUDENT)

        result as ApiResult.Failure
        assertEquals("doit être une adresse électronique syntaxiquement correcte", result.fieldErrors["email"])
    }

    @Test
    fun authenticatedCallSendsBearer() = runBlocking {
        sessionStore.save(Session("jwt-123", "u-1", "sara@example.com", "Sara", "Test"))
        respond(200, """{"id":"p","userId":"u-1","firstName":"Sara","lastName":"Test","email":"sara@example.com","role":"STUDENT","skills":[]}""")

        val result = repository.currentProfile()

        assertEquals(ApiResult.Success(ProfileSummary("Sara", "Test", "STUDENT")), result)
        assertEquals("Bearer jwt-123", server.takeRequest().headers["Authorization"])
    }

    @Test
    fun unauthorizedClearsSession() = runBlocking {
        sessionStore.save(Session("expired", "u-1", "sara@example.com", "Sara", "Test"))
        server.enqueue(MockResponse.Builder().code(401).build())

        val result = repository.currentProfile()

        assertTrue(result is ApiResult.Failure)
        assertNull(sessionStore.session.first())
    }

    @Test
    fun nonJsonErrorGivesGenericMessage() = runBlocking {
        server.enqueue(MockResponse.Builder().code(502).addHeader("Content-Type", "text/html").body("<html>Bad gateway</html>").build())

        assertEquals(ApiResult.Failure("Erreur du serveur (502)."), repository.login("sara@example.com", "password1"))
    }

    @Test
    fun networkFailureGivesReadableMessage() = runBlocking {
        server.close()

        assertEquals(
            ApiResult.Failure("Impossible de joindre le serveur. Vérifiez votre connexion."),
            repository.login("sara@example.com", "password1")
        )
    }
}
