package com.quotexsmarttradeai

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private val bg = 0xFF050B18.toInt()
    private val cardBg = 0xFF10243A.toInt()
    private val cyan = 0xFF00E5F0.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val muted = 0xFF9BB5C9.toInt()

    private lateinit var content: LinearLayout
    private lateinit var tabs: List<TextView>
    private var selectedTab = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = bg
        window.navigationBarColor = bg

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(12))
        }

        header.addView(text("◈ SMARTTRADE AI", 22f, cyan, true))
        header.addView(text("QUOTEX EDITION  •  VERSION 1.0", 10f, muted))

        root.addView(header)

        val scroll = ScrollView(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(16))
        }

        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setBackgroundColor(0xFF0B1628.toInt())
        }

        val names = listOf("AI HOME", "SCANNER", "CHART")

        tabs = names.mapIndexed { index, name ->
            val item = text(name, 11f, muted, true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(16), dp(8), dp(16))
                setOnClickListener {
                    selectedTab = index
                    render()
                }
            }

            nav.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
            item
        }

        root.addView(nav)
        setContentView(root)
        render()
    }

    private fun render() {
        content.removeAllViews()

        tabs.forEachIndexed { index, tab ->
            tab.setTextColor(if (index == selectedTab) cyan else muted)
        }

        when (selectedTab) {
            0 -> home()
            1 -> scanner()
            2 -> chart()
        }
    }

    private fun home() {
        content.addView(title("Welcome Trader", "Your AI trading companion"))

        content.addView(panel {
            addView(text("SYSTEM STATUS", 11f, muted, true))
            addView(text("● READY FOR DEMO ANALYSIS", 15f, cyan, true))
            addView(text("Quotex chart connection: Not connected", 12f, muted))
        })

        content.addView(title("SIGNAL DESK", "1 Minute + 5 Minute"))

        content.addView(panel {
            addView(text("CURRENT SIGNAL", 11f, cyan, true))
            addView(text("WAIT", 25f, 0xFFFFD54F.toInt(), true))
            addView(text("No verified chart data available", 12f, muted))
            addView(text("Entry: —     Expiry: —", 13f, white, true))
            addView(text("Signals will appear only after valid chart analysis.", 11f, muted))
        })

        content.addView(title("AI ASSISTANT", "SmartTradeAI Chat"))

        content.addView(panel {
            addView(text("Hello Trader! 👋", 17f, cyan, true))
            addView(text(
                "I am your Quotex demo analysis assistant. " +
                "I can help review chart patterns and technical indicators.",
                13f, white
            ))
            addView(text(
                "Screen reading is not connected yet.",
                11f, muted
            ))
        })

        content.addView(disclaimer())
    }

    private fun scanner() {
        content.addView(title("MARKET SCANNER", "Instrument selection"))

        content.addView(panel {
            addView(text("DATA SOURCE", 11f, muted, true))
            addView(text("NOT CONNECTED", 16f, cyan, true))
            addView(text("No live Quotex data is being claimed.", 12f, muted))
        })

        listOf(
            "EUR/USD",
            "GBP/USD",
            "USD/JPY",
            "AUD/USD",
            "BTC/USD"
        ).forEach { symbol ->

            content.addView(panel {
                addView(text(symbol, 16f, white, true))
                addView(text("Awaiting chart data", 11f, muted))
            })
        }
    }

    private fun chart() {
        content.addView(title("CHART ANALYSIS", "Technical analysis dashboard"))

        content.addView(panel {
            addView(text("TIMEFRAME", 11f, cyan, true))
            addView(text("1 MINUTE       |       5 MINUTE", 15f, white, true))
        })

        content.addView(panel {
            addView(text("CHART PREVIEW", 12f, cyan, true))
            addView(text("CHART DATA NOT AVAILABLE", 18f, white, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(35), 0, dp(35))
            })
        })

        content.addView(title("TECHNICAL INDICATORS", "Awaiting verified data"))

        listOf("RSI", "EMA 9 / 21", "MACD", "SUPPORT", "RESISTANCE").forEach {
            content.addView(panel {
                addView(text("$it                         —", 14f, white, true))
            })
        }

        content.addView(disclaimer())
    }

    private fun title(main: String, sub: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(3), dp(14), dp(3), dp(8))
            addView(text(main, 19f, white, true))
            addView(text(sub, 11f, muted))
        }
    }

    private fun panel(block: LinearLayout.() -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = rounded(cardBg, cyan)
            val params = LinearLayout.LayoutParams(-1, -2)
            params.setMargins(0, dp(5), 0, dp(9))
            layoutParams = params
            block()
        }
    }

    private fun text(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            setPadding(0, dp(3), 0, dp(3))
        }
    }

    private fun disclaimer(): TextView {
        return text(
            "DEMO ANALYSIS ONLY • No automatic trading • No guaranteed signals",
            10f, muted
        )
    }

    private fun rounded(
        color: Int,
        borderColor: Int
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(15).toFloat()
            setStroke(dp(1), borderColor)
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}

