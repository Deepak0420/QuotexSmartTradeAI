package com.quotexsmarttradeai

data class ValidatedSignalResult(
    val isDataValid: Boolean,
    val validationMessage: String,
    val signal: SignalResult?
)

object ValidatedSignalEngine {

    fun analyze(
        candles: List<Candle>,
        timeframe: ChartTimeframe
    ): ValidatedSignalResult {

        val validation = CandleSeriesValidator.validate(
            candles = candles,
            timeframe = timeframe
        )

        if (!validation.isValid) {
            return ValidatedSignalResult(
                isDataValid = false,
                validationMessage = validation.message,
                signal = null
            )
        }

        val signal = SignalEngine.analyze(candles)

        return ValidatedSignalResult(
            isDataValid = true,
            validationMessage = "Validated ${timeframe.label} candle data",
            signal = signal
        )
    }
}

