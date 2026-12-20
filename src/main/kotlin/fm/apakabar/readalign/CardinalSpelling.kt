package fm.apakabar.readalign

private const val TEN = 10L

internal class CardinalSpelling(
    private val language: NumberLanguage,
) {
    fun words(
        forms: List<String>,
        value: Long,
    ): Said = Said.Either(forms.map { Said.Word(plain(it), count(it), value) })

    fun cardinal(value: Long): Said? {
        val listed = language.numbers[value]
        val scale =
            language.scales.keys
                .filter { it <= value }
                .maxOrNull()
        val tens = value / TEN * TEN
        val below =
            tens.takeIf { it > 0 && it in language.numbers }
                ?: language.numbers.keys
                    .filter { it < value }
                    .maxOrNull()
        return when {
            listed != null -> words(listed, value)
            scale != null -> scaled(value, scale)
            below != null -> cardinal(below)?.let { joined(it, below, value - below) }
            else -> null
        }
    }

    private fun scaled(
        value: Long,
        scale: Long,
    ): Said? {
        val counted = value / scale
        val one = if (counted == 1L) words(language.one, 1) else null
        val counting = Said.either(listOfNotNull(cardinal(counted), one))
        val scaled = counting?.let { Said.All(listOf(it, words(language.scales.getValue(scale), scale))) }
        return scaled?.let { joined(it, counted * scale, value % scale) }
    }

    private fun joined(
        before: Said,
        part: Long,
        rest: Long,
    ): Said? {
        if (rest == 0L) return before
        val key =
            language.joins.keys
                .filter { it <= part }
                .maxOrNull()
        val joins = key?.let { language.joins.getValue(it) } ?: listOf("")
        return cardinal(rest)?.let { Said.All(listOf(before, words(joins, 0), it)) }
    }
}
