package fm.apakabar.readalign

import java.text.Normalizer
import kotlin.math.max

internal fun clusters(word: String): List<String> {
    val found = mutableListOf<String>()
    val letter = StringBuilder()
    var index = 0
    while (index < word.length) {
        val code = word.codePointAt(index)
        if (letter.isNotEmpty() && !joinsOn(code, letter)) {
            found.add(letter.toString())
            letter.setLength(0)
        }
        letter.appendCodePoint(code)
        index += Character.charCount(code)
    }
    if (letter.isNotEmpty()) found.add(letter.toString())
    return found
}

private fun isMark(code: Int): Boolean =
    when (Character.getType(code)) {
        Character.NON_SPACING_MARK.toInt(),
        Character.ENCLOSING_MARK.toInt(),
        Character.COMBINING_SPACING_MARK.toInt(),
        -> true

        else -> false
    }

private fun joinsOn(
    code: Int,
    letter: StringBuilder,
): Boolean {
    if (isMark(code) || code == ZERO_WIDTH_NON_JOINER || code == ZERO_WIDTH_JOINER) return true
    val last = letter.codePointBefore(letter.length)
    return Rules.shared.joins(last) && Character.isLetter(code)
}

private const val ZERO_WIDTH_NON_JOINER = 0x200C
private const val ZERO_WIDTH_JOINER = 0x200D

internal fun isLetter(cluster: String): Boolean {
    val first = cluster.codePointAt(0)
    return Character.isLetter(first) || Character.getType(first) == Character.LETTER_NUMBER.toInt()
}

internal fun letters(word: String): List<String> {
    val composed = Normalizer.normalize(word, Normalizer.Form.NFC).lowercase()
    return clusters(composed).filter(::isLetter)
}

/** What a recogniser drops or invents, taken off both sides before they are compared. */
fun normalize(word: String): String {
    val found = clusters(Normalizer.normalize(word, Normalizer.Form.NFC).lowercase())

    fun figureAt(index: Int): Boolean = index in found.indices && isFigure(found[index])

    fun signAt(index: Int): Boolean = isSign(found[index]) && (figureAt(index - 1) || figureAt(index + 1))

    return found.indices
        .filter { index ->
            isLetter(found[index]) ||
                figureAt(index) ||
                signAt(index) ||
                (figureAt(index - 1) && figureAt(index + 1) && isPunctuation(found[index]))
        }.joinToString("") { found[it] }
}

internal fun printedParts(word: String): Int = max(compoundParts(word).size, 1)

internal fun compoundParts(word: String): List<String> = word.split("-").filter { it.isNotEmpty() }

private val OPENS_A_WORD = setOf('▁', '|', ' ', '\t', '\n')

private const val UNHEARD = "<unk>"

/**
 * Gather a recogniser's tokens into the words they spell.
 *
 * A recogniser answers in tokens, not in words: `be`, `aut`, `y's`. Where one word ends and
 * the next begins is the recogniser's convention, not the caller's, and every side that
 * reads the same model has to read that convention the same way — otherwise one returns
 * `beauty's` where another returns `beautys` and a third splits the word in two, and the
 * three cannot be held against each other however alike they heard the sound.
 *
 * Each word is timed from the token it opens with to the one it closes with. Marks at
 * either end of a word are left off: a word the model wrote `increase,` is the word
 * `increase`, and the comma is the model's punctuation rather than anything it heard. Marks
 * inside a word stay, because `beauty's` and `self-substantial` are words and `beautys` is
 * not.
 */
fun spoken(tokens: List<RecognizedWord>): List<RecognizedWord> {
    val words = mutableListOf<RecognizedWord>()
    var text = StringBuilder()
    var start = 0.0
    var end = 0.0
    for (token in tokens) {
        for (character in token.text.replace(UNHEARD, "")) {
            if (character in OPENS_A_WORD) {
                if (text.isNotEmpty()) {
                    words.add(RecognizedWord(text.toString(), start, end))
                    text = StringBuilder()
                }
                continue
            }
            if (text.isEmpty()) start = token.start
            text.append(character)
            end = token.end
        }
    }
    if (text.isNotEmpty()) words.add(RecognizedWord(text.toString(), start, end))
    return words.mapNotNull(::trimmed)
}

private val SAID_TYPES =
    setOf(
        Character.UPPERCASE_LETTER,
        Character.LOWERCASE_LETTER,
        Character.TITLECASE_LETTER,
        Character.MODIFIER_LETTER,
        Character.OTHER_LETTER,
        Character.NON_SPACING_MARK,
        Character.COMBINING_SPACING_MARK,
        Character.ENCLOSING_MARK,
        Character.DECIMAL_DIGIT_NUMBER,
        Character.LETTER_NUMBER,
        Character.OTHER_NUMBER,
    ).map { it.toInt() }.toSet()

private fun trimmed(word: RecognizedWord): RecognizedWord? {
    val found =
        clusters(word.text).flatMap { cluster ->
            val figure = isFigure(cluster)
            cluster.codePoints().toArray().map { String(Character.toChars(it)) to figure }
        }

    fun stays(
        index: Int,
        neighbour: Int,
    ): Boolean =
        Character.getType(found[index].first.codePointAt(0)) in SAID_TYPES ||
            (isSign(found[index].first) && found.getOrNull(neighbour)?.second == true)

    var start = 0
    var end = found.size
    while (start < end && !stays(start, start + 1)) start += 1
    while (end > start && !stays(end - 1, end - 2)) end -= 1
    val kept = found.subList(start, end).joinToString("") { it.first }
    return if (start < end) RecognizedWord(kept, word.start, word.end) else null
}

/**
 * The word with its marks taken off, so that likeness can be measured without them.
 *
 * Which marks come off is named in the rules rather than left to whatever this language
 * calls a diacritic: those tables disagree, and a port would then answer differently from
 * its sibling on whole writing systems.
 */
fun fold(word: String): String {
    val decomposed = Normalizer.normalize(word, Normalizer.Form.NFD)
    val lifted = decomposed.filterNot { Rules.shared.lifts(it.code) }
    return Normalizer
        .normalize(lifted, Normalizer.Form.NFC)
        .map { Rules.shared.foldedLetters[it.toString()] ?: it.toString() }
        .joinToString("")
}
