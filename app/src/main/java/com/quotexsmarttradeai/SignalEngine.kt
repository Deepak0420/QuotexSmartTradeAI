package com.quotexsmarttradeai

data class Candle(
    val openTime: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double = 0.0
)

data class IndicatorSnapshot(
    val rsi14: Double?,
    val ema9: Double?,
    val ema21: Double?,
    val macd: Double?,
    val signal: String,
    val explanation: String
)

object SignalEngine {

    fun analyze(candles: List<Candle>): IndicatorSnapshot {

        if (candles.size < 35 || candles.any {
                !it.open.isFinite() ||
                !it.high.isFinite() ||
                !it.low.isFinite() ||
                !it.close.isFinite() ||
                it.high < it.low ||
                it.close <= 0.0
            }) {
            return IndicatorSnapshot(
                null, null, null, null,
                "WAIT",
                "At least 35 valid candles are required."
            )
        }

        val closes = candles.map { it.close }

        val ema9 = ema(closes, 9)
        val ema21 = ema(closes, 21)
        val rsi = rsi(closes, 14)

        val macd = ema(closes, 12) - ema(closes, 26)

        val previous = closes.dropLast(1)
        val previousMacd =
            ema(previous, 12) - ema(previous, 26)

        val bullish =
            ema9 > ema21 &&
            rsi in 50.0..68.0 &&
            macd > previousMacd

        val bearish =
            ema9 < ema21 &&
            rsi in 32.0..50.0 &&
            macd < previousMacd

        val signal = when {
            bullish -> "BUY BIAS"
            bearish -> "SELL BIAS"
            else -> "WAIT"
        }

        val explanation = when (signal) {
            "BUY BIAS" ->
                "EMA and RSI show positive momentum. MACD is rising."

            "SELL BIAS" ->
                "EMA and RSI show negative momentum. MACD is falling."

            else ->
                "Indicators do not agree. Avoid forcing a trade."
        }

        return IndicatorSnapshot(
            rsi, ema9, ema21, macd,
            signal, explanation
        )
    }

    private fun ema(
        values: List<Double>,
        period: Int
    ): Double {
        val alpha = 2.0 / (period + 1.0)

        return values.drop(1).fold(values.first()) { previous, value ->
            alpha * value + (1.0 - alpha) * previous
        }
    }

    private fun rsi(
        values: List<Double>,
        period: Int
    ): Double {
        val changes = values.zipWithNext { a, b -> b - a }
        val recent = changes.takeLast(period)

        val gains = recent.filter { it > 0 }.sum() / period
        val losses = recent.filter { it < 0 }.sumOf { -it } / period

        if (losses == 0.0) return 100.0

        val rs = gains / losses
        return 100.0 - (100.0 / (1.0 + rs))
    }
}

