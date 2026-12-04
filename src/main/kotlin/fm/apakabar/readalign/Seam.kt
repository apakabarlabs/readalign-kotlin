package fm.apakabar.readalign

internal data class Seam(
    val keptAfterIt: Int,
    val comingUpToIt: Int,
    val insertionAt: Int? = null,
    val gapWord: RecognizedWord? = null,
)

internal fun agreement(
    kept: List<RecognizedWord>,
    coming: List<RecognizedWord>,
    overlapFrom: Double,
    coveredTo: Double,
): Seam {
    val tail = kept.dropWhile { it.start < overlapFrom }.map { normalize(it.text) }
    val head = coming.takeWhile { it.start < coveredTo }.map { normalize(it.text) }
    val run = longestRun(tail, head)
    if (run == null || (run.length <= 1 && run.length != head.size)) return Seam(0, 0)
    val agreementAt = kept.size - tail.size + run.inTail
    val hasOneWordInGap = run.inHead == 1 && isOneWordInGap(kept, coming.first(), agreementAt)
    return Seam(
        tail.size - (run.inTail + run.length),
        run.inHead + run.length,
        if (hasOneWordInGap) agreementAt else null,
        if (hasOneWordInGap) coming.first() else null,
    )
}

private data class Run(
    val length: Int,
    val inTail: Int,
    val inHead: Int,
)

private fun longestRun(
    tail: List<String>,
    head: List<String>,
): Run? {
    var longest: Run? = null
    for (first in tail.indices) {
        for (second in head.indices) {
            var length = 0
            while (first + length < tail.size &&
                second + length < head.size &&
                tail[first + length] == head[second + length]
            ) {
                length++
            }
            if (length > (longest?.length ?: 0)) longest = Run(length, first, second)
        }
    }
    return longest
}

private fun isOneWordInGap(
    kept: List<RecognizedWord>,
    gap: RecognizedWord,
    agreementAt: Int,
): Boolean {
    val previous = kept.getOrNull(agreementAt - 1) ?: return false
    val gapText = normalize(gap.text)
    val previousText = normalize(previous.text)
    return gap.start >= previous.end &&
        (gap.start + gap.end) / 2 < kept[agreementAt].start &&
        gapText.isNotEmpty() &&
        !previousText.endsWith(gapText) &&
        !gapText.endsWith(previousText)
}
