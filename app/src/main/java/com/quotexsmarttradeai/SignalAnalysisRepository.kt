package com.quotexsmarttradeai

import android.content.Context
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
    fun initialize(context: Context) {
        val appContext = context.applicationContext

        SignalHistoryRepository.initialize(appContext)
        SignalOutcomeRepository.initialize(appContext)
    }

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

        // Evaluate each completed candle against the signal
        // generated from the previous completed candle.
        val outcomeStatus = processCompletedCandles(
            timeframe = timeframe,
            candles = storedCandles
        )

        // Analyze the latest completed candle for the dashboard.
        val analysis = ValidatedSignalEngine.analyze(
            candles = storedCandles,
            timeframe = timeframe
        )

        var finalStatus = analysis.validationMessage

        if (outcomeStatus.isNotBlank()) {
            finalStatus += " | $outcomeStatus"
        }

        if (analysis.isDataValid && analysis.signal != null) {

            val latestCandle = storedCandles.lastOrNull()

            if (latestCandle != null) {

                val saved = SignalHistoryRepository.record(
                    timeframe = timeframe,
                    candleTimestamp = latestCandle.timestamp,
                    signal = analysis.signal
                )

                if (!saved) {
                    finalStatus += " | SIGNAL HISTORY SAVE FAILED"
                }
            }
        }

        _state.value = SignalAnalysisState(
            timeframe = timeframe,
            status = finalStatus,
            signal = analysis.signal,
            isDataValid = analysis.isDataValid,
            candleCount = storedCandles.size,
            lastUpdated = System.currentTimeMillis()
        )

        return batchResult
    }

    private fun processCompletedCandles(
        timeframe: ChartTimeframe,
        candles: List<Candle>
    ): String {

        if (candles.size < 36) {
            return "WAITING FOR NEXT COMPLETED CANDLE"
        }

        var confirmedCount = 0
        var failedCount = 0

        // Index 35 means:
        // First 35 candles generate the signal.
        // Candle at index 35 is used for entry and outcome.
        for (index in 35 until candles.size) {

            val signalCandles = candles.subList(0, index)
            val entryCandle = candles[index]

            val signalAnalysis = ValidatedSignalEngine.analyze(
                candles = signalCandles,
                timeframe = timeframe
            )

            if (
                !signalAnalysis.isDataValid ||
                signalAnalysis.signal == null
            ) {
                continue
            }

            val direction = signalAnalysis.signal.direction

            if (direction == SignalDirection.WAIT) {
                continue
            }

            val signalCandle = signalCandles.last()

            // The next candle's OPEN is the entry price.
            val pendingSaved = SignalOutcomeRepository.recordPending(
                timeframe = timeframe,
                signalCandleTimestamp = signalCandle.timestamp,
                entryCandleTimestamp = entryCandle.timestamp,
                direction = direction,
                entryPrice = entryCandle.open
            )

            // The same completed candle's CLOSE determines
            // WIN, LOSS or DRAW against its OPEN entry price.
            val confirmed = SignalOutcomeRepository.confirm(
                timeframe = timeframe,
                entryCandleTimestamp = entryCandle.timestamp,
                closingPrice = entryCandle.close
            )

            if (confirmed) {
                confirmedCount++
            } else if (!pendingSaved) {
                // A previously saved result may already exist.
                // Do not create a false failure for duplicates.
            } else {
                failedCount++
            }
        }

        return when {
            confirmedCount > 0 ->
                "$confirmedCount CANDLE OUTCOME(S) CONFIRMED"

            failedCount > 0 ->
                "OUTCOME SAVE NEEDS CHECK"

            else ->
                "NO NEW OUTCOME TO CONFIRM"
        }
    }

    @Synchronized
    fun getCurrentState(): SignalAnalysisState {
        return _state.value
    }

    @Synchronized
    fun getSignalHistory(): List<SignalHistoryEntry> {
        return SignalHistoryRepository.getHistory()
    }

    @Synchronized
    fun getOutcomeHistory(): List<SignalOutcomeEntry> {
        return SignalOutcomeRepository.getHistory()
    }

    @Synchronized
    fun getOutcomeStats(): SignalOutcomeStats {
        return SignalOutcomeRepository.getStats()
    }

    @Synchronized
    fun reset() {
        candleManager.clearAll()
        _state.value = SignalAnalysisState()
    }
}

