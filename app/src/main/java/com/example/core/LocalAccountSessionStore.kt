package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.localAccountDataStore by preferencesDataStore(name = "mitigrow_local_account")

data class LocalAccountSession(
    val userId: String,
    val email: String,
    val displayName: String,
    val accountType: String = "GROWER",
    val nurseryName: String = "",
    val location: String = ""
)

class LocalAccountSessionStore(private val context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val USER_ID = stringPreferencesKey("active_local_uid")
        val EMAIL = stringPreferencesKey("active_local_email")
        val DISPLAY_NAME = stringPreferencesKey("active_local_name")
        val ACCOUNT_TYPE = stringPreferencesKey("active_local_type")
        val NURSERY_NAME = stringPreferencesKey("active_local_nursery")
        val LOCATION = stringPreferencesKey("active_local_location")
    }

    val activeSessionFlow: Flow<LocalAccountSession?> =
        appContext.localAccountDataStore.data.map { prefs ->
            val uid = prefs[Keys.USER_ID]
            if (uid.isNullOrBlank()) {
                null
            } else {
                LocalAccountSession(
                    userId = uid,
                    email = prefs[Keys.EMAIL].orEmpty(),
                    displayName = prefs[Keys.DISPLAY_NAME].orEmpty().ifBlank { "Eco Grower" },
                    accountType = prefs[Keys.ACCOUNT_TYPE].orEmpty().ifBlank { "GROWER" },
                    nurseryName = prefs[Keys.NURSERY_NAME].orEmpty(),
                    location = prefs[Keys.LOCATION].orEmpty()
                )
            }
        }

    suspend fun saveSession(session: LocalAccountSession) {
        appContext.localAccountDataStore.edit { prefs ->
            prefs[Keys.USER_ID] = session.userId
            prefs[Keys.EMAIL] = session.email
            prefs[Keys.DISPLAY_NAME] = session.displayName
            prefs[Keys.ACCOUNT_TYPE] = session.accountType
            prefs[Keys.NURSERY_NAME] = session.nurseryName
            prefs[Keys.LOCATION] = session.location
        }
    }

    suspend fun clearSession() {
        appContext.localAccountDataStore.edit { prefs ->
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.EMAIL)
            prefs.remove(Keys.DISPLAY_NAME)
            prefs.remove(Keys.ACCOUNT_TYPE)
            prefs.remove(Keys.NURSERY_NAME)
            prefs.remove(Keys.LOCATION)
        }
    }
}
