package com.quotexsmarttradeai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SignalHistoryEntry(
    val timestamp: Long,
    val candleTimestamp: Long,
    val timeframe: String,
    val direction: String,
    val confidence: Int,
    val ema9: Double?,
    val ema21: Double?,
    val rsi14: Double?,
    val macd: Double?,
    val macdSignal: Double?,
    val reasons: List<String>
)

object SignalHistoryRepository {

    private const val PREFS_NAME = "quotex_signal_history"
    private const val HISTORY_KEY = "signal_entries"
    private const val MAX_ENTRIES = 200

    private var preferences: android.content.SharedPreferences? = null

    private val history = mutableListOf<SignalHistoryEntry>()

    @Synchronized
    fun initialize(context: Context) {

        if (preferences != null) return

        preferences = context.applicationContext.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        )

        history.clear()

        val savedJson = preferences?.getString(HISTORY_KEY, null)
            ?: return

        try {
            val array = JSONArray(savedJson)

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue

                history.add(
                    SignalHistoryEntry(
                        timestamp = item.optLong("timestamp"),
                        candleTimestamp = item.optLong("candleTimestamp"),
                        timeframe = item.optString("timeframe"),
                        direction = item.optString("direction"),
                        confidence = item.optInt("confidence"),
                        ema9 = item.readNullableDouble("ema9"),
                        ema21 = item.readNullableDouble("ema21"),
                        rsi14 = item.readNullableDouble("rsi14"),
                        macd = item.readNullableDouble("macd"),
                        macdSignal = item.readNullableDouble("macdSignal"),
                        reasons = item.readReasons()
                    )
                )
            }

            while (history.size > MAX_ENTRIES) {
                history.removeAt(0)
            }

        } catch (_: Exception) {
            history.clear()
        }
    }

    @Synchronized
    fun record(
        timeframe: ChartTimeframe,
        candleTimestamp: Long,
        signal: SignalResult
    ): Boolean {

        if (preferences == null || candleTimestamp <= 0L) {
            return false
        }

        val indicators = signal.indicators

        val entry = SignalHistoryEntry(
            timestamp = System.currentTimeMillis(),
            candleTimestamp = candleTimestamp,
            timeframe = timeframe.label,
            direction = signal.direction.name,
            confidence = signal.confidence,
            ema9 = indicators.ema9,
            ema21 = indicators.ema21,
            rsi14 = indicators.rsi14,
            macd = indicators.macd,
            macdSignal = indicators.macdSignal,
            reasons = signal.reasons.toList()
        )

        // Update the existing record if this candle was already analyzed.
        val existingIndex = history.indexOfFirst {
            it.timeframe == entry.timeframe &&
            it.candleTimestamp == entry.candleTimestamp
        }

        if (existingIndex >= 0) {
            history[existingIndex] = entry
        } else {
            history.add(entry)
        }

        while (history.size > MAX_ENTRIES) {
            history.removeAt(0)
        }

        return save()
    }

    @Synchronized
    fun getHistory(): List<SignalHistoryEntry> {
        return history.asReversed().toList()
    }

    @Synchronized
    fun clearHistory(): Boolean {
        history.clear()
        return save()
    }

    private fun save(): Boolean {

        val prefs = preferences ?: return false

        return try {
            val array = JSONArray()

            history.forEach { entry ->

                val item = JSONObject().apply {
                    put("timestamp", entry.timestamp)
                    put("candleTimestamp", entry.candleTimestamp)
                    put("timeframe", entry.timeframe)
                    put("direction", entry.direction)
                    put("confidence", entry.confidence)

                    putNullableDouble("ema9", entry.ema9)
                    putNullableDouble("ema21", entry.ema21)
                    putNullableDouble("rsi14", entry.rsi14)
                    putNullableDouble("macd", entry.macd)
                    putNullableDouble("macdSignal", entry.macdSignal)

                    put("reasons", JSONArray(entry.reasons))
                }

                array.put(item)
            }

            prefs.edit()
                .putString(HISTORY_KEY, array.toString())
                .commit()

        } catch (_: Exception) {
            false
        }
    }

    private fun JSONObject.putNullableDouble(
        key: String,
        value: Double?
    ) {
        put(
            key,
            if (value != null && value.isFinite()) {
                value
            } else {
                JSONObject.NULL
            }
        )
    }

    private fun JSONObject.readNullableDouble(
        key: String
    ): Double? {
        if (isNull(key)) return null

        val value = optDouble(key, Double.NaN)
        return value.takeIf { it.isFinite() }
    }

    private fun JSONObject.readReasons(): List<String> {
        val array = optJSONArray("reasons") ?: return emptyList()

        return buildList {
            for (i in 0 until array.length()) {
                val reason = array.optString(i)
                if (reason.isNotBlank()) add(reason)
            }
        }
    }
}

