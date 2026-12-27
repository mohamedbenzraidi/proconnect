package com.mohamedbenzraidi.proconnect.ui

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.mohamedbenzraidi.proconnect.data.remote.ApiService
import com.mohamedbenzraidi.proconnect.data.remote.createApiService
import com.mohamedbenzraidi.proconnect.data.session.SessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.rules.ExternalResource
import org.junit.rules.TemporaryFolder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Serveur HTTP local qui répond selon la route (« GET /opportunities ») et non selon l'ordre d'arrivée :
 * les ViewModels lancent plusieurs appels en parallèle. Une route inconnue répond 404.
 */
class FakeBackend : ExternalResource() {

    private class Reply(val code: Int, val body: String, val gate: CountDownLatch?)
    data class Call(val route: String, val body: String)

    private val tmp = TemporaryFolder()
    private val server = MockWebServer()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val replies = ConcurrentHashMap<String, Reply>()
    private val received = CopyOnWriteArrayList<Call>()

    lateinit var api: ApiService
        private set

    override fun before() {
        tmp.create()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val route = "${request.method} ${request.url.encodedPath.removePrefix("/api/v1")}"
                received += Call(route, request.body?.utf8().orEmpty())
                val reply = replies[route] ?: return MockResponse.Builder().code(404).build()
                reply.gate?.await(5, TimeUnit.SECONDS)
                return MockResponse.Builder().code(reply.code)
                    .addHeader("Content-Type", "application/json").body(reply.body).build()
            }
        }
        server.start()
        val store = PreferenceDataStoreFactory.create(scope = scope) { tmp.root.resolve("session.preferences_pb") }
        api = createApiService(server.url("/api/v1/").toString(), SessionStore(store))
    }

    override fun after() {
        server.close()
        scope.cancel()
        tmp.delete()
    }

    fun reply(route: String, body: String, code: Int = 200) {
        replies[route] = Reply(code, body, null)
    }

    /** Erreur au format du backend. */
    fun fail(route: String, code: Int, message: String, fieldErrors: String = "null") =
        reply(route, """{"status":$code,"message":"$message","fieldErrors":$fieldErrors}""", code)

    /** Comme [reply], mais la réponse attend l'ouverture du verrou renvoyé : simule une requête en cours. */
    fun replyLater(route: String, body: String): CountDownLatch =
        CountDownLatch(1).also { replies[route] = Reply(200, body, it) }

    fun calls(route: String): List<Call> = received.filter { it.route == route }
}

/** Attend, en temps réel, que l'état remplisse la condition. */
suspend fun <T> StateFlow<T>.await(condition: (T) -> Boolean): T = withTimeout(5_000) { first(condition) }
