package fm.apakabar.readalign

import kotlin.math.max
import kotlin.math.min

internal fun similarity(
    left: String,
    right: String,
): Double = letterSimilarity(fold(left), fold(right))

/** Compares normalized spellings without removing additional marks. */
fun letterSimilarity(
    written: String,
    said: String,
): Double =
    when {
        written == said -> 1.0
        written.isEmpty() || said.isEmpty() -> 0.0
        else -> {
            val writtenLetters = clusters(written)
            val saidLetters = clusters(said)
            1 - editDistance(writtenLetters, saidLetters).toDouble() / max(writtenLetters.size, saidLetters.size)
        }
    }

internal fun editDistance(
    left: List<String>,
    right: List<String>,
): Int {
    var previous = IntArray(right.size + 1) { it }
    for (row in 1..left.size) {
        val current = IntArray(right.size + 1)
        current[0] = row
        for (column in 1..right.size) {
            val substitution = previous[column - 1] + if (left[row - 1] == right[column - 1]) 0 else 1
            current[column] = min(min(previous[column] + 1, current[column - 1] + 1), substitution)
        }
        previous = current
    }
    return previous[right.size]
}
