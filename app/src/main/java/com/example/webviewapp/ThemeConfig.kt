package com.example.webviewapp

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.View

/**
 * Converts density-independent pixels (dp) to actual screen pixels.
 */
fun Context.dp(value: Int): Int =
    TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

/**
 * Converts density-independent pixels (dp) to float pixels (used for corner radii & elevation).
 */
fun Context.dpF(value: Int): Float =
    TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    )

/**
 * Defines the visual properties for a single UI theme.
 */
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
    val useWhiteTextOnAccent: Boolean
) {
    val textOnAccent: Int
        get() = if (useWhiteTextOnAccent) Color.WHITE else Color.parseColor("#05050A")
}

object ThemeConfig {

    // Available themes: 0 = Neon HUD, 1 = Soft Slate, 2 = Server Node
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
            useWhiteTextOnAccent = false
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
            useWhiteTextOnAccent = true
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
            useWhiteTextOnAccent = false
        )
    )

    fun get(index: Int): AppTheme = themes[index % themes.size]

    fun nextIndex(current: Int): Int = (current + 1) % themes.size

    /**
     * Applies a rounded background with a colored border to any card View.
     */
    fun styleCard(view: View, fillColor: Int, strokeColor: Int, cornerRadiusPx: Float) {
        view.background = GradientDrawable().apply {
            setColor(fillColor)
            setStroke(3, strokeColor)
            cornerRadius = cornerRadiusPx
        }
    }

    /**
     * Creates a rounded pill drawable for buttons and badges.
     */
    fun pillDrawable(fillColor: Int, cornerRadiusPx: Float): GradientDrawable =
        GradientDrawable().apply {
            setColor(fillColor)
            cornerRadius = cornerRadiusPx
        }
}

