package fm.apakabar.readalign

internal sealed interface NumeralRun {
    data class Figures(
        val groups: List<String>,
        val marks: List<String>,
        val sign: String?,
    ) : NumeralRun

    data class Letters(
        val said: String,
    ) : NumeralRun
}

private val PERCENT_SIGNS = setOf("%", "‰")

private val PUNCTUATION =
    setOf(
        Character.CONNECTOR_PUNCTUATION,
        Character.DASH_PUNCTUATION,
        Character.START_PUNCTUATION,
        Character.END_PUNCTUATION,
        Character.INITIAL_QUOTE_PUNCTUATION,
        Character.FINAL_QUOTE_PUNCTUATION,
        Character.OTHER_PUNCTUATION,
    ).map { it.toInt() }.toSet()

internal fun isFigure(character: String): Boolean = character.length == 1 && character[0] in '0'..'9'

internal fun hasFigures(word: String): Boolean = word.any { it in '0'..'9' }

private fun typeOfOne(character: String): Int? =
    if (character.isNotEmpty() && character.codePointCount(0, character.length) == 1) {
        Character.getType(character.codePointAt(0))
    } else {
        null
    }

internal fun isSign(character: String): Boolean {
    val type = typeOfOne(character)
    return type == Character.CURRENCY_SYMBOL.toInt() || character in PERCENT_SIGNS
}

internal fun isPunctuation(character: String): Boolean {
    val type = typeOfOne(character)
    return type in PUNCTUATION && character !in PERCENT_SIGNS
}

private fun figureAt(
    token: List<String>,
    index: Int,
): Boolean = isFigure(token.getOrNull(index).orEmpty())

private fun figuresIn(
    token: List<String>,
    from: Int,
): Triple<List<String>, List<String>, Int> {
    val groups = mutableListOf(StringBuilder())
    val marks = mutableListOf<String>()
    var index = from
    while (index < token.size) {
        val current = token[index]
        when {
            isFigure(current) -> groups.last().append(current)
            isPunctuation(current) && figureAt(token, index + 1) -> {
                marks += current
                groups += StringBuilder()
            }
            else -> break
        }
        index += 1
    }
    return Triple(groups.map { it.toString() }, marks, index)
}

internal fun runs(word: String): List<NumeralRun>? {
    val token = clusters(word)
    val found = mutableListOf<NumeralRun>()
    var pendingSign: String? = null
    val letters = StringBuilder()
    var index = 0

    fun closeLetters() {
        val said = normalize(letters.toString())
        if (said.isNotEmpty()) found += NumeralRun.Letters(said)
        letters.setLength(0)
    }

    while (index < token.size) {
        val character = token[index]
        if (isFigure(character)) {
            closeLetters()
            val (groups, marks, next) = figuresIn(token, index)
            val after = token.getOrNull(next)?.takeIf(::isSign)
            val signs = listOfNotNull(pendingSign, after)
            if (signs.size > 1) return null
            found += NumeralRun.Figures(groups, marks, signs.firstOrNull())
            pendingSign = null
            index = if (after != null) next + 1 else next
            continue
        }
        when {
            isSign(character) && figureAt(token, index + 1) -> {
                closeLetters()
                pendingSign = character
            }
            plain(character).isEmpty() -> closeLetters()
            else -> letters.append(character)
        }
        index += 1
    }
    closeLetters()
    return if (found.any { it is NumeralRun.Figures }) found else null
}

internal fun NumberLanguage.isOrdinalMark(run: NumeralRun?): Boolean {
    val marks = ordinal?.marks.orEmpty()
    return run is NumeralRun.Letters && marks.any { it.isNotEmpty() && plain(it) == plain(run.said) }
}
