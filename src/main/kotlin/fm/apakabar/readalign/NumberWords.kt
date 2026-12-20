package fm.apakabar.readalign

private const val LAST_TWO_DIGIT_NUMBER = 99L

internal fun NumberLanguage.numberWords(): Automaton {
    val spelling = FigureSpelling(this)
    val values = numbers.keys + scales.keys + (0L..LAST_TWO_DIGIT_NUMBER)
    val cardinal = Said.Either(values.mapNotNull(spelling::cardinal))
    val ordered = ordinal?.let { OrdinalSpelling(it).ordinalOf(cardinal) }
    return Automaton(Said.Either(listOfNotNull(cardinal, ordered)), keepingPauses = false)
}
