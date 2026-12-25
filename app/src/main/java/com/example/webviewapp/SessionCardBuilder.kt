package com.example.webviewapp

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.ToggleButton

// ┌──────────────────────────────────────────────────────────┐
// │  SESSION CARD BUILDER                                    │
// │  Creates each individual Node card on the Sessions tab,  │
// │  complete with status badge, clickable URL, Start/Stop   │
// │  buttons, and the Auto-Start toggle.                     │
// └──────────────────────────────────────────────────────────┘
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
        // Outer card box with shadow and colored border when running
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

        // Top row: Node title on the left, Running/Stopped pill on the right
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
            background = GradientDrawable().apply {
                setColor(Color.parseColor(if (isRunning) "#06361D" else "#330D1E"))
                cornerRadius = context.dpF(50)
            }
        }

        headerRow.addView(nodeLabel)
        headerRow.addView(statusBadge)

        // Website URL (tap it anytime to edit this node's link)
        val urlText = TextView(context).apply {
            text = url
            textSize = 14f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            typeface = theme.typeface
            setTextColor(Color.parseColor("#E2E8F0"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, context.dp(8), 0, context.dp(14)) }
            setOnClickListener { onEditUrl() }
        }

        // Thin divider line above the action buttons
        val divider = View(context).apply {
            setBackgroundColor(Color.parseColor("#1E293B"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                context.dp(1)
            ).apply { setMargins(0, 0, 0, context.dp(12)) }
        }

        // Equal-width row for Start, Stop, and Auto-Start buttons
        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        fun buttonLayoutParams(endMarginDp: Int) = LinearLayout.LayoutParams(
            0,
            context.dp(40),
            1f
        ).apply { setMargins(0, 0, context.dp(endMarginDp), 0) }

        val startBtn = Button(context).apply {
            text = "Start"
            isAllCaps = false
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
            textSize = 13f
            setTextColor(theme.textOnAccent)
            background = pillDrawable(context, theme.activeColor)
            layoutParams = buttonLayoutParams(8)
            setOnClickListener { onStart() }
        }

        val stopBtn = Button(context).apply {
            text = "Stop"
            isAllCaps = false
            typeface = Typeface.create(theme.typeface, Typeface.BOLD)
            textSize = 13f
            setTextColor(Color.WHITE)
            background = pillDrawable(context, theme.stopColor)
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
            background = pillDrawable(
                context,
                if (isChecked) theme.accentColor else Color.parseColor("#334155")
            )
            layoutParams = buttonLayoutParams(0)
            setOnCheckedChangeListener { _, checked -> onToggleAuto(checked) }
        }

        btnRow.addView(startBtn)
        btnRow.addView(stopBtn)
        btnRow.addView(autoToggle)

        card.addView(headerRow)
        card.addView(urlText)
        card.addView(divider)
        card.addView(btnRow)

        return card
    }

    private fun pillDrawable(context: Context, fillColor: Int) = GradientDrawable().apply {
        setColor(fillColor)
        cornerRadius = context.dpF(10)
    }
}

