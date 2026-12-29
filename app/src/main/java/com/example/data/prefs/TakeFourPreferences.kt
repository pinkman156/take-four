package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.TakeFourEdition
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.takeFourDataStore: DataStore<Preferences> by preferencesDataStore(name = "take_four_prefs")

data class ThemePreferences(
    val followSystem: Boolean = false,
    val manualEdition: TakeFourEdition = TakeFourEdition.BOOTLEG,
    val lightPairEdition: TakeFourEdition = TakeFourEdition.BOOTLEG,
    val darkPairEdition: TakeFourEdition = TakeFourEdition.AFTER_HOURS,
) {
    fun resolve(systemIsDark: Boolean): TakeFourEdition {
        return if (followSystem) {
            if (systemIsDark) darkPairEdition else lightPairEdition
        } else {
            manualEdition
        }
    }
}

data class ActiveTakeRecovery(
    val filePath: String,
    val startTimeMs: Long,
    val songId: Long?,
    val title: String,
)

class TakeFourPreferences(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.takeFourDataStore)

    private object Keys {
        val FOLLOW_SYSTEM = booleanPreferencesKey("follow_system_theme")
        val MANUAL_EDITION = stringPreferencesKey("manual_edition")
        val LIGHT_PAIR = stringPreferencesKey("light_pair_edition")
        val DARK_PAIR = stringPreferencesKey("dark_pair_edition")
        val LAST_SETLIST_ID = longPreferencesKey("last_setlist_id")
        val DEMO_INITIALIZED = booleanPreferencesKey("demo_initialized")
        val PLAY_SHOW_LYRICS = booleanPreferencesKey("play_show_lyrics")
        val PLAY_FONT_SCALE = floatPreferencesKey("play_font_scale")
        val PLAY_KEEP_AWAKE = booleanPreferencesKey("play_keep_awake")
        val ACTIVE_TAKE_PATH = stringPreferencesKey("active_take_path")
        val ACTIVE_TAKE_START_MS = longPreferencesKey("active_take_start_ms")
        val ACTIVE_TAKE_SONG_ID = longPreferencesKey("active_take_song_id")
        val ACTIVE_TAKE_TITLE = stringPreferencesKey("active_take_title")
    }

    val themePreferences: Flow<ThemePreferences> = dataStore.data.map { prefs ->
        ThemePreferences(
            followSystem = prefs[Keys.FOLLOW_SYSTEM] ?: false,
            manualEdition = TakeFourEdition.fromNameOrDefault(prefs[Keys.MANUAL_EDITION]),
            lightPairEdition = TakeFourEdition.fromNameOrDefault(prefs[Keys.LIGHT_PAIR] ?: TakeFourEdition.BOOTLEG.name),
            darkPairEdition = TakeFourEdition.fromNameOrDefault(prefs[Keys.DARK_PAIR] ?: TakeFourEdition.AFTER_HOURS.name),
        )
    }

    val lastSetlistId: Flow<Long?> = dataStore.data.map { it[Keys.LAST_SETLIST_ID] }
    val showLyrics: Flow<Boolean> = dataStore.data.map { it[Keys.PLAY_SHOW_LYRICS] ?: true }
    val playFontScale: Flow<Float> = dataStore.data.map { it[Keys.PLAY_FONT_SCALE] ?: 1.0f }
    val keepAwake: Flow<Boolean> = dataStore.data.map { it[Keys.PLAY_KEEP_AWAKE] ?: true }

    val pendingRecovery: Flow<ActiveTakeRecovery?> = dataStore.data.map { prefs ->
        val path = prefs[Keys.ACTIVE_TAKE_PATH] ?: return@map null
        ActiveTakeRecovery(
            filePath = path,
            startTimeMs = prefs[Keys.ACTIVE_TAKE_START_MS] ?: 0L,
            songId = prefs[Keys.ACTIVE_TAKE_SONG_ID]?.takeIf { it > 0L },
            title = prefs[Keys.ACTIVE_TAKE_TITLE] ?: "Recovered take",
        )
    }

    suspend fun setManualEdition(edition: TakeFourEdition) {
        dataStore.edit { prefs ->
            prefs[Keys.FOLLOW_SYSTEM] = false
            prefs[Keys.MANUAL_EDITION] = edition.name
        }
    }

    suspend fun setFollowSystem(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.FOLLOW_SYSTEM] = enabled
        }
    }

    suspend fun setLightPair(edition: TakeFourEdition) {
        dataStore.edit { prefs -> prefs[Keys.LIGHT_PAIR] = edition.name }
    }

    suspend fun setDarkPair(edition: TakeFourEdition) {
        dataStore.edit { prefs -> prefs[Keys.DARK_PAIR] = edition.name }
    }

    suspend fun setLastSetlistId(id: Long) {
        dataStore.edit { prefs -> prefs[Keys.LAST_SETLIST_ID] = id }
    }

    suspend fun isDemoInitialized(): Boolean =
        dataStore.data.first()[Keys.DEMO_INITIALIZED] ?: false

    suspend fun markDemoInitialized() {
        dataStore.edit { prefs -> prefs[Keys.DEMO_INITIALIZED] = true }
    }

    suspend fun setShowLyrics(show: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.PLAY_SHOW_LYRICS] = show }
    }

    suspend fun setPlayFontScale(scale: Float) {
        dataStore.edit { prefs -> prefs[Keys.PLAY_FONT_SCALE] = scale.coerceIn(0.8f, 1.5f) }
    }

    suspend fun setKeepAwake(keep: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.PLAY_KEEP_AWAKE] = keep }
    }

    suspend fun saveSongScrollPosition(songId: Long, rowIndex: Int) {
        val key = intPreferencesKey("scroll_pos_$songId")
        dataStore.edit { prefs -> prefs[key] = rowIndex.coerceAtLeast(0) }
    }

    suspend fun getSongScrollPosition(songId: Long): Int {
        val key = intPreferencesKey("scroll_pos_$songId")
        return dataStore.data.first()[key] ?: 0
    }

    suspend fun markTakeInProgress(path: String, startTimeMs: Long, songId: Long?, title: String) {
        dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_TAKE_PATH] = path
            prefs[Keys.ACTIVE_TAKE_START_MS] = startTimeMs
            prefs[Keys.ACTIVE_TAKE_SONG_ID] = songId ?: -1L
            prefs[Keys.ACTIVE_TAKE_TITLE] = title
        }
    }

    suspend fun clearTakeInProgress() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.ACTIVE_TAKE_PATH)
            prefs.remove(Keys.ACTIVE_TAKE_START_MS)
            prefs.remove(Keys.ACTIVE_TAKE_SONG_ID)
            prefs.remove(Keys.ACTIVE_TAKE_TITLE)
        }
    }
}
