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

private val PERCENT_SIGNS = setOf('%', '‰')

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

internal fun isFigure(character: Char): Boolean = character in '0'..'9'

internal fun hasFigures(word: String): Boolean = word.any(::isFigure)

internal fun isSign(character: Char): Boolean =
    Character.getType(character) == Character.CURRENCY_SYMBOL.toInt() || character in PERCENT_SIGNS

internal fun isPunctuation(character: Char): Boolean {
    val type = Character.getType(character)
    return type in PUNCTUATION && character !in PERCENT_SIGNS
}

private fun figuresIn(
    token: String,
    from: Int,
): Triple<List<String>, List<String>, Int> {
    val groups = mutableListOf(StringBuilder())
    val marks = mutableListOf<String>()
    var index = from
    while (index < token.length) {
        val current = token[index]
        when {
            isFigure(current) -> groups.last().append(current)
            isPunctuation(current) && index + 1 < token.length && isFigure(token[index + 1]) -> {
                marks += current.toString()
                groups += StringBuilder()
            }
            else -> break
        }
        index += 1
    }
    return Triple(groups.map { it.toString() }, marks, index)
}

internal fun runs(token: String): List<NumeralRun>? {
    val found = mutableListOf<NumeralRun>()
    var pendingSign: String? = null
    val letters = StringBuilder()
    var index = 0

    fun closeLetters() {
        val said = plain(letters.toString())
        if (said.isNotEmpty()) found += NumeralRun.Letters(said)
        letters.setLength(0)
    }

    while (index < token.length) {
        val character = token[index]
        if (isFigure(character)) {
            closeLetters()
            val (groups, marks, next) = figuresIn(token, index)
            index = next
            var sign = pendingSign
            pendingSign = null
            if (index < token.length && isSign(token[index])) {
                if (sign != null) return null
                sign = token[index].toString()
                index += 1
            }
            found += NumeralRun.Figures(groups, marks, sign)
            continue
        }
        if (isSign(character) && index + 1 < token.length && isFigure(token[index + 1])) {
            closeLetters()
            pendingSign = character.toString()
        } else {
            letters.append(character)
        }
        index += 1
    }
    closeLetters()
    return if (found.any { it is NumeralRun.Figures }) found else null
}
