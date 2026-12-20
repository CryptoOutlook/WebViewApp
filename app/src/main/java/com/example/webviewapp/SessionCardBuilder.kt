package com.example.webviewapp

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.ToggleButton

/**
 * Builds a single spaced, elevated session card view for the Sessions tab.
 */
object SessionCardBuilder {

    fun createCard(
        context: Context,
        slotIndex: Int,
        url: String,
        isRunning: Boolean,
        isAutoStart: Boolean,
        theme: AppTheme,
        onEditUrl: () -> Unit,
        onStart: () -> Unit,
        onStop: () -> Unit,
        onToggleAuto: (Boolean) -> Unit
    ): LinearLayout {
        // Outer card with 16dp inner padding, 14dp bottom gap, and subtle shadow
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(16), context.dp(16), context.dp(16), context.dp(16))
            elevation = context.dpF(6)
            val borderColor = if (isRunning) theme.activeColor else Color.parseColor("#263042")
            ThemeConfig.styleCard(
                this,
                theme.cardColor,
                borderColor,
                context.dpF(theme.cornerRadiusDp)
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, context.dp(14)) }
        }

        // Top row: "NODE #1" on the left, status pill on the right
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val nodeLabel = TextView(context).apply {
            text = "NODE #${slotIndex + 1}"
            textSize = 12f
            letterSpacing = 0.08f
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
            setTextColor(theme.accentColor)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val statusBadge = TextView(context).apply {
            text = if (isRunning) "● RUNNING" else "○ STOPPED"
            textSize = 11f
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
            setTextColor(if (isRunning) theme.activeColor else theme.stopColor)
            setPadding(context.dp(10), context.dp(4), context.dp(10), context.dp(4))
            background = ThemeConfig.pillDrawable(
                Color.parseColor(if (isRunning) "#06361D" else "#330D1E"),
                context.dpF(50)
            )
        }

        headerRow.addView(nodeLabel)
        headerRow.addView(statusBadge)

        // Tappable URL row with an inline "Edit" hint
        val urlRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, context.dp(8), 0, context.dp(14))
            setOnClickListener { onEditUrl() }
        }

        val urlText = TextView(context).apply {
            text = url
            textSize = 14f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            typeface = theme.typeface
            setTextColor(Color.parseColor("#E2E8F0"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { setMargins(0, 0, context.dp(8), 0) }
        }

        val editHint = TextView(context).apply {
            text = "Edit"
            textSize = 12f
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
            setTextColor(theme.accentColor)
        }

        urlRow.addView(urlText)
        urlRow.addView(editHint)

        // Subtle 1dp divider between URL and buttons
        val divider = View(context).apply {
            setBackgroundColor(Color.parseColor("#1E293B"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                context.dp(1)
            ).apply { setMargins(0, 0, 0, context.dp(12)) }
        }

        // Equal-width button row with 8dp gaps between buttons
        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        fun buttonLayoutParams(endMarginDp: Int) = LinearLayout.LayoutParams(
            0,
            context.dp(40),
            1f
        ).apply { setMargins(0, 0, context.dp(endMarginDp), 0) }

        val buttonRadius = context.dpF(10)

        // Dim & disable Start when already running
        val startBtn = Button(context).apply {
            text = "Start"
            isAllCaps = false
            isEnabled = !isRunning
            alpha = if (isRunning) 0.4f else 1.0f
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
            textSize = 13f
            setTextColor(theme.textOnAccent)
            background = ThemeConfig.pillDrawable(theme.activeColor, buttonRadius)
            layoutParams = buttonLayoutParams(8)
            setOnClickListener { onStart() }
        }

        // Dim & disable Stop when already stopped
        val stopBtn = Button(context).apply {
            text = "Stop"
            isAllCaps = false
            isEnabled = isRunning
            alpha = if (!isRunning) 0.4f else 1.0f
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
            textSize = 13f
            setTextColor(Color.WHITE)
            background = ThemeConfig.pillDrawable(theme.stopColor, buttonRadius)
            layoutParams = buttonLayoutParams(8)
            setOnClickListener { onStop() }
        }

        val autoToggle = ToggleButton(context).apply {
            textOff = "Auto: Off"
            textOn = "Auto: On"
            isAllCaps = false
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
            textSize = 12f
            isChecked = isAutoStart
            setTextColor(
                if (isChecked && !theme.useWhiteTextOnAccent) Color.parseColor("#05050A")
                else Color.WHITE
            )
            background = ThemeConfig.pillDrawable(
                if (isChecked) theme.accentColor else Color.parseColor("#334155"),
                buttonRadius
            )
            layoutParams = buttonLayoutParams(0)
            setOnCheckedChangeListener { _, checked -> onToggleAuto(checked) }
        }

        btnRow.addView(startBtn)
        btnRow.addView(stopBtn)
        btnRow.addView(autoToggle)

        card.addView(headerRow)
        card.addView(urlRow)
        card.addView(divider)
        card.addView(btnRow)

        return card
    }
}

