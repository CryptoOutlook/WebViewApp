package com.example.webviewapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val prefs = getSharedPreferences("WebViewPrefs", MODE_PRIVATE)
        val urlInput = findViewById<EditText>(R.id.urlInput)
        urlInput.setText(prefs.getString("saved_url", "https://example.com"))

        findViewById<Button>(R.id.startBtn).setOnClickListener {
            var url = urlInput.text.toString().trim()
            if (!url.startsWith("http://") && !url.startsWith("https://")) url = "https://$url"
            prefs.edit().putString("saved_url", url).apply()

            val intent = Intent(this, WebViewBackgroundService::class.java).apply { putExtra("TARGET_URL", url) }
            ContextCompat.startForegroundService(this, intent)
            Toast.makeText(this, "Running in background", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.stopBtn).setOnClickListener {
            stopService(Intent(this, WebViewBackgroundService::class.java))
            Toast.makeText(this, "Background service stopped", Toast.LENGTH_SHORT).show()
        }
    }
}
