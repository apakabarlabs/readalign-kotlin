package fm.apakabar.readalign

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.serializer
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import kotlin.test.assertEquals

@Serializable
data class FramingCase(
    val name: String,
    val why: String,
    @SerialName("sample_rate") val sampleRate: Double,
    val samples: List<Float>,
    val lead: Double,
    val tail: Double,
    val want: List<Float>,
)

@Serializable
data class FramingSection(
    val section: String,
    val cases: List<FramingCase>,
)

@Serializable
data class FramingFile(
    val framings: List<List<Double>>,
    val tests: List<FramingSection>,
)

/** The silences a recording is heard again in, and what putting one around it gives. */
class FramingTests {
    private val file = Corpus.load("framing_tests.yaml", serializer<FramingFile>())

    @Test
    fun `lists every lead with every tail`() {
        assertEquals(file.framings, Framing.all.map { listOf(it.lead, it.tail) })
    }

    @TestFactory
    fun framesAsTheCorpusSays(): List<DynamicTest> =
        file.tests
            .flatMap { it.cases }
            .map { framingCase ->
                DynamicTest.dynamicTest(framingCase.name) {
                    val framing = Framing(framingCase.lead, framingCase.tail)
                    val framed = framing.framed(framingCase.samples.toFloatArray(), framingCase.sampleRate)
                    assertEquals(framingCase.want, framed.toList(), framingCase.name)
                    val (before, after) = framing.silence(framingCase.sampleRate)
                    assertEquals(framingCase.want.size, before + framingCase.samples.size + after, framingCase.name)
                }
            }
}
