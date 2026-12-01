package com.quotexsmarttradeai

import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class CandleImportActivity : AppCompatActivity() {

    private lateinit var timeframeSpinner: Spinner
    private lateinit var csvInput: EditText
    private lateinit var statusText: TextView

    private val backgroundColor = Color.rgb(7, 13, 27)
    private val cardColor = Color.rgb(19, 31, 52)
    private val cyan = Color.rgb(0, 230, 220)
    private val white = Color.WHITE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createScreen()
    }

    private fun createScreen() {

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 20, 20, 20)
            setBackgroundColor(backgroundColor)
        }

        val scroll = ScrollView(this)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        content.addView(
            heading("CANDLE DATA IMPORT")
        )

        content.addView(
            text(
                "Import historical OHLC candle data for technical analysis."
            )
        )

        content.addView(
            heading("SELECT TIMEFRAME")
        )

        timeframeSpinner = Spinner(this)

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            listOf("1 Minute (1m)", "5 Minutes (5m)")
        )

        adapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        timeframeSpinner.adapter = adapter

        content.addView(timeframeSpinner)

        content.addView(
            heading("PASTE CSV DATA")
        )

        content.addView(
            text(
                "Required columns: timestamp_ms,open,high,low,close"
            )
        )

        csvInput = EditText(this).apply {
            setTextColor(white)
            setHintTextColor(Color.LTGRAY)
            hint = "timestamp_ms,open,high,low,close\nPaste candle rows here..."
            textSize = 13f
            gravity = Gravity.TOP or Gravity.START
            minLines = 12
            maxLines = 20
            inputType = 0x00020000 or 0x00000001
            setPadding(14, 14, 14, 14)
            background = roundedBackground(cardColor, 12)
        }

        content.addView(
            csvInput,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val importButton = button(
            "VALIDATE AND IMPORT",
            cyan
        )

        importButton.setOnClickListener {
            importCsv()
        }

        content.addView(importButton)

        val clearButton = button(
            "CLEAR CSV",
            Color.rgb(120, 65, 75)
        )

        clearButton.setOnClickListener {
            csvInput.text.clear()
            statusText.text = "CSV input cleared"
        }

        content.addView(clearButton)

        content.addView(
            heading("IMPORT STATUS")
        )

        statusText = text("Waiting for CSV data...")

        content.addView(statusText)

        content.addView(
            heading("IMPORTANT")
        )

        content.addView(
            text(
                "• Minimum 35 candles required.\n\n" +
                "• Timestamps must be milliseconds.\n\n" +
                "• Candle rows must be chronological.\n\n" +
                "• Missing candle intervals are rejected.\n\n" +
                "• Invalid OHLC data is rejected.\n\n" +
                "• Imported data is used only for advisory analysis.\n\n" +
                "• This screen does not connect to Quotex or execute trades."
            )
        )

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

    private fun importCsv() {

        val csv = csvInput.text.toString()

        val timeframe =
            if (timeframeSpinner.selectedItemPosition == 0) {
                ChartTimeframe.ONE_MINUTE
            } else {
                ChartTimeframe.FIVE_MINUTES
            }

        statusText.text = "Validating CSV data..."

        val parsed = CandleCsvParser.parse(
            csvText = csv,
            timeframe = timeframe
        )

        if (!parsed.success) {

            statusText.text =
                "IMPORT REJECTED\n\n${parsed.message}" +
                (parsed.errorLine?.let {
                    "\nCSV line: $it"
                } ?: "")

            return
        }

        val result = SignalAnalysisRepository.addCandles(
            timeframe = timeframe,
            candles = parsed.candles
        )

        statusText.text = if (result.accepted) {

            "IMPORT SUCCESSFUL\n\n" +
            "Timeframe: ${timeframe.label}\n" +
            "Candles imported: ${parsed.candles.size}\n" +
            "Stored candles: ${result.candleCount}\n\n" +
            "Signal engine status:\n${SignalAnalysisRepository.getCurrentState().status}\n\n" +
            "No trade has been executed."

        } else {

            "IMPORT REJECTED\n\n${result.message}"
        }
    }

    private fun heading(value: String): TextView {
        return TextView(this).apply {
            text = value
            textSize = 16f
            setTextColor(cyan)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 20, 0, 10)
        }
    }

    private fun text(value: String): TextView {
        return TextView(this).apply {
            text = value
            textSize = 14f
            setTextColor(white)
            setPadding(14, 14, 14, 14)
            background = roundedBackground(cardColor, 12)
        }
    }

    private fun button(
        value: String,
        color: Int
    ): Button {
        return Button(this).apply {
            text = value
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            isAllCaps = false
            background = roundedBackground(color, 12)

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 12, 0, 5)
            }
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
}

