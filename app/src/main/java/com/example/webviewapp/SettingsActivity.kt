package com.example.webviewapp

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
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
// │  Lets you pick your UI theme, toggle Dashboard icons,    │
// │  set the Auto-Reload timer, toggle Desktop Mode, and     │
// │  clear browser cache & cookies.                          │
// └──────────────────────────────────────────────────────────┘
class SettingsActivity : AppCompatActivity() {

    private lateinit var storage: SessionStorage
    private lateinit var rootLayout: LinearLayout
    private lateinit var container: LinearLayout

    private val reloadOptions = listOf(
        0 to "Off",
        30 to "30s",
        60 to "1m",
        300 to "5m",
        900 to "15m"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
    // │  BUILD SETTINGS CARDS                                    │
    // │  Draws the Back header, Appearance, Auto-Reload, Browser │
    // │  controls, and About section using the current theme.    │
    // └──────────────────────────────────────────────────────────┘
    private fun renderSettings() {
        val theme = ThemeConfig.get(storage.getThemeIndex())
        val iconsOn = storage.getDashboardIconsEnabled()
        val reloadSec = storage.getAutoReloadSeconds()
        val desktopOn = storage.getDesktopMode()

        rootLayout.setBackgroundColor(theme.bgColor)
        container.removeAllViews()

        // Top Bar with Back button and Title
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(4), 0, dp(18)) }
        }

        val backBtn = Button(this).apply {
            text = "← Back"
            isAllCaps = false
            textSize = 13f
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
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
            textSize = 20f
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
            setTextColor(theme.accentColor)
        }

        header.addView(backBtn)
        header.addView(titleView)
        container.addView(header)

        // 1. Appearance Card (Theme Picker + Dashboard Icons Toggle)
        val appearanceCard = createCard(theme)
        appearanceCard.addView(sectionTitle(if (iconsOn) "🎨 APPEARANCE" else "APPEARANCE", theme))

        val themeLabel = TextView(this).apply {
            text = "Color Theme"
            textSize = 12f
            typeface = theme.typeface
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, dp(4), 0, dp(8))
        }
        appearanceCard.addView(themeLabel)

        val themeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(14)) }
        }

        ThemeConfig.themes.forEachIndexed { index, item ->
            val selected = index == storage.getThemeIndex()
            val btn = Button(this).apply {
                text = item.themeName.split(" ").first()
                isAllCaps = false
                textSize = 11f
                typeface = if (selected) Typeface.create(theme.typeface, Typeface.BOLD) else theme.typeface
                setTextColor(if (selected) theme.textOnAccent else Color.parseColor("#CBD5E1"))
                background = ThemeConfig.pillDrawable(
                    if (selected) theme.accentColor else Color.parseColor("#1E293B"),
                    dpF(8)
                )
                layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply {
                    if (index < ThemeConfig.themes.lastIndex) setMargins(0, 0, dp(6), 0)
                }
                setOnClickListener {
                    storage.saveThemeIndex(index)
                    renderSettings()
                }
            }
            themeRow.addView(btn)
        }
        appearanceCard.addView(themeRow)

        appearanceCard.addView(
            createSwitchRow(
                title = "Dashboard Icons",
                subtitle = "Show emoji icons on cards, tabs, and buttons",
                checked = iconsOn,
                theme = theme
            ) { checked ->
                storage.saveDashboardIconsEnabled(checked)
                renderSettings()
            }
        )
        container.addView(appearanceCard)

        // 2. Auto-Reload Timer Card
        val reloadCard = createCard(theme)
        reloadCard.addView(sectionTitle(if (iconsOn) "🔄 AUTO-RELOAD INTERVAL" else "AUTO-RELOAD INTERVAL", theme))

        val reloadDesc = TextView(this).apply {
            text = "Automatically refreshes active background workers on a schedule."
            textSize = 12f
            typeface = theme.typeface
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, dp(4), 0, dp(10))
        }
        reloadCard.addView(reloadDesc)

        val reloadRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        reloadOptions.forEachIndexed { idx, (sec, label) ->
            val selected = reloadSec == sec
            val btn = Button(this).apply {
                text = label
                isAllCaps = false
                textSize = 11f
                typeface = if (selected) Typeface.create(theme.typeface, Typeface.BOLD) else theme.typeface
                setTextColor(if (selected) theme.textOnAccent else Color.parseColor("#CBD5E1"))
                background = ThemeConfig.pillDrawable(
                    if (selected) theme.accentColor else Color.parseColor("#1E293B"),
                    dpF(8)
                )
                layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply {
                    if (idx < reloadOptions.lastIndex) setMargins(0, 0, dp(6), 0)
                }
                setOnClickListener {
                    storage.saveAutoReloadSeconds(sec)
                    notifyServiceSettingsChanged()
                    renderSettings()
                }
            }
            reloadRow.addView(btn)
        }
        reloadCard.addView(reloadRow)
        container.addView(reloadCard)

        // 3. Browser Controls Card (Desktop Mode + Clear Cache & Cookies)
        val browserCard = createCard(theme)
        browserCard.addView(sectionTitle(if (iconsOn) "🌐 BROWSER CONTROLS" else "BROWSER CONTROLS", theme))

        browserCard.addView(
            createSwitchRow(
                title = "Desktop Mode",
                subtitle = "Load full desktop websites instead of mobile pages",
                checked = desktopOn,
                theme = theme
            ) { checked ->
                storage.saveDesktopMode(checked)
                notifyServiceSettingsChanged()
                renderSettings()
            }
        )

        val clearBtn = Button(this).apply {
            text = if (iconsOn) "🧹 Clear Cache & Cookies" else "Clear Cache & Cookies"
            isAllCaps = false
            textSize = 13f
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = ThemeConfig.pillDrawable(theme.stopColor, dpF(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(42)
            ).apply { setMargins(0, dp(12), 0, 0) }
            setOnClickListener { confirmClearBrowserData() }
        }
        browserCard.addView(clearBtn)
        container.addView(browserCard)

        // 4. About Card
        val aboutCard = createCard(theme)
        aboutCard.addView(sectionTitle(if (iconsOn) "ℹ️ ABOUT" else "ABOUT", theme))
        aboutCard.addView(TextView(this).apply {
            text = "${ThemeConfig.APP_TITLE}  ·  v1.2.0"
            textSize = 14f
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#E2E8F0"))
            setPadding(0, dp(4), 0, dp(2))
        })
        aboutCard.addView(TextView(this).apply {
            text = "Multi-worker background WebView manager with live system stats, network routing, and interactive preview."
            textSize = 12f
            typeface = theme.typeface
            setTextColor(Color.parseColor("#94A3B8"))
        })
        container.addView(aboutCard)
    }

    // Tells the running background service to apply the updated Auto-Reload or Desktop Mode setting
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

    private fun createCard(theme: AppTheme): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            ThemeConfig.styleCard(
                this,
                theme.cardColor,
                Color.parseColor("#263042"),
                dpF(theme.cornerRadiusDp)
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(12)) }
        }

    private fun sectionTitle(title: String, theme: AppTheme): TextView =
        TextView(this).apply {
            text = title
            textSize = 11f
            letterSpacing = 0.08f
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
            setTextColor(theme.accentColor)
            setPadding(0, 0, 0, dp(6))
        }

    private fun createSwitchRow(
        title: String,
        subtitle: String,
        checked: Boolean,
        theme: AppTheme,
        onToggle: (Boolean) -> Unit
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { setMargins(0, 0, dp(10), 0) }
        }

        textCol.addView(TextView(this).apply {
            text = title
            textSize = 14f
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#E2E8F0"))
        })
        textCol.addView(TextView(this).apply {
            text = subtitle
            textSize = 11f
            typeface = theme.typeface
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

