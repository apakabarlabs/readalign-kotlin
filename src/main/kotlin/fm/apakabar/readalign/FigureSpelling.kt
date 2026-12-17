package fm.apakabar.readalign

internal class FigureSpelling(
    private val language: NumberLanguage,
) {
    private val counting = CardinalSpelling(language)

    val limit: Long

    init {
        require(language.scales.isNotEmpty()) { "a language says its numbers up to a scale" }
        require(!language.pairs || HUNDRED in language.scales) { "pairs say two zeros as the scale of 100" }
        limit = THOUSAND * language.scales.keys.max()
    }

    fun cardinal(value: Long): Said? = counting.cardinal(value)

    fun said(run: NumeralRun.Figures): Said? =
        if (run.marks.isEmpty()) {
            figures(run.groups[0])
        } else {
            Said.either(listOfNotNull(grouped(run.groups, run.marks), marked(run), groupedThenMarked(run)))
        }

    private fun grouped(
        groups: List<String>,
        marks: List<String>,
    ): Said? {
        val listed = language.groups.orEmpty()
        val isGroup = marks.all { it in listed } && groups.drop(1).all { it.length == GROUP_SIZE }
        return if (isGroup) figures(groups.joinToString("")) else null
    }

    private fun groupedThenMarked(run: NumeralRun.Figures): Said? {
        val last = run.marks.last()
        val forms = language.marks?.get(last)?.takeIf { run.marks.size >= PAIR && last !in language.groups.orEmpty() }
        val grouped = forms?.let { grouped(run.groups.dropLast(1), run.marks.dropLast(1)) }
        return grouped?.let { markedAfter(it, listOf(last), run.groups.takeLast(1)) }
    }

    private fun marked(run: NumeralRun.Figures): Said? {
        val listed = language.marks?.takeIf { marks -> run.marks.all { it in marks } }
        val first = listed?.let { figures(run.groups[0]) }
        return first?.let { markedAfter(it, run.marks, run.groups.drop(1)) }
    }

    private fun markedAfter(
        start: Said,
        marks: List<String>,
        groups: List<String>,
    ): Said? {
        val steps =
            marks.zip(groups).map { (mark, group) ->
                val forms = language.marks?.get(mark).orEmpty()
                val after = figures(group)
                val said = forms.map { if (it.isEmpty()) Said.Pause else Said.Word(plain(it), count(it), 0) }
                val unsaid = mark in language.elideZeroAfter && group.all { it == '0' }
                Said.either(
                    listOfNotNull(
                        after?.let { Said.All(listOf(Said.Either(said), it)) },
                        Said.NOTHING.takeIf { unsaid },
                    ),
                )
            }
        return if (steps.any { it == null }) null else Said.All(listOf(start) + steps.filterNotNull())
    }

    private fun figures(digits: String): Said? {
        val zeros = digits.takeWhile { it == '0' }.length
        val leading = minOf(zeros, digits.length - 1)
        val rest = digits.drop(leading)
        val value =
            rest
                .takeIf { it.length <= limit.toString().length }
                ?.toLongOrNull()
                ?.takeIf { it < limit }
        val number = value?.let { number(it, rest) }
        return if (leading == 0 || number == null) number else afterZeros(number, leading)
    }

    private fun number(
        value: Long,
        digits: String,
    ): Said? {
        val said = counting.cardinal(value)
        val paired = if (isPair(value, digits)) pairs(digits) else null
        return if (said != null && paired != null) Said.Either(listOf(said, paired)) else said
    }

    private fun isPair(
        value: Long,
        digits: String,
    ): Boolean = language.pairs && value in HUNDRED until YEARS_END && digits.length >= GROUP_SIZE

    private fun afterZeros(
        number: Said,
        leading: Int,
    ): Said {
        val zero =
            language.numbers[0L].orEmpty().map {
                Said.Word(plain(it).repeat(leading), count(it) * leading, 0)
            }
        return Said.All(listOf(Said.Either(zero), number))
    }

    private fun pairs(digits: String): Said? {
        val first = counting.cardinal(digits.dropLast(2).toLong())
        val tail = digits.takeLast(2)
        val after = if (tail == "00") counting.words(language.scales.getValue(HUNDRED), HUNDRED) else figures(tail)
        return if (first != null && after != null) Said.All(listOf(first, after)) else null
    }

    private companion object {
        const val PAIR = 2
        const val HUNDRED = 100L
        const val THOUSAND = 1000L
        const val YEARS_END = 10_000L
        const val GROUP_SIZE = 3
    }
}
