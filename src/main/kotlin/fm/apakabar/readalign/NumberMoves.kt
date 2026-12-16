package fm.apakabar.readalign

internal fun joinable(words: List<String>): Boolean = words.all { it.isNotEmpty() && !hasFigures(it) }

internal class NumberMoves(
    private val expected: List<String>,
    private val heard: List<String>,
    private val expectedReadings: List<Readings?>,
    private val heardReadings: List<Readings?>,
) {
    fun straight(
        row: Int,
        column: Int,
        mismatch: Double,
    ): Double? {
        val written = expected[row]
        val said = heard[column]
        if (!hasFigures(written) && !hasFigures(said)) return null
        val writtenReadings = expectedReadings[row]
        val saidReadings = heardReadings[column]
        val same =
            when {
                written == said -> true
                writtenReadings != null && saidReadings != null -> writtenReadings.shares(saidReadings)
                writtenReadings != null -> !hasFigures(said) && writtenReadings.says(fold(said))
                saidReadings != null -> !hasFigures(written) && saidReadings.says(fold(written))
                else -> false
            }
        return if (same) 1.0 else mismatch
    }

    fun joinedHeard(
        row: Int,
        parts: List<String>,
    ): Double? =
        when {
            writtenTogether(parts, expected[row]) -> 1.0
            hasFigures(expected[row]) -> worth(parts, expectedReadings[row])
            else -> null
        }

    fun joinedExpected(
        parts: List<String>,
        column: Int,
    ): Double? =
        when {
            writtenTogether(parts, heard[column]) -> 1.0
            hasFigures(heard[column]) -> worth(parts, heardReadings[column])
            else -> null
        }

    private fun writtenTogether(
        parts: List<String>,
        token: String,
    ): Boolean {
        if (!hasFigures(token) && parts.none(::hasFigures)) return false
        return token.isNotEmpty() && parts.all { it.isNotEmpty() } && fold(parts.joinToString("")) == fold(token)
    }

    fun longestForExpected(row: Int): Int =
        maxOf(expectedReadings[row]?.longest ?: 0, if (hasFigures(expected[row])) clusters(expected[row]).size else 0)

    fun saysPartByPart(
        printed: List<String>,
        first: Int,
        span: Int,
    ): Boolean =
        printed.size == span &&
            span > 1 &&
            printed.indices.all { saysPart(printed[it], first + it) } &&
            printed.indices.any { heardReadings[first + it] != null }

    private fun saysPart(
        part: String,
        column: Int,
    ): Boolean {
        val readings = heardReadings[column]
        return if (readings != null) {
            !hasFigures(part) && readings.says(fold(part))
        } else {
            fold(heard[column]) == fold(part)
        }
    }

    fun longestForHeard(column: Int): Int = heardReadings[column]?.longest ?: 0

    private fun worth(
        parts: List<String>,
        readings: Readings?,
    ): Double {
        val said = readings != null && joinable(parts) && readings.says(fold(parts.joinToString("")))
        return if (said) 1.0 else Double.NEGATIVE_INFINITY
    }
}
