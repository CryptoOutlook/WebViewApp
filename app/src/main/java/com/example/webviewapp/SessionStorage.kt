package com.example.webviewapp

import android.content.Context

// ┌──────────────────────────────────────────────────────────┐
// │  SETTINGS STORAGE                                        │
// │  Saves your chosen UI theme, network mode, website URLs, │
// │  and Auto-Start switches on your phone so they stay      │
// │  remembered even after you close the app.                │
// └──────────────────────────────────────────────────────────┘
class SessionStorage(context: Context) {

    private val prefs = context.getSharedPreferences("WebViewSessions", Context.MODE_PRIVATE)

    // Saved UI theme (0 = Neon, 1 = Slate, 2 = Server, 3 = Icons)
    fun getThemeIndex(): Int = prefs.getInt("ui_theme", 0)

    fun saveThemeIndex(index: Int) {
        prefs.edit().putInt("ui_theme", index).apply()
    }

    // Saved internet preference (0 = Any, 1 = Wi-Fi, 2 = Mobile)
    fun getNetworkModeIndex(): Int = prefs.getInt("network_mode", 0)

    fun saveNetworkModeIndex(index: Int) {
        prefs.edit().putInt("network_mode", index).apply()
    }

    // Saved website link for each node slot (0 to 4)
    fun getUrl(slot: Int): String =
        prefs.getString("url_$slot", "https://example.com") ?: "https://example.com"

    fun saveUrl(slot: Int, url: String) {
        prefs.edit().putString("url_$slot", url).apply()
    }

    // Whether a node should launch automatically when the app opens
    fun getAutoStart(slot: Int): Boolean = prefs.getBoolean("auto_$slot", false)

    fun saveAutoStart(slot: Int, enabled: Boolean) {
        prefs.edit().putBoolean("auto_$slot", enabled).apply()
    }
}

