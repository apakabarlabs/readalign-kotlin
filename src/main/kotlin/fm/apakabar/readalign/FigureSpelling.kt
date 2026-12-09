package fm.apakabar.readalign

internal class FigureSpelling(
    private val language: NumberLanguage,
) {
    val limit: Int

    init {
        require(language.scales.isNotEmpty()) { "a language says its numbers up to a scale" }
        require(!language.pairs || HUNDRED in language.scales) { "pairs say two zeros as the scale of 100" }
        limit = THOUSAND * language.scales.keys.max()
    }

    fun said(run: NumeralRun.Figures): Set<Saying> =
        if (run.marks.isEmpty()) {
            figures(run.groups[0])
        } else {
            grouped(run).orEmpty() + marked(run).orEmpty()
        }

    private fun grouped(run: NumeralRun.Figures): Set<Saying>? {
        val listed = language.groups.orEmpty()
        val isGroup = run.marks.all { it in listed } && run.groups.drop(1).all { it.length == GROUP_SIZE }
        return if (isGroup) figures(run.groups.joinToString("")) else null
    }

    private fun marked(run: NumeralRun.Figures): Set<Saying>? {
        val listed = language.marks?.takeIf { marks -> run.marks.all { it in marks } } ?: return null
        var sayings = figures(run.groups[0])
        for ((mark, group) in run.marks.zip(run.groups.drop(1))) {
            sayings = afterMark(sayings, listed.getValue(mark), group)
        }
        return sayings
    }

    private fun afterMark(
        sayings: Set<Saying>,
        forms: List<String>,
        group: String,
    ): Set<Saying> {
        val after = figures(group)
        val said =
            sayings.flatMap { saying ->
                forms.flatMap { form ->
                    val spoken = if (form.isEmpty()) PAUSE else plain(form)
                    after.map {
                        Saying(
                            saying.whole + spoken + it.head,
                            it.last,
                            it.value,
                            saying.words + count(form) + it.words,
                        )
                    }
                }
            }
        val unsaid = if ("" in forms && group.all { it == '0' }) sayings else emptySet()
        return said.toSet() + unsaid
    }

    private fun figures(digits: String): Set<Saying> {
        val zeros = digits.takeWhile { it == '0' }.length
        val leading = minOf(zeros, digits.length - 1)
        val rest = digits.drop(leading)
        val value = rest.toIntOrNull()?.takeIf { it < limit } ?: return emptySet()
        var sayings = cardinal(value).toSet()
        if (language.pairs && value in HUNDRED until YEARS_END && rest.length >= GROUP_SIZE) {
            sayings = sayings + pairs(rest)
        }
        val zero = language.numbers[0].orEmpty()
        repeat(leading) {
            sayings =
                sayings
                    .flatMap { saying ->
                        zero.map { form ->
                            Saying(plain(form) + saying.head, saying.last, saying.value, count(form) + saying.words)
                        }
                    }.toSet()
        }
        return sayings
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
        return cardinal(head.toInt()).flatMap { before ->
            after.map { Saying(before.whole + it.head, it.last, it.value, before.words + it.words) }
        }
    }

    fun cardinal(value: Int): List<Saying> {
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
        value: Int,
        scale: Int,
    ): List<Saying> {
        val counted = value / scale
        val one = if (counted == 1) language.one.map { Saying("", plain(it), 1, count(it)) } else emptyList()
        val scaled =
            (cardinal(counted) + one).flatMap { before ->
                language.scales.getValue(scale).map { Saying(before.whole, plain(it), scale, before.words + count(it)) }
            }
        return joined(scaled, counted * scale, value % scale)
    }

    private fun joined(
        before: List<Saying>,
        part: Int,
        rest: Int,
    ): List<Saying> {
        if (rest == 0) return before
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
        const val HUNDRED = 100
        const val THOUSAND = 1000
        const val YEARS_END = 10_000
        const val GROUP_SIZE = 3
    }
}
