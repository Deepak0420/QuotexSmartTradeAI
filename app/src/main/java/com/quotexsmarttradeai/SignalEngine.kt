package com.quotexsmarttradeai

import kotlin.math.abs

data class Candle(
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val timestamp: Long = 0L
) {
    fun isValid(): Boolean {
        return open.isFinite() &&
            high.isFinite() &&
            low.isFinite() &&
            close.isFinite() &&
            open > 0.0 &&
            high > 0.0 &&
            low > 0.0 &&
            close > 0.0 &&
            high >= maxOf(open, close, low) &&
            low <= minOf(open, close, high)
    }
}

data class IndicatorSnapshot(
    val ema9: Double?,
    val ema21: Double?,
    val rsi14: Double?,
    val macd: Double?,
    val macdSignal: Double?
)

enum class SignalDirection {
    BUY_BIAS,
    SELL_BIAS,
    WAIT
}

data class SignalResult(
    val direction: SignalDirection,
    val confidence: Int,
    val reasons: List<String>,
    val indicators: IndicatorSnapshot
)

object SignalEngine {

    fun analyze(candles: List<Candle>): SignalResult {

        val emptyIndicators = IndicatorSnapshot(
            null, null, null, null, null
        )

        if (candles.size < 35) {
            return waitResult(
                "At least 35 candles are required",
                emptyIndicators
            )
        }

        if (candles.any { !it.isValid() }) {
            return waitResult(
                "Invalid candle data detected",
                emptyIndicators
            )
        }

        val closes = candles.map { it.close }

        val ema9 = calculateEma(closes, 9)
        val ema21 = calculateEma(closes, 21)

        val rsi = calculateRsi(closes, 14)

        val macdSeries = calculateMacdSeries(closes)
        val macd = macdSeries.lastOrNull()

        val macdSignal = macdSeries
            .takeIf { it.size >= 9 }
            ?.let { calculateEma(it, 9) }

        val indicators = IndicatorSnapshot(
            ema9 = ema9,
            ema21 = ema21,
            rsi14 = rsi,
            macd = macd,
            macdSignal = macdSignal
        )

        if (
            ema9 == null ||
            ema21 == null ||
            rsi == null ||
            macd == null ||
            macdSignal == null
        ) {
            return waitResult(
                "Indicators could not be calculated",
                indicators
            )
        }

        val reasons = mutableListOf<String>()

        val bullish =
            ema9 > ema21 &&
            macd > macdSignal &&
            rsi > 50.0 &&
            rsi < 70.0

        val bearish =
            ema9 < ema21 &&
            macd < macdSignal &&
            rsi < 50.0 &&
            rsi > 30.0

        val direction = when {
            bullish -> {
                reasons.add("EMA9 is above EMA21")
                reasons.add("MACD is above signal line")
                reasons.add("RSI indicates bullish momentum")
                SignalDirection.BUY_BIAS
            }

            bearish -> {
                reasons.add("EMA9 is below EMA21")
                reasons.add("MACD is below signal line")
                reasons.add("RSI indicates bearish momentum")
                SignalDirection.SELL_BIAS
            }

            else -> {
                reasons.add("Indicators are not aligned")
                SignalDirection.WAIT
            }
        }

        return SignalResult(
            direction = direction,
            confidence = if (direction == SignalDirection.WAIT) 0 else 60,
            reasons = reasons,
            indicators = indicators
        )
    }

    private fun calculateEma(
        values: List<Double>,
        period: Int
    ): Double? {

        if (period <= 0 || values.size < period) return null

        val multiplier = 2.0 / (period + 1.0)

        var ema = values.take(period).average()

        for (value in values.drop(period)) {
            ema = (value - ema) * multiplier + ema
        }

        return ema.takeIf { it.isFinite() }
    }

    private fun calculateRsi(
        closes: List<Double>,
        period: Int
    ): Double? {

        if (closes.size <= period) return null

        var gains = 0.0
        var losses = 0.0

        for (i in 1..period) {
            val change = closes[i] - closes[i - 1]

            if (change > 0) gains += change
            else losses += abs(change)
        }

        var averageGain = gains / period
        var averageLoss = losses / period

        for (i in (period + 1) until closes.size) {

            val change = closes[i] - closes[i - 1]

            val gain = maxOf(change, 0.0)
            val loss = maxOf(-change, 0.0)

            averageGain =
                ((averageGain * (period - 1)) + gain) / period

            averageLoss =
                ((averageLoss * (period - 1)) + loss) / period
        }

        if (averageLoss == 0.0) {
            return if (averageGain == 0.0) 50.0 else 100.0
        }

        val rs = averageGain / averageLoss
        val result = 100.0 - (100.0 / (1.0 + rs))

        return result.takeIf { it.isFinite() }
    }

    private fun calculateMacdSeries(
        closes: List<Double>
    ): List<Double> {

        val ema12 = calculateEmaSeries(closes, 12)
        val ema26 = calculateEmaSeries(closes, 26)

        if (ema12.size != ema26.size || ema12.isEmpty()) {
            return emptyList()
        }

        return ema12.indices.map {
            ema12[it] - ema26[it]
        }
    }

    private fun calculateEmaSeries(
        values: List<Double>,
        period: Int
    ): List<Double> {

        if (values.size < period) return emptyList()

        val multiplier = 2.0 / (period + 1.0)

        var ema = values.take(period).average()

        val result = mutableListOf(ema)

        for (value in values.drop(period)) {
            ema = (value - ema) * multiplier + ema
            result.add(ema)
        }

        return result
    }

    private fun waitResult(
        reason: String,
        indicators: IndicatorSnapshot
    ): SignalResult {

        return SignalResult(
            direction = SignalDirection.WAIT,
            confidence = 0,
            reasons = listOf(reason),
            indicators = indicators
        )
    }
}

