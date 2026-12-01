package com.quotexsmarttradeai

data class CandleCsvResult(
    val success: Boolean,
    val candles: List<Candle>,
    val message: String,
    val errorLine: Int? = null
)

object CandleCsvParser {

    private const val MAX_CANDLES = 500

    private val expectedHeaders = listOf(
        "timestamp_ms",
        "open",
        "high",
        "low",
        "close"
    )

    fun parse(
        csvText: String,
        timeframe: ChartTimeframe
    ): CandleCsvResult {

        if (csvText.isBlank()) {
            return failure("CSV data is empty")
        }

        val lines = csvText
            .removePrefix("\uFEFF")
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (lines.size < 2) {
            return failure("CSV must contain a header and candle rows")
        }

        val headers = lines.first()
            .split(",")
            .map { it.trim().lowercase() }

        if (headers != expectedHeaders) {
            return failure(
                "Invalid CSV header. Required: timestamp_ms,open,high,low,close"
            )
        }

        if (lines.size - 1 > MAX_CANDLES) {
            return failure("Maximum $MAX_CANDLES candles are allowed")
        }

        val candles = mutableListOf<Candle>()

        for (index in 1 until lines.size) {

            val lineNumber = index + 1
            val columns = lines[index].split(",")

            if (columns.size != 5) {
                return failure(
                    "Exactly 5 columns are required",
                    lineNumber
                )
            }

            val timestamp = columns[0].trim().toLongOrNull()
                ?: return failure(
                    "Invalid timestamp_ms",
                    lineNumber
                )

            val open = columns[1].trim().toDoubleOrNull()
                ?: return failure("Invalid open price", lineNumber)

            val high = columns[2].trim().toDoubleOrNull()
                ?: return failure("Invalid high price", lineNumber)

            val low = columns[3].trim().toDoubleOrNull()
                ?: return failure("Invalid low price", lineNumber)

            val close = columns[4].trim().toDoubleOrNull()
                ?: return failure("Invalid close price", lineNumber)

            val candle = Candle(
                open = open,
                high = high,
                low = low,
                close = close,
                timestamp = timestamp
            )

            if (!candle.isValid()) {
                return failure(
                    "Invalid OHLC values",
                    lineNumber
                )
            }

            if (timestamp <= 0L) {
                return failure(
                    "Timestamp must be positive milliseconds",
                    lineNumber
                )
            }

            if (timestamp % timeframe.durationMillis != 0L) {
                return failure(
                    "Timestamp does not match ${timeframe.label}",
                    lineNumber
                )
            }

            if (candles.isNotEmpty()) {

                val previous = candles.last()

                if (timestamp <= previous.timestamp) {
                    return failure(
                        "Duplicate or out-of-order timestamp",
                        lineNumber
                    )
                }

                if (
                    timestamp - previous.timestamp !=
                    timeframe.durationMillis
                ) {
                    return failure(
                        "Missing candle between rows",
                        lineNumber
                    )
                }
            }

            candles.add(candle)
        }

        if (candles.size < 35) {
            return failure(
                "At least 35 candles are required. Received ${candles.size}"
            )
        }

        val validation = CandleSeriesValidator.validate(
            candles = candles,
            timeframe = timeframe
        )

        if (!validation.isValid) {
            return failure(validation.message)
        }

        return CandleCsvResult(
            success = true,
            candles = candles,
            message = "Successfully validated ${candles.size} candles for ${timeframe.label}"
        )
    }

    private fun failure(
        message: String,
        line: Int? = null
    ): CandleCsvResult {

        return CandleCsvResult(
            success = false,
            candles = emptyList(),
            message = message,
            errorLine = line
        )
    }
}

