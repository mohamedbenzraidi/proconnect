package com.mohamedbenzraidi.proconnect.ui.network

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mohamedbenzraidi.proconnect.appContainer
import com.mohamedbenzraidi.proconnect.data.ApiResult
import com.mohamedbenzraidi.proconnect.data.network.NetworkRepository
import com.mohamedbenzraidi.proconnect.data.remote.ConnectionDto
import com.mohamedbenzraidi.proconnect.data.remote.MemberDto
import com.mohamedbenzraidi.proconnect.data.remote.SuggestedMemberDto
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Lien entre l'utilisateur connecté et un autre membre. */
sealed interface Relation {
    data object None : Relation
    data class Received(val connectionId: String) : Relation
    data class Sent(val connectionId: String) : Relation
    data class Contact(val connectionId: String) : Relation
}

data class NetworkUiState(
    val userId: String,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val loadError: String? = null,
    val connections: List<ConnectionDto> = emptyList(),
    val suggestions: List<SuggestedMemberDto> = emptyList(),
    val query: String = "",
    /** `null` tant que la recherche affichée n'a pas de réponse. */
    val results: List<MemberDto>? = null,
    val searchError: String? = null,
    /** Membres ou demandes dont une action est en cours. */
    val busy: Set<String> = emptySet(),
    val message: String? = null,
) {
    val received get() = connections.filter { it.status == "PENDING" && it.receiverId == userId }
    val sent get() = connections.filter { it.status == "PENDING" && it.senderId == userId }
    val contacts get() = connections.filter { it.status == "ACCEPTED" }.sortedBy { it.otherName(userId).lowercase() }

    fun relation(memberId: String): Relation {
        val connection = connections.firstOrNull { it.otherId(userId) == memberId } ?: return Relation.None
        return when {
            connection.status == "ACCEPTED" -> Relation.Contact(connection.id)
            connection.receiverId == userId -> Relation.Received(connection.id)
            else -> Relation.Sent(connection.id)
        }
    }
}

fun ConnectionDto.otherId(userId: String) = if (senderId == userId) receiverId else senderId
fun ConnectionDto.otherName(userId: String) = if (senderId == userId) receiverName else senderName

/** Contacts, demandes, suggestions et recherche. Partagé avec les profils pour garder le même état partout. */
class NetworkViewModel(userId: String, private val network: NetworkRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(NetworkUiState(userId))
    val uiState: StateFlow<NetworkUiState> = _uiState.asStateFlow()
    private var loading: Job? = null
    private var searching: Job? = null

    init {
        load()
    }

    /** Le dernier appel l'emporte : une réponse plus ancienne ne remplace jamais une plus récente. */
    fun load() {
        loading?.cancel()
        loading = viewModelScope.launch {
            val connections = async { network.connections() }
            val suggestions = async { network.suggestions() }
            val connectionsResult = connections.await()
            val suggestionsResult = suggestions.await()
            _uiState.update { state ->
                state.copy(
                    isLoading = false, isRefreshing = false,
                    loadError = (connectionsResult as? ApiResult.Failure ?: suggestionsResult as? ApiResult.Failure)?.message,
                    connections = (connectionsResult as? ApiResult.Success)?.value ?: state.connections,
                    suggestions = (suggestionsResult as? ApiResult.Success)?.value ?: state.suggestions,
                )
            }
        }
    }

    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        load()
    }

    /** Lance la recherche après une courte pause dans la saisie, à partir de deux caractères. */
    fun search(query: String) {
        searching?.cancel()
        _uiState.update { it.copy(query = query, results = null, searchError = null) }
        val text = query.trim()
        if (text.length < MIN_QUERY) return
        searching = viewModelScope.launch {
            delay(300)
            when (val result = network.search(text)) {
                is ApiResult.Success -> _uiState.update { it.copy(results = result.value) }
                is ApiResult.Failure -> _uiState.update { it.copy(searchError = result.message) }
            }
        }
    }

    fun connect(memberId: String) = act(memberId, { network.request(memberId) }) { state, connection ->
        state.copy(connections = (state.connections + connection).distinctBy { it.id },
            suggestions = state.suggestions.filterNot { it.userId == memberId }, message = "Demande envoyée.")
    }

    fun accept(connectionId: String) = act(connectionId, { network.accept(connectionId) }) { state, connection ->
        state.copy(connections = state.connections.map { if (it.id == connectionId) connection else it },
            message = "${connection.senderName} fait partie de vos contacts.")
    }

    /** Refuse, annule ou retire, selon le lien existant. */
    fun remove(connectionId: String, message: String) = act(connectionId, { network.remove(connectionId) }) { state, _ ->
        state.copy(connections = state.connections.filterNot { it.id == connectionId }, message = message)
    }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    private fun <T> act(key: String, call: suspend () -> ApiResult<T>, onSuccess: (NetworkUiState, T) -> NetworkUiState) {
        if (key in _uiState.value.busy) return
        _uiState.update { it.copy(busy = it.busy + key) }
        viewModelScope.launch {
            val result = call()
            _uiState.update { state ->
                val next = state.copy(busy = state.busy - key)
                when (result) {
                    is ApiResult.Success -> onSuccess(next, result.value)
                    is ApiResult.Failure -> next.copy(message = result.message)
                }
            }
            // Échec : l'autre personne a pu agir entre-temps, on repart de l'état du serveur.
            // Succès pendant un chargement : sa réponse peut dater d'avant l'action, on la redemande.
            if (result is ApiResult.Failure || loading?.isActive == true) load()
        }
    }

    companion object {
        const val MIN_QUERY = 2

        fun factory(userId: String) = viewModelFactory {
            initializer { NetworkViewModel(userId, appContainer.networkRepository) }
        }
    }
}
