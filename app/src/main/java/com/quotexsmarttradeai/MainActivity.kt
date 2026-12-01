package com.quotexsmarttradeai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var permissionText: TextView

    private var pendingStart = false

    private val overlayPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) {
            if (pendingStart) {
                checkPermissionsAndStart()
            }
        }

    private val notificationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {
            startFloatingService()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createDashboard()
        updatePermissionStatus()
    }

    private fun createDashboard() {

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 24, 20, 20)
            setBackgroundColor(Color.rgb(7, 13, 27))
        }

        val scrollView = ScrollView(this)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val title = TextView(this).apply {
            text = "QUOTEX SMARTTRADE AI"
            textSize = 23f
            setTextColor(Color.rgb(0, 230, 220))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, 15, 0, 8)
        }

        val subtitle = TextView(this).apply {
            text = "YOUR PERSONAL CHART ANALYSIS ASSISTANT"
            textSize = 11f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 25)
        }

        val statusTitle = makeHeading("ASSISTANT STATUS")

        statusText = makeText("AI Assistant is currently stopped")

        permissionText = makeText("Checking permissions...")

        val startButton = makeButton(
            "START AI ASSISTANT",
            Color.rgb(0, 190, 180)
        )

        startButton.setOnClickListener {
            pendingStart = true
            checkPermissionsAndStart()
        }

        val stopButton = makeButton(
            "STOP AI ASSISTANT",
            Color.rgb(180, 55, 70)
        )

        stopButton.setOnClickListener {
            pendingStart = false
            stopFloatingService()
        }

        val featureTitle = makeHeading("AI FEATURES")

        val features = makeText(
            "• 1 Minute Chart Analysis\n\n" +
            "• 5 Minute Chart Analysis\n\n" +
            "• RSI 14 Indicator\n\n" +
            "• EMA 9 / EMA 21\n\n" +
            "• MACD Analysis\n\n" +
            "• Support & Resistance\n\n" +
            "• BUY BIAS / SELL BIAS / WAIT\n\n" +
            "• Signal History & Risk Information"
        )

        val safetyTitle = makeHeading("SAFETY MODE")

        val safety = makeText(
            "READ-ONLY ADVISORY MODE\n\n" +
            "This assistant does not place trades, " +
            "does not access your Quotex login and " +
            "does not control your account.\n\n" +
            "Chart reading will require your permission. " +
            "Signals will only be shown when sufficient " +
            "verified chart data is available."
        )

        content.addView(title)
        content.addView(subtitle)
        content.addView(statusTitle)
        content.addView(statusText)
        content.addView(permissionText)
        content.addView(startButton)
        content.addView(stopButton)
        content.addView(featureTitle)
        content.addView(features)
        content.addView(safetyTitle)
        content.addView(safety)

        scrollView.addView(content)
        root.addView(
            scrollView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        setContentView(root)
    }

    private fun makeHeading(value: String): TextView {
        return TextView(this).apply {
            text = value
            textSize = 16f
            setTextColor(Color.rgb(0, 230, 220))
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 22, 0, 10)
        }
    }

    private fun makeText(value: String): TextView {
        return TextView(this).apply {
            text = value
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(15, 15, 15, 15)
            background = roundedBackground(
                Color.rgb(19, 31, 52),
                14
            )
        }
    }

    private fun makeButton(
        value: String,
        color: Int
    ): Button {
        return Button(this).apply {
            text = value
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = roundedBackground(color, 14)
            isAllCaps = false

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )

            params.setMargins(0, 12, 0, 5)
            layoutParams = params
        }
    }

    private fun roundedBackground(
        color: Int,
        radius: Int
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.toFloat()
        }
    }

    private fun checkPermissionsAndStart() {

        if (!Settings.canDrawOverlays(this)) {
            statusText.text = "Overlay permission required"

            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )

            overlayPermissionLauncher.launch(intent)
            return
        }

        if (Build.VERSION.SDK_INT >= 33) {

            val permission = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            )

            if (permission != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(
                    Manifest.permission.POST_NOTIFICATIONS
                )
                return
            }
        }

        startFloatingService()
    }

    private fun startFloatingService() {

        if (!Settings.canDrawOverlays(this)) {
            statusText.text = "Overlay permission is not enabled"
            updatePermissionStatus()
            return
        }

        try {
            val intent = Intent(
                this,
                FloatingAssistantService::class.java
            )

            ContextCompat.startForegroundService(this, intent)

            statusText.text = "Starting AI Assistant..."

        } catch (e: Exception) {
            statusText.text =
                "Unable to start assistant: ${e.message}"
        }

        updatePermissionStatus()
    }

    private fun stopFloatingService() {

        val intent = Intent(
            this,
            FloatingAssistantService::class.java
        )

        stopService(intent)

        statusText.text = "AI Assistant stopped"
        updatePermissionStatus()
    }

    private fun updatePermissionStatus() {

        val overlay = Settings.canDrawOverlays(this)

        val notification =
            if (Build.VERSION.SDK_INT >= 33) {
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }

        permissionText.text =
            "Overlay Permission: " +
            (if (overlay) "ON" else "OFF") +
            "\nNotification Permission: " +
            (if (notification) "ON" else "OFF")
    }

    override fun onResume() {
        super.onResume()

        if (::permissionText.isInitialized) {
            updatePermissionStatus()
        }
    }
}

