package com.mohamedbenzraidi.proconnect.ui.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mohamedbenzraidi.proconnect.appContainer
import com.mohamedbenzraidi.proconnect.data.ApiResult
import com.mohamedbenzraidi.proconnect.data.ai.AiRepository
import com.mohamedbenzraidi.proconnect.data.remote.CoachExchange
import com.mohamedbenzraidi.proconnect.data.remote.OfferOpinionDto
import com.mohamedbenzraidi.proconnect.data.remote.ProfileAnalysisDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Demande à l'IA : la dernière réponse reste affichée pendant une nouvelle demande. */
data class AiAnswer<T>(val value: T? = null, val isLoading: Boolean = false, val error: String? = null) {
    fun loading() = copy(isLoading = true, error = null)

    fun with(result: ApiResult<T>): AiAnswer<T> = when (result) {
        is ApiResult.Success -> AiAnswer(result.value)
        is ApiResult.Failure -> copy(isLoading = false, error = result.message)
    }
}

data class CoachState(
    val exchanges: List<CoachExchange> = emptyList(),
    val draft: String = "",
    /** Question en attente de réponse. */
    val pending: String? = null,
    val error: String? = null,
)

data class AiUiState(
    val analysis: AiAnswer<ProfileAnalysisDto> = AiAnswer(),
    /** Avis par identifiant d'offre. */
    val opinions: Map<String, AiAnswer<OfferOpinionDto>> = emptyMap(),
    val coach: CoachState = CoachState(),
)

/**
 * Analyse du profil, avis sur les offres et coach. Lié à la connexion et non à un écran : une réponse longue à venir
 * n'est pas perdue si on quitte l'écran. Rien n'est demandé sans un appui, car chaque demande envoie des données à Gemini.
 */
class AiViewModel(private val ai: AiRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(AiUiState())
    val uiState: StateFlow<AiUiState> = _uiState.asStateFlow()

    fun analyzeProfile() {
        if (_uiState.value.analysis.isLoading) return
        _uiState.update { it.copy(analysis = it.analysis.loading()) }
        viewModelScope.launch {
            val result = ai.analyzeProfile()
            _uiState.update { it.copy(analysis = it.analysis.with(result)) }
        }
    }

    fun askOpinion(offerId: String) {
        if (_uiState.value.opinions[offerId]?.isLoading == true) return
        _uiState.update { it.opinion(offerId) { answer -> answer.loading() } }
        viewModelScope.launch {
            val result = ai.offerOpinion(offerId)
            _uiState.update { it.opinion(offerId) { answer -> answer.with(result) } }
        }
    }

    fun type(text: String) = _uiState.update { it.copy(coach = it.coach.copy(draft = text.take(MAX_QUESTION), error = null)) }

    /** En cas d'échec, la question revient dans le champ. Une question proposée laisse intact le brouillon en cours. */
    fun ask(question: String = _uiState.value.coach.draft) {
        val coach = _uiState.value.coach
        val text = question.trim()
        if (text.isEmpty() || coach.pending != null) return
        _uiState.update { it.copy(coach = coach.copy(draft = if (coach.draft.trim() == text) "" else coach.draft, pending = text, error = null)) }
        viewModelScope.launch {
            val result = ai.askCoach(text, coach.exchanges.takeLast(CONTEXT).map { it.copy(reply = it.reply.take(MAX_REPLY)) })
            _uiState.update { state ->
                val now = state.coach.copy(pending = null)
                state.copy(coach = when (result) {
                    is ApiResult.Success -> now.copy(exchanges = now.exchanges + CoachExchange(text, result.value))
                    is ApiResult.Failure -> now.copy(draft = now.draft.ifBlank { text }, error = result.message)
                })
            }
        }
    }

    private fun AiUiState.opinion(offerId: String, change: (AiAnswer<OfferOpinionDto>) -> AiAnswer<OfferOpinionDto>) =
        copy(opinions = opinions + (offerId to change(opinions[offerId] ?: AiAnswer())))

    companion object {
        private const val MAX_QUESTION = 5000

        /** Échanges précédents envoyés avec chaque question ; le backend en accepte dix. */
        private const val CONTEXT = 6

        /** Le backend refuse une réponse plus longue dans l'historique ; elle reste affichée en entier. */
        private const val MAX_REPLY = 10_000

        val Factory = viewModelFactory {
            initializer { AiViewModel(appContainer.aiRepository) }
        }
    }
}
