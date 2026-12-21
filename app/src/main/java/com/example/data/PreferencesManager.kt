package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.crypto.RoxyCrypto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.roxyDataStore: DataStore<Preferences> by preferencesDataStore(name = "roxy_prefs")

enum class ChatWallpaper(val label: String) {
    OBSIDIAN("Obsidian Lattice"),
    AURORA("Midnight Aurora"),
    MINIMAL("Pure Void"),
}

data class LocalAppSettings(
    val darkMode: Boolean = true,
    val wallpaper: ChatWallpaper = ChatWallpaper.OBSIDIAN,
    val appLockEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val hideNotificationPreviews: Boolean = true,
)

class PreferencesManager(private val context: Context) {

    val settingsFlow: Flow<LocalAppSettings> = context.roxyDataStore.data.map { prefs ->
        val wallRaw = prefs[KEY_WALLPAPER] ?: ChatWallpaper.OBSIDIAN.name
        val wallpaper = enumValues<ChatWallpaper>().firstOrNull { it.name == wallRaw }
            ?: ChatWallpaper.OBSIDIAN
        LocalAppSettings(
            darkMode = prefs[KEY_DARK_MODE] ?: true,
            wallpaper = wallpaper,
            appLockEnabled = prefs[KEY_APP_LOCK] ?: false,
            pinHash = prefs[KEY_PIN_HASH] ?: "",
            pinSalt = prefs[KEY_PIN_SALT] ?: "",
            hideNotificationPreviews = prefs[KEY_HIDE_PREVIEWS] ?: true,
        )
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.roxyDataStore.edit { it[KEY_DARK_MODE] = enabled }
    }

    suspend fun setWallpaper(wallpaper: ChatWallpaper) {
        context.roxyDataStore.edit { it[KEY_WALLPAPER] = wallpaper.name }
    }

    suspend fun setHideNotificationPreviews(enabled: Boolean) {
        context.roxyDataStore.edit { it[KEY_HIDE_PREVIEWS] = enabled }
    }

    suspend fun setAppLockPin(pin: String) {
        val salt = RoxyCrypto.generateSalt()
        val hash = RoxyCrypto.hashPin(pin, salt)
        context.roxyDataStore.edit {
            it[KEY_APP_LOCK] = true
            it[KEY_PIN_SALT] = salt
            it[KEY_PIN_HASH] = hash
        }
    }

    suspend fun disableAppLock() {
        context.roxyDataStore.edit {
            it[KEY_APP_LOCK] = false
            it[KEY_PIN_SALT] = ""
            it[KEY_PIN_HASH] = ""
        }
    }

    fun verifyPin(pin: String, settings: LocalAppSettings): Boolean {
        if (!settings.appLockEnabled || settings.pinHash.isBlank() || settings.pinSalt.isBlank()) {
            return true
        }
        return RoxyCrypto.hashPin(pin, settings.pinSalt) == settings.pinHash
    }

    companion object {
        private val KEY_DARK_MODE = booleanPreferencesKey("dark_mode")
        private val KEY_WALLPAPER = stringPreferencesKey("chat_wallpaper")
        private val KEY_APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        private val KEY_PIN_HASH = stringPreferencesKey("pin_hash")
        private val KEY_PIN_SALT = stringPreferencesKey("pin_salt")
        private val KEY_HIDE_PREVIEWS = booleanPreferencesKey("hide_notification_previews")
    }
}
