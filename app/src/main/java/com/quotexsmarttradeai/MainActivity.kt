
package com.quotexsmarttradeai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var permissionText: TextView
    private lateinit var chartAnalysisText: TextView
    private lateinit var signalAnalysisText: TextView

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

    private val screenCaptureLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            if (result.resultCode == RESULT_OK && result.data != null) {
                try {
                    val serviceIntent = Intent(
                        this,
                        ScreenCaptureService::class.java
                    ).apply {
                        putExtra(
                            ScreenCaptureService.EXTRA_RESULT_CODE,
                            result.resultCode
                        )
                        putExtra(
                            ScreenCaptureService.EXTRA_RESULT_DATA,
                            result.data
                        )
                    }

                    ContextCompat.startForegroundService(
                        this,
                        serviceIntent
                    )

                    statusText.text = "Screen capture starting..."

                } catch (e: Exception) {
                    statusText.text =
                        "Screen capture error: ${e.message}"
                }

            } else {
                statusText.text =
                    "Screen capture permission was not granted"
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        createDashboard()
        updatePermissionStatus()
        observeChartAnalysis()
        observeSignalAnalysis()
    }

    private fun observeChartAnalysis() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                ChartAnalysisRepository.state.collect { state ->

                    val reasons = if (state.reasons.isEmpty()) {
                        "No additional information"
                    } else {
                        state.reasons.joinToString(
                            separator = "\n• ",
                            prefix = "• "
                        )
                    }

                    val updated = state.lastUpdated?.let {
                        "Last update: ${formatTime(it)}"
                    } ?: "Waiting for first reading"

                    chartAnalysisText.text =
                        "SCREEN TEXT READING\n\n" +
                        "${state.status}\n\n" +
                        "OCR status: " +
                        (if (state.isUsable) {
                            "PRELIMINARY ONLY"
                        } else {
                            "NOT VERIFIED"
                        }) +
                        "\n\n$reasons\n\n$updated\n\n" +
                        "Note: OCR text is not verified OHLC candle data."
                }
            }
        }
    }

    private fun observeSignalAnalysis() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                SignalAnalysisRepository.state.collect { state ->

                    val signal = state.signal

                    val signalText = if (
                        state.isDataValid && signal != null
                    ) {
                        signal.direction.name
                    } else {
                        "WAIT - NO VERIFIED SIGNAL"
                    }

                    val indicatorText = if (
                        state.isDataValid && signal != null
                    ) {
                        val indicators = signal.indicators

                        "EMA 9: ${formatValue(indicators.ema9)}\n" +
                        "EMA 21: ${formatValue(indicators.ema21)}\n" +
                        "RSI 14: ${formatValue(indicators.rsi14)}\n" +
                        "MACD: ${formatValue(indicators.macd)}\n" +
                        "MACD Signal: ${formatValue(indicators.macdSignal)}"
                    } else {
                        "Indicators will appear after verified candle data is received."
                    }

                    val reasons = if (
                        state.isDataValid &&
                        signal != null &&
                        signal.reasons.isNotEmpty()
                    ) {
                        signal.reasons.joinToString(
                            separator = "\n• ",
                            prefix = "• "
                        )
                    } else {
                        "• ${state.status}"
                    }

                    val updated = state.lastUpdated?.let {
                        formatTime(it)
                    } ?: "Not updated"

                    signalAnalysisText.text =
                        "SIGNAL ENGINE STATUS\n\n" +
                        "Timeframe: ${state.timeframe.label}\n" +
                        "Candles received: ${state.candleCount}\n" +
                        "Data validation: " +
                        (if (state.isDataValid) "VALID" else "NOT VALIDATED") +
                        "\n\nSIGNAL\n$signalText\n\n" +
                        "ENGINE MESSAGE\n${state.status}\n\n" +
                        "INDICATORS\n$indicatorText\n\n" +
                        "ANALYSIS REASONS\n$reasons\n\n" +
                        "Last update: $updated\n\n" +
                        "No automatic trading. No guaranteed signals."
                }
            }
        }
    }

    private fun formatValue(value: Double?): String {
        return value?.let {
            if (it.isFinite()) {
                String.format(Locale.US, "%.5f", it)
            } else {
                "Unavailable"
            }
        } ?: "Unavailable"
    }

    private fun formatTime(timestamp: Long): String {
        return SimpleDateFormat(
            "HH:mm:ss",
            Locale.getDefault()
        ).format(Date(timestamp))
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

        statusText = makeText(
            "AI Assistant is currently stopped"
        )

        permissionText = makeText(
            "Checking permissions..."
        )

        chartAnalysisText = makeText(
            "SCREEN TEXT READING\n\nWaiting for chart data..."
        )

        signalAnalysisText = makeText(
            "SIGNAL ENGINE STATUS\n\nWaiting for verified candle data..."
        )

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
            stopService(
                Intent(this, FloatingAssistantService::class.java)
            )
            statusText.text = "AI Assistant stopped"
        }

        val captureTitle = makeHeading("SCREEN READING")

        val captureInfo = makeText(
            "Read the visible Quotex chart only after " +
            "you approve Android screen sharing."
        )

        val startCaptureButton = makeButton(
            "START SCREEN READING",
            Color.rgb(0, 135, 190)
        )

        startCaptureButton.setOnClickListener {
            requestScreenCapture()
        }

        val stopCaptureButton = makeButton(
            "STOP SCREEN READING",
            Color.rgb(180, 55, 70)
        )

        stopCaptureButton.setOnClickListener {
            stopService(
                Intent(this, ScreenCaptureService::class.java)
            )
            statusText.text = "Screen reading stopped"
        }

        val analysisTitle = makeHeading("SCREEN TEXT ANALYSIS")

        val signalTitle = makeHeading("TECHNICAL SIGNAL ENGINE")

        val featureTitle = makeHeading("AI FEATURES")

        val features = makeText(
            "• 1 Minute Chart Analysis\n\n" +
            "• 5 Minute Chart Analysis\n\n" +
            "• RSI 14 Indicator\n\n" +
            "• EMA 9 / EMA 21\n\n" +
            "• MACD Analysis\n\n" +
            "• Support & Resistance - pending integration\n\n" +
            "• Candlestick Patterns - pending integration\n\n" +
            "• BUY BIAS / SELL BIAS / WAIT\n\n" +
            "• Signal History - pending integration\n\n" +
            "• Outcome Tracker - pending integration"
        )

        val safetyTitle = makeHeading("SAFETY MODE")

        val safety = makeText(
            "READ-ONLY ADVISORY MODE\n\n" +
            "No automatic trades. No Quotex login access. " +
            "No account control.\n\n" +
            "Screen sharing is controlled by Android. " +
            "Signals will only be shown when sufficient " +
            "verified candle data is available."
        )

        content.addView(title)
        content.addView(subtitle)

        content.addView(makeHeading("ASSISTANT STATUS"))
        content.addView(statusText)
        content.addView(permissionText)

        content.addView(startButton)
        content.addView(stopButton)

        content.addView(captureTitle)
        content.addView(captureInfo)
        content.addView(startCaptureButton)
        content.addView(stopCaptureButton)

        content.addView(analysisTitle)
        content.addView(chartAnalysisText)

        content.addView(signalTitle)
        content.addView(signalAnalysisText)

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

    private fun requestScreenCapture() {

        try {
            val manager = getSystemService(
                MEDIA_PROJECTION_SERVICE
            ) as MediaProjectionManager

            screenCaptureLauncher.launch(
                manager.createScreenCaptureIntent()
            )

        } catch (e: Exception) {
            statusText.text =
                "Unable to request screen capture: ${e.message}"
        }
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
