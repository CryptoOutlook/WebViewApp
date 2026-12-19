package com.example.webviewapp

import android.app.AlertDialog
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val maxSessions = 5
    private val urls = mutableListOf(
        "https://example.com",
        "https://example.com",
        "https://example.com",
        "https://example.com",
        "https://example.com"
    )
    private val statuses = mutableListOf("Stopped", "Stopped", "Stopped", "Stopped", "Stopped")
    private val autoStarts = mutableListOf(false, false, false, false, false)

    // 0 = Neon HUD, 1 = Soft Slate, 2 = Server Node
    private var currentTheme = 0
    private var onSessionsTab = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val prefs = getSharedPreferences("WebViewSessions", MODE_PRIVATE)
        currentTheme = prefs.getInt("ui_theme", 0)
        for (i in 0 until maxSessions) {
            urls[i] = prefs.getString("url_" + i, "https://example.com") ?: "https://example.com"
            autoStarts[i] = prefs.getBoolean("auto_" + i, false)
        }

        val homePage = findViewById<LinearLayout>(R.id.homePage)
        val sessionsPage = findViewById<LinearLayout>(R.id.sessionsPage)
        val container = findViewById<LinearLayout>(R.id.sessionsContainer)

        findViewById<Button>(R.id.themeBtn).setOnClickListener {
            currentTheme = (currentTheme + 1) % 3
            prefs.edit().putInt("ui_theme", currentTheme).apply()
            applyTheme(container, prefs)
        }

        findViewById<Button>(R.id.tabHomeBtn).setOnClickListener {
            onSessionsTab = false
            homePage.visibility = View.VISIBLE
            sessionsPage.visibility = View.GONE
            applyTheme(container, prefs)
        }

        findViewById<Button>(R.id.tabSessionsBtn).setOnClickListener {
            onSessionsTab = true
            homePage.visibility = View.GONE
            sessionsPage.visibility = View.VISIBLE
            applyTheme(container, prefs)
        }

        findViewById<Button>(R.id.addUrlBtn).setOnClickListener {
            showUrlDialog(container, prefs)
        }

        applyTheme(container, prefs)
    }

    private fun applyTheme(container: LinearLayout, prefs: SharedPreferences) {
        val bgHex = when (currentTheme) { 0 -> "#05050A"; 1 -> "#0F172A"; else -> "#111318" }
        val cardHex = when (currentTheme) { 0 -> "#0B0E17"; 1 -> "#1E293B"; else -> "#1A1D24" }
        val accentHex = when (currentTheme) { 0 -> "#00F5D4"; 1 -> "#3B82F6"; else -> "#F59E0B" }
        val activeHex = when (currentTheme) { 0 -> "#00E676"; 1 -> "#10B981"; else -> "#22C55E" }
        val stopHex = when (currentTheme) { 0 -> "#FF2A85"; 1 -> "#EF4444"; else -> "#F43F5E" }
        val tf = if (currentTheme == 1) Typeface.SANS_SERIF else Typeface.MONOSPACE

        findViewById<LinearLayout>(R.id.rootLayout).setBackgroundColor(Color.parseColor(bgHex))
        findViewById<LinearLayout>(R.id.tabBar).setBackgroundColor(Color.parseColor(cardHex))

        val header = findViewById<TextView>(R.id.appHeader)
        header.text = when (currentTheme) { 0 -> "// WEBVIEW HUD"; 1 -> "Session Manager"; else -> "NODE CLUSTER" }
        header.setTextColor(Color.parseColor(accentHex))
        header.typeface = tf

        val themeBtn = findViewById<Button>(R.id.themeBtn)
        themeBtn.text = when (currentTheme) { 0 -> "UI: NEON"; 1 -> "UI: SLATE"; else -> "UI: SERVER" }
        themeBtn.backgroundTintList = ColorStateList.valueOf(Color.parseColor(cardHex))
        themeBtn.typeface = tf

        val tabHome = findViewById<Button>(R.id.tabHomeBtn)
        val tabSess = findViewById<Button>(R.id.tabSessionsBtn)
        tabHome.typeface = tf
        tabSess.typeface = tf

        val activeBtn = if (onSessionsTab) tabSess else tabHome
        val idleBtn = if (onSessionsTab) tabHome else tabSess
        activeBtn.backgroundTintList = ColorStateList.valueOf(Color.parseColor(accentHex))
        activeBtn.setTextColor(if (currentTheme == 1) Color.WHITE else Color.parseColor("#05050A"))
        idleBtn.backgroundTintList = ColorStateList.valueOf(Color.parseColor(bgHex))
        idleBtn.setTextColor(Color.parseColor("#94A3B8"))

        styleCard(findViewById(R.id.ramCard), cardHex, accentHex)
        styleCard(findViewById(R.id.cpuCard), cardHex, activeHex)
        styleCard(findViewById(R.id.gpuCard), cardHex, stopHex)

        findViewById<TextView>(R.id.ramText).apply { setTextColor(Color.parseColor(accentHex)); typeface = tf }
        findViewById<TextView>(R.id.cpuText).apply { setTextColor(Color.parseColor(activeHex)); typeface = tf }
        findViewById<TextView>(R.id.gpuText).apply { setTextColor(Color.parseColor(stopHex)); typeface = tf }

        findViewById<ProgressBar>(R.id.ramBar).progressTintList = ColorStateList.valueOf(Color.parseColor(accentHex))
        findViewById<ProgressBar>(R.id.cpuBar).progressTintList = ColorStateList.valueOf(Color.parseColor(activeHex))
        findViewById<ProgressBar>(R.id.gpuBar).progressTintList = ColorStateList.valueOf(Color.parseColor(stopHex))

        val addBtn = findViewById<Button>(R.id.addUrlBtn)
        addBtn.backgroundTintList = ColorStateList.valueOf(Color.parseColor(accentHex))
        addBtn.setTextColor(if (currentTheme == 1) Color.WHITE else Color.parseColor("#05050A"))
        addBtn.typeface = tf

        renderBoxes(container, prefs)
    }

    private fun styleCard(v: View, fillHex: String, strokeHex: String) {
        v.background = GradientDrawable().apply {
            setColor(Color.parseColor(fillHex))
            setStroke(3, Color.parseColor(strokeHex))
            cornerRadius = if (currentTheme == 2) 12f else 26f
        }
    }
    private fun renderBoxes(container: LinearLayout, prefs: SharedPreferences) {
        val cardHex = when (currentTheme) { 0 -> "#0B0E17"; 1 -> "#1E293B"; else -> "#1A1D24" }
        val accentHex = when (currentTheme) { 0 -> "#00F5D4"; 1 -> "#3B82F6"; else -> "#F59E0B" }
        val activeHex = when (currentTheme) { 0 -> "#00E676"; 1 -> "#10B981"; else -> "#22C55E" }
        val stopHex = when (currentTheme) { 0 -> "#FF2A85"; 1 -> "#EF4444"; else -> "#F43F5E" }
        val tf = if (currentTheme == 1) Typeface.SANS_SERIF else Typeface.MONOSPACE

        container.removeAllViews()
        for (i in 0 until maxSessions) {
            val isRunning = statuses.getOrElse(i) { "Stopped" } == "Running"

            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(28, 22, 28, 22)
                styleCard(this, cardHex, if (isRunning) activeHex else "#334155")
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, 18) }
            }

            val titleText = TextView(this).apply {
                text = "#" + (i + 1) + " - " + urls.getOrElse(i) { "https://example.com" }
                textSize = 14f
                typeface = tf
                setTextColor(Color.parseColor("#F8FAFC"))
                gravity = Gravity.CENTER
            }

            val statusText = TextView(this).apply {
                text = if (isRunning) "[ RUNNING ]" else "[ STOPPED ]"
                textSize = 11f
                typeface = tf
                setTextColor(Color.parseColor(if (isRunning) activeHex else stopHex))
                setPadding(22, 6, 22, 6)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(if (isRunning) "#052E16" else "#2A0818"))
                    cornerRadius = 50f
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 10, 0, 14) }
            }

            val btnRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }

            val startBtn = Button(this).apply {
                text = "START"
                typeface = tf
                textSize = 12f
                setTextColor(if (currentTheme == 1) Color.WHITE else Color.parseColor("#05050A"))
                backgroundTintList = ColorStateList.valueOf(Color.parseColor(activeHex))
                setOnClickListener {
                    statuses[i] = "Running"
                    renderBoxes(container, prefs)
                }
            }

            val stopBtn = Button(this).apply {
                text = "STOP"
                typeface = tf
                textSize = 12f
                setTextColor(Color.WHITE)
                backgroundTintList = ColorStateList.valueOf(Color.parseColor(stopHex))
                setOnClickListener {
                    statuses[i] = "Stopped"
                    renderBoxes(container, prefs)
                }
            }

            val autoToggle = ToggleButton(this).apply {
                textOff = "AUTO:OFF"
                textOn = "AUTO:ON"
                typeface = tf
                textSize = 12f
                isChecked = autoStarts.getOrElse(i) { false }
                setTextColor(if (isChecked && currentTheme != 1) Color.parseColor("#05050A") else Color.WHITE)
                backgroundTintList = ColorStateList.valueOf(
                    Color.parseColor(if (isChecked) accentHex else "#334155")
                )
                setOnCheckedChangeListener { _, isChecked ->
                    autoStarts[i] = isChecked
                    prefs.edit().putBoolean("auto_" + i, isChecked).apply()
                    renderBoxes(container, prefs)
                }
            }

            btnRow.addView(startBtn)
            btnRow.addView(stopBtn)
            btnRow.addView(autoToggle)

            box.addView(titleText)
            box.addView(statusText)
            box.addView(btnRow)
            container.addView(box)
        }
    }

    private fun showUrlDialog(container: LinearLayout, prefs: SharedPreferences) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 10)
        }
        val slotSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                arrayOf("Node #1", "Node #2", "Node #3", "Node #4", "Node #5")
            )
        }
        val input = EditText(this).apply { hint = "https://..." }
        layout.addView(slotSpinner)
        layout.addView(input)

        AlertDialog.Builder(this)
            .setTitle("Configure Node URL")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                val idx = slotSpinner.selectedItemPosition
                var u = input.text.toString().trim()
                if (u.isNotEmpty()) {
                    if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://" + u
                    urls[idx] = u
                    prefs.edit().putString("url_" + idx, u).apply()
                    renderBoxes(container, prefs)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
