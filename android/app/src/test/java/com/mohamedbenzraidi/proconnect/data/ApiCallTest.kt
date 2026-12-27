package com.mohamedbenzraidi.proconnect.data

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class ApiCallTest {

    private val unavailable = "Le service ne répond pas pour le moment. Réessayez dans quelques instants."

    private fun failure(code: Int, body: String) = runBlocking {
        safeApiCall<Unit> { throw HttpException(Response.error<Unit>(code, body.toResponseBody("application/json".toMediaType()))) }
    } as ApiResult.Failure

    @Test
    fun unavailableServiceGivesAReadableMessage() {
        // Format réel du backend quand Gemini ne répond pas : « detail », sans « message ».
        val problem = """{"type":"about:blank","title":"AI service unavailable","status":503,"detail":"Try again later."}"""
        for (code in listOf(502, 503)) {
            for (body in listOf(problem, "<html>Bad gateway</html>", "", """{"message":null}""")) {
                assertEquals("$code $body", unavailable, failure(code, body).message)
            }
        }
    }

    @Test
    fun backendMessageWins() {
        for (code in listOf(429, 502, 503)) {
            assertEquals("Trop de demandes", failure(code, """{"status":$code,"message":"Trop de demandes"}""").message)
        }
    }

    @Test
    fun otherErrorsKeepTheirMessage() {
        assertEquals("Votre session a expiré. Reconnectez-vous.", failure(401, "").message)
        assertEquals("Erreur du serveur (500).", failure(500, "").message)
        assertEquals("Erreur du serveur (504).", failure(504, "").message)
    }
}
