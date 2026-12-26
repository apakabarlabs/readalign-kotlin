package fm.apakabar.readalign

internal fun joinable(words: List<String>): Boolean = words.all { it.isNotEmpty() && !hasFigures(it) }

internal class NumberMoves(
    private val numerals: Numerals?,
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
        val writtenReadings = expectedReadings[row]
        val saidReadings = heardReadings[column]
        val figures = hasFigures(written) || hasFigures(said)
        if (writtenReadings == null && saidReadings == null && !figures) return null
        val same =
            when {
                written == said -> true
                writtenReadings != null && saidReadings != null -> writtenReadings.shares(saidReadings)
                writtenReadings != null -> !hasFigures(said) && writtenReadings.says(said)
                saidReadings != null -> !hasFigures(written) && saidReadings.says(written)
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
            else -> worth(parts, expectedReadings[row], expected[row])
        }

    fun joinedExpected(
        parts: List<String>,
        column: Int,
    ): Double? =
        when {
            writtenTogether(parts, heard[column]) -> 1.0
            else -> worth(parts, heardReadings[column], heard[column])
        }

    private fun codeForm(text: String): String = numerals?.readingForm(text) ?: fold(text)

    private fun writtenTogether(
        parts: List<String>,
        token: String,
    ): Boolean {
        val numeric = hasFigures(token) || parts.any(::hasFigures)
        if (token.isEmpty() || parts.any { it.isEmpty() }) return false
        return numeric && codeForm(parts.joinToString("")) == codeForm(token)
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
            !hasFigures(part) && readings.says(part)
        } else {
            fold(heard[column]) == fold(part)
        }
    }

    fun heardInFiguresOnly(column: Int): Boolean = heardReadings[column] == null && hasFigures(heard[column])

    fun longestForHeard(column: Int): Int = heardReadings[column]?.longest ?: 0

    private fun worth(
        parts: List<String>,
        readings: Readings?,
        token: String,
    ): Double? {
        val said = readings != null && joinable(parts) && readings.says(parts.joinToString(" "))
        return when {
            said -> 1.0
            readings != null || hasFigures(token) -> Double.NEGATIVE_INFINITY
            else -> null
        }
    }
}
