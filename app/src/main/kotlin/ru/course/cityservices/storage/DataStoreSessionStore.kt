package ru.course.cityservices.storage

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import ru.course.cityservices.core.SessionStore
import ru.course.cityservices.core.User

private val Context.sessionStore by preferencesDataStore(name = "session")

class DataStoreSessionStore(context: Context) : SessionStore {
    private val store = context.applicationContext.sessionStore

    override suspend fun save(user: User) {
        store.edit { preferences ->
            preferences[USER_ID] = user.id
            preferences[USERNAME] = user.username
            preferences[DISPLAY_NAME] = user.displayName
        }
    }

    override suspend fun load(): User? {
        val preferences = store.data.first()
        val id = preferences[USER_ID] ?: return null
        val name = preferences[USERNAME] ?: return null
        return User(id, name, preferences[DISPLAY_NAME] ?: name)
    }

    override suspend fun clear() {
        store.edit { it.clear() }
    }

    private companion object {
        val USER_ID = longPreferencesKey("user_id")
        val USERNAME = stringPreferencesKey("username")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
    }
}
