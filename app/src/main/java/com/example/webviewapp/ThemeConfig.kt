package com.example.webviewapp

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.View
import android.content.res.ColorStateList import android.graphics.drawable.Drawable import android.graphics.drawable.RippleDrawable

// ┌──────────────────────────────────────────────────────────┐
// │  SCREEN SIZE HELPERS                                     │
// │  Converts standard "dp" measurements into exact pixels   │
// │  so cards and buttons look sharp on every phone screen.  │
// └──────────────────────────────────────────────────────────┘
fun Context.dp(value: Int): Int =
    TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

fun Context.dpF(value: Int): Float =
    TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    )

// ┌──────────────────────────────────────────────────────────┐
// │  THEME BLUEPRINT                                         │
// │  Holds the colors, font style, and corner roundness for  │
// │  a theme while keeping the app name "WebPulse" unified.  │
// └──────────────────────────────────────────────────────────┘
data class AppTheme(
    val themeName: String,
    val bgColor: Int,
    val cardColor: Int,
    val accentColor: Int,
    val activeColor: Int,
    val stopColor: Int,
    val typeface: Typeface,
    val cornerRadiusDp: Int,
    val useWhiteTextOnAccent: Boolean
) {
    val textOnAccent: Int
        get() = if (useWhiteTextOnAccent) Color.WHITE else Color.parseColor("#05050A")
}

// ┌──────────────────────────────────────────────────────────┐
// │  THEME PRESETS & CARD STYLING                            │
// │  Stores all 4 visual themes (Neon, Slate, Server, Sky)   │
// │  and draws rounded borders and pill-shaped buttons.      │
// └──────────────────────────────────────────────────────────┘
object ThemeConfig {

    const val APP_TITLE = "WebPulse"

    val themes = listOf(
        AppTheme(
            themeName = "Neon HUD",
            bgColor = Color.parseColor("#05050A"),
            cardColor = Color.parseColor("#0B0E17"),
            accentColor = Color.parseColor("#00F5D4"),
            activeColor = Color.parseColor("#00E676"),
            stopColor = Color.parseColor("#FF2A85"),
            typeface = Typeface.MONOSPACE,
            cornerRadiusDp = 16,
            useWhiteTextOnAccent = false
        ),
        AppTheme(
            themeName = "Soft Slate",
            bgColor = Color.parseColor("#0F172A"),
            cardColor = Color.parseColor("#1E293B"),
            accentColor = Color.parseColor("#3B82F6"),
            activeColor = Color.parseColor("#10B981"),
            stopColor = Color.parseColor("#EF4444"),
            typeface = Typeface.SANS_SERIF,
            cornerRadiusDp = 16,
            useWhiteTextOnAccent = true
        ),
        AppTheme(
            themeName = "Server Amber",
            bgColor = Color.parseColor("#111318"),
            cardColor = Color.parseColor("#1A1D24"),
            accentColor = Color.parseColor("#F59E0B"),
            activeColor = Color.parseColor("#22C55E"),
            stopColor = Color.parseColor("#F43F5E"),
            typeface = Typeface.MONOSPACE,
            cornerRadiusDp = 8,
            useWhiteTextOnAccent = false
        ),
        AppTheme(
            themeName = "Sky Pulse",
            bgColor = Color.parseColor("#070B14"),
            cardColor = Color.parseColor("#111827"),
            accentColor = Color.parseColor("#38BDF8"),
            activeColor = Color.parseColor("#34D399"),
            stopColor = Color.parseColor("#FB7185"),
            typeface = Typeface.SANS_SERIF,
            cornerRadiusDp = 16,
            useWhiteTextOnAccent = false
        )
    )

    fun get(index: Int): AppTheme = themes[index.coerceIn(0, themes.lastIndex)]

    // Draws a rounded card background with a colored outline
    fun styleCard(view: View, fillColor: Int, strokeColor: Int, cornerRadiusPx: Float) {
        view.background = GradientDrawable().apply {
            setColor(fillColor)
            setStroke(3, strokeColor)
            cornerRadius = cornerRadiusPx
        }
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │ PILL BUTTON DRAWABLE (WITH TAP FEEDBACK)                 │
    // │ Draws a rounded button with a semi-transparent ripple    │
    // │ effect whenever you press it.                            |
    // └──────────────────────────────────────────────────────────┘
    fun pillDrawable(fillColor: Int, cornerRadiusPx: Float): Drawable {
        val content = GradientDrawable().apply {
            setColor(fillColor)
            cornerRadius = cornerRadiusPx
            }
        val mask = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = cornerRadiusPx
            }
        val pressHighlight = ColorStateList.valueOf(Color.argb(85, 255, 255, 255))
        return RippleDrawable(pressHighlight, content, mask)
    }
}

