
package com.quotexsmarttradeai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import android.provider.Settings
import android.content.pm.ServiceInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class FloatingAssistantService : Service() {

    companion object {
        const val CHANNEL_ID = "quotex_ai_assistant"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.quotexsmarttradeai.STOP_ASSISTANT"
    }

    private lateinit var wm: WindowManager

    private var bubble: TextView? = null
    private var panel: LinearLayout? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    private var statusLabel: TextView? = null
    private var qualityLabel: TextView? = null
    private var reasonsLabel: TextView? = null
    private var updatedLabel: TextView? = null

    private val serviceScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val cyan = 0xFF00E5F0.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val muted = 0xFF9BB5C9.toInt()
    private val yellow = 0xFFFFD54F.toInt()

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    private fun overlayType(): Int {
        return if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Quotex AI Assistant",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Floating chart analysis assistant"
            }

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)

        val pendingIntent = PendingIntent.getActivity(
            this,
            1,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(
            this,
            FloatingAssistantService::class.java
        ).apply {
            action = ACTION_STOP
        }

        val stopPendingIntent = PendingIntent.getService(
            this,
            2,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Quotex SmartTradeAI")
            .setContentText("Floating AI Assistant is running")
            .setContentIntent(pendingIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "STOP",
                stopPendingIntent
            )
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun startAsForeground() {
        createNotificationChannel()

        val notification = buildNotification()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onCreate() {
        super.onCreate()

        wm = getSystemService(WINDOW_SERVICE) as WindowManager

        observeChartAnalysis()
    }

    private fun observeChartAnalysis() {
        serviceScope.launch {
            ChartAnalysisRepository.state.collect { state ->

                statusLabel?.text = state.status

                qualityLabel?.text =
                    if (state.isUsable) {
                        "DATA QUALITY: PRELIMINARY"
                    } else {
                        "DATA QUALITY: NOT VERIFIED"
                    }

                reasonsLabel?.text =
                    if (state.reasons.isEmpty()) {
                        "No additional information"
                    } else {
                        state.reasons.joinToString(
                            separator = "\n• ",
                            prefix = "• "
                        )
                    }

                updatedLabel?.text =
                    state.lastUpdated?.let {
                        "Updated: ${
                            java.text.SimpleDateFormat(
                                "HH:mm:ss",
                                java.util.Locale.getDefault()
                            ).format(java.util.Date(it))
                        }"
                    } ?: "Waiting for chart reading"
            }
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        try {
            startAsForeground()

            if (!Settings.canDrawOverlays(this)) {
                stopSelf()
                return START_NOT_STICKY
            }

            if (bubble == null) {
                addBubble()
            }

        } catch (e: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }

        return START_STICKY
    }

    private fun addBubble() {
        val b = TextView(this).apply {
            text = "AI"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(0xFF041018.toInt())
            background = shape(cyan, 100)
            elevation = dp(8).toFloat()
        }

        val params = WindowManager.LayoutParams(
            dp(58),
            dp(58),
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            x = dp(12)
        }

        bubble = b
        bubbleParams = params

        b.setOnTouchListener(
            object : android.view.View.OnTouchListener {

                private var startX = 0
                private var startY = 0
                private var downX = 0f
                private var downY = 0f
                private var moved = false

                override fun onTouch(
                    view: android.view.View,
                    event: MotionEvent
                ): Boolean {

                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            startX = params.x
                            startY = params.y
                            downX = event.rawX
                            downY = event.rawY
                            moved = false
                            return true
                        }

                        MotionEvent.ACTION_MOVE -> {
                            val dx =
                                (event.rawX - downX).toInt()
                            val dy =
                                (event.rawY - downY).toInt()

                            if (
                                kotlin.math.abs(dx) > dp(5) ||
                                kotlin.math.abs(dy) > dp(5)
                            ) {
                                moved = true
                            }

                            params.x =
                                (startX - dx).coerceAtLeast(0)
                            params.y = startY + dy

                            try {
                                wm.updateViewLayout(view, params)
                            } catch (_: Exception) {}

                            return true
                        }

                        MotionEvent.ACTION_UP -> {
                            if (!moved) {
                                togglePanel()
                            }
                            return true
                        }
                    }

                    return false
                }
            }
        )

        try {
            wm.addView(b, params)
        } catch (_: Exception) {
            bubble = null
            stopSelf()
        }
    }

    private fun togglePanel() {
        if (panel != null) {
            removePanel()
            return
        }

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = shape(0xFF0B1628.toInt(), 20).apply {
                setStroke(dp(1), cyan)
            }
        }

        box.addView(
            label("◈ SMARTTRADE AI", 19f, cyan, true)
        )

        box.addView(
            label("QUOTEX CHART ASSISTANT", 10f, muted, true)
        )

        box.addView(
            label("LIVE ANALYSIS STATUS", 12f, cyan, true)
        )

        statusLabel = label(
            "WAITING FOR CHART DATA",
            18f,
            yellow,
            true
        )
        box.addView(statusLabel)

        qualityLabel = label(
            "DATA QUALITY: NOT VERIFIED",
            11f,
            muted,
            true
        )
        box.addView(qualityLabel)

        box.addView(
            label("VALIDATION DETAILS", 11f, cyan, true)
        )

        reasonsLabel = label(
            "Waiting for chart reading",
            11f,
            white,
            false
        )
        box.addView(reasonsLabel)

        updatedLabel = label(
            "Waiting for chart reading",
            10f,
            muted,
            false
        )
        box.addView(updatedLabel)

        box.addView(
            label("TIMEFRAME: 1m + 5m planned", 11f, cyan, true)
        )

        box.addView(
            label(
                "No automatic trading. Advisory only.",
                11f,
                muted,
                false
            )
        )

        box.addView(
            label("CLOSE PANEL", 13f, cyan, true).apply {
                setPadding(0, dp(12), 0, dp(5))
                setOnClickListener { removePanel() }
            }
        )

        panel = box

        try {
            wm.addView(
                box,
                WindowManager.LayoutParams(
                    dp(290),
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    overlayType(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.END or Gravity.CENTER_VERTICAL
                    x = dp(12)
                }
            )

            val current = ChartAnalysisRepository.state.value

            statusLabel?.text = current.status

            qualityLabel?.text =
                if (current.isUsable) {
                    "DATA QUALITY: PRELIMINARY"
                } else {
                    "DATA QUALITY: NOT VERIFIED"
                }

            reasonsLabel?.text =
                current.reasons.joinToString(
                    separator = "\n• ",
                    prefix = "• "
                )

        } catch (_: Exception) {
            panel = null
            statusLabel = null
            qualityLabel = null
            reasonsLabel = null
            updatedLabel = null
        }
    }

    private fun removePanel() {
        panel?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {}
        }

        panel = null
        statusLabel = null
        qualityLabel = null
        reasonsLabel = null
        updatedLabel = null
    }

    private fun label(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)

            if (bold) {
                typeface = Typeface.DEFAULT_BOLD
            }

            setPadding(0, dp(5), 0, dp(5))
        }
    }

    private fun shape(
        color: Int,
        radius: Int
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()

        removePanel()

        bubble?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {}
        }

        bubble = null
        bubbleParams = null

        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
