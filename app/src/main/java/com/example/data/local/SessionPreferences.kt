package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.LoggedUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "portal6d_prefs")

data class LoginLockoutState(
    val failedAttempts: Int = 0,
    val blockedUntilMillis: Long = 0L
)

class SessionPreferences(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val SESSION_NAME = stringPreferencesKey("session_name")
        val SESSION_TURMA = stringPreferencesKey("session_turma")
        val SESSION_EMAIL = stringPreferencesKey("session_email")
        val SESSION_IS_ADMIN = booleanPreferencesKey("session_is_admin")
        val SESSION_TIME = longPreferencesKey("session_time")
        val FAILED_ATTEMPTS = intPreferencesKey("login_failed_attempts")
        val BLOCKED_UNTIL = longPreferencesKey("login_blocked_until")
    }

    companion object {
        private const val SESSION_MAX_AGE_MS = 12L * 60L * 60L * 1000L
        private const val SESSION_FUTURE_TOLERANCE_MS = 5L * 60L * 1000L
    }

    val isDarkTheme: Flow<Boolean?> = context.dataStore.data.map { prefs ->
        prefs[Keys.DARK_THEME]
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DARK_THEME] = enabled
        }
    }

    suspend fun saveSession(user: LoggedUser) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SESSION_NAME] = user.nome
            prefs[Keys.SESSION_TURMA] = user.turma
            prefs[Keys.SESSION_EMAIL] = user.email
            prefs[Keys.SESSION_IS_ADMIN] = user.isAdmin
            prefs[Keys.SESSION_TIME] = System.currentTimeMillis()
        }
    }

    suspend fun loadValidSession(): LoggedUser? {
        val prefs = context.dataStore.data.first()
        val name = prefs[Keys.SESSION_NAME] ?: return null
        val savedAt = prefs[Keys.SESSION_TIME] ?: 0L
        val age = System.currentTimeMillis() - savedAt
        if (savedAt <= 0L || age > SESSION_MAX_AGE_MS || age < -SESSION_FUTURE_TOLERANCE_MS) {
            clearSession()
            return null
        }
        return LoggedUser(
            nome = name,
            turma = prefs[Keys.SESSION_TURMA] ?: "6º D",
            email = prefs[Keys.SESSION_EMAIL] ?: "",
            isAdmin = prefs[Keys.SESSION_IS_ADMIN] ?: false
        )
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.SESSION_NAME)
            prefs.remove(Keys.SESSION_TURMA)
            prefs.remove(Keys.SESSION_EMAIL)
            prefs.remove(Keys.SESSION_IS_ADMIN)
            prefs.remove(Keys.SESSION_TIME)
        }
    }

    suspend fun getLockoutState(): LoginLockoutState {
        val prefs = context.dataStore.data.first()
        return LoginLockoutState(
            failedAttempts = prefs[Keys.FAILED_ATTEMPTS] ?: 0,
            blockedUntilMillis = prefs[Keys.BLOCKED_UNTIL] ?: 0L
        )
    }

    suspend fun saveLockoutState(state: LoginLockoutState) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FAILED_ATTEMPTS] = state.failedAttempts
            prefs[Keys.BLOCKED_UNTIL] = state.blockedUntilMillis
        }
    }
}
