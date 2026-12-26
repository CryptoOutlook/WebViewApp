package com.example.webviewapp

import android.content.Context

// ┌──────────────────────────────────────────────────────────┐
// │  SETTINGS STORAGE                                        │
// │  Saves all your visual, display, logs, network, and      │
// │  worker preferences so nothing resets on restart.        │
// └──────────────────────────────────────────────────────────┘
class SessionStorage(context: Context) {

    private val prefs = context.getSharedPreferences("WebViewSessions", Context.MODE_PRIVATE)

    // Theme & Icon preferences
    fun getThemeIndex(): Int = prefs.getInt("ui_theme", 0)
    fun saveThemeIndex(index: Int) = prefs.edit().putInt("ui_theme", index).apply()

    fun getDashboardIconsEnabled(): Boolean =
        prefs.getBoolean("dashboard_icons", getThemeIndex() == 3)
    fun saveDashboardIconsEnabled(enabled: Boolean) =
        prefs.edit().putBoolean("dashboard_icons", enabled).apply()

    // Font family (0 = Theme, 1 = Ubuntu, 2 = Clean Sans, 3 = Condensed, 4 = Tech Mono)
    fun getFontFamilyIndex(): Int = prefs.getInt("font_family", 0)
    fun saveFontFamilyIndex(index: Int) = prefs.edit().putInt("font_family", index).apply()

    // Font size multiplier (0 = Small 0.85x, 1 = Normal 1.0x, 2 = Large 1.15x)
    fun getFontSizeIndex(): Int = prefs.getInt("font_size", 1)
    fun saveFontSizeIndex(index: Int) = prefs.edit().putInt("font_size", index).apply()

    // Display density (0 = Compact, 1 = Standard, 2 = Spacious)
    fun getDisplayDensityIndex(): Int = prefs.getInt("display_density", 1)
    fun saveDisplayDensityIndex(index: Int) = prefs.edit().putInt("display_density", index).apply()

    // Card corner shape (0 = Theme Default, 1 = Sharp, 2 = Rounded, 3 = Soft Pill)
    fun getCardShapeIndex(): Int = prefs.getInt("card_shape", 0)
    fun saveCardShapeIndex(index: Int) = prefs.edit().putInt("card_shape", index).apply()

    // Extra Display & Monitoring toggles
    fun getKeepScreenOn(): Boolean = prefs.getBoolean("keep_screen_on", false)
    fun saveKeepScreenOn(enabled: Boolean) = prefs.edit().putBoolean("keep_screen_on", enabled).apply()

    fun getPrivacyMode(): Boolean = prefs.getBoolean("privacy_mode", false)
    fun savePrivacyMode(enabled: Boolean) = prefs.edit().putBoolean("privacy_mode", enabled).apply()

    fun getShowCpuGpuRow(): Boolean = prefs.getBoolean("show_cpu_gpu", true)
    fun saveShowCpuGpuRow(enabled: Boolean) = prefs.edit().putBoolean("show_cpu_gpu", enabled).apply()

    // Automatically save logs to local .txt and .json files
    fun getAutoSaveLogs(): Boolean = prefs.getBoolean("auto_save_logs", true)
    fun saveAutoSaveLogs(enabled: Boolean) = prefs.edit().putBoolean("auto_save_logs", enabled).apply()

    // Dashboard live refresh speed in milliseconds (1000, 2000, or 5000)
    fun getRefreshIntervalMs(): Long = prefs.getLong("refresh_ms", 2000L)
    fun saveRefreshIntervalMs(ms: Long) = prefs.edit().putLong("refresh_ms", ms).apply()

    // Auto-reload interval in seconds (0 = Off, 30, 60, 300, 900)
    fun getAutoReloadSeconds(): Int = prefs.getInt("auto_reload_sec", 0)
    fun saveAutoReloadSeconds(seconds: Int) = prefs.edit().putInt("auto_reload_sec", seconds).apply()

    // Whether WebViews should request desktop-sized websites
    fun getDesktopMode(): Boolean = prefs.getBoolean("desktop_mode", false)
    fun saveDesktopMode(enabled: Boolean) = prefs.edit().putBoolean("desktop_mode", enabled).apply()

    // Saved internet preference (0 = Any, 1 = Wi-Fi, 2 = Mobile)
    fun getNetworkModeIndex(): Int = prefs.getInt("network_mode", 0)
    fun saveNetworkModeIndex(index: Int) = prefs.edit().putInt("network_mode", index).apply()

    // Saved custom name for each worker (defaults to "Worker 01" .. "Worker 05")
    fun getWorkerName(slot: Int): String {
        val defaultName = "Worker ${String.format("%02d", slot + 1)}"
        val saved = prefs.getString("name_$slot", defaultName)?.trim()
        return if (saved.isNullOrEmpty()) defaultName else saved
    }

    fun saveWorkerName(slot: Int, name: String) {
        val cleaned = name.trim()
        val finalName = if (cleaned.isEmpty()) {
            "Worker ${String.format("%02d", slot + 1)}"
        } else {
            cleaned
        }
        prefs.edit().putString("name_$slot", finalName).apply()
    }

    // Saved website link for each worker slot (0 to 4)
    fun getUrl(slot: Int): String =
        prefs.getString("url_$slot", "https://example.com") ?: "https://example.com"

    fun saveUrl(slot: Int, url: String) = prefs.edit().putString("url_$slot", url).apply()

    // Whether a worker should launch automatically when the app opens
    fun getAutoStart(slot: Int): Boolean = prefs.getBoolean("auto_$slot", false)
    fun saveAutoStart(slot: Int, enabled: Boolean) = prefs.edit().putBoolean("auto_$slot", enabled).apply()
}
