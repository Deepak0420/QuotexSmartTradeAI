package com.quotexsmarttradeai

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

class FloatingAssistantService : Service() {

    private lateinit var wm: WindowManager
    private var bubble: TextView? = null
    private var panel: LinearLayout? = null

    @Suppress("DEPRECATION")
    private fun overlayType(): Int {
        return if (Build.VERSION.SDK_INT >= 26)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE
    }

    private fun dp(v: Int) =
        (v * resources.displayMetrics.density).toInt()

    private fun params(w: Int, h: Int, gravity: Int) =
        WindowManager.LayoutParams(
            w, h, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { this.gravity = gravity }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        addBubble()
    }

    private fun addBubble() {
        val b = TextView(this).apply {
            text = "AI"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(0xFF041018.toInt())
            background = shape(0xFF00E5F0.toInt(), 100)
            elevation = dp(8).toFloat()
            setOnClickListener { togglePanel() }
        }

        bubble = b

        try {
            wm.addView(
                b,
                params(dp(58), dp(58),
                    Gravity.END or Gravity.CENTER_VERTICAL)
            )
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
                setStroke(dp(1), 0xFF00E5F0.toInt())
            }
        }

        box.addView(label("SMARTTRADE AI", 18f, 0xFF00E5F0.toInt(), true))
        box.addView(label("QUOTEX DEMO ASSISTANT", 10f, 0xFF9BB5C9.toInt(), true))
        box.addView(label("SIGNAL: WAIT", 20f, 0xFFFFD54F.toInt(), true))
        box.addView(label("Waiting for verified chart data.", 12f, -1, false))
        box.addView(label("1m + 5m analysis", 12f, 0xFF00E5F0.toInt(), true))
        box.addView(label("No automatic trading. No guaranteed signals.", 10f, 0xFF9BB5C9.toInt(), false))

        box.addView(label("CLOSE", 12f, 0xFF00E5F0.toInt(), true).apply {
            setOnClickListener { removePanel() }
            setPadding(0, dp(12), 0, 0)
        })

        panel = box

        try {
            wm.addView(
                box,
                params(
                    dp(280),
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    Gravity.END or Gravity.CENTER_VERTICAL
                ).apply { x = dp(12) }
            )
        } catch (_: Exception) {
            panel = null
        }
    }

    private fun removePanel() {
        panel?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }
        panel = null
    }

    private fun label(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean
    ) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
        setPadding(0, dp(4), 0, dp(4))
    }

    private fun shape(color: Int, radius: Int) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    override fun onDestroy() {
        removePanel()
        bubble?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }
        bubble = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

