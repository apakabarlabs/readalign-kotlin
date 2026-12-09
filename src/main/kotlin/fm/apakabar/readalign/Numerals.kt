package fm.apakabar.readalign

import com.charleskorn.kaml.Yaml
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

@Serializable
internal data class NumberLanguage(
    val numbers: Map<Long, List<String>>,
    val scales: Map<Long, List<String>> = emptyMap(),
    val one: List<String> = emptyList(),
    val joins: Map<Long, List<String>> = emptyMap(),
    val pairs: Boolean = false,
    val marks: Map<String, List<String>>? = null,
    val groups: List<String>? = null,
    val ordinal: NumberOrdinal? = null,
    val signs: Map<String, List<String>>? = null,
)

@Serializable
internal data class NumberOrdinal(
    val stems: Map<Long, List<String>>? = null,
    val endings: List<String>,
    val marks: List<String>,
)

internal data class Saying(
    val head: String,
    val last: String,
    val value: Long,
    val words: Int,
) {
    val whole: String get() = head + last
}

internal class Readings(
    val parted: Set<String>,
    val longest: Int,
) {
    val said: Set<String> = parted.map { it.replace(PAUSE, "") }.toSet()
}

/** How one language says a number, read from `numbers.yaml`. */
class Numerals private constructor(
    private val language: NumberLanguage,
) {
    private val spelling = FigureSpelling(language)

    internal val limit: Long get() = spelling.limit

    internal fun cardinal(value: Long): List<Saying> = spelling.cardinal(value)

    fun reads(
        token: String,
        words: String,
    ): Boolean = readings(token)?.said?.contains(plain(words)) == true

    fun agree(
        written: String,
        said: String,
    ): Boolean {
        val left = normalize(written)
        val right = normalize(said)
        if (left == right) return true
        val one = readings(written)
        val other = readings(said)
        return when {
            one != null && other != null -> one.parted.any { it in other.parted }
            one != null -> !hasFigures(right) && plain(said) in one.said
            other != null -> !hasFigures(left) && plain(written) in other.said
            else -> false
        }
    }

    internal fun readings(token: String): Readings? =
        runs(token)
            ?.let(::sayingsOf)
            ?.takeIf { it.isNotEmpty() }
            ?.let { sayings -> Readings(sayings.map { it.whole }.toSet(), sayings.maxOf { it.words }) }

    private fun sayingsOf(runs: List<NumeralRun>): Set<Saying>? {
        var sayings: Set<Saying>? = setOf(Saying("", "", 0, 0))
        var index = 0
        while (index < runs.size && sayings != null) {
            val ordinalOnly = isOrdinalMark(runs.getOrNull(index + 1))
            val options =
                when (val run = runs[index]) {
                    is NumeralRun.Figures -> number(run, ordinalOnly)
                    is NumeralRun.Letters -> listOf(Saying("", run.said, 0, 1))
                }
            sayings =
                options
                    ?.takeIf { it.size <= MOST_READINGS }
                    ?.let { following -> followed(sayings, following) }
                    ?.takeIf { it.size <= MOST_READINGS }
            index += if (runs[index] is NumeralRun.Figures && ordinalOnly) 2 else 1
        }
        return sayings
    }

    private fun isOrdinalMark(run: NumeralRun?): Boolean {
        val marks = language.ordinal?.marks.orEmpty()
        return run is NumeralRun.Letters && marks.any { it.isNotEmpty() && plain(it) == run.said }
    }

    private fun followed(
        before: Set<Saying>,
        options: List<Saying>,
    ): Set<Saying> =
        before
            .flatMap { saying ->
                options.map { Saying(saying.whole + it.head, it.last, it.value, saying.words + it.words) }
            }.toSet()

    private fun number(
        run: NumeralRun.Figures,
        ordinalOnly: Boolean,
    ): List<Saying>? {
        val cardinal = spelling.said(run)?.takeIf { it.isNotEmpty() && it.size <= MOST_READINGS }
        val said = cardinal?.let { spoken(it, ordinalOnly) }
        return said?.let { signed(it, run.sign) }
    }

    private fun spoken(
        cardinal: Set<Saying>,
        ordinalOnly: Boolean,
    ): List<Saying>? {
        val ordinal = language.ordinal
        return when {
            ordinal == null -> if (ordinalOnly) null else cardinal.toList()
            ordinalOnly -> cardinal.flatMap { ordinals(it, ordinal) }
            "" in ordinal.marks -> cardinal.toList() + cardinal.flatMap { ordinals(it, ordinal) }
            else -> cardinal.toList()
        }
    }

    private fun signed(
        said: List<Saying>,
        sign: String?,
    ): List<Saying>? =
        if (sign == null) {
            said
        } else {
            language.signs?.get(sign)?.let { forms ->
                said.flatMap { saying ->
                    forms.map { Saying(saying.whole, plain(it), saying.value, saying.words + count(it)) }
                }
            }
        }

    private fun ordinals(
        saying: Saying,
        ordinal: NumberOrdinal,
    ): List<Saying> {
        val stems = ordinal.stems?.get(saying.value)?.map(::plain) ?: listOf(saying.last)
        return stems.flatMap { stem ->
            ordinal.endings.map { Saying(saying.head, stem + plain(it), saying.value, saying.words) }
        }
    }

    companion object {
        /** Whether this character, as a reader sees it, is one of the figures `0` to `9`. */
        fun isFigure(character: String): Boolean = fm.apakabar.readalign.isFigure(character)

        /** Whether this is a sign that stays in a token beside figures: a currency sign, `%` or `‰`. */
        fun isSign(character: String): Boolean = fm.apakabar.readalign.isSign(character)

        /** Whether this is a mark that stays in a token between two figures, as in `4.30`. */
        fun isPunctuation(character: String): Boolean = fm.apakabar.readalign.isPunctuation(character)

        private val languages: Map<String, NumberLanguage> by lazy {
            val text =
                checkNotNull(Numerals::class.java.getResourceAsStream("/fm/apakabar/readalign/numbers.yaml")) {
                    "numbers.yaml is missing from the library"
                }.use { it.readBytes().decodeToString() }
            Yaml.default.decodeFromString(MapSerializer(String.serializer(), NumberLanguage.serializer()), text)
        }

        /** The languages `numbers.yaml` says numbers in. */
        val languageCodes: List<String> get() = languages.keys.sorted()

        /** How this language says a number, or null where `numbers.yaml` does not say. */
        fun of(code: String): Numerals? = languages[code]?.let(::Numerals)
    }
}

internal const val PAUSE = "|"

internal const val MOST_READINGS = 100_000

internal fun plain(form: String): String = fold(normalize(form))

internal fun count(form: String): Int = form.split(" ").count { it.isNotEmpty() }
