package com.example.webviewapp

import android.content.Context

// ┌──────────────────────────────────────────────────────────┐
// │  SETTINGS STORAGE                                        │
// │  Saves your theme, icon preference, auto-reload timer,   │
// │  desktop mode, network mode, worker names, URLs, and     │
// │  Auto-Start switches so they stay remembered on restart. │
// └──────────────────────────────────────────────────────────┘
class SessionStorage(context: Context) {

    private val prefs = context.getSharedPreferences("WebViewSessions", Context.MODE_PRIVATE)

    // Saved UI theme (0 = Neon, 1 = Slate, 2 = Server, 3 = Icons)
    fun getThemeIndex(): Int = prefs.getInt("ui_theme", 0)

    fun saveThemeIndex(index: Int) {
        prefs.edit().putInt("ui_theme", index).apply()
    }

    // Whether to show emoji icons on Dashboard cards & buttons
    fun getDashboardIconsEnabled(): Boolean =
        prefs.getBoolean("dashboard_icons", getThemeIndex() == 3)

    fun saveDashboardIconsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("dashboard_icons", enabled).apply()
    }

    // Auto-reload interval in seconds (0 = Off, 30, 60, 300, 900)
    fun getAutoReloadSeconds(): Int = prefs.getInt("auto_reload_sec", 0)

    fun saveAutoReloadSeconds(seconds: Int) {
        prefs.edit().putInt("auto_reload_sec", seconds).apply()
    }

    // Whether WebViews should request desktop-sized websites
    fun getDesktopMode(): Boolean = prefs.getBoolean("desktop_mode", false)

    fun saveDesktopMode(enabled: Boolean) {
        prefs.edit().putBoolean("desktop_mode", enabled).apply()
    }

    // Saved internet preference (0 = Any, 1 = Wi-Fi, 2 = Mobile)
    fun getNetworkModeIndex(): Int = prefs.getInt("network_mode", 0)

    fun saveNetworkModeIndex(index: Int) {
        prefs.edit().putInt("network_mode", index).apply()
    }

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

    fun saveUrl(slot: Int, url: String) {
        prefs.edit().putString("url_$slot", url).apply()
    }

    // Whether a worker should launch automatically when the app opens
    fun getAutoStart(slot: Int): Boolean = prefs.getBoolean("auto_$slot", false)

    fun saveAutoStart(slot: Int, enabled: Boolean) {
        prefs.edit().putBoolean("auto_$slot", enabled).apply()
    }
}

