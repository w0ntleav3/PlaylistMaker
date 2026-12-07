package com.example.playlistmaker.data

import android.content.Context
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.example.playlistmaker.Track
import com.google.gson.Gson
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.userDataStore by
    preferencesDataStore(
        name = "user_preferences",
        produceMigrations = { context ->
            listOf(
                SharedPreferencesMigration(context, "settings"),
                SharedPreferencesMigration(context, "search_history_prefs"),
            )
        },
    )

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

interface UserSettings {
    val theme: Flow<ThemeMode>
    val history: Flow<List<Track>>

    suspend fun setTheme(mode: ThemeMode)

    suspend fun remember(track: Track)

    suspend fun clearHistory()
}

class UserPreferences(context: Context, private val gson: Gson) : UserSettings {
    private val store = context.userDataStore
    private val themeKey = stringPreferencesKey("theme")
    private val historyKey = stringPreferencesKey("history_list")
    private val data =
        store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }
    override val theme =
        data.map { prefs ->
            prefs[themeKey]?.let { value -> ThemeMode.entries.firstOrNull { it.name == value } }
                ?: when (prefs[booleanPreferencesKey("night_mode")]) {
                    true -> ThemeMode.DARK
                    false -> ThemeMode.LIGHT
                    null -> ThemeMode.SYSTEM
                }
        }
    override val history = data.map { decodeHistory(it[historyKey]) }

    override suspend fun setTheme(mode: ThemeMode) {
        store.edit { it[themeKey] = mode.name }
    }

    override suspend fun remember(track: Track) {
        store.edit { prefs ->
            val tracks =
                (listOf(track) + decodeHistory(prefs[historyKey]))
                    .distinctBy { it.trackId }
                    .take(20)
            prefs[historyKey] = gson.toJson(tracks)
        }
    }

    override suspend fun clearHistory() {
        store.edit { it.remove(historyKey) }
    }

    private fun decodeHistory(json: String?): List<Track> =
        try {
            json?.let { gson.fromJson(it, Array<Track>::class.java)?.toList() } ?: emptyList()
        } catch (_: com.google.gson.JsonParseException) {
            emptyList()
        }
}
