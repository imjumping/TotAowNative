package com.totaow.nativeclient.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

/** 界面风格：Material 3 或 Miuix（HyperOS 观感 + 液态玻璃）。 */
enum class UiStyle {
    MATERIAL,
    MIUIX,
}

data class AppSettings(
    val endpoint: String = DEFAULT_ENDPOINT,
    val account: String = "",
    val token: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val wifiOnly: Boolean = true,
    val uiStyle: UiStyle = UiStyle.MATERIAL,
    val glassBars: Boolean = false,
    val lastBackupAt: Long? = null,
) {
    companion object {
        const val DEFAULT_ENDPOINT = "http://192.168.3.162:5000"
    }
}

/**
 * 轻量设置存储：SharedPreferences + StateFlow。
 */
class SettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("totaow_settings", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(read())
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    fun setEndpoint(value: String) = edit { it.copy(endpoint = value) }

    fun saveSession(account: String, token: String) = edit { it.copy(account = account, token = token) }

    fun clearSession() = edit { it.copy(token = "") }

    fun markBackup(at: Long) = edit { it.copy(lastBackupAt = at) }

    fun clearLastBackup() = edit { it.copy(lastBackupAt = null) }

    fun setThemeMode(mode: ThemeMode) = edit { it.copy(themeMode = mode) }

    fun setDynamicColor(enabled: Boolean) = edit { it.copy(dynamicColor = enabled) }

    fun setWifiOnly(enabled: Boolean) = edit { it.copy(wifiOnly = enabled) }

    fun setUiStyle(style: UiStyle) = edit { it.copy(uiStyle = style) }

    fun setGlassBars(enabled: Boolean) = edit { it.copy(glassBars = enabled) }

    private fun edit(block: (AppSettings) -> AppSettings) {
        val next = block(_state.value)
        if (next == _state.value) return
        _state.value = next
        prefs.edit()
            .putString(KEY_ENDPOINT, next.endpoint)
            .putString(KEY_ACCOUNT, next.account)
            .putString(KEY_TOKEN, next.token)
            .putString(KEY_THEME, next.themeMode.name)
            .putBoolean(KEY_DYNAMIC, next.dynamicColor)
            .putBoolean(KEY_WIFI_ONLY, next.wifiOnly)
            .putString(KEY_UI_STYLE, next.uiStyle.name)
            .putBoolean(KEY_GLASS_BARS, next.glassBars)
            .putLong(KEY_LAST_BACKUP, next.lastBackupAt ?: -1L)
            .apply()
    }

    private fun read(): AppSettings = AppSettings(
        endpoint = prefs.getString(KEY_ENDPOINT, AppSettings.DEFAULT_ENDPOINT)
            ?.takeIf { it.isNotBlank() } ?: AppSettings.DEFAULT_ENDPOINT,
        account = prefs.getString(KEY_ACCOUNT, "").orEmpty(),
        token = prefs.getString(KEY_TOKEN, "").orEmpty(),
        themeMode = runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: "") }
            .getOrDefault(ThemeMode.SYSTEM),
        dynamicColor = prefs.getBoolean(KEY_DYNAMIC, true),
        wifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, true),
        uiStyle = runCatching { UiStyle.valueOf(prefs.getString(KEY_UI_STYLE, null) ?: "") }
            .getOrDefault(UiStyle.MATERIAL),
        glassBars = prefs.getBoolean(KEY_GLASS_BARS, false),
        lastBackupAt = prefs.getLong(KEY_LAST_BACKUP, -1L).takeIf { it > 0 },
    )

    private companion object {
        const val KEY_ENDPOINT = "endpoint"
        const val KEY_ACCOUNT = "account"
        const val KEY_TOKEN = "token"
        const val KEY_THEME = "theme"
        const val KEY_DYNAMIC = "dynamic_color"
        const val KEY_WIFI_ONLY = "wifi_only"
        const val KEY_UI_STYLE = "ui_style"
        const val KEY_GLASS_BARS = "glass_bars"
        const val KEY_LAST_BACKUP = "last_backup"
    }
}
