package com.example.webviewapp

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

// ┌──────────────────────────────────────────────────────────┐
// │  INTERACTIVE PREVIEW SCREEN                              │
// │  Opens a visible browser window for any worker so you    │
// │  can sign into accounts, solve CAPTCHAs, or verify the   │
// │  page. Also follows your Font & Keep Screen On settings. │
// └──────────────────────────────────────────────────────────┘
class PreviewActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_WORKER_NAME = "WORKER_NAME"
        const val EXTRA_URL = "TARGET_URL"
        const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
    }

    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val storage = SessionStorage(this)
        val theme = ThemeConfig.get(storage.getThemeIndex())
        val display = ThemeConfig.getDisplayConfig(this, storage, theme)
        val workerName = intent.getStringExtra(EXTRA_WORKER_NAME) ?: "Worker"
        val targetUrl = intent.getStringExtra(EXTRA_URL) ?: "https://example.com"

        if (storage.getKeepScreenOn()) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.bgColor)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val sys = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(sys.left, sys.top, sys.right, sys.bottom)
            insets
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(theme.cardColor)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        val backBtn = Button(this).apply {
            text = "←"
            textSize = 16f
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = ThemeConfig.pillDrawable(Color.parseColor("#1E293B"), dpF(8))
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(38))
                .apply { setMargins(0, 0, dp(10), 0) }
            setOnClickListener { finish() }
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { setMargins(0, 0, dp(8), 0) }
        }

        val nameView = TextView(this).apply {
            text = workerName
            textSize = 14f * display.fontScale
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(theme.accentColor)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }

        val urlView = TextView(this).apply {
            text = ThemeConfig.formatVisibleUrl(targetUrl, storage.getPrivacyMode())
            textSize = 11f * display.fontScale
            typeface = display.typeface
            setTextColor(Color.parseColor("#94A3B8"))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }

        titleCol.addView(nameView)
        titleCol.addView(urlView)

        val reloadBtn = Button(this).apply {
            text = "↻"
            textSize = 16f
            typeface = Typeface.create(display.typeface, Typeface.BOLD)
            setTextColor(theme.textOnAccent)
            background = ThemeConfig.pillDrawable(theme.accentColor, dpF(8))
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(38))
            setOnClickListener { webView.reload() }
        }

        topBar.addView(backBtn)
        topBar.addView(titleCol)
        topBar.addView(reloadBtn)

        val progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(3)
            )
        }

        webView = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            if (storage.getDesktopMode()) {
                settings.userAgentString = DESKTOP_USER_AGENT
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
            }
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    val visible = url ?: targetUrl
                    urlView.text = ThemeConfig.formatVisibleUrl(visible, storage.getPrivacyMode())
                    CookieManager.getInstance().flush()
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progressBar.progress = newProgress
                }
            }
        }

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        root.addView(topBar)
        root.addView(progressBar)
        root.addView(webView)
        setContentView(root)

        webView.loadUrl(targetUrl)
    }

    override fun onDestroy() {
        CookieManager.getInstance().flush()
        webView.stopLoading()
        webView.destroy()
        super.onDestroy()
    }
}
