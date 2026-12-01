package com.quotexsmarttradeai

data class ParsedChartData(
    val rawText: String,
    val priceCandidates: List<Double>,
    val rsiValues: List<Double>,
    val detectedTimeframes: List<String>,
    val hasPriceLabel: Boolean,
    val hasRsiLabel: Boolean
)

object ChartDataParser {

    private val numberRegex = Regex(
        """(?<![A-Za-z])\d{1,3}(?:,\d{3})*(?:\.\d+)?|\d+(?:\.\d+)?"""
    )

    fun parse(rawText: String): ParsedChartData {

        val lines = rawText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val priceCandidates = mutableListOf<Double>()
        val rsiValues = mutableListOf<Double>()

        var hasPriceLabel = false
        var hasRsiLabel = false

        val timeframes = mutableSetOf<String>()

        for (line in lines) {

            val normalized = line.lowercase()

            if (
                normalized.contains("price") ||
                normalized.contains("quote") ||
                normalized.contains("rate")
            ) {
                hasPriceLabel = true

                extractNumbers(line).forEach {
                    if (it > 0.0) {
                        priceCandidates.add(it)
                    }
                }
            }

            if (
                normalized.contains("rsi") ||
                normalized.contains("relative strength")
            ) {
                hasRsiLabel = true

                extractNumbers(line).forEach {
                    if (it in 0.0..100.0) {
                        rsiValues.add(it)
                    }
                }
            }

            if (
                Regex("""\b1\s*m(in)?\b""").containsMatchIn(normalized)
            ) {
                timeframes.add("1m")
            }

            if (
                Regex("""\b5\s*m(in)?\b""").containsMatchIn(normalized)
            ) {
                timeframes.add("5m")
            }
        }

        return ParsedChartData(
            rawText = rawText,
            priceCandidates = priceCandidates.distinct(),
            rsiValues = rsiValues.distinct(),
            detectedTimeframes = timeframes.toList(),
            hasPriceLabel = hasPriceLabel,
            hasRsiLabel = hasRsiLabel
        )
    }

    private fun extractNumbers(text: String): List<Double> {

        return numberRegex.findAll(text)
            .mapNotNull { match ->

                match.value
                    .replace(",", "")
                    .toDoubleOrNull()
            }
            .toList()
    }
}

