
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

        val empty = IndicatorSnapshot(
            null, null, null, null, null
        )

        if (candles.size < 35) {
            return waitResult("At least 35 candles are required", empty)
        }

        if (candles.any { !it.isValid() }) {
            return waitResult("Invalid candle data detected", empty)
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
            ema9,
            ema21,
            rsi,
            macd,
            macdSignal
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
            bullish -> SignalDirection.BUY_BIAS
            bearish -> SignalDirection.SELL_BIAS
            else -> SignalDirection.WAIT
        }

        val reasons = when (direction) {
            SignalDirection.BUY_BIAS -> listOf(
                "EMA9 is above EMA21",
                "MACD is above signal line",
                "RSI indicates bullish momentum"
            )

            SignalDirection.SELL_BIAS -> listOf(
                "EMA9 is below EMA21",
                "MACD is below signal line",
                "RSI indicates bearish momentum"
            )

            SignalDirection.WAIT -> listOf(
                "Indicators are not aligned"
            )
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
            ema += (value - ema) * multiplier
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

        if (closes.size < 26) return emptyList()

        val multiplier12 = 2.0 / 13.0
        val multiplier26 = 2.0 / 27.0

        var ema12 = closes.take(12).average()
        var ema26 = closes.take(26).average()

        for (i in 12 until 26) {
            ema12 += (closes[i] - ema12) * multiplier12
        }

        val result = mutableListOf(ema12 - ema26)

        for (i in 26 until closes.size) {
            ema12 += (closes[i] - ema12) * multiplier12
            ema26 += (closes[i] - ema26) * multiplier26

            result.add(ema12 - ema26)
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
