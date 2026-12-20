package fm.apakabar.readalign

internal class NumberPhrase(
    private val language: NumberLanguage,
    private val numerals: Numerals,
) {
    private val joins =
        language.joins.values
            .flatten()
            .toSet()

    fun figures(text: String): String {
        val tokens = tokens(text)
        val output = StringBuilder()
        var cursor = 0
        var index = 0
        while (index < tokens.size) {
            val token = tokens[index]
            val head = if (NUMBERS.matches(token.value)) Match(index, token.value) else number(text, tokens, index)
            val found = head?.let { withUnits(it, text, tokens) }?.takeUnless { it.figures == "1" && it.last == index }
            if (found != null) {
                output.append(text, cursor, tokens[index].range.first).append(found.figures)
                index = found.last
                cursor = tokens[index].range.last + 1
                if (found.figures.endsWith(".") && text.getOrNull(cursor) == '.') cursor++
            }
            index++
        }
        return output.append(text, cursor, text.length).toString()
    }

    private data class Token(
        val value: String,
        val range: IntRange,
    )

    private fun tokens(text: String): List<Token> {
        val words = mutableListOf<Token>()
        var start: Int? = null
        var end = 0
        var offset = 0

        fun finish() {
            start?.let { words.add(Token(text.substring(it, end), it until end)) }
            start = null
        }
        for (cluster in clusters(text)) {
            val numeric = NUMBERS.containsMatchIn(cluster)
            if (isLetter(cluster) || numeric) {
                start = start ?: offset
                end = offset + cluster.length
            } else if (cluster !in "-'’") {
                finish()
            }
            offset += cluster.length
        }
        finish()
        return words
    }

    private data class Match(
        val last: Int,
        val figures: String,
    )

    private fun withUnits(
        initial: Match,
        text: String,
        tokens: List<Token>,
    ): Match {
        var found = initial
        val i = found.last
        if (i + 2 < tokens.size) {
            val join = text.substring(tokens[i].range.last + 1, tokens[i + 2].range.first).lowercase()
            val mark =
                language.marks?.entries?.firstOrNull { (_, forms) ->
                    forms.any { it.isNotEmpty() && join == " $it " }
                }
            if (mark != null) {
                val tail = number(text, tokens, i + 2)
                if (tail != null && tail.figures.all(Char::isDigit)) {
                    found = Match(tail.last, found.figures + mark.key + tail.figures)
                }
            }
        }
        for (form in language.signs?.get("%").orEmpty()) {
            val end = found.last + form.split(" ").size
            if (end < tokens.size &&
                text.substring(tokens[found.last].range.last + 1, tokens[end].range.last + 1).lowercase() == " $form"
            ) {
                return Match(end, found.figures + "%")
            }
        }
        return found
    }

    private fun number(
        text: String,
        tokens: List<Token>,
        start: Int,
    ): Match? {
        var best: Match? = null
        val state = Reading()
        for (index in start until tokens.size) {
            val token = tokens[index]
            val gap = if (index == start) "" else text.substring(tokens[index - 1].range.last + 1, token.range.first)
            if (!SPACE.matches(gap) || NUMBERS.containsMatchIn(token.value)) return best
            val spelled = text.substring(tokens[start].range.first, token.range.last + 1)
            val article = index == start && token.value.lowercase() in language.one
            if (!article) {
                val digits = state.advance(token.value, spelled, index - start) ?: break
                if (digits.isNotEmpty()) best = Match(index, digits)
            }
        }
        return best
    }

    private inner class Reading {
        var total = 0L
        var group = 0L
        var firstValue: Long? = null
        var joining = false

        fun advance(
            token: String,
            spelled: String,
            offset: Int,
        ): String? {
            val value = numerals.values(token).singleOrNull()
            if (value == null) {
                joining = !joining && firstValue != null && token.lowercase() in joins
                return if (joining) "" else null
            }
            joining = false
            val digits = candidates(value).firstNotNullOfOrNull { render(it, spelled) }
            firstValue = firstValue ?: value
            val zeroInYear = language.pairs && value == 0L && offset == 1
            return digits ?: "".takeIf { zeroInYear }
        }

        private fun candidates(value: Long): List<Long> {
            when {
                value !in language.scales -> group += value
                value == THOUSAND && total == 0L -> {
                    total = maxOf(group, 1L) * value
                    group = 0L
                }
                value != THOUSAND && group < value -> group = maxOf(group, 1L) * value
                else -> return emptyList()
            }
            val lead = firstValue
            val paired = lead?.takeIf { language.pairs && it < HUNDRED && total + group - it < HUNDRED }
            return listOfNotNull(total + group, paired?.let { it * HUNDRED + total + group - it })
        }
    }

    private val spelling = FigureSpelling(language)

    private fun render(
        value: Long,
        words: String,
    ): String? {
        val digits = value.toString()
        val cardinal = spelling.said(NumeralRun.Figures(listOf(digits), emptyList(), null)) ?: return null
        val text = numerals.readingForm(normalize(words))
        return if (Automaton(cardinal, keepingPauses = false).accepts(text)) {
            digits
        } else {
            language.ordinal?.let { rule ->
                val ordered = OrdinalSpelling(rule).ordinalOf(cardinal)
                ordered
                    ?.takeIf { Automaton(it, keepingPauses = false).accepts(text) }
                    ?.let { suffix(value, rule.marks) }
                    ?.let { digits + it }
            }
        }
    }

    private fun suffix(
        value: Long,
        marks: List<String>,
    ): String? {
        if ("" in marks) return "."
        val ending =
            when {
                value % HUNDRED in TEENS -> "th"
                else -> ENDINGS[value % TEN] ?: "th"
            }
        return ending.takeIf { it in marks }
    }

    private companion object {
        val ENDINGS = mapOf(1L to "st", 2L to "nd", 3L to "rd")
        val TEENS = 11L..13L
        const val TEN = 10L
        val NUMBERS = Regex("""\p{N}+""")
        val SPACE = Regex("""[\p{Zs}\t]*""")
        const val HUNDRED = 100L
        const val THOUSAND = 1000L
    }
}
