package com.mohamedbenzraidi.proconnect.ui

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.mohamedbenzraidi.proconnect.data.remote.ApiService
import com.mohamedbenzraidi.proconnect.data.remote.createApiService
import com.mohamedbenzraidi.proconnect.data.session.SessionStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.withTimeout
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.rules.ExternalResource
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.net.ServerSocketFactory

/**
 * Serveur HTTP local qui répond selon la route (« GET /opportunities ») et non selon l'ordre d'arrivée :
 * les ViewModels lancent plusieurs appels en parallèle. Une route inconnue répond 404.
 * Une route avec paramètres (« GET /users/search?query=sara ») passe avant la même route sans paramètres.
 */
class FakeBackend : ExternalResource() {

    private class Reply(val code: Int, val body: String, val gate: CountDownLatch?)
    data class Call(val route: String, val body: String, val query: String?)

    private val server = MockWebServer()
    private val sockets = CopyOnWriteArrayList<Socket>()
    private val replies = ConcurrentHashMap<String, Reply>()
    private val received = CopyOnWriteArrayList<Call>()

    /** Messagerie en direct, sur « /ws ». */
    val stomp = FakeStomp()

    lateinit var api: ApiService
        private set
    lateinit var sessionStore: SessionStore
        private set

    val baseUrl: String get() = server.url("/api/v1/").toString()

    override fun before() {
        server.serverSocketFactory = RecordingSockets(sockets)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val route = "${request.method} ${request.url.encodedPath.removePrefix("/api/v1")}"
                val query = request.url.encodedQuery
                received += Call(route, request.body?.utf8().orEmpty(), query)
                if (route == "GET /ws") return stomp.answer()
                val reply = replies["$route?$query"] ?: replies[route] ?: return MockResponse.Builder().code(404).build()
                reply.gate?.await(5, TimeUnit.SECONDS)
                return MockResponse.Builder().code(reply.code)
                    .addHeader("Content-Type", "application/json").body(reply.body).build()
            }
        }
        server.start()
        sessionStore = SessionStore(MemoryPreferences())
        api = createApiService(baseUrl, sessionStore)
    }

    override fun after() {
        cutNetwork()
        server.close()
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

    /** Coupe toutes les connexions en cours, sans prévenir ; les suivantes sont acceptées. */
    fun cutNetwork() = sockets.forEach { it.close() }

    fun calls(route: String): List<Call> = received.filter { it.route == route }
}

private class RecordingSockets(private val accepted: MutableList<Socket>) : ServerSocketFactory() {
    override fun createServerSocket(): ServerSocket = object : ServerSocket() {
        override fun accept(): Socket = super.accept().also { accepted += it }
    }

    override fun createServerSocket(port: Int) = throw UnsupportedOperationException()
    override fun createServerSocket(port: Int, backlog: Int) = throw UnsupportedOperationException()
    override fun createServerSocket(port: Int, backlog: Int, address: InetAddress?) = throw UnsupportedOperationException()
}

/** Session en mémoire : sous Windows, réécrire un fichier de préférences encore lu échoue parfois. */
private class MemoryPreferences : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) = data.updateAndGet { transform(it) }
}

/** Attend, en temps réel, que l'état remplisse la condition. */
suspend fun <T> StateFlow<T>.await(condition: (T) -> Boolean): T = withTimeout(5_000) { first(condition) }

/** Attend un effet qui ne passe pas par l'état, comme l'arrivée d'une requête sur le serveur. */
suspend fun eventually(what: String, condition: () -> Boolean) {
    repeat(500) {
        if (condition()) return
        delay(10)
    }
    throw AssertionError("Jamais arrivé : $what")
}
