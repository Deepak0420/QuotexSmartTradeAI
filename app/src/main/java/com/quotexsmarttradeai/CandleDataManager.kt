
package com.quotexsmarttradeai

enum class ChartTimeframe(
    val label: String,
    val durationMillis: Long
) {
    ONE_MINUTE("1m", 60_000L),
    FIVE_MINUTES("5m", 300_000L)
}

data class CandleBatchResult(
    val accepted: Boolean,
    val message: String,
    val candleCount: Int
)

class CandleDataManager(
    private val maximumCandles: Int = 500
) {

    private val candles = mutableMapOf<
        ChartTimeframe,
        MutableList<Candle>
    >()

    init {
        require(maximumCandles >= 35) {
            "At least 35 candle slots are required"
        }

        ChartTimeframe.values().forEach {
            candles[it] = mutableListOf()
        }
    }

    @Synchronized
    fun addCandle(
        timeframe: ChartTimeframe,
        candle: Candle
    ): CandleBatchResult {
        return addCandles(timeframe, listOf(candle))
    }

    @Synchronized
    fun addCandles(
        timeframe: ChartTimeframe,
        newCandles: List<Candle>
    ): CandleBatchResult {

        if (newCandles.isEmpty()) {
            return result(false, "No candle data received")
        }

        if (newCandles.any {
                !it.isValid() || it.timestamp <= 0L
            }
        ) {
            return result(
                false,
                "Batch contains invalid candles"
            )
        }

        // Verify timeframe alignment.
        if (newCandles.any {
                it.timestamp % timeframe.durationMillis != 0L
            }
        ) {
            return result(
                false,
                "Candle timestamp does not match ${timeframe.label} interval"
            )
        }

        val sorted = newCandles.sortedBy {
            it.timestamp
        }

        for (i in 1 until sorted.size) {
            if (
                sorted[i].timestamp ==
                sorted[i - 1].timestamp
            ) {
                return result(
                    false,
                    "Duplicate timestamps in batch"
                )
            }
        }

        val current = candles[timeframe]
            ?: return result(
                false,
                "Unsupported timeframe"
            )

        val workingCopy = current.toMutableList()

        for (candle in sorted) {

            val existingIndex = workingCopy.indexOfFirst {
                it.timestamp == candle.timestamp
            }

            if (existingIndex >= 0) {
                workingCopy[existingIndex] = candle
                continue
            }

            if (
                workingCopy.isNotEmpty() &&
                candle.timestamp < workingCopy.last().timestamp
            ) {
                return result(
                    false,
                    "Out-of-order candle rejected. No changes saved.",
                    current.size
                )
            }

            workingCopy.add(candle)
        }

        for (i in 1 until workingCopy.size) {

            val previous = workingCopy[i - 1]
            val next = workingCopy[i]

            if (next.timestamp <= previous.timestamp) {
                return result(
                    false,
                    "Candle timestamp ordering failed",
                    current.size
                )
            }

            if (
                previous.timestamp % timeframe.durationMillis != 0L ||
                next.timestamp % timeframe.durationMillis != 0L
            ) {
                return result(
                    false,
                    "Stored candle timeframe validation failed",
                    current.size
                )
            }
        }

        while (workingCopy.size > maximumCandles) {
            workingCopy.removeAt(0)
        }

        // Commit only after all checks pass.
        current.clear()
        current.addAll(workingCopy)

        return result(
            true,
            "Validated ${timeframe.label} candle batch accepted",
            current.size
        )
    }

    @Synchronized
    fun getCandles(
        timeframe: ChartTimeframe
    ): List<Candle> {
        return candles[timeframe]?.toList()
            ?: emptyList()
    }

    @Synchronized
    fun getLatestCandle(
        timeframe: ChartTimeframe
    ): Candle? {
        return candles[timeframe]?.lastOrNull()
    }

    @Synchronized
    fun clear(timeframe: ChartTimeframe) {
        candles[timeframe]?.clear()
    }

    @Synchronized
    fun clearAll() {
        candles.values.forEach {
            it.clear()
        }
    }

    @Synchronized
    fun hasEnoughData(
        timeframe: ChartTimeframe
    ): Boolean {
        return candles[timeframe]?.size?.let {
            it >= 35
        } ?: false
    }

    private fun result(
        accepted: Boolean,
        message: String,
        count: Int = 0
    ): CandleBatchResult {
        return CandleBatchResult(
            accepted = accepted,
            message = message,
            candleCount = count
        )
    }
}
