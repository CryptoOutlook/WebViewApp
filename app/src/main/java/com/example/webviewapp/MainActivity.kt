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
import android.widget.Button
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
// │  MAIN SCREEN CONTROLLER                                  │
// │  Connects the Dashboard stats, Theme Switcher, Network   │
// │  controls, Battery exemption, and the 5 Session cards.   │
// └──────────────────────────────────────────────────────────┘
class MainActivity : AppCompatActivity() {

    private data class RamStats(
        val usedGb: Double,
        val totalGb: Double,
        val freeGb: Double,
        val percent: Int
    )

    private val maxSessions = 5
    private val urls = MutableList(maxSessions) { "https://example.com" }
    private val autoStarts = MutableList(maxSessions) { false }

    private var currentThemeIndex = 0
    private var currentNetworkMode = NetworkMode.ANY
    private var onSessionsTab = false
    private var isSessionsExpanded = false
    private var isSpeedTesting = false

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
    // │  Updates RAM, CPU, GPU, and node timers every 2 seconds  │
    // │  while the app is open on your screen.                   │
    // └──────────────────────────────────────────────────────────┘
    private val refreshHandler = Handler(Looper.getMainLooper())
    private val refreshRunnable = object : Runnable {
        override fun run() {
            sampleAppCpuUsage()
            updateDashboardStats(ThemeConfig.get(currentThemeIndex))
            refreshHandler.postDelayed(this, 2000L)
        }
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  APP STARTUP                                             │
    // │  Loads saved URLs, theme, and network choice, starts any │
    // │  Auto-Start nodes, and wires up all buttons.             │
    // └──────────────────────────────────────────────────────────┘
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Keeps content safely below the phone's status bar and camera cutout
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
        val savedNetIndex = storage.getNetworkModeIndex().coerceIn(0, NetworkMode.entries.lastIndex)
        currentNetworkMode = NetworkMode.entries[savedNetIndex]

        for (i in 0 until maxSessions) {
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

        // Tap the Active Sessions card to expand or hide per-node details
        findViewById<LinearLayout>(R.id.activeNodesCard).setOnClickListener {
            isSessionsExpanded = !isSessionsExpanded
            updateDashboardStats(ThemeConfig.get(currentThemeIndex))
        }

        // Cycle through the 4 UI themes (Neon, Slate, Server, Icons)
        findViewById<Button>(R.id.themeBtn).setOnClickListener {
            currentThemeIndex = ThemeConfig.nextIndex(currentThemeIndex)
            storage.saveThemeIndex(currentThemeIndex)
            applyTheme()
        }

        // Switch between Dashboard and Sessions tabs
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

        // Network Mode buttons (Any / Wi-Fi / Mobile)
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
    // │  Starts live screen timers when you open the app and     │
    // │  pauses them when you leave so battery isn't wasted.     │
    // └──────────────────────────────────────────────────────────┘
    override fun onResume() {
        super.onResume()
        startFrameMetricsTracking()
        applyTheme()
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

    // ┌──────────────────────────────────────────────────────────┐
    // │  SWITCH NETWORK MODE (Any / Wi-Fi / Mobile Data)         │
    // │  Saves your choice and tells the app which internet      │
    // │  connection to use—even forcing Mobile Data over Wi-Fi.  │
    // └──────────────────────────────────────────────────────────┘
    private fun switchNetworkMode(mode: NetworkMode) {
        currentNetworkMode = mode
        storage.saveNetworkModeIndex(mode.ordinal)
        networkManager.applyMode(mode) { status ->
            findViewById<TextView>(R.id.networkStatusBadge).text = status
        }
        updateDashboardStats(ThemeConfig.get(currentThemeIndex))
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  RUN INTERNET SPEED TEST                                 │
    // │  Tests ping and download speed on the active connection. │
    // └──────────────────────────────────────────────────────────┘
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

    // ┌──────────────────────────────────────────────────────────┐
    // │  BATTERY EXEMPTION PROMPT                                │
    // │  Asks Android to let this app stay awake in the          │
    // │  background without Doze mode slowing it down.           │
    // └──────────────────────────────────────────────────────────┘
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

    // ┌──────────────────────────────────────────────────────────┐
    // │  GPU / RENDER SPEED MONITOR                              │
    // │  Measures how long it takes the phone to draw each frame │
    // │  of this app's screen compared to the display budget.    │
    // └──────────────────────────────────────────────────────────┘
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

    // ┌──────────────────────────────────────────────────────────┐
    // │  APP CPU MONITOR                                         │
    // │  Calculates what percentage of the phone's processor     │
    // │  this app is currently using.                            │
    // └──────────────────────────────────────────────────────────┘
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

    // ┌──────────────────────────────────────────────────────────┐
    // │  START & STOP BACKGROUND NODES                           │
    // │  Sends commands to WebViewBackgroundService to launch or │
    // │  close an individual node (0 to 4).                      │
    // └──────────────────────────────────────────────────────────┘
    private fun startNodeService(slot: Int, url: String) {
        if (!WebViewBackgroundService.activeStartTimes.containsKey(slot)) {
            WebViewBackgroundService.activeStartTimes[slot] = System.currentTimeMillis()
        }
        val intent = Intent(this, WebViewBackgroundService::class.java).apply {
            action = WebViewBackgroundService.ACTION_START
            putExtra(WebViewBackgroundService.EXTRA_SLOT, slot)
            putExtra(WebViewBackgroundService.EXTRA_URL, url)
        }
        ContextCompat.startForegroundService(this, intent)
    }

    private fun stopNodeService(slot: Int) {
        WebViewBackgroundService.activeStartTimes.remove(slot)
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
        UrlDialogHelper.show(this, urls, preselectedSlot) { slot, url ->
            urls[slot] = url
            storage.saveUrl(slot, url)
            if (WebViewBackgroundService.activeStartTimes.containsKey(slot)) {
                startNodeService(slot, url)
            }
            renderSessionCards()
        }
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  APPLY ACTIVE THEME                                      │
    // │  Paints the screen background, header, tabs, Dashboard   │
    // │  cards, and Session cards using the selected theme.      │
    // └──────────────────────────────────────────────────────────┘
    private fun applyTheme() {
        val theme = ThemeConfig.get(currentThemeIndex)

        findViewById<LinearLayout>(R.id.rootLayout).setBackgroundColor(theme.bgColor)

        val tabBar = findViewById<LinearLayout>(R.id.tabBar)
        ThemeConfig.styleCard(tabBar, theme.cardColor, Color.parseColor("#263042"), dpF(14))

        findViewById<TextView>(R.id.appHeader).apply {
            text = theme.headerTitle
            setTextColor(theme.accentColor)
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
        }

        findViewById<Button>(R.id.themeBtn).apply {
            text = theme.buttonLabel
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = ThemeConfig.pillDrawable(theme.cardColor, dpF(10))
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
        }

        val tabHome = findViewById<Button>(R.id.tabHomeBtn)
        val tabSess = findViewById<Button>(R.id.tabSessionsBtn)
        tabHome.text = if (theme.useDashboardIcons) "📊 Dashboard" else "Dashboard"
        tabSess.text = if (theme.useDashboardIcons) "🔌 Sessions" else "Sessions"

        val activeTab = if (onSessionsTab) tabSess else tabHome
        val idleTab = if (onSessionsTab) tabHome else tabSess

        activeTab.background = ThemeConfig.pillDrawable(theme.accentColor, dpF(10))
        activeTab.setTextColor(theme.textOnAccent)
        activeTab.typeface = Typeface.create(theme.typeface, Typeface.BOLD)

        idleTab.background = ThemeConfig.pillDrawable(Color.TRANSPARENT, dpF(10))
        idleTab.setTextColor(Color.parseColor("#94A3B8"))
        idleTab.typeface = theme.typeface

        updateDashboardStats(theme)

        findViewById<Button>(R.id.addUrlBtn).apply {
            text = if (theme.useDashboardIcons) "➕ Configure Node URL" else "+ Configure Node URL"
            background = ThemeConfig.pillDrawable(theme.accentColor, dpF(12))
            setTextColor(theme.textOnAccent)
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
        }

        renderSessionCards()
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  UPDATE DASHBOARD CARDS                                  │
    // │  Refreshes all 5 Dashboard sections with live numbers    │
    // │  for Sessions, RAM, CPU, GPU, Network, and Battery.      │
    // └──────────────────────────────────────────────────────────┘
    private fun updateDashboardStats(theme: AppTheme) {
        val activeMap = WebViewBackgroundService.activeStartTimes
        val runningCount = activeMap.size

        // 1. Active Sessions Card
        ThemeConfig.styleCard(
            findViewById(R.id.activeNodesCard),
            theme.cardColor,
            theme.accentColor,
            dpF(theme.cornerRadiusDp)
        )
        findViewById<TextView>(R.id.activeNodesTitle).apply {
            text = if (theme.useDashboardIcons) "⚡ ACTIVE SESSIONS" else "ACTIVE SESSIONS"
            setTextColor(Color.parseColor("#94A3B8"))
            typeface = theme.typeface
        }
        findViewById<TextView>(R.id.activeNodesExpandHint).apply {
            text = if (isSessionsExpanded) "▴ Hide" else "▾ Details"
            setTextColor(theme.accentColor)
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
        }
        findViewById<TextView>(R.id.activeNodesCount).apply {
            text = "$runningCount / $maxSessions Nodes Running"
            setTextColor(theme.accentColor)
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
        }

        val detailsContainer = findViewById<LinearLayout>(R.id.activeNodesDetails)
        detailsContainer.visibility = if (isSessionsExpanded) View.VISIBLE else View.GONE
        if (isSessionsExpanded) {
            renderExpandedSessionDetails(detailsContainer, theme)
        }

        // 2. RAM Usage Card
        val ram = getDeviceRamStats()
        styleStatCard(
            R.id.ramCard, R.id.ramText, R.id.ramValueText, R.id.ramBar,
            ram.percent, theme.cardColor, theme.accentColor, theme,
            if (theme.useDashboardIcons) "🧠 RAM USAGE" else "RAM USAGE"
        )
        findViewById<TextView>(R.id.ramDetailText).apply {
            text = String.format(
                Locale.US,
                "%.1f GB / %.1f GB used  ·  %.1f GB free",
                ram.usedGb,
                ram.totalGb,
                ram.freeGb
            )
            setTextColor(Color.parseColor("#94A3B8"))
            typeface = theme.typeface
        }

        // 3. Compact 2-Column Row: App CPU + App GPU/Render
        styleStatCard(
            R.id.cpuCard, R.id.cpuText, R.id.cpuValueText, R.id.cpuBar,
            currentCpuPercent, theme.cardColor, theme.activeColor, theme,
            if (theme.useDashboardIcons) "⚙️ CPU" else "CPU"
        )
        findViewById<TextView>(R.id.cpuDetailText).apply {
            text = "App Process"
            setTextColor(Color.parseColor("#94A3B8"))
            typeface = theme.typeface
        }

        styleStatCard(
            R.id.gpuCard, R.id.gpuText, R.id.gpuValueText, R.id.gpuBar,
            currentGpuPercent, theme.cardColor, theme.stopColor, theme,
            if (theme.useDashboardIcons) "🎨 GPU" else "GPU"
        )
        findViewById<TextView>(R.id.gpuDetailText).apply {
            text = String.format(Locale.US, "%.1f ms / frame", lastFrameMs)
            setTextColor(Color.parseColor("#94A3B8"))
            typeface = theme.typeface
        }

        // 4. Network & Speed Test Card
        ThemeConfig.styleCard(
            findViewById(R.id.networkCard),
            theme.cardColor,
            Color.parseColor("#263042"),
            dpF(theme.cornerRadiusDp)
        )
        findViewById<TextView>(R.id.networkTitle).apply {
            text = if (theme.useDashboardIcons) "🌐 NETWORK & SPEED" else "NETWORK & SPEED"
            setTextColor(theme.accentColor)
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
        }
        findViewById<TextView>(R.id.networkStatusBadge).apply {
            text = if (currentNetworkMode == NetworkMode.ANY) {
                networkManager.getDefaultTransportLabel()
            } else {
                networkManager.currentStatusText
            }
            setTextColor(theme.activeColor)
            typeface = theme.typeface
        }

        styleModeButton(R.id.netAnyBtn, currentNetworkMode == NetworkMode.ANY, theme,
            if (theme.useDashboardIcons) "🌐 Any" else "Any")
        styleModeButton(R.id.netWifiBtn, currentNetworkMode == NetworkMode.WIFI_ONLY, theme,
            if (theme.useDashboardIcons) "📶 Wi-Fi" else "Wi-Fi")
        styleModeButton(R.id.netMobileBtn, currentNetworkMode == NetworkMode.MOBILE_ONLY, theme,
            if (theme.useDashboardIcons) "📱 Mobile" else "Mobile")

        findViewById<TextView>(R.id.speedTestResultText).apply {
            setTextColor(Color.parseColor("#CBD5E1"))
            typeface = theme.typeface
        }
        findViewById<Button>(R.id.speedTestBtn).apply {
            text = if (theme.useDashboardIcons) "⚡ Speed Test" else "Speed Test"
            background = ThemeConfig.pillDrawable(theme.accentColor, dpF(8))
            setTextColor(theme.textOnAccent)
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
        }

        // 5. Battery & Doze Optimization Card
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        val isUnrestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pm.isIgnoringBatteryOptimizations(packageName)
        } else true

        ThemeConfig.styleCard(
            findViewById(R.id.batteryCard),
            theme.cardColor,
            if (isUnrestricted) theme.activeColor else Color.parseColor("#263042"),
            dpF(theme.cornerRadiusDp)
        )
        findViewById<TextView>(R.id.batteryTitle).apply {
            text = if (theme.useDashboardIcons) "🔋 BATTERY" else "BATTERY"
            setTextColor(if (isUnrestricted) theme.activeColor else theme.accentColor)
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
        }
        findViewById<TextView>(R.id.batteryStatusText).apply {
            text = if (isUnrestricted) "Unrestricted (Doze Exempt)" else "Optimized (May Throttle)"
            setTextColor(Color.parseColor("#94A3B8"))
            typeface = theme.typeface
        }
        findViewById<Button>(R.id.batteryOptBtn).apply {
            text = if (isUnrestricted) "Settings" else "Unrestrict"
            background = ThemeConfig.pillDrawable(
                if (isUnrestricted) Color.parseColor("#334155") else theme.accentColor,
                dpF(8)
            )
            setTextColor(if (isUnrestricted) Color.WHITE else theme.textOnAccent)
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
        }
    }

    private fun styleModeButton(btnId: Int, selected: Boolean, theme: AppTheme, label: String) {
        findViewById<Button>(btnId).apply {
            text = label
            background = ThemeConfig.pillDrawable(
                if (selected) theme.accentColor else Color.parseColor("#1E293B"),
                dpF(8)
            )
            setTextColor(if (selected) theme.textOnAccent else Color.parseColor("#94A3B8"))
            typeface = if (selected) Typeface.create(theme.typeface, Typeface.BOLD) else theme.typeface
        }
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  EXPANDED SESSION DETAILS                                │
    // │  Draws the App Process RAM total and a row for each of   │
    // │  the 5 nodes showing its status, URL, and uptime.        │
    // └──────────────────────────────────────────────────────────┘
    private fun renderExpandedSessionDetails(container: LinearLayout, theme: AppTheme) {
        container.removeAllViews()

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
            textSize = 12f
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#CBD5E1"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(10)) }
        })

        for (i in 0 until maxSessions) {
            val startTime = WebViewBackgroundService.activeStartTimes[i]
            val isRunning = startTime != null
            val currentUrl = urls[i]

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

            val nodeTitle = TextView(this).apply {
                val dot = if (isRunning) "●" else "○"
                text = "$dot Node #${i + 1}"
                textSize = 12f
                typeface = Typeface.create(theme.typeface, Typeface.BOLD)
                setTextColor(if (isRunning) theme.activeColor else Color.parseColor("#94A3B8"))
            }

            val nodeUrl = TextView(this).apply {
                text = currentUrl
                textSize = 11f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                typeface = theme.typeface
                setTextColor(Color.parseColor("#CBD5E1"))
            }

            leftCol.addView(nodeTitle)
            leftCol.addView(nodeUrl)

            val uptimeText = TextView(this).apply {
                text = if (isRunning) formatUptime(startTime ?: 0L) else "Stopped"
                textSize = 11f
                typeface = theme.typeface
                setTextColor(if (isRunning) theme.accentColor else theme.stopColor)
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
        theme: AppTheme,
        labelText: String
    ) {
        ThemeConfig.styleCard(findViewById(cardId), fillColor, accentColor, dpF(theme.cornerRadiusDp))
        findViewById<TextView>(labelId).apply {
            text = labelText
            setTextColor(accentColor)
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
        }
        findViewById<TextView>(valueId).apply {
            text = "$percent%"
            setTextColor(Color.parseColor("#E2E8F0"))
            typeface = theme.typeface
        }
        findViewById<ProgressBar>(barId).apply {
            progress = percent
            progressTintList = ColorStateList.valueOf(accentColor)
        }
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  BUILD THE 5 SESSION CARDS                               │
    // │  Draws all 5 node cards in the Sessions tab and connects │
    // │  their Start, Stop, URL Edit, and Auto-Start actions.    │
    // └──────────────────────────────────────────────────────────┘
    private fun renderSessionCards() {
        val theme = ThemeConfig.get(currentThemeIndex)
        sessionsContainer.removeAllViews()

        for (i in 0 until maxSessions) {
            val isRunning = WebViewBackgroundService.activeStartTimes.containsKey(i)
            val card = SessionCardBuilder.createCard(
                context = this,
                slotIndex = i,
                url = urls[i],
                isRunning = isRunning,
                isAutoStart = autoStarts[i],
                theme = theme,
                onEditUrl = { openUrlDialog(preselectedSlot = i) },
                onStart = {
                    startNodeService(i, urls[i])
                    updateDashboardStats(theme)
                    renderSessionCards()
                },
                onStop = {
                    stopNodeService(i)
                    updateDashboardStats(theme)
                    renderSessionCards()
                },
                onToggleAuto = { checked ->
                    autoStarts[i] = checked
                    storage.saveAutoStart(i, checked)
                    renderSessionCards()
                }
            )
            sessionsContainer.addView(card)
        }
    }
}

