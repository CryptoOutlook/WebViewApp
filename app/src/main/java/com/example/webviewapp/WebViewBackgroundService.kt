package com.example.webviewapp

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import java.util.concurrent.ConcurrentHashMap

// ┌──────────────────────────────────────────────────────────┐
// │  REAL PAGE-LOAD STATES                                   │
// │  Tracks whether each worker is Stopped, Loading, Online, │
// │  or hit a loading Error.                                 │
// └──────────────────────────────────────────────────────────┘
enum class NodeLoadStatus {
    STOPPED,
    LOADING,
    ONLINE,
    ERROR
}

// ┌──────────────────────────────────────────────────────────┐
// │  BACKGROUND WEBVIEW SERVICE                              │
// │  Keeps up to 5 hidden web browser workers running in the │
// │  background, logs every load/error/JS console event to   │
// │  WorkerLogManager, and manages Auto-Reload.              │
// └──────────────────────────────────────────────────────────┘
class WebViewBackgroundService : Service() {

    companion object {
        const val ACTION_START = "com.example.webviewapp.ACTION_START"
        const val ACTION_STOP = "com.example.webviewapp.ACTION_STOP"
        const val ACTION_APPLY_SETTINGS = "com.example.webviewapp.ACTION_APPLY_SETTINGS"
        const val EXTRA_SLOT = "SLOT_INDEX"
        const val EXTRA_URL = "TARGET_URL"

        private const val CHANNEL_ID = "webview_bg_channel"
        private const val NOTIFICATION_ID = 101

        // Remembers start times and real page-load status for each active worker
        val activeStartTimes = ConcurrentHashMap<Int, Long>()
        val nodeStatuses = ConcurrentHashMap<Int, NodeLoadStatus>()
    }

    private val webViews = mutableMapOf<Int, WebView>()
    private val reloadHandler = Handler(Looper.getMainLooper())
    private val reloadRunnable = object : Runnable {
        override fun run() {
            val storage = SessionStorage(applicationContext)
            val intervalSec = storage.getAutoReloadSeconds()
            if (intervalSec > 0 && webViews.isNotEmpty()) {
                webViews.forEach { (slot, view) ->
                    nodeStatuses[slot] = NodeLoadStatus.LOADING
                    val name = storage.getWorkerName(slot)
                    WorkerLogManager.log(slot, name, LogLevel.INFO, "Auto-reload triggered (${intervalSec}s)")
                    view.reload()
                }
                reloadHandler.postDelayed(this, intervalSec * 1000L)
            }
        }
    }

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
            ACTION_APPLY_SETTINGS -> {
                applyBrowserSettingsToRunningWorkers()
                scheduleAutoReload()
            }
            else -> {
                if (webViews.isEmpty()) stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  START A WORKER                                          │
    // │  Creates (or reuses) a hidden browser for this slot and  │
    // │  logs page loads, errors, and JS console messages.       │
    // └──────────────────────────────────────────────────────────┘
    @SuppressLint("SetJavaScriptEnabled")
    private fun startNode(slot: Int, url: String) {
        val storage = SessionStorage(applicationContext)
        val workerName = storage.getWorkerName(slot)
        val desktopMode = storage.getDesktopMode()

        val webView = webViews.getOrPut(slot) {
            WebView(applicationContext).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true

                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                        nodeStatuses[slot] = NodeLoadStatus.LOADING
                        val name = SessionStorage(applicationContext).getWorkerName(slot)
                        WorkerLogManager.log(slot, name, LogLevel.INFO, "Loading ${url ?: ""}")
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        val name = SessionStorage(applicationContext).getWorkerName(slot)
                        if (nodeStatuses[slot] != NodeLoadStatus.ERROR) {
                            nodeStatuses[slot] = NodeLoadStatus.ONLINE
                            WorkerLogManager.log(slot, name, LogLevel.SUCCESS, "Online: ${url ?: ""}")
                        }
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true) {
                            nodeStatuses[slot] = NodeLoadStatus.ERROR
                            val name = SessionStorage(applicationContext).getWorkerName(slot)
                            val desc = error?.description?.toString() ?: "Load failed"
                            val code = error?.errorCode ?: -1
                            WorkerLogManager.log(slot, name, LogLevel.ERROR, "Error ($code): $desc")
                        }
                    }
                }

                // Captures JavaScript console.log / console.error from the running web page
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        consoleMessage?.let { msg ->
                            val name = SessionStorage(applicationContext).getWorkerName(slot)
                            val level = when (msg.messageLevel()) {
                                ConsoleMessage.MessageLevel.ERROR -> LogLevel.ERROR
                                ConsoleMessage.MessageLevel.WARNING -> LogLevel.WARN
                                else -> LogLevel.INFO
                            }
                            WorkerLogManager.log(slot, name, level, "[JS] ${msg.message()}")
                        }
                        return true
                    }
                }
            }
        }

        webView.settings.userAgentString = if (desktopMode) {
            PreviewActivity.DESKTOP_USER_AGENT
        } else {
            null
        }

        nodeStatuses[slot] = NodeLoadStatus.LOADING
        WorkerLogManager.log(slot, workerName, LogLevel.INFO, "Worker started → $url")
        webView.loadUrl(url)

        if (!activeStartTimes.containsKey(slot)) {
            activeStartTimes[slot] = System.currentTimeMillis()
        }

        promoteToForeground()
        scheduleAutoReload()
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  STOP A WORKER                                           │
    // │  Closes the hidden browser to free memory and logs it.   │
    // └──────────────────────────────────────────────────────────┘
    private fun stopNode(slot: Int) {
        val workerName = SessionStorage(applicationContext).getWorkerName(slot)
        webViews.remove(slot)?.let { view ->
            view.stopLoading()
            view.destroy()
            WorkerLogManager.log(slot, workerName, LogLevel.WARN, "Worker stopped")
        }
        activeStartTimes.remove(slot)
        nodeStatuses.remove(slot)

        if (webViews.isEmpty()) {
            reloadHandler.removeCallbacks(reloadRunnable)
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else {
            promoteToForeground()
        }
    }

    private fun applyBrowserSettingsToRunningWorkers() {
        val storage = SessionStorage(applicationContext)
        val desktopMode = storage.getDesktopMode()
        WorkerLogManager.log(-1, "System", LogLevel.INFO, "Applied settings (Desktop=$desktopMode)")
        webViews.forEach { (slot, view) ->
            view.settings.userAgentString = if (desktopMode) {
                PreviewActivity.DESKTOP_USER_AGENT
            } else {
                null
            }
            nodeStatuses[slot] = NodeLoadStatus.LOADING
            view.reload()
        }
    }

    private fun scheduleAutoReload() {
        reloadHandler.removeCallbacks(reloadRunnable)
        val intervalSec = SessionStorage(applicationContext).getAutoReloadSeconds()
        if (intervalSec > 0 && webViews.isNotEmpty()) {
            reloadHandler.postDelayed(reloadRunnable, intervalSec * 1000L)
        }
    }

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
                "WebPulse Background",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        val activeList = activeStartTimes.keys.sorted().joinToString(", ") { "#${it + 1}" }
        val summary = if (activeStartTimes.isEmpty()) {
            "Idle"
        } else {
            "${activeStartTimes.size} worker(s) active ($activeList)"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("${ThemeConfig.APP_TITLE} Running")
            .setContentText(summary)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        reloadHandler.removeCallbacks(reloadRunnable)
        webViews.values.forEach { view ->
            view.stopLoading()
            view.destroy()
        }
        webViews.clear()
        activeStartTimes.clear()
        nodeStatuses.clear()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
