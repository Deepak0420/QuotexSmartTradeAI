
package com.quotexsmarttradeai

data class CandleSeriesValidation(
    val isValid: Boolean,
    val message: String,
    val candleCount: Int
)

object CandleSeriesValidator {

    fun validate(
        candles: List<Candle>,
        timeframe: ChartTimeframe
    ): CandleSeriesValidation {

        if (candles.isEmpty()) {
            return invalid("No candle data received", 0)
        }

        if (candles.size < 35) {
            return invalid(
                "At least 35 candles are required",
                candles.size
            )
        }

        if (candles.any { !it.isValid() || it.timestamp <= 0L }) {
            return invalid(
                "Invalid candle data detected",
                candles.size
            )
        }

        for (i in candles.indices) {
            if (candles[i].timestamp % timeframe.durationMillis != 0L) {
                return invalid(
                    "Candle timestamp does not match ${timeframe.label}",
                    candles.size
                )
            }
        }

        for (i in 1 until candles.size) {
            val previous = candles[i - 1]
            val current = candles[i]

            if (current.timestamp <= previous.timestamp) {
                return invalid(
                    "Candles are not in chronological order",
                    candles.size
                )
            }

            if (
                current.timestamp - previous.timestamp !=
                timeframe.durationMillis
            ) {
                return invalid(
                    "Missing candle detected in ${timeframe.label} series",
                    candles.size
                )
            }
        }

        return CandleSeriesValidation(
            isValid = true,
            message = "Candle sequence validated",
            candleCount = candles.size
        )
    }

    private fun invalid(
        message: String,
        count: Int
    ) = CandleSeriesValidation(
        isValid = false,
        message = message,
        candleCount = count
    )
}
