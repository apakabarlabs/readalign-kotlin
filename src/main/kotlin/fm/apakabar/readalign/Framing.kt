package fm.apakabar.readalign

import com.charleskorn.kaml.Yaml
import kotlinx.serialization.Serializable
import kotlinx.serialization.serializer
import kotlin.math.floor

/**
 * Silence put before and after a recording, so that one and the same speech can be heard in
 * each of the framings a speaker might have given it.
 */
data class Framing(
    val lead: Double,
    val tail: Double,
) {
    /**
     * How many samples of silence go before the recording and after it, each counted to the
     * nearest whole sample, for a caller that keeps its samples in a buffer of its own.
     */
    fun silence(sampleRate: Double): Pair<Int, Int> = count(lead, sampleRate) to count(tail, sampleRate)

    /** The samples with digital silence of [lead] before them and [tail] after them. */
    fun framed(
        samples: FloatArray,
        sampleRate: Double,
    ): FloatArray {
        val (before, after) = silence(sampleRate)
        return FloatArray(before) + samples + FloatArray(after)
    }

    @Serializable
    internal data class Silences(
        val leads: List<Double>,
        val tails: List<Double>,
    )

    companion object {
        /** Every lead of `framings.yaml` with every tail of it, leads first. */
        val all: List<Framing> by lazy {
            val text =
                checkNotNull(Framing::class.java.getResourceAsStream("/fm/apakabar/readalign/framings.yaml")) {
                    "framings.yaml is missing from the library"
                }.use { it.readBytes().decodeToString() }
            val silences = Yaml.decodeFromString(serializer<Silences>(), text)
            silences.leads.flatMap { lead -> silences.tails.map { tail -> Framing(lead, tail) } }
        }

        private const val HALF = 0.5

        private fun count(
            seconds: Double,
            sampleRate: Double,
        ): Int = floor(seconds * sampleRate + HALF).toInt()
    }
}
