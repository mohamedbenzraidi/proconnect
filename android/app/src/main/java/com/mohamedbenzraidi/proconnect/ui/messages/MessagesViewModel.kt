package com.mohamedbenzraidi.proconnect.ui.messages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mohamedbenzraidi.proconnect.appContainer
import com.mohamedbenzraidi.proconnect.data.ApiResult
import com.mohamedbenzraidi.proconnect.data.messages.MessagesRepository
import com.mohamedbenzraidi.proconnect.data.messages.SocketEvent
import com.mohamedbenzraidi.proconnect.data.remote.ConversationDto
import com.mohamedbenzraidi.proconnect.data.remote.MessageDto
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

/** Discussion avec une personne. */
data class ChatThread(
    /** Du plus ancien au plus récent. */
    val messages: List<MessageDto> = emptyList(),
    val isLoading: Boolean = false,
    val loadError: String? = null,
    val draft: String = "",
    val isSending: Boolean = false,
    val sendError: String? = null,
)

data class MessagesUiState(
    val userId: String,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val loadError: String? = null,
    /** Conversations qui ont au moins un message, la plus récente d'abord. */
    val conversations: List<ConversationDto> = emptyList(),
    /** Discussions ouvertes depuis le lancement, par identifiant de l'autre personne. */
    val threads: Map<String, ChatThread> = emptyMap(),
    /** Personne dont la discussion est à l'écran. */
    val openWith: String? = null,
) {
    val unreadCount: Long get() = conversations.sumOf { it.unreadCount }
}

/** Conversations de l'utilisateur connecté, tenues à jour en direct. */
class MessagesViewModel(private val userId: String, private val repository: MessagesRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(MessagesUiState(userId))
    val uiState: StateFlow<MessagesUiState> = _uiState.asStateFlow()
    private var loading: Job? = null

    /** À collecter tant que l'app est au premier plan. Chaque (re)connexion rattrape les messages manqués. */
    suspend fun listen() = repository.events().collect { event ->
        when (event) {
            SocketEvent.Connected -> load()
            is SocketEvent.Received -> onMessage(event.message)
        }
    }

    /** Le dernier appel l'emporte : une réponse plus ancienne ne remplace jamais une plus récente. */
    fun load() {
        loading?.cancel()
        loading = viewModelScope.launch { fetchConversations() }
    }

    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        load()
    }

    private suspend fun fetchConversations() {
        when (val result = repository.conversations()) {
            is ApiResult.Success -> {
                _uiState.update { state ->
                    state.copy(
                        isLoading = false, isRefreshing = false, loadError = null,
                        conversations = result.value.filter { it.lastMessage != null }
                            .map { if (it.userId == state.openWith) it.copy(unreadCount = 0) else it },
                    )
                }
                _uiState.value.openWith?.let { fetchHistory(it) }
            }
            is ApiResult.Failure -> _uiState.update { state ->
                state.copy(isLoading = false, isRefreshing = false, loadError = result.message)
                    .thread(state.openWith) { it.copy(isLoading = false, loadError = result.message) }
            }
        }
    }

    fun open(peerId: String) {
        _uiState.update { state ->
            state.copy(openWith = peerId, conversations = state.conversations.map { if (it.userId == peerId) it.copy(unreadCount = 0) else it })
                .thread(peerId) { it.copy(isLoading = it.messages.isEmpty(), loadError = null) }
        }
        load() // retrouve la conversation, puis charge son historique
    }

    fun close(peerId: String) = _uiState.update { if (it.openWith == peerId) it.copy(openWith = null) else it }

    /** L'appel marque aussi les messages reçus comme lus. */
    private suspend fun fetchHistory(peerId: String) {
        val conversation = _uiState.value.conversations.firstOrNull { it.userId == peerId }
        if (conversation == null) { // premier échange avec cette personne
            _uiState.update { state -> state.thread(peerId) { it.copy(isLoading = false, loadError = null) } }
            return
        }
        when (val result = repository.history(conversation.id)) {
            is ApiResult.Success -> _uiState.update { state ->
                state.thread(peerId) { it.copy(isLoading = false, loadError = null, messages = merge(it.messages, result.value)) }
            }
            is ApiResult.Failure -> _uiState.update { state ->
                state.thread(peerId) { it.copy(isLoading = false, loadError = result.message) }
            }
        }
    }

    fun type(peerId: String, text: String) =
        _uiState.update { state -> state.thread(peerId) { it.copy(draft = text.take(MAX_LENGTH), sendError = null) } }

    /** Le texte reste dans le champ tant que l'envoi n'a pas réussi. */
    fun send(peerId: String) {
        val thread = _uiState.value.threads[peerId] ?: return
        val content = thread.draft.trim()
        if (content.isEmpty() || thread.isSending) return
        _uiState.update { state -> state.thread(peerId) { it.copy(isSending = true, sendError = null) } }
        viewModelScope.launch {
            when (val result = repository.send(peerId, content)) {
                is ApiResult.Success -> {
                    _uiState.update { state ->
                        // Ce qui a été tapé pendant l'envoi est conservé.
                        state.thread(peerId) { it.copy(isSending = false, draft = if (it.draft.trim() == content) "" else it.draft) }
                    }
                    onMessage(result.value)
                }
                is ApiResult.Failure -> _uiState.update { state ->
                    state.thread(peerId) { it.copy(isSending = false, sendError = result.message) }
                }
            }
        }
    }

    /** Un message envoyé arrive deux fois, par la réponse de l'API et par le direct : le second passage ne change rien. */
    private fun onMessage(message: MessageDto) {
        val received = message.recipientId == userId
        val peerId = if (received) message.senderId else message.recipientId
        val state = _uiState.value
        if (state.threads[peerId]?.messages.orEmpty().any { it.id == message.id }) return

        val isOpen = state.openWith == peerId
        val known = state.conversations.firstOrNull { it.userId == peerId }
        _uiState.update { current ->
            val updated = known?.copy(lastMessage = message.content, lastMessageAt = message.createdAt)
            current.copy(
                conversations = if (updated == null) current.conversations
                else listOf(updated) + current.conversations.filterNot { it.userId == peerId },
            ).thread(peerId) { it.copy(messages = merge(it.messages, listOf(message))) }
        }
        when {
            // Relire la discussion à l'écran marque le message comme lu.
            received && isOpen && known != null -> viewModelScope.launch { fetchHistory(peerId) }
            // Le nombre de non lus et le nom d'une nouvelle personne viennent du serveur.
            // Un chargement en cours peut dater d'avant ce message : on le relance.
            received || known == null || loading?.isActive == true -> load()
        }
    }

    private fun MessagesUiState.thread(peerId: String?, change: (ChatThread) -> ChatThread): MessagesUiState =
        if (peerId == null) this else copy(threads = threads + (peerId to change(threads[peerId] ?: ChatThread())))

    private fun merge(current: List<MessageDto>, added: List<MessageDto>): List<MessageDto> =
        (current + added).distinctBy { it.id }.sortedBy { runCatching { Instant.parse(it.createdAt) }.getOrDefault(Instant.MAX) }

    companion object {
        const val MAX_LENGTH = 5000

        fun factory(userId: String) = viewModelFactory {
            initializer { MessagesViewModel(userId, appContainer.messagesRepository) }
        }
    }
}
