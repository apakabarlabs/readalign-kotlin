package fm.apakabar.readalign

internal sealed interface Said {
    data class Word(
        val text: String,
        val words: Int,
        val value: Long,
    ) : Said

    data object Pause : Said

    data class All(
        val parts: List<Said>,
    ) : Said

    data class Either(
        val options: List<Said>,
    ) : Said

    data class Ordinal(
        val said: Said,
        val stems: Map<Long, List<String>>,
        val endings: List<String>,
    ) : Said

    val canBeNothing: Boolean
        get() =
            when (this) {
                is Word -> text.isEmpty()
                Pause, is Ordinal -> false
                is All -> parts.all { it.canBeNothing }
                is Either -> options.any { it.canBeNothing }
            }

    val ordinalLongest: Int?
        get() =
            when (this) {
                is Word -> if (text.isEmpty()) null else words
                Pause, is Ordinal -> null
                is Either -> options.mapNotNull { it.ordinalLongest }.maxOrNull()
                is All -> {
                    var best: Int? = null
                    var before = 0
                    parts.zip(ending(parts)).forEach { (part, last) ->
                        val made = if (last) part.ordinalLongest else null
                        if (made != null) best = maxOf(best ?: 0, before + made)
                        before += part.longest
                    }
                    best
                }
            }

    val longest: Int
        get() =
            when (this) {
                is Word -> words
                Pause -> 0
                is All -> parts.sumOf { it.longest }
                is Either -> options.maxOfOrNull { it.longest } ?: 0
                is Ordinal -> said.ordinalLongest ?: 0
            }

    companion object {
        val NOTHING: Said = All(emptyList())

        fun ending(parts: List<Said>): List<Boolean> {
            var after = true
            val found = MutableList(parts.size) { false }
            for (index in parts.indices.reversed()) {
                found[index] = after
                after = after && parts[index].canBeNothing
            }
            return found
        }

        fun either(options: List<Said>): Said? =
            when (options.size) {
                0 -> null
                1 -> options[0]
                else -> Either(options)
            }
    }
}

internal class Automaton(
    said: Said,
    private val keepingPauses: Boolean,
) {
    private class Step(
        val on: Int?,
        val to: Int,
    )

    private val steps = mutableListOf(mutableListOf<Step>())
    private val end: Int = build(said, 0)

    private fun state(): Int {
        steps += mutableListOf<Step>()
        return steps.size - 1
    }

    private fun chain(
        text: String,
        start: Int,
    ): Int {
        var reached = start
        text.codePoints().forEach { point ->
            val next = state()
            steps[reached] += Step(point, next)
            reached = next
        }
        return reached
    }

    private fun build(
        said: Said,
        start: Int,
    ): Int =
        when (said) {
            is Said.Word -> chain(said.text, start)
            Said.Pause -> if (keepingPauses) chain(PAUSE, start) else start
            is Said.All -> said.parts.fold(start) { reached, part -> build(part, reached) }
            is Said.Either -> {
                val joined = state()
                for (option in said.options) steps[build(option, start)] += Step(null, joined)
                joined
            }
            is Said.Ordinal -> state().also { buildOrdinal(said.said, said, start, it) }
        }

    private fun buildOrdinal(
        said: Said,
        ordinal: Said.Ordinal,
        start: Int,
        end: Int,
    ) {
        when (said) {
            is Said.Word ->
                if (said.text.isNotEmpty()) {
                    for (stem in ordinal.stems[said.value] ?: listOf(said.text)) {
                        for (made in ordinal.endings) steps[chain(stem + made, start)] += Step(null, end)
                    }
                }
            Said.Pause, is Said.Ordinal -> Unit
            is Said.Either -> said.options.forEach { buildOrdinal(it, ordinal, start, end) }
            is Said.All -> {
                var reached = start
                said.parts.zip(Said.ending(said.parts)).forEachIndexed { index, (part, last) ->
                    if (last) buildOrdinal(part, ordinal, reached, end)
                    if (index < said.parts.lastIndex) reached = build(part, reached)
                }
            }
        }
    }

    private fun closure(states: Set<Int>): Set<Int> {
        val found = states.toMutableSet()
        val waiting = ArrayDeque(states)
        while (waiting.isNotEmpty()) {
            for (step in steps[waiting.removeLast()]) {
                if (step.on == null && found.add(step.to)) waiting += step.to
            }
        }
        return found
    }

    fun visitSpellings(visit: (String) -> Unit) {
        fun walk(
            state: Int,
            text: String,
        ) {
            if (state == end) {
                visit(text)
                return
            }
            for (step in steps[state]) {
                val suffix = step.on?.let { String(Character.toChars(it)) }.orEmpty()
                walk(step.to, text + suffix)
            }
        }
        walk(0, "")
    }

    fun accepts(text: String): Boolean {
        var states = closure(setOf(0))
        for (point in text.codePoints().toArray()) {
            val next = states.flatMap { state -> steps[state].filter { it.on == point }.map { it.to } }.toSet()
            if (next.isEmpty()) return false
            states = closure(next)
        }
        return end in states
    }

    fun meets(other: Automaton): Boolean {
        val seen = mutableSetOf(0 to 0)
        val waiting = ArrayDeque(listOf(0 to 0))

        fun visit(pair: Pair<Int, Int>) {
            if (seen.add(pair)) waiting += pair
        }

        var met = false
        while (waiting.isNotEmpty() && !met) {
            val (mine, theirs) = waiting.removeLast()
            met = mine == end && theirs == other.end
            for (step in steps[mine]) {
                when (step.on) {
                    null -> visit(step.to to theirs)
                    else -> other.steps[theirs].filter { it.on == step.on }.forEach { visit(step.to to it.to) }
                }
            }
            other.steps[theirs].filter { it.on == null }.forEach { visit(mine to it.to) }
        }
        return met
    }
}
