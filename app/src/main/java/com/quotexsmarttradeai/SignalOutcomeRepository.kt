package com.quotexsmarttradeai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class SignalOutcome {
    PENDING,
    WIN,
    LOSS,
    DRAW
}

data class SignalOutcomeEntry(
    val timeframe: String,
    val signalCandleTimestamp: Long,
    val entryCandleTimestamp: Long,
    val direction: String,
    val entryPrice: Double,
    val closingPrice: Double?,
    val outcome: SignalOutcome,
    val createdAt: Long,
    val confirmedAt: Long?
)

data class SignalOutcomeStats(
    val total: Int,
    val wins: Int,
    val losses: Int,
    val draws: Int,
    val pending: Int,
    val winRate: Double
)

object SignalOutcomeRepository {

    private const val PREFS_NAME = "quotex_signal_outcomes"
    private const val OUTCOMES_KEY = "outcome_entries"
    private const val MAX_ENTRIES = 500

    private var preferences: android.content.SharedPreferences? = null

    private val entries = mutableListOf<SignalOutcomeEntry>()

    @Synchronized
    fun initialize(context: Context) {

        if (preferences != null) return

        preferences = context.applicationContext.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        )

        entries.clear()

        val saved = preferences?.getString(OUTCOMES_KEY, null)
            ?: return

        try {
            val array = JSONArray(saved)

            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue

                val outcomeName = item.optString("outcome")

                val outcome = try {
                    SignalOutcome.valueOf(outcomeName)
                } catch (_: Exception) {
                    continue
                }

                val entryPrice = item.optDouble("entryPrice", Double.NaN)

                if (!entryPrice.isFinite() || entryPrice <= 0.0) {
                    continue
                }

                val closing = item.optDouble("closingPrice", Double.NaN)
                    .takeIf { it.isFinite() && it > 0.0 }

                entries.add(
                    SignalOutcomeEntry(
                        timeframe = item.optString("timeframe"),
                        signalCandleTimestamp = item.optLong("signalCandleTimestamp"),
                        entryCandleTimestamp = item.optLong("entryCandleTimestamp"),
                        direction = item.optString("direction"),
                        entryPrice = entryPrice,
                        closingPrice = closing,
                        outcome = outcome,
                        createdAt = item.optLong("createdAt"),
                        confirmedAt = item.readNullableLong("confirmedAt")
                    )
                )
            }

            while (entries.size > MAX_ENTRIES) {
                entries.removeAt(0)
            }

        } catch (_: Exception) {
            entries.clear()
        }
    }

    @Synchronized
    fun recordPending(
        timeframe: ChartTimeframe,
        signalCandleTimestamp: Long,
        entryCandleTimestamp: Long,
        direction: SignalDirection,
        entryPrice: Double
    ): Boolean {

        if (
            preferences == null ||
            signalCandleTimestamp <= 0L ||
            entryCandleTimestamp <= signalCandleTimestamp ||
            !entryPrice.isFinite() ||
            entryPrice <= 0.0 ||
            direction == SignalDirection.WAIT
        ) {
            return false
        }

        if (
            entryCandleTimestamp - signalCandleTimestamp !=
            timeframe.durationMillis
        ) {
            return false
        }

        val duplicate = entries.any {
            it.timeframe == timeframe.label &&
            it.signalCandleTimestamp == signalCandleTimestamp
        }

        if (duplicate) return false

        entries.add(
            SignalOutcomeEntry(
                timeframe = timeframe.label,
                signalCandleTimestamp = signalCandleTimestamp,
                entryCandleTimestamp = entryCandleTimestamp,
                direction = direction.name,
                entryPrice = entryPrice,
                closingPrice = null,
                outcome = SignalOutcome.PENDING,
                createdAt = System.currentTimeMillis(),
                confirmedAt = null
            )
        )

        trimEntries()
        return save()
    }

    @Synchronized
    fun confirm(
        timeframe: ChartTimeframe,
        entryCandleTimestamp: Long,
        closingPrice: Double
    ): Boolean {

        if (
            preferences == null ||
            entryCandleTimestamp <= 0L ||
            !closingPrice.isFinite() ||
            closingPrice <= 0.0
        ) {
            return false
        }

        val index = entries.indexOfFirst {
            it.timeframe == timeframe.label &&
            it.entryCandleTimestamp == entryCandleTimestamp &&
            it.outcome == SignalOutcome.PENDING
        }

        if (index < 0) return false

        val pending = entries[index]

        val outcome = when (pending.direction) {
            SignalDirection.BUY_BIAS.name -> when {
                closingPrice > pending.entryPrice -> SignalOutcome.WIN
                closingPrice < pending.entryPrice -> SignalOutcome.LOSS
                else -> SignalOutcome.DRAW
            }

            SignalDirection.SELL_BIAS.name -> when {
                closingPrice < pending.entryPrice -> SignalOutcome.WIN
                closingPrice > pending.entryPrice -> SignalOutcome.LOSS
                else -> SignalOutcome.DRAW
            }

            else -> return false
        }

        entries[index] = pending.copy(
            closingPrice = closingPrice,
            outcome = outcome,
            confirmedAt = System.currentTimeMillis()
        )

        return save()
    }

    @Synchronized
    fun getHistory(): List<SignalOutcomeEntry> {
        return entries.asReversed().toList()
    }

    @Synchronized
    fun getStats(): SignalOutcomeStats {

        val wins = entries.count { it.outcome == SignalOutcome.WIN }
        val losses = entries.count { it.outcome == SignalOutcome.LOSS }
        val draws = entries.count { it.outcome == SignalOutcome.DRAW }
        val pending = entries.count { it.outcome == SignalOutcome.PENDING }

        val decided = wins + losses

        val rate = if (decided > 0) {
            wins.toDouble() * 100.0 / decided
        } else {
            0.0
        }

        return SignalOutcomeStats(
            total = entries.size,
            wins = wins,
            losses = losses,
            draws = draws,
            pending = pending,
            winRate = rate
        )
    }

    @Synchronized
    fun clearHistory(): Boolean {
        entries.clear()
        return save()
    }

    private fun trimEntries() {
        while (entries.size > MAX_ENTRIES) {
            entries.removeAt(0)
        }
    }

    private fun save(): Boolean {

        val prefs = preferences ?: return false

        return try {
            val array = JSONArray()

            entries.forEach { entry ->
                array.put(
                    JSONObject().apply {
                        put("timeframe", entry.timeframe)
                        put("signalCandleTimestamp", entry.signalCandleTimestamp)
                        put("entryCandleTimestamp", entry.entryCandleTimestamp)
                        put("direction", entry.direction)
                        put("entryPrice", entry.entryPrice)

                        put(
                            "closingPrice",
                            entry.closingPrice ?: JSONObject.NULL
                        )

                        put("outcome", entry.outcome.name)
                        put("createdAt", entry.createdAt)

                        put(
                            "confirmedAt",
                            entry.confirmedAt ?: JSONObject.NULL
                        )
                    }
                )
            }

            prefs.edit()
                .putString(OUTCOMES_KEY, array.toString())
                .commit()

        } catch (_: Exception) {
            false
        }
    }

    private fun JSONObject.readNullableLong(key: String): Long? {
        if (isNull(key)) return null
        return optLong(key).takeIf { it > 0L }
    }
}

