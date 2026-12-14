package fm.apakabar.readalign

import kotlinx.serialization.Serializable
import kotlinx.serialization.serializer
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Whether a token with figures reads as the words printed for it, by the cases every port shares. */
class NumberTests {
    @Serializable
    data class NumberCase(
        val language: String,
        val figures: String,
        val words: String,
        val reads: Boolean,
    )

    @Serializable
    data class NumberSection(
        val section: String,
        val cases: List<NumberCase>,
    )

    @Serializable
    data class NumberFile(
        val tests: List<NumberSection>,
    )

    @TestFactory
    fun readsAsTheCorpusSays(): List<DynamicTest> =
        Corpus
            .load("number_tests.yaml", serializer<NumberFile>())
            .tests
            .flatMap { it.cases }
            .map { case ->
                DynamicTest.dynamicTest("${case.language} ${case.figures} ${case.words}") {
                    val numerals = checkNotNull(Numerals.of(case.language))
                    assertEquals(case.reads, numerals.reads(case.figures, case.words))
                }
            }

    @TestFactory
    fun everyLanguageSaysEveryNumberUpToItsLimit(): List<DynamicTest> =
        Numerals.languageCodes.map { code ->
            DynamicTest.dynamicTest(code) {
                val numerals = checkNotNull(Numerals.of(code))
                for (value in 0 until numerals.limit step 997) {
                    assertTrue(numerals.cardinal(value) != null, "$code $value")
                }
            }
        }

    @Test
    fun anOrdinalWithThousandsOfUnsaidGroupsReads() {
        val token = "1" + ":00".repeat(3000) + "th"
        assertTrue(checkNotNull(Numerals.of("eng")).reads(token, "first"))
    }

    @Test
    fun aLanguageNotListedHasNoNumerals() {
        assertNull(Numerals.of("xxx"))
    }
}
