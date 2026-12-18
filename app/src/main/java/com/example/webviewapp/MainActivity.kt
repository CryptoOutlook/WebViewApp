package com.example.webviewapp

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val maxSessions = 5
    private val urls = Array(maxSessions) { "https://example.com" }
    private val statuses = Array(maxSessions) { "Stopped" }
    private val autoStarts = BooleanArray(maxSessions) { false }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val prefs = getSharedPreferences("WebViewSessions", MODE_PRIVATE)
        for (i in 0 until maxSessions) {
            urls[i] = prefs.getString("url_$i", "https://example.com") ?: "https://example.com"
            autoStarts[i] = prefs.getBoolean("auto_$i", false)
        }

        val homePage = findViewById<LinearLayout>(R.id.homePage)
        val sessionsPage = findViewById<LinearLayout>(R.id.sessionsPage)
        val container = findViewById<LinearLayout>(R.id.sessionsContainer)

        findViewById<Button>(R.id.tabHomeBtn).setOnClickListener {
            homePage.visibility = View.VISIBLE
            sessionsPage.visibility = View.GONE
        }

        findViewById<Button>(R.id.tabSessionsBtn).setOnClickListener {
            homePage.visibility = View.GONE
            sessionsPage.visibility = View.VISIBLE
        }

        findViewById<Button>(R.id.addUrlBtn).setOnClickListener {
            showUrlDialog(container, prefs)
        }

        renderBoxes(container, prefs)
    }

    private fun renderBoxes(container: LinearLayout, prefs: android.content.SharedPreferences) {
        container.removeAllViews()
        for (i in 0 until maxSessions) {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(24, 20, 24, 20)
                background = GradientDrawable().apply {
                    setStroke(2, Color.GRAY)
                    cornerRadius = 12f
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, 20) }
            }

            val titleText = TextView(this).apply {
                text = "#${i + 1}: ${urls[i]}"
                textSize = 14f
            }

            val statusText = TextView(this).apply {
                text = "Status: ${statuses[i]}"
                textSize = 13f
                setPadding(0, 6, 0, 10)
            }

            val btnRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            val startBtn = Button(this).apply {
                text = "Start"
                setOnClickListener {
                    statuses[i] = "Running"
                    renderBoxes(container, prefs)
                }
            }

            val stopBtn = Button(this).apply {
                text = "Stop"
                setOnClickListener {
                    statuses[i] = "Stopped"
                    renderBoxes(container, prefs)
                }
            }

            val autoToggle = ToggleButton(this).apply {
                textOff = "Auto: OFF"
                textOn = "Auto: ON"
                isChecked = autoStarts[i]
                setOnCheckedChangeListener { _, isChecked ->
                    autoStarts[i] = isChecked
                    prefs.edit().putBoolean("auto_$i", isChecked).apply()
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

    private fun showUrlDialog(container: LinearLayout, prefs: android.content.SharedPreferences) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 10)
        }
        val slotSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                arrayOf("Slot #1", "Slot #2", "Slot #3", "Slot #4", "Slot #5")
            )
        }
        val input = EditText(this).apply { hint = "https://..." }
        layout.addView(slotSpinner)
        layout.addView(input)

        AlertDialog.Builder(this)
            .setTitle("Set Session URL")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                val idx = slotSpinner.selectedItemPosition
                var u = input.text.toString().trim()
                if (u.isNotEmpty()) {
                    if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://$u"
                    urls[idx] = u
                    prefs.edit().putString("url_$idx", u).apply()
                    renderBoxes(container, prefs)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
