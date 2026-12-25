package com.example.webviewapp

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.View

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
// │  Holds the colors, font style, corner roundness, and     │
// │  whether Dashboard icons are turned on for a theme.      │
// └──────────────────────────────────────────────────────────┘
data class AppTheme(
    val headerTitle: String,
    val buttonLabel: String,
    val bgColor: Int,
    val cardColor: Int,
    val accentColor: Int,
    val activeColor: Int,
    val stopColor: Int,
    val typeface: Typeface,
    val cornerRadiusDp: Int,
    val useWhiteTextOnAccent: Boolean,
    val useDashboardIcons: Boolean = false
) {
    val textOnAccent: Int
        get() = if (useWhiteTextOnAccent) Color.WHITE else Color.parseColor("#05050A")
}

// ┌──────────────────────────────────────────────────────────┐
// │  THEME PRESETS & CARD STYLING                            │
// │  Stores all 4 visual themes (Neon, Slate, Server, Icons) │
// │  and draws rounded borders and pill-shaped buttons.      │
// └──────────────────────────────────────────────────────────┘
object ThemeConfig {

    private val themes = listOf(
        AppTheme(
            headerTitle = "// WEBVIEW HUD",
            buttonLabel = "UI: NEON",
            bgColor = Color.parseColor("#05050A"),
            cardColor = Color.parseColor("#0B0E17"),
            accentColor = Color.parseColor("#00F5D4"),
            activeColor = Color.parseColor("#00E676"),
            stopColor = Color.parseColor("#FF2A85"),
            typeface = Typeface.MONOSPACE,
            cornerRadiusDp = 16,
            useWhiteTextOnAccent = false,
            useDashboardIcons = false
        ),
        AppTheme(
            headerTitle = "Session Manager",
            buttonLabel = "UI: SLATE",
            bgColor = Color.parseColor("#0F172A"),
            cardColor = Color.parseColor("#1E293B"),
            accentColor = Color.parseColor("#3B82F6"),
            activeColor = Color.parseColor("#10B981"),
            stopColor = Color.parseColor("#EF4444"),
            typeface = Typeface.SANS_SERIF,
            cornerRadiusDp = 16,
            useWhiteTextOnAccent = true,
            useDashboardIcons = false
        ),
        AppTheme(
            headerTitle = "NODE CLUSTER",
            buttonLabel = "UI: SERVER",
            bgColor = Color.parseColor("#111318"),
            cardColor = Color.parseColor("#1A1D24"),
            accentColor = Color.parseColor("#F59E0B"),
            activeColor = Color.parseColor("#22C55E"),
            stopColor = Color.parseColor("#F43F5E"),
            typeface = Typeface.MONOSPACE,
            cornerRadiusDp = 8,
            useWhiteTextOnAccent = false,
            useDashboardIcons = false
        ),
        AppTheme(
            headerTitle = "⚡ WEBVIEW HUD",
            buttonLabel = "UI: ICONS",
            bgColor = Color.parseColor("#070B14"),
            cardColor = Color.parseColor("#111827"),
            accentColor = Color.parseColor("#38BDF8"),
            activeColor = Color.parseColor("#34D399"),
            stopColor = Color.parseColor("#FB7185"),
            typeface = Typeface.SANS_SERIF,
            cornerRadiusDp = 16,
            useWhiteTextOnAccent = false,
            useDashboardIcons = true
        )
    )

    fun get(index: Int): AppTheme = themes[index % themes.size]

    fun nextIndex(current: Int): Int = (current + 1) % themes.size

    // Draws a rounded card background with a colored outline
    fun styleCard(view: View, fillColor: Int, strokeColor: Int, cornerRadiusPx: Float) {
        view.background = GradientDrawable().apply {
            setColor(fillColor)
            setStroke(3, strokeColor)
            cornerRadius = cornerRadiusPx
        }
    }

    // Draws a smooth rounded pill shape for buttons and tabs
    fun pillDrawable(fillColor: Int, cornerRadiusPx: Float): GradientDrawable =
        GradientDrawable().apply {
            setColor(fillColor)
            cornerRadius = cornerRadiusPx
        }
}

