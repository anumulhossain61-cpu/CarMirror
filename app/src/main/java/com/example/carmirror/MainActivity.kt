package com.example.carmirror

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.Formatter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.car.app.connection.CarConnection

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var carStateText: TextView

    private val screenCaptureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val serviceIntent = Intent(this, ScreenStreamService::class.java).apply {
                putExtra("RESULT_CODE", result.resultCode)
                putExtra("DATA", result.data)
            }
            startForegroundService(serviceIntent)
            statusText.text = "Streaming Active!\nConnect to IP: ${getLocalIpAddress()}:8888"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.BLUETOOTH_CONNECT), 101)
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }

        statusText = TextView(this).apply {
            text = "Ready. Phone IP: ${getLocalIpAddress()}"
            textSize = 18f
            setPadding(0, 0, 0, 24)
        }

        carStateText = TextView(this).apply {
            text = "Car Connection Status: Checking..."
            textSize = 14f
            setPadding(0, 0, 0, 48)
        }

        CarConnection(this).type.observe(this) { state ->
            carStateText.text = when (state) {
                CarConnection.CONNECTION_TYPE_PROJECTION -> "Car Status: Connected (Projection / Auto)"
                CarConnection.CONNECTION_TYPE_NATIVE -> "Car Status: Native Automotive Head Unit"
                else -> "Car Status: Waiting for Toyota Bridge / Bluetooth"
            }
        }

        val btnAccessibility = Button(this).apply {
            text = "1. Enable Touch Control (Accessibility)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val btnStart = Button(this).apply {
            text = "2. Start CarMirror Server"
            setOnClickListener {
                launchScreenCapture()
            }
        }

        val btnStop = Button(this).apply {
            text = "Stop Server"
            setOnClickListener {
                stopService(Intent(this, ScreenStreamService::class.java))
                statusText.text = "Server Stopped."
            }
        }

        layout.addView(statusText)
        layout.addView(carStateText)
        layout.addView(btnAccessibility)
        layout.addView(btnStart)
        layout.addView(btnStop)
        setContentView(layout)

        if (intent.getBooleanExtra("AUTO_TRIGGER", false)) {
            launchScreenCapture()
        }
    }

    private fun launchScreenCapture() {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        screenCaptureLauncher.launch(manager.createScreenCaptureIntent())
    }

    @Suppress("DEPRECATION")
    private fun getLocalIpAddress(): String {
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        return Formatter.formatIpAddress(wm.connectionInfo.ipAddress)
    }
}
