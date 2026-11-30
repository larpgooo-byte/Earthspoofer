package com.example.earthspoofer

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var locationManager: LocationManager

    private var targetLat = 37.7749
    private var targetLng = -122.4194
    private var isSpoofing = false

    private val handler = Handler(Looper.getMainLooper())
    private val spoofRunnable = object : Runnable {
        override fun run() {
            if (isSpoofing) {
                pushMockLocation(targetLat, targetLng)
                handler.postDelayed(this, 1000L)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        ActivityCompat.requestPermissions(
            this,
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
            100
        )

        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager

        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            webChromeClient = WebChromeClient()
            webViewClient = WebViewClient()
            addJavascriptInterface(MockGpsBridge(), "AndroidBridge")
            loadUrl("file:///android_asset/index.html")
        }

        setContentView(webView)
    }

    inner class MockGpsBridge {
        @JavascriptInterface
        fun updateCoordinates(lat: Double, lng: Double) {
            targetLat = lat
            targetLng = lng
        }

        @JavascriptInterface
        fun startSpoofing(lat: Double, lng: Double): Boolean {
            targetLat = lat
            targetLng = lng
            var success = false
            runOnUiThread {
                try {
                    if (locationManager.getProvider(LocationManager.GPS_PROVIDER) != null) {
                        try {
                            locationManager.removeTestProvider(LocationManager.GPS_PROVIDER)
                        } catch (_: Exception) {}
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        locationManager.addTestProvider(
                            LocationManager.GPS_PROVIDER,
                            false, false, false, false, true, true, true,
                            ProviderProperties.POWER_USAGE_LOW,
                            ProviderProperties.ACCURACY_FINE
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        locationManager.addTestProvider(
                            LocationManager.GPS_PROVIDER,
                            false, false, false, false, true, true, true,
                            1, 1
                        )
                    }
                    locationManager.setTestProviderEnabled(LocationManager.GPS_PROVIDER, true)
                    isSpoofing = true
                    handler.removeCallbacks(spoofRunnable)
                    handler.post(spoofRunnable)
                    success = true
                } catch (e: SecurityException) {
                    Toast.makeText(
                        this@MainActivity,
                        "Select 'Earth Spoofer' in Developer Options > Select mock location app!",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            return true
        }

        @JavascriptInterface
        fun stopSpoofing() {
            runOnUiThread {
                isSpoofing = false
                handler.removeCallbacks(spoofRunnable)
                try {
                    locationManager.removeTestProvider(LocationManager.GPS_PROVIDER)
                } catch (_: Exception) {}
            }
        }
    }

    private fun pushMockLocation(lat: Double, lng: Double) {
        val mockLocation = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = lat
            longitude = lng
            altitude = 12.0
            time = System.currentTimeMillis()
            accuracy = 3.0f
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        }
        try {
            locationManager.setTestProviderLocation(LocationManager.GPS_PROVIDER, mockLocation)
        } catch (_: Exception) {}
    }
}
