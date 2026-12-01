package com.quotexsmarttradeai

data class ChartDataQuality(
    val isUsable: Boolean,
    val status: String,
    val reasons: List<String>,
    val price: Double?,
    val rsi: Double?,
    val timeframe: String?
)

object ChartDataQualityChecker {

    fun check(data: ParsedChartData): ChartDataQuality {

        val reasons = mutableListOf<String>()

        val price = data.priceCandidates.singleOrNull()
        val rsi = data.rsiValues.singleOrNull()
        val timeframe = data.detectedTimeframes.singleOrNull()

        if (!data.hasPriceLabel) {
            reasons.add("Price label not detected")
        }

        if (price == null) {
            reasons.add("Price is missing or ambiguous")
        } else if (!price.isFinite() || price <= 0.0) {
            reasons.add("Price value is invalid")
        }

        if (!data.hasRsiLabel) {
            reasons.add("RSI label not detected")
        }

        if (rsi == null) {
            reasons.add("RSI is missing or ambiguous")
        } else if (!rsi.isFinite() || rsi !in 0.0..100.0) {
            reasons.add("RSI value is outside valid range")
        }

        if (timeframe == null) {
            reasons.add("Timeframe is missing or ambiguous")
        }

        val usable = reasons.isEmpty()

        return ChartDataQuality(
            isUsable = usable,
            status = if (usable) {
                "PRELIMINARY DATA - NOT VERIFIED"
            } else {
                "WAIT - INSUFFICIENT DATA"
            },
            reasons = reasons,
            price = price,
            rsi = rsi,
            timeframe = timeframe
        )
    }
}

