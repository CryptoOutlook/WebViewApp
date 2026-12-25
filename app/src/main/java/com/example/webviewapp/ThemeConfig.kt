package com.example.webviewapp

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.View
import androidx.core.content.res.ResourcesCompat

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
// │  DISPLAY & FONT SETTINGS                                 │
// │  Holds your chosen Font Size, Display Density, Card      │
// │  Shape, and Font Family (including Ubuntu).              │
// └──────────────────────────────────────────────────────────┘
data class DisplayConfig(
    val fontScale: Float,
    val densityScale: Float,
    val cornerRadiusDp: Int,
    val typeface: Typeface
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
// │  THEME PRESETS, FONTS & CARD STYLING                     │
// │  Stores all 4 visual themes, loads Ubuntu or UI fonts,   │
// │  and draws rounded cards & ripple-enabled pill buttons.  │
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

    // Builds the combined DisplayConfig from your saved Settings
    fun getDisplayConfig(context: Context, storage: SessionStorage, theme: AppTheme): DisplayConfig {
        val fontScale = when (storage.getFontSizeIndex()) {
            0 -> 0.85f
            2 -> 1.15f
            else -> 1.0f
        }
        val densityScale = when (storage.getDisplayDensityIndex()) {
            0 -> 0.78f
            2 -> 1.22f
            else -> 1.0f
        }
        val cornerRadiusDp = when (storage.getCardShapeIndex()) {
            1 -> 4
            2 -> 16
            3 -> 24
            else -> theme.cornerRadiusDp
        }
        val typeface = resolveTypeface(context, storage.getFontFamilyIndex(), theme.typeface)
        return DisplayConfig(fontScale, densityScale, cornerRadiusDp, typeface)
    }

    // Loads Ubuntu (if placed in res/font/ubuntu_regular.ttf) or clean built-in UI fonts
    fun resolveTypeface(context: Context, fontIndex: Int, fallback: Typeface): Typeface {
        return when (fontIndex) {
            1 -> loadUbuntuFont(context)
            2 -> Typeface.SANS_SERIF
            3 -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
            4 -> Typeface.MONOSPACE
            else -> fallback
        }
    }

    private fun loadUbuntuFont(context: Context): Typeface {
        val resId = context.resources.getIdentifier("ubuntu_regular", "font", context.packageName)
        if (resId != 0) {
            try {
                ResourcesCompat.getFont(context, resId)?.let { return it }
            } catch (_: Exception) {
            }
        }
        return Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    // Masks full URLs when Privacy Mode is turned on
    fun formatVisibleUrl(url: String, privacyMode: Boolean): String {
        if (!privacyMode) return url
        return try {
            val host = android.net.Uri.parse(url).host
            if (!host.isNullOrBlank()) "$host/••••••" else "••••••••"
        } catch (_: Exception) {
            "••••••••"
        }
    }

    // Draws a rounded card background with a colored outline
    fun styleCard(view: View, fillColor: Int, strokeColor: Int, cornerRadiusPx: Float) {
        view.background = GradientDrawable().apply {
            setColor(fillColor)
            setStroke(3, strokeColor)
            cornerRadius = cornerRadiusPx
        }
    }

    // Draws a rounded button with a semi-transparent ripple effect on tap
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
