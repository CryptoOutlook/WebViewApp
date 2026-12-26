package com.example.webviewapp

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

// ┌──────────────────────────────────────────────────────────┐
// │  LIVE CONSOLE & WORKER LOGS SCREEN                       │
// │  Shows real-time activity from all 5 workers, JS page    │
// │  consoles, and network events with per-worker filters.   │
// └──────────────────────────────────────────────────────────┘
class ConsoleActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_FILTER_SLOT = "FILTER_SLOT"
        const val FILTER_ALL = -99
        const val FILTER_SYSTEM = -1
    }

    private lateinit var storage: SessionStorage
    private lateinit var rootLayout: LinearLayout
    private lateinit var filterRow: LinearLayout
    private lateinit var logScroll: ScrollView
    private lateinit var logContainer: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var countBadge: TextView
    private lateinit var autoScrollBtn: Button

    private var selectedFilter: Int = FILTER_ALL
    private var autoScrollEnabled = true
    private var lastRenderedLogId = -1L

    private val refreshHandler = Handler(Looper.getMainLooper())
    private val refreshRunnable = object : Runnable {
        override fun run() {
            renderLogs(force = false)
            refreshHandler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        storage = SessionStorage(this)
        selectedFilter = intent.getIntExtra(EXTRA_FILTER_SLOT, FILTER_ALL)

        val theme = ThemeConfig.get(storage.getThemeIndex())
        val display = ThemeConfig.getDisplayConfig(this, storage, theme)
        val iconsOn = storage.getDashboardIconsEnabled()

        if (storage.getKeepScreenOn()) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.bgColor)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val basePad = dp(16)
        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { view, insets ->
            val sys = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(
                sys.left + basePad,
                sys.top + basePad,
                sys.right + basePad,
                sys.bottom + basePad
            )
            insets
        }

        // Top Bar: Back, Title, Auto-Scroll toggle, Clear button
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(4), 0, dp(12)) }
        }

        val backBtn = Button(this).apply {
            text = "←"
            textSize = 16f
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = ThemeConfig.pillDrawable(theme.cardColor, dpF(10))
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(38))
                .apply { setMargins(0, 0, dp(10), 0) }
            setOnClickListener { finish() }
        }

        titleView = TextView(this).apply {
            text = if (iconsOn) "🖥️ Live Console" else "Live Console"
            textSize = 18f * display.fontScale
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(theme.accentColor)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        autoScrollBtn = Button(this).apply {
            text = "Auto ↓"
            isAllCaps = false
            textSize = 11f * display.fontScale
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(34)
            ).apply { setMargins(0, 0, dp(6), 0) }
            setPadding(dp(10), 0, dp(10), 0)
            setOnClickListener {
                autoScrollEnabled = !autoScrollEnabled
                styleAutoScrollBtn(theme, display)
            }
        }

        val clearBtn = Button(this).apply {
            text = "Clear"
            isAllCaps = false
            textSize = 11f * display.fontScale
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = ThemeConfig.pillDrawable(theme.stopColor, dpF(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(34)
            )
            setPadding(dp(12), 0, dp(12), 0)
            setOnClickListener {
                val target = if (selectedFilter == FILTER_ALL) null else selectedFilter
                WorkerLogManager.clear(target)
                renderLogs(force = true)
            }
        }

        topBar.addView(backBtn)
        topBar.addView(titleView)
        topBar.addView(autoScrollBtn)
        topBar.addView(clearBtn)
        rootLayout.addView(topBar)

        // Filter Pills Row (All, W1..W5, System)
        filterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(10)) }
        }
        rootLayout.addView(filterRow)

        // Status & Entry Count Bar
        countBadge = TextView(this).apply {
            text = "0 events"
            textSize = 11f * display.fontScale
            typeface = display.typeface
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(dp(2), 0, 0, dp(8))
        }
        rootLayout.addView(countBadge)

        // Console Output Box
        val consoleBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            ThemeConfig.styleCard(
                this,
                theme.cardColor,
                Color.parseColor("#263042"),
                dpF(display.cornerRadiusDp)
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        logScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
            isVerticalScrollBarEnabled = true
        }

        logContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        logScroll.addView(logContainer)
        consoleBox.addView(logScroll)
        rootLayout.addView(consoleBox)
        setContentView(rootLayout)

        styleAutoScrollBtn(theme, display)
        renderFilterPills(theme, display)
        renderLogs(force = true)
    }

    override fun onResume() {
        super.onResume()
        refreshHandler.post(refreshRunnable)
    }

    override fun onPause() {
        super.onPause()
        refreshHandler.removeCallbacks(refreshRunnable)
    }

    private fun styleAutoScrollBtn(theme: AppTheme, display: DisplayConfig) {
        autoScrollBtn.background = ThemeConfig.pillDrawable(
            if (autoScrollEnabled) theme.accentColor else Color.parseColor("#1E293B"),
            dpF(8)
        )
        autoScrollBtn.setTextColor(
            if (autoScrollEnabled) theme.textOnAccent else Color.parseColor("#94A3B8")
        )
    }

    private fun renderFilterPills(theme: AppTheme, display: DisplayConfig) {
        filterRow.removeAllViews()
        val filters = listOf(
            FILTER_ALL to "All",
            0 to "W1",
            1 to "W2",
            2 to "W3",
            3 to "W4",
            4 to "W5",
            FILTER_SYSTEM to "Sys"
        )

        filters.forEachIndexed { idx, (filterId, label) ->
            val selected = selectedFilter == filterId
            val btn = Button(this).apply {
                text = label
                isAllCaps = false
                textSize = 11f * display.fontScale
                typeface = if (selected) Typeface.create(display.typeface, Typeface.BOLD) else display.typeface
                setTextColor(if (selected) theme.textOnAccent else Color.parseColor("#CBD5E1"))
                background = ThemeConfig.pillDrawable(
                    if (selected) theme.accentColor else Color.parseColor("#1E293B"),
                    dpF(8)
                )
                setPadding(dp(2), 0, dp(2), 0)
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    dp(32),
                    1f
                ).apply {
                    if (idx < filters.lastIndex) setMargins(0, 0, dp(4), 0)
                }
                setOnClickListener {
                    selectedFilter = filterId
                    renderFilterPills(theme, display)
                    renderLogs(force = true)
                }
            }
            filterRow.addView(btn)
        }
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  RENDER LOG ENTRIES                                      │
    // │  Only redraws when new log lines arrive so scrolling     │
    // │  stays smooth and battery-friendly.                      │
    // └──────────────────────────────────────────────────────────┘
    private fun renderLogs(force: Boolean) {
        val filterArg = if (selectedFilter == FILTER_ALL) null else selectedFilter
        val logs = WorkerLogManager.getLogs(filterArg)
        val newestId = logs.lastOrNull()?.id ?: -1L
        if (!force && newestId == lastRenderedLogId) return
        lastRenderedLogId = newestId

        val theme = ThemeConfig.get(storage.getThemeIndex())
        val display = ThemeConfig.getDisplayConfig(this, storage, theme)
        val privacyMode = storage.getPrivacyMode()

        countBadge.text = "${logs.size} event(s)  ·  Live updating"
        logContainer.removeAllViews()

        if (logs.isEmpty()) {
            logContainer.addView(TextView(this).apply {
                text = "No logs yet. Start a worker or run a speed test to see live activity here."
                textSize = 12f * display.fontScale
                typeface = Typeface.MONOSPACE
                setTextColor(Color.parseColor("#64748B"))
                setPadding(0, dp(12), 0, dp(12))
            })
            return
        }

        logs.forEach { entry ->
            val levelColor = when (entry.level) {
                LogLevel.SUCCESS -> theme.activeColor
                LogLevel.WARN -> Color.parseColor("#F59E0B")
                LogLevel.ERROR -> theme.stopColor
                LogLevel.INFO -> theme.accentColor
            }

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(4), 0, dp(6))
            }

            val metaLine = TextView(this).apply {
                val timeStr = WorkerLogManager.formatTime(entry.timestampMs)
                text = "[$timeStr] [${entry.level.tag}] ${entry.source}"
                textSize = 10.5f * display.fontScale
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                setTextColor(levelColor)
            }

            val msgText = if (privacyMode) maskUrlsInMessage(entry.message) else entry.message
            val bodyLine = TextView(this).apply {
                text = msgText
                textSize = 11.5f * display.fontScale
                typeface = Typeface.MONOSPACE
                setTextColor(Color.parseColor("#E2E8F0"))
                setPadding(dp(8), dp(1), 0, dp(4))
            }

            val divider = View(this).apply {
                setBackgroundColor(Color.parseColor("#1E293B"))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(1)
                )
            }

            row.addView(metaLine)
            row.addView(bodyLine)
            row.addView(divider)
            logContainer.addView(row)
        }

        if (autoScrollEnabled) {
            logScroll.post { logScroll.fullScroll(View.FOCUS_DOWN) }
        }
    }

    private fun maskUrlsInMessage(msg: String): String =
        msg.replace(Regex("https?://[^\\s]+")) { match ->
            ThemeConfig.formatVisibleUrl(match.value, privacyMode = true)
        }
}
