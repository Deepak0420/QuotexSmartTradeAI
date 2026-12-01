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

        if (!candle.isValid()) {
            return result(
                false,
                "Invalid OHLC candle"
            )
        }

        if (candle.timestamp <= 0L) {
            return result(
                false,
                "Candle timestamp is missing"
            )
        }

        val list = candles[timeframe] ?: return result(
            false,
            "Unsupported timeframe"
        )

        val existingIndex = list.indexOfFirst {
            it.timestamp == candle.timestamp
        }

        if (existingIndex >= 0) {
            list[existingIndex] = candle

            return result(
                true,
                "Existing candle updated",
                list.size
            )
        }

        if (
            list.isNotEmpty() &&
            candle.timestamp < list.last().timestamp
        ) {
            return result(
                false,
                "Out-of-order candle rejected",
                list.size
            )
        }

        list.add(candle)

        while (list.size > maximumCandles) {
            list.removeAt(0)
        }

        return result(
            true,
            "Candle accepted",
            list.size
        )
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

        if (newCandles.any { !it.isValid() || it.timestamp <= 0L }) {
            return result(
                false,
                "Batch contains invalid candles"
            )
        }

        val sorted = newCandles.sortedBy {
            it.timestamp
        }

        for (i in 1 until sorted.size) {
            if (sorted[i].timestamp == sorted[i - 1].timestamp) {
                return result(
                    false,
                    "Duplicate timestamps in batch"
                )
            }
        }

        var acceptedCount = 0

        for (candle in sorted) {

            val response = addCandle(
                timeframe,
                candle
            )

            if (!response.accepted) {
                return result(
                    false,
                    response.message,
                    acceptedCount
                )
            }

            acceptedCount++
        }

        return result(
            true,
            "Batch accepted",
            acceptedCount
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

        return getCandles(timeframe).size >= 35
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

