package fm.apakabar.readalign

internal class OrdinalSpelling(
    ordinal: NumberOrdinal,
) {
    private val stems = ordinal.stems.orEmpty().mapValues { (_, forms) -> forms.map(::plain) }
    private val endings = ordinal.endings.map(::plain)

    fun ordinalOf(said: Said): Said? = if (said.ordinalLongest == null) null else Said.Ordinal(said, stems, endings)
}
