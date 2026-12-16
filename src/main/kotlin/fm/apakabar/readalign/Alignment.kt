package fm.apakabar.readalign

import kotlin.math.max

/** One written word lined up with one heard word, or with the two that stood in for it. */
data class WordMatch(
    val expected: IntRange,
    val heard: IntRange,
)

internal class Alignment(
    private val expected: List<String>,
    private val heard: List<String>,
    private val threshold: Double,
    equivalent: ((String, String, String?) -> Boolean)?,
    printedParts: List<List<String>>,
    numbers: NumberMoves,
) {
    private val gapPenalty = Rules.shared.gapPenalty
    private val moves = Moves(expected, heard, threshold, equivalent, printedParts, numbers)

    fun scores(): Array<DoubleArray> {
        val score = Array(expected.size + 1) { DoubleArray(heard.size + 1) }
        for (row in 1..expected.size) score[row][0] = row * gapPenalty
        for (column in 1..heard.size) score[0][column] = column * gapPenalty
        for (row in 1..expected.size) {
            for (column in 1..heard.size) {
                var best = score[row - 1][column - 1] + moves.straight(row - 1, column - 1)
                best = max(best, score[row - 1][column] + gapPenalty)
                best = max(best, score[row][column - 1] + gapPenalty)
                for (span in moves.consideredSpansForExpectedAt(row - 1)) {
                    if (column >= span) {
                        best = max(best, score[row - 1][column - span] + moves.joinedHeard(row - 1, column - 1, span))
                    }
                }
                for (span in moves.joinedExpectedSpans(row, column - 1)) {
                    best = max(best, score[row - span][column - 1] + moves.joinedExpected(row - 1, column - 1, span))
                }
                if (row >= PAIR && column >= PAIR) {
                    best = max(best, score[row - PAIR][column - PAIR] + moves.joinedPair(row - 1, column - 1))
                }
                score[row][column] = best
            }
        }
        return score
    }

    fun matches(score: Array<DoubleArray>): List<WordMatch> {
        val matches = mutableListOf<WordMatch>()
        var row = expected.size
        var column = heard.size
        while (row > 0 && column > 0) {
            val step = stepInto(score, row, column)
            if (step.kept) {
                matches.add(WordMatch(row - step.rows until row, column - step.columns until column))
            }
            row -= step.rows
            column -= step.columns
        }
        return matches.reversed()
    }

    private data class Step(
        val rows: Int,
        val columns: Int,
        val kept: Boolean,
    )

    private fun stepInto(
        score: Array<DoubleArray>,
        row: Int,
        column: Int,
    ): Step {
        val cell = score[row][column]
        val straight = moves.straight(row - 1, column - 1)
        val cameStraight = cell == score[row - 1][column - 1] + straight
        val heardSpan = if (cameStraight) null else heardJoinInto(score, row, column)
        val expectedSpan = expectedJoinInto(score, row, column)
        return when {
            cameStraight -> Step(1, 1, straight >= threshold)
            heardSpan != null ->
                Step(1, heardSpan, moves.joinedHeard(row - 1, column - 1, heardSpan) >= moves.joinThreshold)
            row >= PAIR &&
                column >= PAIR &&
                cell == score[row - PAIR][column - PAIR] + moves.joinedPair(row - 1, column - 1) ->
                Step(PAIR, PAIR, moves.joinedPair(row - 1, column - 1) >= moves.joinThreshold)
            expectedSpan != null ->
                Step(expectedSpan, 1, moves.joinedExpected(row - 1, column - 1, expectedSpan) >= moves.joinThreshold)
            cell == score[row - 1][column] + gapPenalty -> Step(1, 0, false)
            else -> Step(0, 1, false)
        }
    }

    private fun heardJoinInto(
        score: Array<DoubleArray>,
        row: Int,
        column: Int,
    ): Int? =
        moves.consideredSpansForExpectedAt(row - 1).firstOrNull { span ->
            column >= span &&
                score[row][column] == score[row - 1][column - span] + moves.joinedHeard(row - 1, column - 1, span)
        }

    private fun expectedJoinInto(
        score: Array<DoubleArray>,
        row: Int,
        column: Int,
    ): Int? =
        moves.joinedExpectedSpans(row, column - 1).firstOrNull { span ->
            score[row][column] == score[row - span][column - 1] + moves.joinedExpected(row - 1, column - 1, span)
        }

    companion object {
        /**
         * Two rows or columns of the table, which is what a join looks back at. Not a
         * tuned value: a pair is two by arithmetic. How far a join may reach on the heard
         * side is `join_span` in the rules.
         */
        const val PAIR = 2
    }
}
