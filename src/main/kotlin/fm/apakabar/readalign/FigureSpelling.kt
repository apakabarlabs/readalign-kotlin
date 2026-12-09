package fm.apakabar.readalign

internal class FigureSpelling(
    private val language: NumberLanguage,
) {
    val limit: Long

    init {
        require(language.scales.isNotEmpty()) { "a language says its numbers up to a scale" }
        require(!language.pairs || HUNDRED in language.scales) { "pairs say two zeros as the scale of 100" }
        limit = THOUSAND * language.scales.keys.max()
    }

    fun said(run: NumeralRun.Figures): Set<Saying>? {
        if (run.marks.isEmpty()) return figures(run.groups[0])
        val marked = marked(run)
        val groupedThenMarked = groupedThenMarked(run)
        return if (marked == null || groupedThenMarked == null) {
            null
        } else {
            grouped(run.groups, run.marks).orEmpty() + marked + groupedThenMarked
        }
    }

    private fun grouped(
        groups: List<String>,
        marks: List<String>,
    ): Set<Saying>? {
        val listed = language.groups.orEmpty()
        val isGroup = marks.all { it in listed } && groups.drop(1).all { it.length == GROUP_SIZE }
        return if (isGroup) figures(groups.joinToString("")) else null
    }

    private fun groupedThenMarked(run: NumeralRun.Figures): Set<Saying>? {
        val last = run.marks.last()
        val forms = language.marks?.get(last)?.takeIf { run.marks.size >= PAIR && last !in language.groups.orEmpty() }
        val grouped = forms?.let { grouped(run.groups.dropLast(1), run.marks.dropLast(1)) }
        return if (forms == null || grouped == null) emptySet() else afterMark(grouped, forms, run.groups.last())
    }

    private fun marked(run: NumeralRun.Figures): Set<Saying>? {
        val listed = language.marks?.takeIf { marks -> run.marks.all { it in marks } } ?: return emptySet()
        var sayings: Set<Saying>? = figures(run.groups[0])
        for ((mark, group) in run.marks.zip(run.groups.drop(1))) {
            sayings = sayings?.let { afterMark(it, listed.getValue(mark), group) }
        }
        return sayings
    }

    private fun afterMark(
        sayings: Set<Saying>,
        forms: List<String>,
        group: String,
    ): Set<Saying>? {
        val after = figures(group)
        val unsaid = "" in forms && group.all { it == '0' }
        val said = mutableSetOf<Saying>()
        for (saying in sayings) {
            for (form in forms) {
                val spoken = if (form.isEmpty()) PAUSE else plain(form)
                after.mapTo(said) {
                    Saying(saying.whole + spoken + it.head, it.last, it.value, saying.words + count(form) + it.words)
                }
            }
            if (unsaid) said += saying
            if (said.size > MOST_READINGS) return null
        }
        return said
    }

    private fun figures(digits: String): Set<Saying> {
        val zeros = digits.takeWhile { it == '0' }.length
        val leading = minOf(zeros, digits.length - 1)
        val rest = digits.drop(leading)
        val value =
            rest
                .takeIf { it.length <= limit.toString().length }
                ?.toLongOrNull()
                ?.takeIf { it < limit }
        val sayings = value?.let { number(it, rest) }.orEmpty()
        return if (leading == 0) sayings else afterZeros(sayings, leading, language.numbers[0L].orEmpty())
    }

    private fun number(
        value: Long,
        digits: String,
    ): Set<Saying> {
        val said = cardinal(value).toSet()
        val paired = language.pairs && value in HUNDRED until YEARS_END && digits.length >= GROUP_SIZE
        return if (paired) said + pairs(digits) else said
    }

    private fun pairs(digits: String): List<Saying> {
        val head = digits.dropLast(2)
        val tail = digits.takeLast(2)
        val after =
            if (tail == "00") {
                language.scales.getValue(HUNDRED).map { Saying("", plain(it), HUNDRED, count(it)) }
            } else {
                figures(tail).toList()
            }
        return cardinal(head.toLong()).flatMap { before ->
            after.map { Saying(before.whole + it.head, it.last, it.value, before.words + it.words) }
        }
    }

    fun cardinal(value: Long): List<Saying> {
        val listed = language.numbers[value]
        val scale =
            language.scales.keys
                .filter { it <= value }
                .maxOrNull()
        val below =
            language.numbers.keys
                .filter { it < value }
                .maxOrNull()
        return when {
            listed != null -> listed.map { Saying("", plain(it), value, count(it)) }
            scale != null -> scaled(value, scale)
            below != null -> joined(cardinal(below), below, value - below)
            else -> emptyList()
        }
    }

    private fun scaled(
        value: Long,
        scale: Long,
    ): List<Saying> {
        val counted = value / scale
        val one = if (counted == 1L) language.one.map { Saying("", plain(it), 1, count(it)) } else emptyList()
        val scaled =
            (cardinal(counted) + one).flatMap { before ->
                language.scales.getValue(scale).map { Saying(before.whole, plain(it), scale, before.words + count(it)) }
            }
        return joined(scaled, counted * scale, value % scale)
    }

    private fun joined(
        before: List<Saying>,
        part: Long,
        rest: Long,
    ): List<Saying> {
        if (rest == 0L) return before
        val key =
            language.joins.keys
                .filter { it <= part }
                .maxOrNull()
        val joins = key?.let { language.joins.getValue(it) } ?: listOf("")
        val after = cardinal(rest)
        return before.flatMap { saying ->
            joins.flatMap { join ->
                after.map {
                    Saying(
                        saying.whole + plain(join) + it.head,
                        it.last,
                        it.value,
                        saying.words + count(join) + it.words,
                    )
                }
            }
        }
    }

    private companion object {
        const val PAIR = 2
        const val HUNDRED = 100L
        const val THOUSAND = 1000L
        const val YEARS_END = 10_000L
        const val GROUP_SIZE = 3
    }
}

private fun afterZeros(
    sayings: Set<Saying>,
    leading: Int,
    zero: List<String>,
): Set<Saying> =
    sayings
        .flatMap { saying ->
            zero.map { form ->
                Saying(
                    plain(form).repeat(leading) + saying.head,
                    saying.last,
                    saying.value,
                    count(form) * leading + saying.words,
                )
            }
        }.toSet()
