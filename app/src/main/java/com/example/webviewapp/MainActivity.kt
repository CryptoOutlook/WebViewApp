package com.example.webviewapp

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.view.FrameMetrics
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.util.Locale

// ┌──────────────────────────────────────────────────────────┐
// │  MAIN SCREEN CONTROLLER (WebPulse)                       │
// │  Wires up the Dashboard, custom Display & Font settings, │
// │  true Wi-Fi / Mobile icons, Network & Speed Test,        │
// │  Battery exemption, and the 5 Worker cards.              │
// └──────────────────────────────────────────────────────────┘
class MainActivity : AppCompatActivity() {

    private data class RamStats(
        val usedGb: Double,
        val totalGb: Double,
        val freeGb: Double,
        val percent: Int
    )

    private val maxSessions = 5
    private val workerNames = MutableList(maxSessions) { "Worker 0${it + 1}" }
    private val urls = MutableList(maxSessions) { "https://example.com" }
    private val autoStarts = MutableList(maxSessions) { false }

    private var currentThemeIndex = 0
    private var showDashboardIcons = false
    private var currentNetworkMode = NetworkMode.ANY
    private var onSessionsTab = false
    private var isSessionsExpanded = false
    private var isSpeedTesting = false
    private var refreshIntervalMs = 2000L

    private lateinit var storage: SessionStorage
    private lateinit var networkManager: NetworkManager
    private lateinit var sessionsContainer: LinearLayout

    // Tracks how much processor time this app uses
    private var lastCpuTimeMs = 0L
    private var lastWallTimeMs = 0L
    private var currentCpuPercent = 0

    // Tracks how fast this app draws each screen frame (GPU/Render load)
    private var frameMetricsThread: HandlerThread? = null
    private var frameMetricsListener: Window.OnFrameMetricsAvailableListener? = null
    @Volatile private var lastFrameMs = 0.0
    @Volatile private var currentGpuPercent = 0

    // ┌──────────────────────────────────────────────────────────┐
    // │  LIVE AUTO-REFRESH LOOP                                  │
    // │  Refreshes RAM, CPU, GPU, and worker status using your   │
    // │  chosen speed from Settings (1s, 2s, or 5s).             │
    // └──────────────────────────────────────────────────────────┘
    private val refreshHandler = Handler(Looper.getMainLooper())
    private val refreshRunnable = object : Runnable {
        override fun run() {
            sampleAppCpuUsage()
            val theme = ThemeConfig.get(currentThemeIndex)
            val display = ThemeConfig.getDisplayConfig(this@MainActivity, storage, theme)
            updateDashboardStats(theme, display)
            if (onSessionsTab) renderSessionCards(theme, display)
            refreshHandler.postDelayed(this, refreshIntervalMs)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val rootLayout = findViewById<LinearLayout>(R.id.rootLayout)
        val basePadding = dp(16)
        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { view, insets ->
            val systemInsets = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(
                systemInsets.left + basePadding,
                systemInsets.top + basePadding,
                systemInsets.right + basePadding,
                systemInsets.bottom + basePadding
            )
            insets
        }

        requestNotificationPermissionIfNeeded()

        storage = SessionStorage(this)
        networkManager = NetworkManager(this)

        currentThemeIndex = storage.getThemeIndex()
        showDashboardIcons = storage.getDashboardIconsEnabled()
        refreshIntervalMs = storage.getRefreshIntervalMs()
        val savedNetIndex = storage.getNetworkModeIndex().coerceIn(0, NetworkMode.entries.lastIndex)
        currentNetworkMode = NetworkMode.entries[savedNetIndex]

        for (i in 0 until maxSessions) {
            workerNames[i] = storage.getWorkerName(i)
            urls[i] = storage.getUrl(i)
            autoStarts[i] = storage.getAutoStart(i)
            if (autoStarts[i] && !WebViewBackgroundService.activeStartTimes.containsKey(i)) {
                startNodeService(i, urls[i])
            }
        }

        networkManager.applyMode(currentNetworkMode) { status ->
            findViewById<TextView>(R.id.networkStatusBadge).text = status
        }

        val homePage = findViewById<View>(R.id.homePage)
        val sessionsPage = findViewById<View>(R.id.sessionsPage)
        sessionsContainer = findViewById(R.id.sessionsContainer)

        findViewById<LinearLayout>(R.id.activeNodesCard).setOnClickListener {
            isSessionsExpanded = !isSessionsExpanded
            val theme = ThemeConfig.get(currentThemeIndex)
            val display = ThemeConfig.getDisplayConfig(this, storage, theme)
            updateDashboardStats(theme, display)
        }

        findViewById<ImageButton>(R.id.settingsBtn).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        findViewById<Button>(R.id.tabHomeBtn).setOnClickListener {
            onSessionsTab = false
            homePage.visibility = View.VISIBLE
            sessionsPage.visibility = View.GONE
            applyTheme()
        }

        findViewById<Button>(R.id.tabSessionsBtn).setOnClickListener {
            onSessionsTab = true
            homePage.visibility = View.GONE
            sessionsPage.visibility = View.VISIBLE
            applyTheme()
        }

        findViewById<Button>(R.id.addUrlBtn).setOnClickListener {
            openUrlDialog(preselectedSlot = 0)
        }

        findViewById<Button>(R.id.startAllBtn).setOnClickListener {
            for (i in 0 until maxSessions) {
                startNodeService(i, urls[i])
            }
            applyTheme()
        }

        findViewById<Button>(R.id.stopAllBtn).setOnClickListener {
            for (i in 0 until maxSessions) {
                if (WebViewBackgroundService.activeStartTimes.containsKey(i)) {
                    stopNodeService(i)
                }
            }
            applyTheme()
        }

        findViewById<Button>(R.id.netAnyBtn).setOnClickListener { switchNetworkMode(NetworkMode.ANY) }
        findViewById<Button>(R.id.netWifiBtn).setOnClickListener { switchNetworkMode(NetworkMode.WIFI_ONLY) }
        findViewById<Button>(R.id.netMobileBtn).setOnClickListener { switchNetworkMode(NetworkMode.MOBILE_ONLY) }

        findViewById<Button>(R.id.speedTestBtn).setOnClickListener { runSpeedTest() }
        findViewById<Button>(R.id.batteryOptBtn).setOnClickListener { requestBatteryUnrestricted() }

        lastCpuTimeMs = Process.getElapsedCpuTime()
        lastWallTimeMs = SystemClock.elapsedRealtime()
        applyTheme()
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  PAUSE & RESUME LIFECYCLE                                │
    // │  Reloads any Display, Font, or Theme changes made in     │
    // │  Settings and applies Keep Screen On if enabled.         │
    // └──────────────────────────────────────────────────────────┘
    override fun onResume() {
        super.onResume()
        currentThemeIndex = storage.getThemeIndex()
        showDashboardIcons = storage.getDashboardIconsEnabled()
        refreshIntervalMs = storage.getRefreshIntervalMs()

        if (storage.getKeepScreenOn()) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        startFrameMetricsTracking()
        applyTheme()
        refreshHandler.removeCallbacks(refreshRunnable)
        refreshHandler.post(refreshRunnable)
    }

    override fun onPause() {
        super.onPause()
        refreshHandler.removeCallbacks(refreshRunnable)
        stopFrameMetricsTracking()
    }

    override fun onDestroy() {
        networkManager.release()
        super.onDestroy()
    }

    private fun switchNetworkMode(mode: NetworkMode) {
        currentNetworkMode = mode
        storage.saveNetworkModeIndex(mode.ordinal)
        networkManager.applyMode(mode) { status ->
            findViewById<TextView>(R.id.networkStatusBadge).text = status
        }
        val theme = ThemeConfig.get(currentThemeIndex)
        val display = ThemeConfig.getDisplayConfig(this, storage, theme)
        updateDashboardStats(theme, display)
    }

    private fun runSpeedTest() {
        if (isSpeedTesting) return
        isSpeedTesting = true
        val resultView = findViewById<TextView>(R.id.speedTestResultText)
        val btn = findViewById<Button>(R.id.speedTestBtn)
        resultView.text = "Testing..."
        btn.isEnabled = false

        networkManager.runSpeedTest { pingMs, mbps, error ->
            isSpeedTesting = false
            btn.isEnabled = true
            resultView.text = if (error != null) {
                "Error: $error"
            } else {
                String.format(Locale.US, "Ping: %d ms  ·  Down: %.2f Mbps", pingMs, mbps)
            }
        }
    }

    @SuppressLint("BatteryLife")
    private fun requestBatteryUnrestricted() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            !pm.isIgnoringBatteryOptimizations(packageName)
        ) {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        } else {
            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            startActivity(intent)
        }
    }

    private fun startFrameMetricsTracking() {
        if (frameMetricsListener != null) return
        val thread = HandlerThread("FrameMetricsThread").apply { start() }
        frameMetricsThread = thread
        val handler = Handler(thread.looper)

        val refreshHz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.refreshRate ?: 60f
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.refreshRate
        }.coerceAtLeast(30f)
        val budgetMs = 1000.0 / refreshHz

        val listener = Window.OnFrameMetricsAvailableListener { _, frameMetrics, _ ->
            val totalNs = frameMetrics.getMetric(FrameMetrics.TOTAL_DURATION)
            val ms = totalNs / 1_000_000.0
            lastFrameMs = ms
            currentGpuPercent = ((ms / budgetMs) * 100.0).toInt().coerceIn(0, 100)
        }
        frameMetricsListener = listener
        window.addOnFrameMetricsAvailableListener(listener, handler)
    }

    private fun stopFrameMetricsTracking() {
        frameMetricsListener?.let { window.removeOnFrameMetricsAvailableListener(it) }
        frameMetricsListener = null
        frameMetricsThread?.quitSafely()
        frameMetricsThread = null
    }

    private fun sampleAppCpuUsage() {
        val nowWall = SystemClock.elapsedRealtime()
        val nowCpu = Process.getElapsedCpuTime()
        val wallDelta = nowWall - lastWallTimeMs
        val cpuDelta = nowCpu - lastCpuTimeMs
        if (wallDelta > 200L) {
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
            currentCpuPercent = ((cpuDelta.toDouble() / (wallDelta * cores)) * 100.0)
                .toInt().coerceIn(0, 100)
            lastWallTimeMs = nowWall
            lastCpuTimeMs = nowCpu
        }
    }

    private fun startNodeService(slot: Int, url: String) {
        if (!WebViewBackgroundService.activeStartTimes.containsKey(slot)) {
            WebViewBackgroundService.activeStartTimes[slot] = System.currentTimeMillis()
        }
        WebViewBackgroundService.nodeStatuses[slot] = NodeLoadStatus.LOADING
        val intent = Intent(this, WebViewBackgroundService::class.java).apply {
            action = WebViewBackgroundService.ACTION_START
            putExtra(WebViewBackgroundService.EXTRA_SLOT, slot)
            putExtra(WebViewBackgroundService.EXTRA_URL, url)
        }
        ContextCompat.startForegroundService(this, intent)
    }

    private fun stopNodeService(slot: Int) {
        WebViewBackgroundService.activeStartTimes.remove(slot)
        WebViewBackgroundService.nodeStatuses.remove(slot)
        val intent = Intent(this, WebViewBackgroundService::class.java).apply {
            action = WebViewBackgroundService.ACTION_STOP
            putExtra(WebViewBackgroundService.EXTRA_SLOT, slot)
        }
        startService(intent)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    1001
                )
            }
        }
    }

    private fun openUrlDialog(preselectedSlot: Int) {
        UrlDialogHelper.show(this, workerNames, urls, preselectedSlot) { slot, customName, url ->
            workerNames[slot] = customName
            urls[slot] = url
            storage.saveWorkerName(slot, customName)
            storage.saveUrl(slot, url)
            if (WebViewBackgroundService.activeStartTimes.containsKey(slot)) {
                startNodeService(slot, url)
            }
            applyTheme()
        }
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  APPLY THEME, FONT & DISPLAY SETTINGS                    │
    // │  Paints the screen with your chosen palette, Font Style, │
    // │  Font Size, Display Density, and tinted Settings icon.   │
    // └──────────────────────────────────────────────────────────┘
    private fun applyTheme() {
        val theme = ThemeConfig.get(currentThemeIndex)
        val display = ThemeConfig.getDisplayConfig(this, storage, theme)

        findViewById<LinearLayout>(R.id.rootLayout).setBackgroundColor(theme.bgColor)

        val tabBar = findViewById<LinearLayout>(R.id.tabBar)
        ThemeConfig.styleCard(tabBar, theme.cardColor, Color.parseColor("#263042"), dpF(14))

        findViewById<TextView>(R.id.appHeader).apply {
            text = ThemeConfig.APP_TITLE
            textSize = 22f * display.fontScale
            setTextColor(theme.accentColor)
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
        }

        findViewById<ImageButton>(R.id.settingsBtn).apply {
            background = ThemeConfig.pillDrawable(theme.cardColor, dpF(10))
            imageTintList = ColorStateList.valueOf(theme.accentColor)
        }

        val tabHome = findViewById<Button>(R.id.tabHomeBtn)
        val tabSess = findViewById<Button>(R.id.tabSessionsBtn)
        tabHome.text = if (showDashboardIcons) "📊 Dashboard" else "Dashboard"
        tabSess.text = if (showDashboardIcons) "🔌 Sessions" else "Sessions"
        tabHome.textSize = 13f * display.fontScale
        tabSess.textSize = 13f * display.fontScale

        val activeTab = if (onSessionsTab) tabSess else tabHome
        val idleTab = if (onSessionsTab) tabHome else tabSess

        activeTab.background = ThemeConfig.pillDrawable(theme.accentColor, dpF(10))
        activeTab.setTextColor(theme.textOnAccent)
        activeTab.typeface = Typeface.create(display.typeface, Typeface.BOLD)

        idleTab.background = ThemeConfig.pillDrawable(Color.TRANSPARENT, dpF(10))
        idleTab.setTextColor(Color.parseColor("#94A3B8"))
        idleTab.typeface = display.typeface

        updateDashboardStats(theme, display)

        findViewById<Button>(R.id.addUrlBtn).apply {
            text = if (showDashboardIcons) "➕ Configure Worker" else "+ Configure Worker"
            textSize = 14f * display.fontScale
            background = ThemeConfig.pillDrawable(theme.accentColor, dpF(12))
            setTextColor(theme.textOnAccent)
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
        }

        findViewById<Button>(R.id.startAllBtn).apply {
            text = if (showDashboardIcons) "▶ Start All" else "Start All"
            textSize = 12f * display.fontScale
            background = ThemeConfig.pillDrawable(theme.activeColor, dpF(10))
            setTextColor(theme.textOnAccent)
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
        }

        findViewById<Button>(R.id.stopAllBtn).apply {
            text = if (showDashboardIcons) "⏹ Stop All" else "Stop All"
            textSize = 12f * display.fontScale
            background = ThemeConfig.pillDrawable(theme.stopColor, dpF(10))
            setTextColor(Color.WHITE)
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
        }

        renderSessionCards(theme, display)
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  UPDATE DASHBOARD CARDS                                  │
    // │  Refreshes all Dashboard cards with live stats, custom   │
    // │  spacing, optional CPU/GPU row, and true Wi-Fi / Mobile  │
    // │  vector icons.                                           │
    // └──────────────────────────────────────────────────────────┘
    private fun updateDashboardStats(theme: AppTheme, display: DisplayConfig) {
        val activeMap = WebViewBackgroundService.activeStartTimes
        val runningCount = activeMap.size
        val padH = dp((14 * display.densityScale).toInt())
        val padV = dp((14 * display.densityScale).toInt())

        // 1. Active Workers Card
        val activeCard = findViewById<LinearLayout>(R.id.activeNodesCard)
        activeCard.setPadding(padH, padV, padH, padV)
        ThemeConfig.styleCard(activeCard, theme.cardColor, theme.accentColor, dpF(display.cornerRadiusDp))
        findViewById<TextView>(R.id.activeNodesTitle).apply {
            text = if (showDashboardIcons) "⚡ ACTIVE WORKERS" else "ACTIVE WORKERS"
            textSize = 11f * display.fontScale
            setTextColor(Color.parseColor("#94A3B8"))
            typeface = display.typeface
        }
        findViewById<TextView>(R.id.activeNodesExpandHint).apply {
            text = if (isSessionsExpanded) "▴ Hide" else "▾ Details"
            textSize = 11f * display.fontScale
            setTextColor(theme.accentColor)
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
        }
        findViewById<TextView>(R.id.activeNodesCount).apply {
            text = "$runningCount / $maxSessions Workers Active"
            textSize = 18f * display.fontScale
            setTextColor(theme.accentColor)
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
        }

        val detailsContainer = findViewById<LinearLayout>(R.id.activeNodesDetails)
        detailsContainer.visibility = if (isSessionsExpanded) View.VISIBLE else View.GONE
        if (isSessionsExpanded) {
            renderExpandedSessionDetails(detailsContainer, theme, display)
        }

        // 2. RAM Usage Card
        val ram = getDeviceRamStats()
        findViewById<LinearLayout>(R.id.ramCard).setPadding(padH, padV, padH, padV)
        styleStatCard(
            R.id.ramCard, R.id.ramText, R.id.ramValueText, R.id.ramBar,
            ram.percent, theme.cardColor, theme.accentColor, display,
            if (showDashboardIcons) "🧠 RAM USAGE" else "RAM USAGE"
        )
        findViewById<TextView>(R.id.ramDetailText).apply {
            text = String.format(
                Locale.US,
                "%.1f GB / %.1f GB used  ·  %.1f GB free",
                ram.usedGb,
                ram.totalGb,
                ram.freeGb
            )
            textSize = 11f * display.fontScale
            setTextColor(Color.parseColor("#94A3B8"))
            typeface = display.typeface
        }

        // 3. Optional 2-Column Row: App CPU + App GPU/Render
        val cpuGpuRow = findViewById<LinearLayout>(R.id.cpuGpuRow)
        if (storage.getShowCpuGpuRow()) {
            cpuGpuRow.visibility = View.VISIBLE
            val compactPad = dp((12 * display.densityScale).toInt())
            findViewById<LinearLayout>(R.id.cpuCard).setPadding(compactPad, compactPad, compactPad, compactPad)
            findViewById<LinearLayout>(R.id.gpuCard).setPadding(compactPad, compactPad, compactPad, compactPad)

            styleStatCard(
                R.id.cpuCard, R.id.cpuText, R.id.cpuValueText, R.id.cpuBar,
                currentCpuPercent, theme.cardColor, theme.activeColor, display,
                if (showDashboardIcons) "⚙️ CPU" else "CPU"
            )
            findViewById<TextView>(R.id.cpuDetailText).apply {
                text = "App Process"
                textSize = 10f * display.fontScale
                setTextColor(Color.parseColor("#94A3B8"))
                typeface = display.typeface
            }

            styleStatCard(
                R.id.gpuCard, R.id.gpuText, R.id.gpuValueText, R.id.gpuBar,
                currentGpuPercent, theme.cardColor, theme.stopColor, display,
                if (showDashboardIcons) "🎨 GPU" else "GPU"
            )
            findViewById<TextView>(R.id.gpuDetailText).apply {
                text = String.format(Locale.US, "%.1f ms / frame", lastFrameMs)
                textSize = 10f * display.fontScale
                setTextColor(Color.parseColor("#94A3B8"))
                typeface = display.typeface
            }
        } else {
            cpuGpuRow.visibility = View.GONE
        }

        // 4. Network & Speed Test Card (with true Wi-Fi & Mobile Data vector icons)
        val netCard = findViewById<LinearLayout>(R.id.networkCard)
        netCard.setPadding(padH, padV, padH, padV)
        ThemeConfig.styleCard(netCard, theme.cardColor, Color.parseColor("#263042"), dpF(display.cornerRadiusDp))
        findViewById<TextView>(R.id.networkTitle).apply {
            text = if (showDashboardIcons) "🌐 NETWORK & SPEED" else "NETWORK & SPEED"
            textSize = 12f * display.fontScale
            setTextColor(theme.accentColor)
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
        }
        findViewById<TextView>(R.id.networkStatusBadge).apply {
            text = if (currentNetworkMode == NetworkMode.ANY) {
                networkManager.getDefaultTransportLabel()
            } else {
                networkManager.currentStatusText
            }
            textSize = 11f * display.fontScale
            setTextColor(theme.activeColor)
            typeface = display.typeface
        }

        styleModeButton(
            btnId = R.id.netAnyBtn,
            selected = currentNetworkMode == NetworkMode.ANY,
            theme = theme,
            display = display,
            label = if (showDashboardIcons) "🌐 Any" else "Any",
            iconResId = null
        )
        styleModeButton(
            btnId = R.id.netWifiBtn,
            selected = currentNetworkMode == NetworkMode.WIFI_ONLY,
            theme = theme,
            display = display,
            label = "Wi-Fi",
            iconResId = if (showDashboardIcons) R.drawable.ic_wifi else null
        )
        styleModeButton(
            btnId = R.id.netMobileBtn,
            selected = currentNetworkMode == NetworkMode.MOBILE_ONLY,
            theme = theme,
            display = display,
            label = "Mobile",
            iconResId = if (showDashboardIcons) R.drawable.ic_mobile_data else null
        )

        findViewById<TextView>(R.id.speedTestResultText).apply {
            textSize = 12f * display.fontScale
            setTextColor(Color.parseColor("#CBD5E1"))
            typeface = display.typeface
        }
        findViewById<Button>(R.id.speedTestBtn).apply {
            text = if (showDashboardIcons) "⚡ Speed Test" else "Speed Test"
            textSize = 11f * display.fontScale
            background = ThemeConfig.pillDrawable(theme.accentColor, dpF(8))
            setTextColor(theme.textOnAccent)
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
        }

        // 5. Battery & Doze Optimization Card
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        val isUnrestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pm.isIgnoringBatteryOptimizations(packageName)
        } else true

        val batCard = findViewById<LinearLayout>(R.id.batteryCard)
        batCard.setPadding(padH, padV, padH, padV)
        ThemeConfig.styleCard(
            batCard,
            theme.cardColor,
            if (isUnrestricted) theme.activeColor else Color.parseColor("#263042"),
            dpF(display.cornerRadiusDp)
        )
        findViewById<TextView>(R.id.batteryTitle).apply {
            text = if (showDashboardIcons) "🔋 BATTERY" else "BATTERY"
            textSize = 12f * display.fontScale
            setTextColor(if (isUnrestricted) theme.activeColor else theme.accentColor)
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
        }
        findViewById<TextView>(R.id.batteryStatusText).apply {
            text = if (isUnrestricted) "Unrestricted (Doze Exempt)" else "Optimized (May Throttle)"
            textSize = 11f * display.fontScale
            setTextColor(Color.parseColor("#94A3B8"))
            typeface = display.typeface
        }
        findViewById<Button>(R.id.batteryOptBtn).apply {
            text = if (isUnrestricted) "Settings" else "Unrestrict"
            textSize = 12f * display.fontScale
            background = ThemeConfig.pillDrawable(
                if (isUnrestricted) Color.parseColor("#334155") else theme.accentColor,
                dpF(8)
            )
            setTextColor(if (isUnrestricted) Color.WHITE else theme.textOnAccent)
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
        }
    }

    private fun styleModeButton(
        btnId: Int,
        selected: Boolean,
        theme: AppTheme,
        display: DisplayConfig,
        label: String,
        iconResId: Int?
    ) {
        findViewById<Button>(btnId).apply {
            text = label
            textSize = 12f * display.fontScale
            val textColor = if (selected) theme.textOnAccent else Color.parseColor("#94A3B8")
            background = ThemeConfig.pillDrawable(
                if (selected) theme.accentColor else Color.parseColor("#1E293B"),
                dpF(8)
            )
            setTextColor(textColor)
            typeface = if (selected) Typeface.create(display.typeface, Typeface.BOLD) else display.typeface

            if (iconResId != null) {
                val drawable = ContextCompat.getDrawable(this@MainActivity, iconResId)?.mutate()
                drawable?.setTint(textColor)
                setCompoundDrawablesRelativeWithIntrinsicBounds(drawable, null, null, null)
                compoundDrawablePadding = dp(4)
            } else {
                setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, null, null)
            }
        }
    }

    private fun renderExpandedSessionDetails(
        container: LinearLayout,
        theme: AppTheme,
        display: DisplayConfig
    ) {
        container.removeAllViews()
        val privacyMode = storage.getPrivacyMode()

        container.addView(View(this).apply {
            setBackgroundColor(Color.parseColor("#1E293B"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1)
            ).apply { setMargins(0, 0, 0, dp(10)) }
        })

        val appRamMb = getAppProcessMemoryMb()
        container.addView(TextView(this).apply {
            text = "App Process RAM: $appRamMb MB"
            textSize = 12f * display.fontScale
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#CBD5E1"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(10)) }
        })

        for (i in 0 until maxSessions) {
            val startTime = WebViewBackgroundService.activeStartTimes[i]
            val status = WebViewBackgroundService.nodeStatuses[i] ?: NodeLoadStatus.STOPPED
            val currentUrl = ThemeConfig.formatVisibleUrl(urls[i], privacyMode)

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(8), dp(10), dp(8))
                background = ThemeConfig.pillDrawable(Color.parseColor("#0F172A"), dpF(8))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, dp(6)) }
            }

            val leftCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    .apply { setMargins(0, 0, dp(8), 0) }
            }

            val (dot, color) = when (status) {
                NodeLoadStatus.ONLINE -> "●" to theme.activeColor
                NodeLoadStatus.LOADING -> "⏳" to theme.accentColor
                NodeLoadStatus.ERROR -> "⚠" to theme.stopColor
                NodeLoadStatus.STOPPED -> "○" to Color.parseColor("#94A3B8")
            }

            val nodeTitle = TextView(this).apply {
                text = "$dot ${workerNames[i]}"
                textSize = 12f * display.fontScale
                typeface = Typeface.create(display.typeface, Typeface.BOLD)
                setTextColor(color)
            }

            val nodeUrl = TextView(this).apply {
                text = currentUrl
                textSize = 11f * display.fontScale
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                typeface = display.typeface
                setTextColor(Color.parseColor("#CBD5E1"))
            }

            leftCol.addView(nodeTitle)
            leftCol.addView(nodeUrl)

            val uptimeText = TextView(this).apply {
                text = when (status) {
                    NodeLoadStatus.STOPPED -> "Stopped"
                    NodeLoadStatus.ERROR -> "Error · ${formatUptime(startTime ?: 0L)}"
                    NodeLoadStatus.LOADING -> "Loading · ${formatUptime(startTime ?: 0L)}"
                    NodeLoadStatus.ONLINE -> formatUptime(startTime ?: 0L)
                }
                textSize = 11f * display.fontScale
                typeface = display.typeface
                setTextColor(color)
            }

            row.addView(leftCol)
            row.addView(uptimeText)
            container.addView(row)
        }
    }

    private fun formatUptime(startMs: Long): String {
        if (startMs <= 0L) return "00m 00s"
        val elapsedSec = ((System.currentTimeMillis() - startMs) / 1000L).coerceAtLeast(0L)
        val hours = elapsedSec / 3600
        val mins = (elapsedSec % 3600) / 60
        val secs = elapsedSec % 60
        return if (hours > 0) {
            String.format(Locale.US, "%dh %02dm %02ds", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02dm %02ds", mins, secs)
        }
    }

    private fun getDeviceRamStats(): RamStats {
        val activityManager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val gb = 1024.0 * 1024.0 * 1024.0
        val totalGb = memInfo.totalMem / gb
        val freeGb = memInfo.availMem / gb
        val usedGb = (memInfo.totalMem - memInfo.availMem) / gb
        val percent = if (memInfo.totalMem > 0L) {
            ((usedGb / totalGb) * 100).toInt().coerceIn(0, 100)
        } else 0

        return RamStats(usedGb, totalGb, freeGb, percent)
    }

    private fun getAppProcessMemoryMb(): Int {
        val activityManager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val memInfos = activityManager.getProcessMemoryInfo(intArrayOf(Process.myPid()))
        val totalPssKb = memInfos.firstOrNull()?.totalPss ?: 0
        return totalPssKb / 1024
    }

    private fun styleStatCard(
        cardId: Int,
        labelId: Int,
        valueId: Int,
        barId: Int,
        percent: Int,
        fillColor: Int,
        accentColor: Int,
        display: DisplayConfig,
        labelText: String
    ) {
        ThemeConfig.styleCard(findViewById(cardId), fillColor, accentColor, dpF(display.cornerRadiusDp))
        findViewById<TextView>(labelId).apply {
            text = labelText
            textSize = 12f * display.fontScale
            setTextColor(accentColor)
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
        }
        findViewById<TextView>(valueId).apply {
            text = "$percent%"
            textSize = 12f * display.fontScale
            setTextColor(Color.parseColor("#E2E8F0"))
            typeface = display.typeface
        }
        findViewById<ProgressBar>(barId).apply {
            progress = percent
            progressTintList = ColorStateList.valueOf(accentColor)
        }
    }

    private fun renderSessionCards(theme: AppTheme, display: DisplayConfig) {
        val privacyMode = storage.getPrivacyMode()
        sessionsContainer.removeAllViews()

        for (i in 0 until maxSessions) {
            val status = WebViewBackgroundService.nodeStatuses[i] ?: NodeLoadStatus.STOPPED
            val card = SessionCardBuilder.createCard(
                context = this,
                workerName = workerNames[i],
                url = urls[i],
                status = status,
                isAutoStart = autoStarts[i],
                theme = theme,
                display = display,
                privacyMode = privacyMode,
                onEditUrl = { openUrlDialog(preselectedSlot = i) },
                onPreview = {
                    val intent = Intent(this, PreviewActivity::class.java).apply {
                        putExtra(PreviewActivity.EXTRA_WORKER_NAME, workerNames[i])
                        putExtra(PreviewActivity.EXTRA_URL, urls[i])
                    }
                    startActivity(intent)
                },
                onStart = {
                    startNodeService(i, urls[i])
                    applyTheme()
                },
                onStop = {
                    stopNodeService(i)
                    applyTheme()
                },
                onToggleAuto = { checked ->
                    autoStarts[i] = checked
                    storage.saveAutoStart(i, checked)
                    renderSessionCards(theme, display)
                }
            )
            sessionsContainer.addView(card)
        }
    }
}
