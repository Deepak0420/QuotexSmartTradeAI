package com.quotexsmarttradeai

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ChartAnalysisState(
    val isUsable: Boolean = false,
    val status: String = "WAITING FOR CHART DATA",
    val reasons: List<String> = listOf("Start screen reading to inspect the chart"),
    val lastUpdated: Long? = null
)

object ChartAnalysisRepository {

    private val _state = MutableStateFlow(ChartAnalysisState())

    val state: StateFlow<ChartAnalysisState> = _state.asStateFlow()

    @Synchronized
    fun publish(
        isUsable: Boolean,
        status: String,
        reasons: List<String>
    ) {
        _state.value = ChartAnalysisState(
            isUsable = isUsable,
            status = status,
            reasons = reasons.toList(),
            lastUpdated = System.currentTimeMillis()
        )
    }

    @Synchronized
    fun reset() {
        _state.value = ChartAnalysisState()
    }
}

