package com.raamgroup.salesrecorder

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

val Context.dataStore by preferencesDataStore(name = "session_prefs")

object SessionKeys {
    val USER_FULL_NAME = stringPreferencesKey("user_full_name")
    val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
    val CREATED_AT = longPreferencesKey("session_created_at")
}

class SessionRepo(private val appCtx: Context) {
    fun setLoggedIn(name: String) = runBlocking {
        appCtx.dataStore.edit { prefs ->
            prefs[SessionKeys.USER_FULL_NAME] = name
            prefs[SessionKeys.IS_LOGGED_IN] = true
            prefs[SessionKeys.CREATED_AT] = System.currentTimeMillis()
        }
    }

    fun logout() = runBlocking {
        appCtx.dataStore.edit { prefs ->
            prefs[SessionKeys.USER_FULL_NAME] = ""
            prefs[SessionKeys.IS_LOGGED_IN] = false
            prefs[SessionKeys.CREATED_AT] = 0L
        }
    }

    fun isLoggedIn(): Boolean = runBlocking {
        val prefs = appCtx.dataStore.data.first()
        prefs[SessionKeys.IS_LOGGED_IN] == true &&
                !prefs[SessionKeys.USER_FULL_NAME].isNullOrBlank()
    }

    fun userName(): String = runBlocking {
        appCtx.dataStore.data.first()[SessionKeys.USER_FULL_NAME].orEmpty()
    }
}
