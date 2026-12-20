package fm.apakabar.readalign

private const val LAST_TWO_DIGIT_NUMBER = 99L

internal fun NumberLanguage.numberWords(): Map<String, Set<Long>> {
    val spelling = FigureSpelling(this)
    val values = numbers.keys + scales.keys + (0L..LAST_TWO_DIGIT_NUMBER)
    val result = mutableMapOf<String, MutableSet<Long>>()
    val ordering = ordinal?.let(::OrdinalSpelling)
    for (value in values) {
        val cardinal = spelling.cardinal(value) ?: continue
        val ordered = ordering?.ordinalOf(cardinal)
        Automaton(Said.Either(listOfNotNull(cardinal, ordered)), keepingPauses = false).visitSpellings { text ->
            if (text.isNotEmpty()) result.getOrPut(text) { mutableSetOf() }.add(value)
        }
    }
    return result
}
