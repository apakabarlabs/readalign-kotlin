package fm.apakabar.readalign

import com.charleskorn.kaml.Yaml
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.serializer

@Serializable
internal data class NumberLanguage(
    val numbers: Map<Long, List<String>>,
    val scales: Map<Long, List<String>> = emptyMap(),
    val one: List<String> = emptyList(),
    val joins: Map<Long, List<String>> = emptyMap(),
    val preserveLetters: List<String> = emptyList(),
    val romanPlaces: List<List<String>> = emptyList(),
    val letterNames: Map<String, List<String>> = emptyMap(),
    val pairs: Boolean = false,
    val marks: Map<String, List<String>>? = null,
    val elideZeroAfter: List<String> = emptyList(),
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

internal class Readings(
    said: Said,
    literal: Said,
    private val language: NumberLanguage,
) {
    val longest: Int = said.longest
    private val parted = Automaton(literal, keepingPauses = true)
    private val spoken = Automaton(said, keepingPauses = false)

    fun says(words: String): Boolean = spoken.accepts(language.readingForm(words))

    fun shares(other: Readings): Boolean = parted.meets(other.parted)
}

/** How one language says a number, read from `numbers.yaml`. */
class Numerals private constructor(
    private val language: NumberLanguage,
) {
    private val spelling = FigureSpelling(language)

    internal val limit: Long get() = spelling.limit

    internal fun cardinal(value: Long): Said? = spelling.cardinal(value)

    fun reads(
        token: String,
        words: String,
    ): Boolean = readings(token)?.says(normalize(words)) == true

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
            one != null && other != null -> one.shares(other)
            one != null -> !hasFigures(right) && one.says(right)
            other != null -> !hasFigures(left) && other.says(left)
            else -> false
        }
    }

    internal fun decimal(token: String): String = language.decimal(token)

    internal fun readings(token: String): Readings? = runs(decimal(token))?.let(::readingsForRuns)

    private fun readingsForRuns(runs: List<NumeralRun>): Readings? {
        val parts = mutableListOf<Said>()
        val literals = mutableListOf<Said>()
        var index = 0
        while (index < runs.size) {
            val ordinalOnly = isOrdinalMark(runs.getOrNull(index + 1))
            val run = runs[index]
            val part =
                when (run) {
                    is NumeralRun.Figures -> number(run, ordinalOnly)
                    is NumeralRun.Letters -> Said.Word(language.readingForm(run.said), 1, 0)
                } ?: return null
            literals += part
            parts += if (run is NumeralRun.Letters) language.codeLetters(run.said, part) else part
            index += if (run is NumeralRun.Figures && ordinalOnly) 2 else 1
        }
        return Readings(Said.All(parts), Said.All(literals), language)
    }

    private fun isOrdinalMark(run: NumeralRun?): Boolean {
        val marks = language.ordinal?.marks.orEmpty()
        return run is NumeralRun.Letters && marks.any { it.isNotEmpty() && plain(it) == plain(run.said) }
    }

    private fun number(
        run: NumeralRun.Figures,
        ordinalOnly: Boolean,
    ): Said? {
        val cardinal = spelling.said(run)
        val said = cardinal?.let { spoken(it, ordinalOnly) }
        return said?.let { signed(it, run.sign) }
    }

    private fun spoken(
        cardinal: Said,
        ordinalOnly: Boolean,
    ): Said? {
        val made =
            language.ordinal
                ?.takeIf { ordinalOnly || "" in it.marks }
                ?.let { OrdinalSpelling(it).ordinalOf(cardinal) }
        return Said.either(listOfNotNull(cardinal.takeIf { !ordinalOnly }, made))
    }

    private fun signed(
        said: Said,
        sign: String?,
    ): Said? =
        if (sign == null) {
            said
        } else {
            language.signs?.get(sign)?.let { forms ->
                Said.All(listOf(said, Said.Either(forms.map { Said.Word(plain(it), count(it), 0) })))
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
            Yaml.decodeFromString(MapSerializer(String.serializer(), serializer<NumberLanguage>()), text)
        }

        /** The languages `numbers.yaml` says numbers in. */
        val languageCodes: List<String> get() = languages.keys.sorted()

        /** How this language says a number, or null where `numbers.yaml` does not say. */
        fun of(code: String): Numerals? = languages[code]?.let(::Numerals)
    }
}

internal const val PAUSE = "|"

internal fun plain(form: String): String = fold(normalize(form))

internal fun count(form: String): Int = form.split(" ").count { it.isNotEmpty() }
