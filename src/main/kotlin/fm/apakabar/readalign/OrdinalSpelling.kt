package fm.apakabar.readalign

internal class OrdinalSpelling(
    private val ordinal: NumberOrdinal,
) {
    fun ordinalOf(said: Said): Said? =
        when (said) {
            is Said.Word -> if (said.text.isEmpty()) null else endings(said)
            Said.Pause -> null
            is Said.Either -> Said.either(said.options.mapNotNull { ordinalOf(it) })
            is Said.All -> lastMadeOrdinal(said.parts)
        }

    private fun lastMadeOrdinal(parts: List<Said>): Said? {
        val last = parts.lastOrNull() ?: return null
        val before = parts.dropLast(1)
        val made = ordinalOf(last)?.let { Said.All(before + it) }
        val earlier = if (last.canBeNothing) ordinalOf(Said.All(before)) else null
        return Said.either(listOfNotNull(made, earlier))
    }

    private fun endings(word: Said.Word): Said {
        val stems = ordinal.stems?.get(word.value)?.map(::plain) ?: listOf(word.text)
        return Said.Either(
            stems.flatMap { stem -> ordinal.endings.map { Said.Word(stem + plain(it), word.words, word.value) } },
        )
    }
}
