package com.mohamedbenzraidi.proconnect.data

import com.mohamedbenzraidi.proconnect.data.remote.ErrorResponse
import com.mohamedbenzraidi.proconnect.data.remote.apiJson
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

const val NETWORK_ERROR = "Impossible de joindre le serveur. Vérifiez votre connexion."

/**
 * Exécute un appel au backend et transforme toute erreur en [ApiResult.Failure] avec un message lisible.
 * Les messages et erreurs de champ du backend sont repris tels quels. Ne lance jamais d'exception,
 * sauf l'annulation de la coroutine.
 */
suspend fun <T> safeApiCall(block: suspend () -> T): ApiResult<T> =
    try {
        ApiResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        httpFailure(e)
    } catch (e: IOException) {
        ApiResult.Failure(NETWORK_ERROR)
    } catch (e: SerializationException) {
        ApiResult.Failure("Réponse inattendue du serveur.")
    }

private fun httpFailure(e: HttpException): ApiResult.Failure {
    val error = runCatching {
        e.response()?.errorBody()?.string()?.let { apiJson.decodeFromString<ErrorResponse>(it) }
    }.getOrNull()

    val message = error?.message ?: when (e.code()) {
        401 -> "Votre session a expiré. Reconnectez-vous."
        502, 503 -> "Le service ne répond pas pour le moment. Réessayez dans quelques instants."
        else -> "Erreur du serveur (${e.code()})."
    }
    return ApiResult.Failure(message, error?.fieldErrors.orEmpty())
}
