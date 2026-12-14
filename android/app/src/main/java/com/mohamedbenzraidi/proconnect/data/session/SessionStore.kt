package com.mohamedbenzraidi.proconnect.data.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Session(
    val token: String,
    val userId: String,
    val email: String,
    val firstName: String,
    val lastName: String,
)

/** Session de l'utilisateur connecté, persistée sur l'appareil. `null` = déconnecté. */
class SessionStore(private val dataStore: DataStore<Preferences>) {

    val session: Flow<Session?> = dataStore.data.map { prefs ->
        val token = prefs[TOKEN] ?: return@map null
        Session(
            token = token,
            userId = prefs[USER_ID].orEmpty(),
            email = prefs[EMAIL].orEmpty(),
            firstName = prefs[FIRST_NAME].orEmpty(),
            lastName = prefs[LAST_NAME].orEmpty(),
        )
    }

    suspend fun save(session: Session) {
        dataStore.edit { prefs ->
            prefs[TOKEN] = session.token
            prefs[USER_ID] = session.userId
            prefs[EMAIL] = session.email
            prefs[FIRST_NAME] = session.firstName
            prefs[LAST_NAME] = session.lastName
        }
    }

    suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    private companion object {
        val TOKEN = stringPreferencesKey("token")
        val USER_ID = stringPreferencesKey("user_id")
        val EMAIL = stringPreferencesKey("email")
        val FIRST_NAME = stringPreferencesKey("first_name")
        val LAST_NAME = stringPreferencesKey("last_name")
    }
}
