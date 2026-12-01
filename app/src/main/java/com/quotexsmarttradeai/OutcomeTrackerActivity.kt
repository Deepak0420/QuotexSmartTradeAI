package com.quotexsmarttradeai

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OutcomeTrackerActivity : AppCompatActivity() {

    private lateinit var summaryText: TextView
    private lateinit var historyText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        SignalAnalysisRepository.initialize(applicationContext)

        createScreen()
        refreshData()
    }

    override fun onResume() {
        super.onResume()

        if (::summaryText.isInitialized) {
            refreshData()
        }
    }

    private fun createScreen() {

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 22, 18, 18)
            setBackgroundColor(Color.rgb(7, 13, 27))
        }

        val scroll = ScrollView(this)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val title = TextView(this).apply {
            text = "SIGNAL OUTCOME TRACKER"
            textSize = 22f
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(0, 230, 220))
            setPadding(0, 18, 0, 8)
        }

        val subtitle = TextView(this).apply {
            text = "WIN / LOSS / DRAW PERFORMANCE"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.LTGRAY)
            setPadding(0, 0, 0, 20)
        }

        summaryText = makeCard(
            "Loading outcome statistics..."
        )

        historyText = makeCard(
            "No signal outcomes recorded yet."
        )

        val refreshButton = makeButton("REFRESH RESULTS")
        refreshButton.setOnClickListener {
            refreshData()
        }

        val note = makeCard(
            "IMPORTANT\n\n" +
            "Results are calculated only from stored candle data. " +
            "This tracker does not guarantee future results. " +
            "A CSV-based result is not a live Quotex result."
        )

        content.addView(title)
        content.addView(subtitle)
        content.addView(makeHeading("PERFORMANCE SUMMARY"))
        content.addView(summaryText)
        content.addView(refreshButton)
        content.addView(makeHeading("SIGNAL RESULT HISTORY"))
        content.addView(historyText)
        content.addView(makeHeading("DATA NOTICE"))
        content.addView(note)

        scroll.addView(content)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        setContentView(root)
    }

    private fun refreshData() {

        val stats = SignalAnalysisRepository.getOutcomeStats()

        summaryText.text =
            "TOTAL SIGNALS: ${stats.total}\n\n" +
            "WIN: ${stats.wins}\n" +
            "LOSS: ${stats.losses}\n" +
            "DRAW: ${stats.draws}\n" +
            "PENDING: ${stats.pending}\n\n" +
            "WIN RATE: ${String.format(Locale.US, "%.2f", stats.winRate)}%\n\n" +
            "Win Rate = WIN / (WIN + LOSS). DRAW and PENDING are excluded."

        val history = SignalAnalysisRepository.getOutcomeHistory()

        historyText.text = if (history.isEmpty()) {
            "No signal outcomes recorded yet."
        } else {
            history.take(100).joinToString(
                separator = "\n\n--------------------\n\n"
            ) { entry ->

                val confirmed = entry.confirmedAt?.let {
                    formatTime(it)
                } ?: "Not confirmed"

                val closing = entry.closingPrice?.let {
                    formatPrice(it)
                } ?: "Waiting"

                "Timeframe: ${entry.timeframe}\n" +
                "Signal: ${entry.direction}\n" +
                "Entry Price: ${formatPrice(entry.entryPrice)}\n" +
                "Closing Price: $closing\n" +
                "Result: ${entry.outcome.name}\n" +
                "Signal Time: ${formatTime(entry.signalCandleTimestamp)}\n" +
                "Confirmed: $confirmed"
            }
        }
    }

    private fun makeHeading(value: String): TextView {
        return TextView(this).apply {
            text = value
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(0, 230, 220))
            setPadding(0, 22, 0, 10)
        }
    }

    private fun makeCard(value: String): TextView {
        return TextView(this).apply {
            text = value
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(16, 16, 16, 16)
            background = roundedBackground(
                Color.rgb(19, 31, 52)
            )
        }
    }

    private fun makeButton(value: String): Button {
        return Button(this).apply {
            text = value
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = roundedBackground(
                Color.rgb(0, 150, 150)
            )

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 14, 0, 8)
            }
        }
    }

    private fun roundedBackground(color: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = 18f
        }
    }

    private fun formatTime(timestamp: Long): String {
        return SimpleDateFormat(
            "dd-MM-yyyy HH:mm:ss",
            Locale.getDefault()
        ).format(Date(timestamp))
    }

    private fun formatPrice(price: Double): String {
        return String.format(Locale.US, "%.5f", price)
    }
}

