package com.example.webviewapp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.app.NotificationCompat

class WebViewBackgroundService : Service() {
    private var webView: WebView? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val targetUrl = intent?.getStringExtra("TARGET_URL") ?: "https://example.com"
        startForegroundNotification(targetUrl)

        if (webView == null) {
            webView = WebView(applicationContext).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webViewClient = WebViewClient()
            }
        }
        webView?.loadUrl(targetUrl)
        return START_STICKY
    }

    private fun startForegroundNotification(url: String) {
        val channelId = "webview_bg_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Background WebView", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Background WebView Active")
            .setContentText("Running: $url")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .build()
        startForeground(101, notification)
    }

    override fun onDestroy() {
        webView?.destroy()
        webView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
