package fm.apakabar.readalign

import com.charleskorn.kaml.Yaml
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.serializer

private val numberWhitespace = Regex("""[\p{Z}\u0009-\u000D\u0085]+""")

@Serializable
internal data class NumberLanguage(
    val numbers: Map<Long, List<String>>,
    val scales: Map<Long, List<String>> = emptyMap(),
    val one: List<String> = emptyList(),
    val joins: Map<Long, List<String>> = emptyMap(),
    val preserveLetters: List<String> = emptyList(),
    val romanPlaces: List<List<String>> = emptyList(),
    val romanMinLength: Int = 1,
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
    parts: List<Said>,
    literal: Said,
    private val language: NumberLanguage,
) {
    val longest: Int = Said.All(parts).longest
    private val parted = Automaton(literal, keepingPauses = true)
    private val spoken = Automaton(literal, keepingPauses = false)
    private val sections =
        if (language.letterNames.isNotEmpty() && parts.size > 1) {
            parts.map { Automaton(it, keepingPauses = false) }
        } else {
            emptyList()
        }

    fun says(words: String): Boolean {
        val tokens =
            words
                .split(numberWhitespace)
                .map { language.readingForm(normalize(it)) }
                .filter { it.isNotEmpty() }
        return spoken.accepts(tokens.joinToString("")) || acceptsSections(tokens)
    }

    private fun acceptsSections(tokens: List<String>): Boolean {
        if (sections.isEmpty() || tokens.size < sections.size) return false
        var starts = setOf(0)
        for (section in sections) {
            val ends = mutableSetOf<Int>()
            for (start in starts) {
                val text = StringBuilder()
                for (index in start until tokens.size) {
                    text.append(tokens[index])
                    if (section.accepts(text.toString())) ends.add(index + 1)
                }
            }
            starts = ends
        }
        return tokens.size in starts
    }

    fun shares(other: Readings): Boolean = parted.meets(other.parted)
}

/** How one language says a number, read from `numbers.yaml`. */
class Numerals private constructor(
    private val language: NumberLanguage,
    private val code: String,
) {
    private val spelling = FigureSpelling(language)

    internal val limit: Long get() = spelling.limit

    internal fun cardinal(value: Long): Said? = spelling.cardinal(value)

    /** Integer readings of one token. Words cover 0 through 99 and listed numbers and scales.
     * A percentage keeps its printed value.
     */
    fun values(word: String): Set<Long> {
        val parts = runs(language.decimal(word))
        val run = parts?.firstOrNull() as? NumeralRun.Figures
        if (parts == null || run == null) {
            return numberWords.getValue(code)[readingForm(normalize(word))].orEmpty().toSet()
        }
        val numeric = parts.size == 1 || (parts.size == 2 && language.isOrdinalMark(parts[1]))
        val whole = run.marks.isEmpty() || spelling.grouped(run.groups, run.marks) != null
        val value = run.groups.joinToString("").toLongOrNull()
        return setOfNotNull(value?.takeIf { numeric && whole && readingsForRuns(parts) != null })
    }

    /** The same phrase with each recognized number written in figures. */
    fun figures(text: String): String = NumberPhrase(language, this).figures(text)

    fun reads(
        token: String,
        words: String,
    ): Boolean = readings(token)?.says(words) == true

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
            one != null -> !hasFigures(right) && one.says(said)
            other != null -> !hasFigures(left) && other.says(written)
            else -> false
        }
    }

    internal fun readingForm(text: String): String = language.readingForm(text)

    internal fun readings(token: String): Readings? = runs(language.decimal(token))?.let(::readingsForRuns)

    private fun readingsForRuns(runs: List<NumeralRun>): Readings? {
        val parts = mutableListOf<Said>()
        val literals = mutableListOf<Said>()
        var index = 0
        while (index < runs.size) {
            val ordinalOnly = language.isOrdinalMark(runs.getOrNull(index + 1))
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
        return Readings(parts, Said.All(literals), language)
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

        private val numberWords by lazy {
            languages.mapValues { (_, language) -> language.numberWords() }
        }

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
        @JvmOverloads
        fun of(
            code: String,
            romanAndLetterCodes: Boolean = false,
        ): Numerals? =
            languages[code]?.let { language ->
                val basic = language.copy(romanPlaces = emptyList(), letterNames = emptyMap())
                Numerals(if (romanAndLetterCodes) language else basic, code)
            }
    }
}

internal const val PAUSE = "|"

internal fun plain(form: String): String = fold(normalize(form))

internal fun count(form: String): Int = form.split(" ").count { it.isNotEmpty() }
