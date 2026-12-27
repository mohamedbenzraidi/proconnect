package com.mohamedbenzraidi.proconnect.data.messages

import com.mohamedbenzraidi.proconnect.data.remote.MessageDto
import com.mohamedbenzraidi.proconnect.data.remote.apiJson
import com.mohamedbenzraidi.proconnect.data.session.SessionStore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed interface SocketEvent {
    /** Abonnement en place : tout ce qui est arrivé avant doit être rattrapé par l'API REST. */
    data object Connected : SocketEvent
    data class Received(val message: MessageDto) : SocketEvent
}

/**
 * Réception des messages en direct : STOMP sur WebSocket, en lecture seule (l'envoi passe par l'API REST).
 * L'expéditeur reçoit aussi ses propres messages : dédoublonner par identifiant.
 */
class MessageSocket(baseUrl: String, private val sessionStore: SessionStore) {

    private val url = requireNotNull(baseUrl.toHttpUrl().resolve("/ws"))

    // Le ping détecte une connexion morte, par exemple après un changement de réseau.
    private val client = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).build()

    /** Reste connecté tant que le flux est collecté ; après une coupure, réessaie après 1 s, 2 s, 4 s… jusqu'à 30 s. */
    fun events(): Flow<SocketEvent> {
        var failures = 0
        return connection()
            .onEach { failures = 0 }
            .retryWhen { cause, _ ->
                if (cause !is IOException) return@retryWhen false
                delay(1_000L * (1L shl failures.coerceAtMost(5)).coerceAtMost(30))
                failures++
                true
            }
    }

    private fun connection(): Flow<SocketEvent> = callbackFlow {
        val token = sessionStore.session.first()?.token ?: throw IOException("Aucune session")
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(stompFrame("CONNECT", "accept-version" to "1.2", "host" to url.host, "Authorization" to "Bearer $token"))
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val frame = parseStompFrame(text) ?: return
                when (frame.command) {
                    "CONNECTED" -> {
                        webSocket.send(stompFrame("SUBSCRIBE", "id" to "messages", "destination" to "/user/queue/messages"))
                        trySendBlocking(SocketEvent.Connected)
                    }
                    "MESSAGE" -> runCatching { apiJson.decodeFromString<MessageDto>(frame.body) }
                        .onSuccess { trySendBlocking(SocketEvent.Received(it)) }
                    "ERROR" -> close(IOException(frame.body))
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                close(IOException("Connexion fermée ($code)"))
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                close(IOException(t))
            }
        }
        val request = Request.Builder().url(url).header("Sec-WebSocket-Protocol", "v12.stomp").build()
        val socket = client.newWebSocket(request, listener)
        awaitClose { if (!socket.close(1000, null)) socket.cancel() }
    }
}

internal data class StompFrame(val command: String, val body: String)

internal fun stompFrame(command: String, vararg headers: Pair<String, String>): String =
    headers.joinToString("", prefix = "$command\n", postfix = "\n\u0000") { (name, value) -> "$name:$value\n" }

/** `null` pour un simple retour à la ligne (signal de maintien). */
internal fun parseStompFrame(text: String): StompFrame? {
    val frame = text.replace("\r\n", "\n").trimStart('\n').substringBefore('\u0000')
    if (frame.isBlank()) return null
    return StompFrame(frame.substringBefore('\n'), frame.substringAfter("\n\n", ""))
}
