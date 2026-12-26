package com.example.webviewapp

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

// ┌──────────────────────────────────────────────────────────┐
// │  DEDICATED SETTINGS PAGE                                 │
// │  Lets you customize Theme, Font Family (including        │
// │  Ubuntu), Font Size, Display Size, Card Shape, Privacy   │
// │  Mode, Keep Screen On, Local Log Backup, and Browser.    │
// └──────────────────────────────────────────────────────────┘
class SettingsActivity : AppCompatActivity() {

    private lateinit var storage: SessionStorage
    private lateinit var rootLayout: LinearLayout
    private lateinit var container: LinearLayout

    private val fontFamilies = listOf("Theme", "Ubuntu", "Sans", "Cond.", "Mono")
    private val fontSizes = listOf("Small", "Normal", "Large")
    private val displayDensities = listOf("Compact", "Standard", "Spacious")
    private val cardShapes = listOf("Theme", "Sharp", "Rounded", "Pill")
    private val refreshOptions = listOf(1000L to "1s Fast", 2000L to "2s Normal", 5000L to "5s Saver")
    private val reloadOptions = listOf(0 to "Off", 30 to "30s", 60 to "1m", 300 to "5m", 900 to "15m")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WorkerLogManager.init(applicationContext)
        storage = SessionStorage(this)

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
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

        val scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            isVerticalScrollBarEnabled = false
        }

        container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(24))
        }

        scrollView.addView(container)
        rootLayout.addView(scrollView)
        setContentView(rootLayout)

        renderSettings()
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  BUILD ALL SETTINGS CARDS                                │
    // │  Draws Appearance, Typography & Display Size, Display    │
    // │  Behavior, Logs & Backup, Auto-Reload, Browser, & About. │
    // └──────────────────────────────────────────────────────────┘
    private fun renderSettings() {
        val theme = ThemeConfig.get(storage.getThemeIndex())
        val display = ThemeConfig.getDisplayConfig(this, storage, theme)
        val iconsOn = storage.getDashboardIconsEnabled()

        if (storage.getKeepScreenOn()) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        rootLayout.setBackgroundColor(theme.bgColor)
        container.removeAllViews()

        // Top Bar with Back button and Title
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(4), 0, dp(16)) }
        }

        val backBtn = Button(this).apply {
            text = "← Back"
            isAllCaps = false
            textSize = 13f * display.fontScale
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = ThemeConfig.pillDrawable(theme.cardColor, dpF(10))
            setPadding(dp(14), 0, dp(14), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(38)
            ).apply { setMargins(0, 0, dp(12), 0) }
            setOnClickListener { finish() }
        }

        val titleView = TextView(this).apply {
            text = if (iconsOn) "⚙️ Settings" else "Settings"
            textSize = 20f * display.fontScale
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(theme.accentColor)
        }

        header.addView(backBtn)
        header.addView(titleView)
        container.addView(header)

        // 1. Appearance Card (Theme + Card Shape + Dashboard Icons)
        val appearanceCard = createCard(theme, display)
        appearanceCard.addView(sectionTitle(if (iconsOn) "🎨 APPEARANCE" else "APPEARANCE", theme, display))

        appearanceCard.addView(subLabel("Color Theme", display))
        appearanceCard.addView(
            createOptionRow(
                labels = ThemeConfig.themes.map { it.themeName.split(" ").first() },
                selectedIndex = storage.getThemeIndex(),
                theme = theme,
                display = display
            ) { idx ->
                storage.saveThemeIndex(idx)
                renderSettings()
            }
        )

        appearanceCard.addView(subLabel("Card Corner Shape", display))
        appearanceCard.addView(
            createOptionRow(
                labels = cardShapes,
                selectedIndex = storage.getCardShapeIndex(),
                theme = theme,
                display = display
            ) { idx ->
                storage.saveCardShapeIndex(idx)
                renderSettings()
            }
        )

        appearanceCard.addView(
            createSwitchRow(
                title = "Dashboard Icons",
                subtitle = "Show emoji icons on cards, tabs, and buttons",
                checked = iconsOn,
                theme = theme,
                display = display
            ) { checked ->
                storage.saveDashboardIconsEnabled(checked)
                renderSettings()
            }
        )
        container.addView(appearanceCard)

        // 2. Typography & Display Size Card
        val typographyCard = createCard(theme, display)
        typographyCard.addView(sectionTitle(if (iconsOn) "🔤 FONT & DISPLAY SIZE" else "FONT & DISPLAY SIZE", theme, display))

        typographyCard.addView(subLabel("Font Style (Ubuntu, Clean Sans, Condensed, Mono)", display))
        typographyCard.addView(
            createOptionRow(
                labels = fontFamilies,
                selectedIndex = storage.getFontFamilyIndex(),
                theme = theme,
                display = display
            ) { idx ->
                storage.saveFontFamilyIndex(idx)
                renderSettings()
            }
        )

        typographyCard.addView(subLabel("Font Size", display))
        typographyCard.addView(
            createOptionRow(
                labels = fontSizes,
                selectedIndex = storage.getFontSizeIndex(),
                theme = theme,
                display = display
            ) { idx ->
                storage.saveFontSizeIndex(idx)
                renderSettings()
            }
        )

        typographyCard.addView(subLabel("Display Size / Spacing", display))
        typographyCard.addView(
            createOptionRow(
                labels = displayDensities,
                selectedIndex = storage.getDisplayDensityIndex(),
                theme = theme,
                display = display,
                bottomMarginDp = 0
            ) { idx ->
                storage.saveDisplayDensityIndex(idx)
                renderSettings()
            }
        )
        container.addView(typographyCard)

        // 3. Dashboard & Display Behavior Card
        val displayBehaviorCard = createCard(theme, display)
        displayBehaviorCard.addView(sectionTitle(if (iconsOn) "🖥️ DISPLAY & PRIVACY" else "DISPLAY & PRIVACY", theme, display))

        displayBehaviorCard.addView(
            createSwitchRow(
                title = "Keep Screen On",
                subtitle = "Prevents screen sleep while monitoring Dashboard or Preview",
                checked = storage.getKeepScreenOn(),
                theme = theme,
                display = display
            ) { checked ->
                storage.saveKeepScreenOn(checked)
                renderSettings()
            }
        )

        displayBehaviorCard.addView(
            createSwitchRow(
                title = "Privacy Mode (Hide URLs)",
                subtitle = "Masks full website links on Dashboard & Worker cards",
                checked = storage.getPrivacyMode(),
                theme = theme,
                display = display,
                topMarginDp = 10
            ) { checked ->
                storage.savePrivacyMode(checked)
                renderSettings()
            }
        )

        displayBehaviorCard.addView(
            createSwitchRow(
                title = "Show CPU & GPU Row",
                subtitle = "Display the 2-column App CPU and GPU/Render cards",
                checked = storage.getShowCpuGpuRow(),
                theme = theme,
                display = display,
                topMarginDp = 10
            ) { checked ->
                storage.saveShowCpuGpuRow(checked)
                renderSettings()
            }
        )

        displayBehaviorCard.addView(subLabel("Stats Refresh Speed", display, topMarginDp = 12))
        val currentRefreshIdx = refreshOptions.indexOfFirst { it.first == storage.getRefreshIntervalMs() }
            .coerceAtLeast(1)
        displayBehaviorCard.addView(
            createOptionRow(
                labels = refreshOptions.map { it.second },
                selectedIndex = currentRefreshIdx,
                theme = theme,
                display = display,
                bottomMarginDp = 0
            ) { idx ->
                storage.saveRefreshIntervalMs(refreshOptions[idx].first)
                renderSettings()
            }
        )
        container.addView(displayBehaviorCard)

        // 4. Logs & Local Backup Card
        val logsCard = createCard(theme, display)
        logsCard.addView(sectionTitle(if (iconsOn) "📝 LOGS & LOCAL BACKUP" else "LOGS & LOCAL BACKUP", theme, display))

        logsCard.addView(
            createSwitchRow(
                title = "Auto-Save Logs (.txt & .json)",
                subtitle = "Automatically writes worker & system logs to local storage",
                checked = storage.getAutoSaveLogs(),
                theme = theme,
                display = display
            ) { checked ->
                storage.saveAutoSaveLogs(checked)
                renderSettings()
            }
        )

        logsCard.addView(TextView(this).apply {
            text = "Saved to: ${WorkerLogManager.getLogPathsSummary(this@SettingsActivity)}"
            textSize = 10.5f * display.fontScale
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, dp(8), 0, dp(10))
        })

        val openConsoleBtn = Button(this).apply {
            text = if (iconsOn) "🖥️ Open Live Console" else "Open Live Console"
            isAllCaps = false
            textSize = 12.5f * display.fontScale
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(theme.textOnAccent)
            background = ThemeConfig.pillDrawable(theme.accentColor, dpF(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp((38 * display.densityScale).toInt())
            )
            setOnClickListener {
                startActivity(Intent(this@SettingsActivity, ConsoleActivity::class.java))
            }
        }
        logsCard.addView(openConsoleBtn)
        container.addView(logsCard)

        // 5. Auto-Reload Timer Card
        val reloadCard = createCard(theme, display)
        reloadCard.addView(sectionTitle(if (iconsOn) "🔄 AUTO-RELOAD INTERVAL" else "AUTO-RELOAD INTERVAL", theme, display))
        reloadCard.addView(subLabel("Automatically refreshes active background workers on a schedule.", display))

        val currentReloadIdx = reloadOptions.indexOfFirst { it.first == storage.getAutoReloadSeconds() }
            .coerceAtLeast(0)
        reloadCard.addView(
            createOptionRow(
                labels = reloadOptions.map { it.second },
                selectedIndex = currentReloadIdx,
                theme = theme,
                display = display,
                bottomMarginDp = 0
            ) { idx ->
                storage.saveAutoReloadSeconds(reloadOptions[idx].first)
                notifyServiceSettingsChanged()
                renderSettings()
            }
        )
        container.addView(reloadCard)

        // 6. Browser Controls Card
        val browserCard = createCard(theme, display)
        browserCard.addView(sectionTitle(if (iconsOn) "🌐 BROWSER CONTROLS" else "BROWSER CONTROLS", theme, display))

        browserCard.addView(
            createSwitchRow(
                title = "Desktop Mode",
                subtitle = "Load full desktop websites instead of mobile pages",
                checked = storage.getDesktopMode(),
                theme = theme,
                display = display
            ) { checked ->
                storage.saveDesktopMode(checked)
                notifyServiceSettingsChanged()
                renderSettings()
            }
        )

        val clearBtn = Button(this).apply {
            text = if (iconsOn) "🧹 Clear Cache & Cookies" else "Clear Cache & Cookies"
            isAllCaps = false
            textSize = 13f * display.fontScale
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = ThemeConfig.pillDrawable(theme.stopColor, dpF(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp((42 * display.densityScale).toInt())
            ).apply { setMargins(0, dp(12), 0, 0) }
            setOnClickListener { confirmClearBrowserData() }
        }
        browserCard.addView(clearBtn)
        container.addView(browserCard)

        // 7. About Card (reads versionName, DEVELOPER_NAME, and GITHUB_URL from build.gradle.kts)
        val aboutCard = createCard(theme, display)
        aboutCard.addView(sectionTitle(if (iconsOn) "ℹ️ ABOUT" else "ABOUT", theme, display))
        aboutCard.addView(TextView(this).apply {
            text = "${ThemeConfig.APP_TITLE}  ·  v${BuildConfig.VERSION_NAME}"
            textSize = 14f * display.fontScale
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#E2E8F0"))
            setPadding(0, dp(4), 0, dp(2))
        })
        aboutCard.addView(TextView(this).apply {
            text = "Developed by ${BuildConfig.DEVELOPER_NAME}"
            textSize = 12f * display.fontScale
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(theme.accentColor)
            setPadding(0, 0, 0, dp(4))
        })
        aboutCard.addView(TextView(this).apply {
            text = if (iconsOn) "🔗 ${BuildConfig.GITHUB_URL}" else BuildConfig.GITHUB_URL
            textSize = 12f * display.fontScale
            typeface = display.typeface
            setTextColor(Color.parseColor("#38BDF8"))
            setPadding(0, 0, 0, dp(8))
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.GITHUB_URL)))
            }
        })
        aboutCard.addView(TextView(this).apply {
            text = "Multi-worker background WebView manager with live stats, network routing, custom display & typography, and local log backup."
            textSize = 12f * display.fontScale
            typeface = display.typeface
            setTextColor(Color.parseColor("#94A3B8"))
        })
        container.addView(aboutCard)
    }

    private fun notifyServiceSettingsChanged() {
        if (WebViewBackgroundService.activeStartTimes.isNotEmpty()) {
            val intent = Intent(this, WebViewBackgroundService::class.java).apply {
                action = WebViewBackgroundService.ACTION_APPLY_SETTINGS
            }
            ContextCompat.startForegroundService(this, intent)
        }
    }

    private fun confirmClearBrowserData() {
        AlertDialog.Builder(this)
            .setTitle("Clear Cache & Cookies?")
            .setMessage("This will sign you out of websites and clear cached files across all workers.")
            .setPositiveButton("Clear") { _, _ ->
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
                WebView(this).apply {
                    clearCache(true)
                    destroy()
                }
                Toast.makeText(this, "Browser cache & cookies cleared", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun createCard(theme: AppTheme, display: DisplayConfig): LinearLayout {
        val padH = dp((16 * display.densityScale).toInt())
        val padV = dp((14 * display.densityScale).toInt())
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padH, padV, padH, padV)
            ThemeConfig.styleCard(
                this,
                theme.cardColor,
                Color.parseColor("#263042"),
                dpF(display.cornerRadiusDp)
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp((12 * display.densityScale).toInt())) }
        }
    }

    private fun sectionTitle(title: String, theme: AppTheme, display: DisplayConfig): TextView =
        TextView(this).apply {
            text = title
            textSize = 11f * display.fontScale
            letterSpacing = 0.08f
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(theme.accentColor)
            setPadding(0, 0, 0, dp(6))
        }

    private fun subLabel(text: String, display: DisplayConfig, topMarginDp: Int = 2): TextView =
        TextView(this).apply {
            this.text = text
            textSize = 12f * display.fontScale
            typeface = display.typeface
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, dp(topMarginDp), 0, dp(6))
        }

    private fun createOptionRow(
        labels: List<String>,
        selectedIndex: Int,
        theme: AppTheme,
        display: DisplayConfig,
        bottomMarginDp: Int = 12,
        onSelect: (Int) -> Unit
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(bottomMarginDp)) }
        }

        labels.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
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
                setPadding(dp(4), 0, dp(4), 0)
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    dp((36 * display.densityScale).toInt()),
                    1f
                ).apply {
                    if (idx < labels.lastIndex) setMargins(0, 0, dp(5), 0)
                }
                setOnClickListener { onSelect(idx) }
            }
            row.addView(btn)
        }
        return row
    }

    private fun createSwitchRow(
        title: String,
        subtitle: String,
        checked: Boolean,
        theme: AppTheme,
        display: DisplayConfig,
        topMarginDp: Int = 0,
        onToggle: (Boolean) -> Unit
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(topMarginDp), 0, 0) }
        }

        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { setMargins(0, 0, dp(10), 0) }
        }

        textCol.addView(TextView(this).apply {
            text = title
            textSize = 14f * display.fontScale
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#E2E8F0"))
        })
        textCol.addView(TextView(this).apply {
            text = subtitle
            textSize = 11f * display.fontScale
            typeface = display.typeface
            setTextColor(Color.parseColor("#94A3B8"))
        })

        val toggle = Switch(this).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, isChecked -> onToggle(isChecked) }
        }

        row.addView(textCol)
        row.addView(toggle)
        return row
    }
}
