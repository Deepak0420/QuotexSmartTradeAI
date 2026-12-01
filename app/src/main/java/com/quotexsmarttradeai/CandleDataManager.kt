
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

        ChartTimeframe.values().forEach { timeframe ->
            candles[timeframe] = mutableListOf()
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
            return result(
                false,
                "No candle data received"
            )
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

        // Work on a temporary copy.
        // Original data will not change unless the full batch succeeds.
        val workingCopy = current.toMutableList()

        for (candle in sorted) {

            val existingIndex = workingCopy.indexOfFirst {
                it.timestamp == candle.timestamp
            }

            if (existingIndex >= 0) {
                // Update an existing candle safely.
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

        // Verify strict timestamp ordering before committing.
        for (i in 1 until workingCopy.size) {
            if (
                workingCopy[i].timestamp <=
                workingCopy[i - 1].timestamp
            ) {
                return result(
                    false,
                    "Candle timestamp ordering failed",
                    current.size
                )
            }
        }

        // Keep only the newest candles.
        while (workingCopy.size > maximumCandles) {
            workingCopy.removeAt(0)
        }

        // Commit the complete batch in one operation.
        current.clear()
        current.addAll(workingCopy)

        return result(
            true,
            "Complete batch accepted",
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
