package com.maxr3.taskmanager.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.taskPrefsDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "task_manager_prefs")

enum class ThemeMode {
  SYSTEM,
  DARK,
  LIGHT,
}

data class UserPreferences(
  val refreshIntervalMs: Int = 1000,
  val paused: Boolean = false,
  val themeMode: ThemeMode = ThemeMode.DARK,
  val overlayBubbleOpacity: Float = 0.90f,
  val overlayPositionLocked: Boolean = false,
  val showSystemProcesses: Boolean = true,
  val defaultGraceSeconds: Int = 5,
)

class PreferencesRepository(private val context: Context) {

  private object Keys {
    val REFRESH_INTERVAL_MS = intPreferencesKey("refresh_interval_ms")
    val PAUSED = booleanPreferencesKey("paused")
    val THEME_MODE = intPreferencesKey("theme_mode")
    val OVERLAY_OPACITY = floatPreferencesKey("overlay_opacity")
    val OVERLAY_LOCKED = booleanPreferencesKey("overlay_locked")
    val SHOW_SYSTEM = booleanPreferencesKey("show_system_processes")
    val GRACE_SECONDS = intPreferencesKey("default_grace_seconds")
  }

  val preferences: Flow<UserPreferences> =
    context.taskPrefsDataStore.data.map { prefs ->
      UserPreferences(
        refreshIntervalMs = prefs[Keys.REFRESH_INTERVAL_MS] ?: 1000,
        paused = prefs[Keys.PAUSED] ?: false,
        themeMode =
          ThemeMode.entries.getOrElse(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.ordinal) {
            ThemeMode.DARK
          },
        overlayBubbleOpacity = (prefs[Keys.OVERLAY_OPACITY] ?: 0.90f).coerceIn(0.35f, 1.0f),
        overlayPositionLocked = prefs[Keys.OVERLAY_LOCKED] ?: false,
        showSystemProcesses = prefs[Keys.SHOW_SYSTEM] ?: true,
        defaultGraceSeconds = (prefs[Keys.GRACE_SECONDS] ?: 5).coerceIn(2, 60),
      )
    }

  suspend fun setRefreshInterval(intervalMs: Int) {
    context.taskPrefsDataStore.edit { it[Keys.REFRESH_INTERVAL_MS] = intervalMs }
  }

  suspend fun setPaused(paused: Boolean) {
    context.taskPrefsDataStore.edit { it[Keys.PAUSED] = paused }
  }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.taskPrefsDataStore.edit { it[Keys.THEME_MODE] = mode.ordinal }
  }

  suspend fun setOverlayOpacity(opacity: Float) {
    context.taskPrefsDataStore.edit { it[Keys.OVERLAY_OPACITY] = opacity.coerceIn(0.35f, 1.0f) }
  }

  suspend fun setOverlayLocked(locked: Boolean) {
    context.taskPrefsDataStore.edit { it[Keys.OVERLAY_LOCKED] = locked }
  }

  suspend fun setShowSystemProcesses(show: Boolean) {
    context.taskPrefsDataStore.edit { it[Keys.SHOW_SYSTEM] = show }
  }

  suspend fun setDefaultGraceSeconds(seconds: Int) {
    context.taskPrefsDataStore.edit { it[Keys.GRACE_SECONDS] = seconds.coerceIn(2, 60) }
  }
}
