package fm.apakabar.readalign

import kotlin.math.max

/** A word a recogniser returned, and where in the recording it heard it. */
data class RecognizedWord(
    val text: String,
    val start: Double,
    val end: Double,
)

/** When one word of the text was spoken. */
data class WordSpan(
    val start: Double,
    val end: Double,
)

/**
 * Lines a recogniser's output up with the text that was read, and says when each word of
 * that text was spoken.
 *
 * Not transcription: the words are known in advance, and the recogniser is only asked
 * where they are. It gets some of them wrong, the more so the further the text is from
 * what it was trained on, so words are paired by how alike they look on paper, and a word
 * left unpaired has its time taken from the words around it.
 */

data class SpokenLanguage(
    val weighting: SpeechWeighting = EnglishSyllableWeighting(),
    val numerals: Numerals? = null,
)

object TranscriptAligner {
    val matchThreshold: Double get() = Rules.shared.matchThreshold

    /**
     * One span per written word, in reading order.
     *
     * A recording nothing was heard in comes back empty rather than with a span per word,
     * because every span would be a guess dressed as a measurement.
     */
    fun align(
        expected: List<String>,
        heard: List<RecognizedWord>,
        duration: Double,
        language: SpokenLanguage = SpokenLanguage(),
        equivalent: ((String, String, String?) -> Boolean)? = null,
    ): List<WordSpan> {
        if (expected.isEmpty() || heard.isEmpty()) return emptyList()
        val pairs = match(expected, heard, language.weighting, equivalent, language.numerals)
        return fill(expected, pairs, duration, language.weighting)
    }

    /** Which written word came back as which heard word. */
    fun pair(
        expected: List<String>,
        heard: List<String>,
        threshold: Double,
        equivalent: ((String, String, String?) -> Boolean)? = null,
        numerals: Numerals? = null,
    ): List<WordMatch> {
        if (expected.isEmpty() || heard.isEmpty()) return emptyList()
        val written = expected.map { numerals?.decimal(it) ?: it }
        val said = heard.map { numerals?.decimal(it) ?: it }
        val alignment =
            Alignment(
                expected = written.map(::normalize),
                heard = said.map(::normalize),
                threshold = threshold,
                equivalent = equivalent,
                printedParts = expected.map(::compoundParts),
                numbers =
                    NumberMoves(
                        written.map(::normalize),
                        said.map(::normalize),
                        written.map { numerals?.readings(it) },
                        said.map { numerals?.readings(it) },
                    ),
            )
        return alignment.matches(alignment.scores())
    }

    internal fun match(
        expected: List<String>,
        heard: List<RecognizedWord>,
        weighting: SpeechWeighting = EnglishSyllableWeighting(),
        equivalent: ((String, String, String?) -> Boolean)? = null,
        numerals: Numerals? = null,
    ): Map<Int, RecognizedWord> {
        val placed = mutableMapOf<Int, RecognizedWord>()
        for (match in pair(expected, heard.map { it.text }, matchThreshold, equivalent, numerals)) {
            val start = heard[match.heard.first].start
            val end = heard[match.heard.last].end
            val said = heard[match.heard.first].text
            if (match.expected.count() == 1) {
                placed[match.expected.first] = RecognizedWord(said, start, end)
                continue
            }
            val weights = match.expected.map { speechWeight(expected[it], weighting) }
            val total = weights.sum()
            var cursor = start
            for ((index, weight) in match.expected.zip(weights)) {
                val length = (end - start) * weight / total
                placed[index] = RecognizedWord(said, cursor, cursor + length)
                cursor += length
            }
        }
        return placed
    }

    internal fun fill(
        expected: List<String>,
        pairs: Map<Int, RecognizedWord>,
        duration: Double,
        weighting: SpeechWeighting = EnglishSyllableWeighting(),
    ): List<WordSpan> {
        val timings = arrayOfNulls<WordSpan>(expected.size)
        for ((index, word) in pairs) timings[index] = WordSpan(word.start, word.end)

        var index = 0
        while (index < timings.size) {
            if (timings[index] != null) {
                index += 1
                continue
            }
            var runEnd = index
            while (runEnd < timings.size && timings[runEnd] == null) runEnd += 1
            val stretch = stretchFor(index until runEnd, timings, expected, duration, weighting)
            share(stretch, timings, expected, weighting)
            index = runEnd
        }
        return timings.filterNotNull()
    }

    private data class Stretch(
        val words: IntRange,
        val start: Double,
        val end: Double,
    )

    private fun stretchFor(
        run: IntRange,
        timings: Array<WordSpan?>,
        expected: List<String>,
        duration: Double,
        weighting: SpeechWeighting,
    ): Stretch {
        val start = if (run.first > 0) timings[run.first - 1]?.end ?: 0.0 else 0.0
        val end = if (run.last + 1 < timings.size) timings[run.last + 1]?.start ?: duration else duration
        val crowded = end - start < Rules.shared.roomEnough * (run.last + 1 - run.first)
        val host = if (crowded) swallower(run, timings, expected, weighting) else null
        val swallowed = host?.let { timings[it] }
        return when {
            host == null || swallowed == null -> Stretch(run, start, end)
            host < run.first -> Stretch(host..run.last, swallowed.start, end)
            else -> Stretch(run.first..host, start, swallowed.end)
        }
    }

    private fun share(
        stretch: Stretch,
        timings: Array<WordSpan?>,
        expected: List<String>,
        weighting: SpeechWeighting,
    ) {
        val weights = stretch.words.map { speechWeight(expected[it], weighting) }
        val total = weights.sum()
        var cursor = stretch.start
        for ((offset, weight) in stretch.words.zip(weights)) {
            val length = max(stretch.end - stretch.start, 0.0) * weight / total
            timings[offset] = WordSpan(cursor, cursor + length)
            cursor += length
        }
    }

    private fun swallower(
        run: IntRange,
        timings: Array<WordSpan?>,
        expected: List<String>,
        weighting: SpeechWeighting,
    ): Int? {
        fun perSyllable(index: Int): Double? {
            val timing = timings.getOrNull(index) ?: return null
            return (timing.end - timing.start) / speechWeight(expected[index], weighting)
        }
        val before = perSyllable(run.first - 1)
        val after = perSyllable(run.last + 1)
        return when {
            before != null && after != null -> if (after >= before) run.last + 1 else run.first - 1
            before != null -> run.first - 1
            after != null -> run.last + 1
            else -> null
        }
    }

    private fun speechWeight(
        word: String,
        weighting: SpeechWeighting,
    ): Double {
        val weight = weighting.weight(word)
        val lightest = Rules.shared.lightestWord
        return if (weight.isFinite()) max(weight, lightest) else lightest
    }
}
