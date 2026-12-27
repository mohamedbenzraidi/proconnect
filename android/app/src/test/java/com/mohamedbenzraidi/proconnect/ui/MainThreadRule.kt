package com.mohamedbenzraidi.proconnect.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.rules.ExternalResource
import java.util.concurrent.Executors

/**
 * Vrai thread principal unique, comme sur Android : les réponses du serveur sont traitées une par une.
 * Nécessaire aux ViewModels qui reçoivent des événements de plusieurs sources à la fois.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainThreadRule : ExternalResource() {

    private val thread = Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    override fun before() = Dispatchers.setMain(thread)

    override fun after() {
        Dispatchers.resetMain()
        thread.close()
    }

    /** Exécute le test sur le thread principal. */
    fun run(block: suspend CoroutineScope.() -> Unit): Unit =
        runBlocking(Dispatchers.Main) { withTimeout(15_000) { block() } }
}
