package fm.apakabar.readalign

private const val DECIMAL_BASE = 10

internal fun NumberLanguage.decimal(token: String): String {
    var rest = token
    var value = 0
    for (place in romanPlaces) {
        val digit = place.indexOfLast { rest.startsWith(it) }
        if (digit < 0) return token
        value = value * DECIMAL_BASE + digit
        rest = rest.drop(place[digit].length)
    }
    return if (token.length >= romanMinLength && rest.isEmpty() && value > 0) value.toString() else token
}

internal fun NumberLanguage.codeLetters(
    letters: String,
    literal: Said,
): Said {
    val parts =
        letters.map { letter ->
            val forms = letterNames[letter.toString()] ?: return literal
            Said.Either(forms.map { Said.Word(readingForm(normalize(it)), count(it), 0) })
        }
    return Said.Either(listOf(literal, Said.All(parts)))
}

internal fun NumberLanguage.readingForm(normalized: String): String =
    if (preserveLetters.isEmpty()) {
        fold(normalized)
    } else {
        clusters(normalized).joinToString("") { if (it in preserveLetters) it else fold(it) }
    }
