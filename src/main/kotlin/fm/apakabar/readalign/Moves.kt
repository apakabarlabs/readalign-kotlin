package fm.apakabar.readalign

import fm.apakabar.readalign.Alignment.Companion.PAIR
import kotlin.math.max

internal class Moves(
    private val expected: List<String>,
    private val heard: List<String>,
    private val threshold: Double,
    private val equivalent: ((String, String, String?) -> Boolean)?,
    private val printedParts: List<List<String>>,
    private val numbers: NumberMoves,
) {
    private val mismatchPenalty = Rules.shared.mismatchPenalty

    val joinThreshold: Double get() = max(threshold, Rules.shared.joinFloor)

    private fun before(row: Int): String? = if (row > 0) expected[row - 1] else null

    fun straight(
        row: Int,
        column: Int,
    ): Double {
        if (equivalent?.invoke(expected[row], heard[column], before(row)) == true) return 1.0
        return numbers.straight(row, column, mismatchPenalty)
            ?: worth(similarity(expected[row], heard[column]), threshold)
    }

    fun joinedHeard(
        row: Int,
        column: Int,
        span: Int,
    ): Double {
        val parts = heard.subList(column - span + 1, column + 1)
        val joined = parts.joinToString("")
        val number = numbers.joinedHeard(row, parts)
        return when {
            number != null -> number
            numbers.saysPartByPart(printedParts[row], column - span + 1, span) -> 1.0
            parts.any(::hasFigures) -> if (vouches(listOf(expected[row]), parts, before(row))) 1.0 else mismatchPenalty
            !joinable(parts) || expected[row].isEmpty() -> mismatchPenalty
            equivalent?.invoke(expected[row], joined, before(row)) == true -> 1.0
            span > spansForExpectedAt(row) -> Double.NEGATIVE_INFINITY
            else -> worth(similarity(expected[row], joined), joinThreshold)
        }
    }

    fun spansForExpectedAt(row: Int): Int = max(Rules.shared.joinSpan, printedParts[row].size)

    fun consideredSpansForExpectedAt(row: Int): IntRange {
        val farthest = maxOf(spansForExpectedAt(row), Rules.shared.vouchedJoinSpan, numbers.longestForExpected(row))
        return PAIR..farthest
    }

    fun joinedExpected(
        row: Int,
        column: Int,
        span: Int,
    ): Double {
        val parts = expected.subList(row - span + 1, row + 1)
        val joined = parts.joinToString("")
        val wordBefore = if (row >= span) expected[row - span] else null
        val spelledOut = { joinable(parts) && heard[column].isNotEmpty() && fold(joined) == fold(heard[column]) }
        val number = vouchedFigures(numbers.joinedExpected(parts, column), parts, column, wordBefore)
        return when {
            number != null -> number
            span > Rules.shared.vouchedJoinSpan -> if (spelledOut()) 1.0 else Double.NEGATIVE_INFINITY
            !joinable(parts) || heard[column].isEmpty() -> mismatchPenalty
            equivalent?.invoke(joined, heard[column], wordBefore) == true -> 1.0
            span > PAIR -> if (spelledOut()) 1.0 else Double.NEGATIVE_INFINITY
            else -> worth(similarity(joined, heard[column]), joinThreshold)
        }
    }

    fun joinedExpectedSpans(
        row: Int,
        column: Int,
    ): IntRange {
        val characters = clusters(heard[column]).size
        val farthest = maxOf(Rules.shared.vouchedJoinSpan, characters, numbers.longestForHeard(column))
        return PAIR..minOf(row, farthest)
    }

    fun joinedPair(
        row: Int,
        column: Int,
    ): Double {
        val written = expected[row - 1] + expected[row]
        val said = heard[column - 1] + heard[column]
        val wordBefore = if (row > 1) expected[row - PAIR] else null
        return when {
            !joinable(expected.subList(row - 1, row + 1)) || !joinable(heard.subList(column - 1, column + 1)) ->
                mismatchPenalty
            equivalent?.invoke(written, said, wordBefore) == true -> 1.0
            (0 until PAIR).any { offset ->
                numbers.straight(row - offset, column - offset, mismatchPenalty) == mismatchPenalty
            } -> mismatchPenalty
            else -> worth(similarity(written, said), joinThreshold)
        }
    }

    private fun vouchedFigures(
        number: Double?,
        parts: List<String>,
        column: Int,
        wordBefore: String?,
    ): Double? {
        if (number != Double.NEGATIVE_INFINITY || !numbers.heardInFiguresOnly(column)) return number
        val vouched = parts.size <= Rules.shared.vouchedJoinSpan && vouches(parts, listOf(heard[column]), wordBefore)
        return if (vouched) 1.0 else Double.NEGATIVE_INFINITY
    }

    private fun vouches(
        written: List<String>,
        said: List<String>,
        wordBefore: String?,
    ): Boolean =
        written.all { it.isNotEmpty() } &&
            said.all { it.isNotEmpty() } &&
            equivalent?.invoke(written.joinToString(""), said.joinToString(""), wordBefore) == true

    private fun worth(
        similarity: Double,
        bar: Double,
    ): Double = if (similarity >= bar) similarity else mismatchPenalty
}
