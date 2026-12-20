package com.example.webviewapp

import android.content.Context

/**
 * Persists user settings (theme, URLs, auto-start flags) in SharedPreferences.
 */
class SessionStorage(context: Context) {

    private val prefs = context.getSharedPreferences("WebViewSessions", Context.MODE_PRIVATE)

    fun getThemeIndex(): Int = prefs.getInt("ui_theme", 0)

    fun saveThemeIndex(index: Int) {
        prefs.edit().putInt("ui_theme", index).apply()
    }

    fun getUrl(slot: Int): String =
        prefs.getString("url_$slot", "https://example.com") ?: "https://example.com"

    fun saveUrl(slot: Int, url: String) {
        prefs.edit().putString("url_$slot", url).apply()
    }

    fun getAutoStart(slot: Int): Boolean = prefs.getBoolean("auto_$slot", false)

    fun saveAutoStart(slot: Int, enabled: Boolean) {
        prefs.edit().putBoolean("auto_$slot", enabled).apply()
    }
}

