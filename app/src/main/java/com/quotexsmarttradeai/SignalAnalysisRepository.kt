package com.quotexsmarttradeai

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SignalAnalysisState(
    val timeframe: ChartTimeframe = ChartTimeframe.ONE_MINUTE,
    val status: String = "WAITING FOR CANDLE DATA",
    val signal: SignalResult? = null,
    val isDataValid: Boolean = false,
    val candleCount: Int = 0,
    val lastUpdated: Long? = null
)

object SignalAnalysisRepository {

    private val candleManager = CandleDataManager()

    private val _state = MutableStateFlow(
        SignalAnalysisState()
    )

    val state: StateFlow<SignalAnalysisState> =
        _state.asStateFlow()

    @Synchronized
    fun addCandles(
        timeframe: ChartTimeframe,
        candles: List<Candle>
    ): CandleBatchResult {

        val batchResult = candleManager.addCandles(
            timeframe,
            candles
        )

        if (!batchResult.accepted) {
            _state.value = SignalAnalysisState(
                timeframe = timeframe,
                status = batchResult.message,
                candleCount = batchResult.candleCount,
                isDataValid = false,
                signal = null,
                lastUpdated = System.currentTimeMillis()
            )

            return batchResult
        }

        val storedCandles = candleManager.getCandles(timeframe)

        val analysis = ValidatedSignalEngine.analyze(
            candles = storedCandles,
            timeframe = timeframe
        )

        _state.value = SignalAnalysisState(
            timeframe = timeframe,
            status = analysis.validationMessage,
            signal = analysis.signal,
            isDataValid = analysis.isDataValid,
            candleCount = storedCandles.size,
            lastUpdated = System.currentTimeMillis()
        )

        return batchResult
    }

    @Synchronized
    fun getCurrentState(): SignalAnalysisState {
        return _state.value
    }

    @Synchronized
    fun reset() {
        candleManager.clearAll()
        _state.value = SignalAnalysisState()
    }
}

