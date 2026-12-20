package com.example.webviewapp

import android.Manifest
import android.app.ActivityManager
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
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

class MainActivity : AppCompatActivity() {

    private val maxSessions = 5
    private val urls = MutableList(maxSessions) { "https://example.com" }
    private val statuses = MutableList(maxSessions) { "Stopped" }
    private val autoStarts = MutableList(maxSessions) { false }

    private var currentThemeIndex = 0
    private var onSessionsTab = false

    private lateinit var storage: SessionStorage
    private lateinit var sessionsContainer: LinearLayout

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

        // Load saved preferences
        storage = SessionStorage(this)
        currentThemeIndex = storage.getThemeIndex()
        for (i in 0 until maxSessions) {
            urls[i] = storage.getUrl(i)
            autoStarts[i] = storage.getAutoStart(i)
        }

        val homePage = findViewById<View>(R.id.homePage)
        val sessionsPage = findViewById<View>(R.id.sessionsPage)
        sessionsContainer = findViewById(R.id.sessionsContainer)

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
        // Active Nodes summary card
        val runningCount = statuses.count { it == "Running" }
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
        findViewById<TextView>(R.id.activeNodesCount).apply {
            text = "$runningCount / $maxSessions Nodes Running"
            setTextColor(theme.accentColor)
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
        }

        // Real device RAM usage
        val ramPercent = getDeviceRamUsagePercent()
        styleStatCard(
            R.id.ramCard, R.id.ramText, R.id.ramValueText, R.id.ramBar,
            ramPercent, theme.cardColor, theme.accentColor, theme
        )
        styleStatCard(
            R.id.cpuCard, R.id.cpuText, R.id.cpuValueText, R.id.cpuBar,
            28, theme.cardColor, theme.activeColor, theme
        )
        styleStatCard(
            R.id.gpuCard, R.id.gpuText, R.id.gpuValueText, R.id.gpuBar,
            15, theme.cardColor, theme.stopColor, theme
        )
    }

    private fun getDeviceRamUsagePercent(): Int {
        val activityManager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        if (memInfo.totalMem <= 0L) return 0
        val used = memInfo.totalMem - memInfo.availMem
        return ((used.toDouble() / memInfo.totalMem) * 100).toInt().coerceIn(0, 100)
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
            val card = SessionCardBuilder.createCard(
                context = this,
                slotIndex = i,
                url = urls[i],
                isRunning = statuses[i] == "Running",
                isAutoStart = autoStarts[i],
                theme = theme,
                onEditUrl = { openUrlDialog(preselectedSlot = i) },
                onStart = {
                    statuses[i] = "Running"
                    updateDashboardStats(theme)
                    renderSessionCards()
                },
                onStop = {
                    statuses[i] = "Stopped"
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

