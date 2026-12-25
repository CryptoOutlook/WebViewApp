package com.example.webviewapp

import android.Manifest
import android.app.ActivityManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.text.TextUtils
import android.view.Gravity
import android.view.View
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
    private var onSessionsTab = false
    private var isSessionsExpanded = false

    private lateinit var storage: SessionStorage
    private lateinit var sessionsContainer: LinearLayout

    // Refreshes live RAM and per-node uptimes every 2 seconds while visible
    private val refreshHandler = Handler(Looper.getMainLooper())
    private val refreshRunnable = object : Runnable {
        override fun run() {
            updateDashboardStats(ThemeConfig.get(currentThemeIndex))
            refreshHandler.postDelayed(this, 2000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Push content below the status bar, notification area, and camera cutout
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

        // Request notification permission on Android 13+ for the foreground service
        requestNotificationPermissionIfNeeded()

        // Load saved preferences and auto-start enabled nodes
        storage = SessionStorage(this)
        currentThemeIndex = storage.getThemeIndex()
        for (i in 0 until maxSessions) {
            urls[i] = storage.getUrl(i)
            autoStarts[i] = storage.getAutoStart(i)
            if (autoStarts[i] && !WebViewBackgroundService.activeStartTimes.containsKey(i)) {
                startNodeService(i, urls[i])
            }
        }

        val homePage = findViewById<View>(R.id.homePage)
        val sessionsPage = findViewById<View>(R.id.sessionsPage)
        sessionsContainer = findViewById(R.id.sessionsContainer)

        // Toggle expanded details on Active Sessions card
        findViewById<LinearLayout>(R.id.activeNodesCard).setOnClickListener {
            isSessionsExpanded = !isSessionsExpanded
            updateDashboardStats(ThemeConfig.get(currentThemeIndex))
        }

        // Cycle through the 3 themes
        findViewById<Button>(R.id.themeBtn).setOnClickListener {
            currentThemeIndex = ThemeConfig.nextIndex(currentThemeIndex)
            storage.saveThemeIndex(currentThemeIndex)
            applyTheme()
        }

        // Switch to Dashboard tab
        findViewById<Button>(R.id.tabHomeBtn).setOnClickListener {
            onSessionsTab = false
            homePage.visibility = View.VISIBLE
            sessionsPage.visibility = View.GONE
            applyTheme()
        }

        // Switch to Sessions tab
        findViewById<Button>(R.id.tabSessionsBtn).setOnClickListener {
            onSessionsTab = true
            homePage.visibility = View.GONE
            sessionsPage.visibility = View.VISIBLE
            applyTheme()
        }

        // Open dialog to edit a slot URL
        findViewById<Button>(R.id.addUrlBtn).setOnClickListener {
            openUrlDialog(preselectedSlot = 0)
        }

        applyTheme()
    }

    override fun onResume() {
        super.onResume()
        applyTheme()
        refreshHandler.post(refreshRunnable)
    }

    override fun onPause() {
        super.onPause()
        refreshHandler.removeCallbacks(refreshRunnable)
    }

    private fun startNodeService(slot: Int, url: String) {
        // Optimistically record start time so the UI updates immediately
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

    /**
     * Requests POST_NOTIFICATIONS on Android 13+ so background service notifications can appear.
     */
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
            // Reload the running node if its URL was updated while active
            if (WebViewBackgroundService.activeStartTimes.containsKey(slot)) {
                startNodeService(slot, url)
            }
            renderSessionCards()
        }
    }

    /**
     * Applies the active theme to headers, tabs, resource cards, and session cards.
     */
    private fun applyTheme() {
        val theme = ThemeConfig.get(currentThemeIndex)

        findViewById<LinearLayout>(R.id.rootLayout).setBackgroundColor(theme.bgColor)

        // Rounded segmented tab container
        val tabBar = findViewById<LinearLayout>(R.id.tabBar)
        ThemeConfig.styleCard(tabBar, theme.cardColor, Color.parseColor("#263042"), dpF(14))

        findViewById<TextView>(R.id.appHeader).apply {
            text = theme.headerTitle
            setTextColor(theme.accentColor)
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
        }

        // Rounded pill theme switcher button
        findViewById<Button>(R.id.themeBtn).apply {
            text = theme.buttonLabel
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = ThemeConfig.pillDrawable(theme.cardColor, dpF(10))
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
        }

        // Rounded segmented navigation tabs
        val tabHome = findViewById<Button>(R.id.tabHomeBtn)
        val tabSess = findViewById<Button>(R.id.tabSessionsBtn)
        val activeTab = if (onSessionsTab) tabSess else tabHome
        val idleTab = if (onSessionsTab) tabHome else tabSess

        activeTab.background = ThemeConfig.pillDrawable(theme.accentColor, dpF(10))
        activeTab.setTextColor(theme.textOnAccent)
        activeTab.typeface = Typeface.create(theme.typeface, Typeface.BOLD)

        idleTab.background = ThemeConfig.pillDrawable(Color.TRANSPARENT, dpF(10))
        idleTab.setTextColor(Color.parseColor("#94A3B8"))
        idleTab.typeface = theme.typeface

        // Update Dashboard summary & live RAM stats
        updateDashboardStats(theme)

        findViewById<Button>(R.id.addUrlBtn).apply {
            background = ThemeConfig.pillDrawable(theme.accentColor, dpF(12))
            setTextColor(theme.textOnAccent)
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
        }

        renderSessionCards()
    }

    private fun updateDashboardStats(theme: AppTheme) {
        val activeMap = WebViewBackgroundService.activeStartTimes
        val runningCount = activeMap.size

        ThemeConfig.styleCard(
            findViewById(R.id.activeNodesCard),
            theme.cardColor,
            theme.accentColor,
            dpF(theme.cornerRadiusDp)
        )
        findViewById<TextView>(R.id.activeNodesTitle).apply {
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

        // Expandable per-node details (all 5 nodes)
        val detailsContainer = findViewById<LinearLayout>(R.id.activeNodesDetails)
        detailsContainer.visibility = if (isSessionsExpanded) View.VISIBLE else View.GONE
        if (isSessionsExpanded) {
            renderExpandedSessionDetails(detailsContainer, theme)
        }

        // Real device RAM usage (used / total / free)
        val ram = getDeviceRamStats()
        styleStatCard(
            R.id.ramCard, R.id.ramText, R.id.ramValueText, R.id.ramBar,
            ram.percent, theme.cardColor, theme.accentColor, theme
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

        styleStatCard(
            R.id.cpuCard, R.id.cpuText, R.id.cpuValueText, R.id.cpuBar,
            28, theme.cardColor, theme.activeColor, theme
        )
        styleStatCard(
            R.id.gpuCard, R.id.gpuText, R.id.gpuValueText, R.id.gpuBar,
            15, theme.cardColor, theme.stopColor, theme
        )
    }

    private fun renderExpandedSessionDetails(container: LinearLayout, theme: AppTheme) {
        container.removeAllViews()

        // Divider line
        container.addView(View(this).apply {
            setBackgroundColor(Color.parseColor("#1E293B"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1)
            ).apply { setMargins(0, 0, 0, dp(10)) }
        })

        // App process memory usage (Android shares WebView memory at the process level)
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

        // List all 5 nodes with status, URL, and uptime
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
        theme: AppTheme
    ) {
        ThemeConfig.styleCard(findViewById(cardId), fillColor, accentColor, dpF(theme.cornerRadiusDp))
        findViewById<TextView>(labelId).apply {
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

    /**
     * Rebuilds the list of 5 session cards inside the Sessions container.
     */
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

