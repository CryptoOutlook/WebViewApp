package com.example.webviewapp

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import java.net.HttpURLConnection
import java.net.URL

// ┌──────────────────────────────────────────────────────────┐
// │  NETWORK MODE OPTIONS                                    │
// │  The three internet modes you can choose on the          │
// │  Dashboard: Automatic (Any), Wi-Fi only, or Mobile only. │
// └──────────────────────────────────────────────────────────┘
enum class NetworkMode(val label: String) {
    ANY("Any"),
    WIFI_ONLY("Wi-Fi"),
    MOBILE_ONLY("Mobile")
}

// ┌──────────────────────────────────────────────────────────┐
// │  NETWORK MANAGER                                         │
// │  Controls which internet connection the entire app uses  │
// │  (even forcing Mobile Data while Wi-Fi is connected)     │
// │  and runs the Ping & Download Speed Test on demand.      │
// └──────────────────────────────────────────────────────────┘
class NetworkManager(context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var activeCallback: ConnectivityManager.NetworkCallback? = null
    var currentStatusText: String = "Checking..."
        private set

    // ┌──────────────────────────────────────────────────────────┐
    // │  APPLY NETWORK MODE                                      │
    // │  Tells Android to route all app traffic through Any,     │
    // │  Wi-Fi only, or Mobile Data only.                        │
    // └──────────────────────────────────────────────────────────┘
    fun applyMode(mode: NetworkMode, onStatusChanged: (String) -> Unit) {
        unregisterCallback()

        if (mode == NetworkMode.ANY) {
            connectivityManager.bindProcessToNetwork(null)
            currentStatusText = getDefaultTransportLabel()
            onStatusChanged(currentStatusText)
            return
        }

        val transport = if (mode == NetworkMode.WIFI_ONLY) {
            NetworkCapabilities.TRANSPORT_WIFI
        } else {
            NetworkCapabilities.TRANSPORT_CELLULAR
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addTransportType(transport)
            .build()

        currentStatusText = if (mode == NetworkMode.WIFI_ONLY) {
            "Connecting Wi-Fi..."
        } else {
            "Connecting Mobile..."
        }
        onStatusChanged(currentStatusText)

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                connectivityManager.bindProcessToNetwork(network)
                val label = if (mode == NetworkMode.WIFI_ONLY) {
                    "Wi-Fi Only (Bound)"
                } else {
                    "Mobile Only (Bound)"
                }
                currentStatusText = label
                mainHandler.post { onStatusChanged(label) }
            }

            override fun onLost(network: Network) {
                connectivityManager.bindProcessToNetwork(null)
                val label = if (mode == NetworkMode.WIFI_ONLY) {
                    "Wi-Fi Lost"
                } else {
                    "Mobile Data Lost"
                }
                currentStatusText = label
                mainHandler.post { onStatusChanged(label) }
            }

            override fun onUnavailable() {
                connectivityManager.bindProcessToNetwork(null)
                val label = if (mode == NetworkMode.WIFI_ONLY) {
                    "Wi-Fi Unavailable"
                } else {
                    "Mobile Data Unavailable"
                }
                currentStatusText = label
                mainHandler.post { onStatusChanged(label) }
            }
        }

        activeCallback = callback
        try {
            connectivityManager.requestNetwork(request, callback, 6000)
        } catch (e: SecurityException) {
            currentStatusText = "Permission missing"
            onStatusChanged(currentStatusText)
        }
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  CHECK CURRENT CONNECTION                                │
    // │  Reads whether the phone is currently using Wi-Fi,       │
    // │  Mobile Data, Ethernet, or is Offline.                   │
    // └──────────────────────────────────────────────────────────┘
    fun getDefaultTransportLabel(): String {
        val network = connectivityManager.activeNetwork ?: return "Offline"
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return "Offline"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi (Auto)"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile (Auto)"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet (Auto)"
            else -> "Connected"
        }
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  RUN SPEED TEST                                          │
    // │  1. Pings a fast server to measure response time (ms).   │
    // │  2. Downloads a small 2 MB test file to calculate speed  │
    // │     in Mbps using whichever network mode is active.      │
    // └──────────────────────────────────────────────────────────┘
    fun runSpeedTest(onResult: (pingMs: Long, mbps: Double, error: String?) -> Unit) {
        Thread {
            try {
                val boundNetwork = connectivityManager.boundNetworkForProcess

                val pingStart = System.nanoTime()
                val pingUrl = URL("https://www.google.com/generate_204")
                val pingConn = (boundNetwork?.openConnection(pingUrl) ?: pingUrl.openConnection()) as HttpURLConnection
                pingConn.connectTimeout = 5000
                pingConn.readTimeout = 5000
                pingConn.requestMethod = "HEAD"
                pingConn.connect()
                pingConn.responseCode
                pingConn.disconnect()
                val pingMs = ((System.nanoTime() - pingStart) / 1_000_000L).coerceAtLeast(1L)

                val dlUrl = URL("https://speed.cloudflare.com/__down?bytes=2000000")
                val dlConn = (boundNetwork?.openConnection(dlUrl) ?: dlUrl.openConnection()) as HttpURLConnection
                dlConn.connectTimeout = 8000
                dlConn.readTimeout = 8000

                val dlStart = System.nanoTime()
                var totalBytes = 0L
                val buffer = ByteArray(8192)
                dlConn.inputStream.use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        totalBytes += read
                    }
                }
                dlConn.disconnect()

                val elapsedSec = ((System.nanoTime() - dlStart) / 1_000_000_000.0).coerceAtLeast(0.01)
                val mbps = (totalBytes * 8.0) / (elapsedSec * 1_000_000.0)

                mainHandler.post { onResult(pingMs, mbps, null) }
            } catch (e: Exception) {
                mainHandler.post { onResult(0L, 0.0, e.message ?: "Test failed") }
            }
        }.start()
    }

    // ┌──────────────────────────────────────────────────────────┐
    // │  CLEAN UP ON APP EXIT                                    │
    // │  Releases the custom network request and returns the     │
    // │  phone to normal automatic internet routing.             │
    // └──────────────────────────────────────────────────────────┘
    fun release() {
        unregisterCallback()
        connectivityManager.bindProcessToNetwork(null)
    }

    private fun unregisterCallback() {
        activeCallback?.let {
            try {
                connectivityManager.unregisterNetworkCallback(it)
            } catch (_: Exception) {
            }
        }
        activeCallback = null
    }
}

