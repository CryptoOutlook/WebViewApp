package com.example.webviewapp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import java.util.concurrent.ConcurrentHashMap

// ┌──────────────────────────────────────────────────────────┐
// │  BACKGROUND WEBVIEW SERVICE                              │
// │  Keeps up to 5 hidden web browser sessions running in    │
// │  the background even when you switch apps or lock the    │
// │  phone, backed by a persistent status notification.      │
// └──────────────────────────────────────────────────────────┘
class WebViewBackgroundService : Service() {

    companion object {
        const val ACTION_START = "com.example.webviewapp.ACTION_START"
        const val ACTION_STOP = "com.example.webviewapp.ACTION_STOP"
        const val EXTRA_SLOT = "SLOT_INDEX"
        const val EXTRA_URL = "TARGET_URL"

        private const val CHANNEL_ID = "webview_bg_channel"
        private const val NOTIFICATION_ID = 101

        // Remembers which slots are running and when each one started
        val activeStartTimes = ConcurrentHashMap<Int, Long>()
    }

    private val webViews = mutableMapOf<Int, WebView>()

    // ┌──────────────────────────────────────────────────────────┐
    // │  HANDLE START & STOP COMMANDS                            │
    // │  Receives Start or Stop requests from the main screen    │
    // │  and routes them to the matching node slot (0 to 4).     │
    // └──────────────────────────────────────────────────────────┘
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val slot = intent.getIntExtra(EXTRA_SLOT, 0)
                val targetUrl = intent.getStringExtra(EXTRA_URL) ?: "https://example.com"
                startNode(slot, targetUrl)
            }
            ACTION_STOP -> {
                val slot = intent.getIntExtra(EXTRA_SLOT, -1)
                stopNode(slot)
            }
            else -> {
                if (webViews.isEmpty()) {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  START A NODE                                            │
    // │  Creates (or reuses) a hidden browser for this slot,     │
    // │  loads the website URL, and updates the notification.    │
    // └──────────────────────────────────────────────────────────┘
    private fun startNode(slot: Int, url: String) {
        val webView = webViews.getOrPut(slot) {
            WebView(applicationContext).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webViewClient = WebViewClient()
            }
        }
        webView.loadUrl(url)

        if (!activeStartTimes.containsKey(slot)) {
            activeStartTimes[slot] = System.currentTimeMillis()
        }

        promoteToForeground()
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  STOP A NODE                                             │
    // │  Closes the hidden browser for this slot to free memory. │
    // │  If no nodes are left running, stops the service too.    │
    // └──────────────────────────────────────────────────────────┘
    private fun stopNode(slot: Int) {
        webViews.remove(slot)?.let { view ->
            view.stopLoading()
            view.destroy()
        }
        activeStartTimes.remove(slot)

        if (webViews.isEmpty()) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else {
            promoteToForeground()
        }
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  PERSISTENT NOTIFICATION                                 │
    // │  Shows Android that this app is actively working so the  │
    // │  system does not shut down your running web sessions.    │
    // └──────────────────────────────────────────────────────────┘
    private fun promoteToForeground() {
        val notification = buildNotification()
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
    }

    private fun buildNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Background WebView",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        val activeList = activeStartTimes.keys.sorted().joinToString(", ") { "#${it + 1}" }
        val summary = if (activeStartTimes.isEmpty()) {
            "Idle"
        } else {
            "${activeStartTimes.size} node(s) active ($activeList)"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("WebView Nodes Running")
            .setContentText(summary)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .build()
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  SHUTDOWN CLEANUP                                        │
    // │  Safely closes all running browsers if the service ends. │
    // └──────────────────────────────────────────────────────────┘
    override fun onDestroy() {
        webViews.values.forEach { view ->
            view.stopLoading()
            view.destroy()
        }
        webViews.clear()
        activeStartTimes.clear()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

