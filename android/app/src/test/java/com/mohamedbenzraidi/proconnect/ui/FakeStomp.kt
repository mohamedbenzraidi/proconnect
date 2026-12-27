package com.mohamedbenzraidi.proconnect.ui

import kotlinx.coroutines.flow.MutableStateFlow
import mockwebserver3.MockResponse
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/** Côté serveur de la messagerie : accepte CONNECT et SUBSCRIBE, puis envoie ce que demande le test. */
class FakeStomp {

    /** Nombre de connexions à refuser avant d'accepter : par HTTP (503) ou par une trame ERROR. */
    val refusals = AtomicInteger(0)
    val errors = AtomicInteger(0)

    /** Trames reçues de l'app, dans l'ordre. */
    val frames = CopyOnWriteArrayList<String>()

    /** Abonnements reçus depuis le début du test. */
    val subscriptions = MutableStateFlow(0)

    /** Code de fermeture envoyé par l'app. */
    val closeCode = MutableStateFlow<Int?>(null)

    /** Si faux, CONNECT reste sans réponse. */
    @Volatile var acceptsConnect = true

    @Volatile private var socket: WebSocket? = null

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            socket = webSocket
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            frames += text
            when (text.substringBefore('\n')) {
                "CONNECT" -> when {
                    !acceptsConnect -> Unit
                    errors.getAndUpdate { maxOf(0, it - 1) } > 0 -> webSocket.send("ERROR\nmessage:refus\n\nJeton invalide\u0000")
                    else -> connected(webSocket)
                }
                "SUBSCRIBE" -> subscriptions.value++
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            closeCode.value = code
            webSocket.close(code, null)
        }
    }

    private fun connected(webSocket: WebSocket) = webSocket.send("CONNECTED\nversion:1.2\nheart-beat:0,0\n\n\u0000")

    fun answer(): MockResponse =
        if (refusals.getAndUpdate { maxOf(0, it - 1) } > 0) MockResponse.Builder().code(503).build()
        else MockResponse.Builder().webSocketUpgrade(listener).build()

    fun acceptConnect() = connected(socket!!)

    fun sendRaw(text: String) {
        check(socket!!.send(text)) { "connexion fermée" }
    }

    fun push(messageJson: String) =
        sendRaw("MESSAGE\ndestination:/user/queue/messages\ncontent-type:application/json\n\n$messageJson\u0000")

    /** Fermeture propre par le serveur. */
    fun close(code: Int) {
        socket?.close(code, null)
    }
}
