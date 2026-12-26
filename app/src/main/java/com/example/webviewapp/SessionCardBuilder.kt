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
// │  Creates each Worker card on the Sessions tab with a     │
// │  compact "Logs" button in the header, live status badge, │
// │  Preview, Start/Reload, Stop, and Auto-Start controls.   │
// └──────────────────────────────────────────────────────────┘
object SessionCardBuilder {

    fun createCard(
        context: Context,
        workerName: String,
        url: String,
        status: NodeLoadStatus,
        isAutoStart: Boolean,
        theme: AppTheme,
        display: DisplayConfig,
        privacyMode: Boolean,
        onEditUrl: () -> Unit,
        onOpenLogs: () -> Unit,
        onPreview: () -> Unit,
        onStart: () -> Unit,
        onStop: () -> Unit,
        onToggleAuto: (Boolean) -> Unit
    ): LinearLayout {
        val isRunning = status != NodeLoadStatus.STOPPED
        val borderColor = when (status) {
            NodeLoadStatus.ONLINE -> theme.activeColor
            NodeLoadStatus.LOADING -> theme.accentColor
            NodeLoadStatus.ERROR -> theme.stopColor
            NodeLoadStatus.STOPPED -> Color.parseColor("#263042")
        }

        val padH = context.dp((16 * display.densityScale).toInt())
        val padV = context.dp((14 * display.densityScale).toInt())
        val gapBottom = context.dp((12 * display.densityScale).toInt())

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padH, padV, padH, padV)
            elevation = context.dpF(6)
            ThemeConfig.styleCard(
                this,
                theme.cardColor,
                borderColor,
                context.dpF(display.cornerRadiusDp)
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, gapBottom) }
        }

        // Top row: Custom Worker Name on the left, Logs pill + Status badge on the right
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val nameLabel = TextView(context).apply {
            text = workerName
            textSize = 14f * display.fontScale
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(theme.accentColor)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { setMargins(0, 0, context.dp(8), 0) }
        }

        val logsChip = TextView(context).apply {
            text = "Logs"
            textSize = 10.5f * display.fontScale
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#CBD5E1"))
            setPadding(context.dp(9), context.dp(4), context.dp(9), context.dp(4))
            background = ThemeConfig.pillDrawable(Color.parseColor("#1E293B"), context.dpF(50))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, context.dp(6), 0) }
            setOnClickListener { onOpenLogs() }
        }

        val (badgeText, badgeTextColor, badgeBgHex) = when (status) {
            NodeLoadStatus.ONLINE -> Triple("● ONLINE", theme.activeColor, "#06361D")
            NodeLoadStatus.LOADING -> Triple("⏳ LOADING", theme.accentColor, "#0F2942")
            NodeLoadStatus.ERROR -> Triple("⚠ ERROR", theme.stopColor, "#3B0D16")
            NodeLoadStatus.STOPPED -> Triple("○ STOPPED", theme.stopColor, "#330D1E")
        }

        val statusBadge = TextView(context).apply {
            text = badgeText
            textSize = 11f * display.fontScale
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(badgeTextColor)
            setPadding(context.dp(10), context.dp(4), context.dp(10), context.dp(4))
            background = GradientDrawable().apply {
                setColor(Color.parseColor(badgeBgHex))
                cornerRadius = context.dpF(50)
            }
        }

        headerRow.addView(nameLabel)
        headerRow.addView(logsChip)
        headerRow.addView(statusBadge)

        // Website URL (masked when Privacy Mode is on; tap anytime to edit)
        val urlText = TextView(context).apply {
            text = ThemeConfig.formatVisibleUrl(url, privacyMode)
            textSize = 13f * display.fontScale
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            typeface = display.typeface
            setTextColor(Color.parseColor("#CBD5E1"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, context.dp(6), 0, context.dp((12 * display.densityScale).toInt())) }
            setOnClickListener { onEditUrl() }
        }

        val divider = View(context).apply {
            setBackgroundColor(Color.parseColor("#1E293B"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                context.dp(1)
            ).apply { setMargins(0, 0, 0, context.dp((10 * display.densityScale).toInt())) }
        }

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val btnHeight = context.dp((38 * display.densityScale).toInt())
        fun buttonLayoutParams(endMarginDp: Int) = LinearLayout.LayoutParams(
            0,
            btnHeight,
            1f
        ).apply { setMargins(0, 0, context.dp(endMarginDp), 0) }

        val previewBtn = Button(context).apply {
            text = "Preview"
            isAllCaps = false
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            textSize = 11f * display.fontScale
            setTextColor(Color.WHITE)
            background = ThemeConfig.pillDrawable(Color.parseColor("#334155"), context.dpF(8))
            layoutParams = buttonLayoutParams(6)
            setOnClickListener { onPreview() }
        }

        val startBtn = Button(context).apply {
            text = if (isRunning) "Reload" else "Start"
            isAllCaps = false
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            textSize = 12f * display.fontScale
            setTextColor(theme.textOnAccent)
            background = ThemeConfig.pillDrawable(theme.activeColor, context.dpF(8))
            layoutParams = buttonLayoutParams(6)
            setOnClickListener { onStart() }
        }

        val stopBtn = Button(context).apply {
            text = "Stop"
            isAllCaps = false
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            textSize = 12f * display.fontScale
            setTextColor(Color.WHITE)
            background = ThemeConfig.pillDrawable(theme.stopColor, context.dpF(8))
            layoutParams = buttonLayoutParams(6)
            setOnClickListener { onStop() }
        }

        val autoToggle = ToggleButton(context).apply {
            textOff = "Auto: Off"
            textOn = "Auto: On"
            isAllCaps = false
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            textSize = 11f * display.fontScale
            isChecked = isAutoStart
            setTextColor(
                if (isChecked && !theme.useWhiteTextOnAccent) Color.parseColor("#05050A")
                else Color.WHITE
            )
            background = ThemeConfig.pillDrawable(
                if (isChecked) theme.accentColor else Color.parseColor("#334155"),
                context.dpF(8)
            )
            layoutParams = buttonLayoutParams(0)
            setOnCheckedChangeListener { _, checked -> onToggleAuto(checked) }
        }

        btnRow.addView(previewBtn)
        btnRow.addView(startBtn)
        btnRow.addView(stopBtn)
        btnRow.addView(autoToggle)

        card.addView(headerRow)
        card.addView(urlText)
        card.addView(divider)
        card.addView(btnRow)

        return card
    }
}
