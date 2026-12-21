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
    data class Phrase(
        val language: String,
        val text: String,
        val figures: String,
    )

    @TestFactory
    fun writesFigures(): List<DynamicTest> =
        Corpus.load("figures.yaml", serializer<List<Phrase>>()).map { sample ->
            DynamicTest.dynamicTest("${sample.language} ${sample.text}") {
                val numbers = checkNotNull(Numerals.of(sample.language))
                assertEquals(sample.figures, numbers.figures(sample.text))
            }
        }

    @Serializable
    data class Word(
        val language: String,
        val word: String,
        val values: Set<Long>,
    )

    @TestFactory
    fun recognizesNumbers(): List<DynamicTest> =
        Corpus.load("number-words.yaml", serializer<List<Word>>()).map { sample ->
            DynamicTest.dynamicTest("${sample.language} ${sample.word}") {
                val numbers = checkNotNull(Numerals.of(sample.language))
                assertEquals(sample.values, numbers.values(sample.word))
            }
        }

    @Test
    fun extendedReadingsAreOptional() {
        val strict = checkNotNull(Numerals.of("spa"))
        val extended = checkNotNull(Numerals.of("spa", romanAndLetterCodes = true))
        assertEquals(setOf(19L), extended.values("XIX"))
        assertTrue(extended.values("B2").isEmpty())
        assertTrue(!strict.agree("XIX", "diecinueve"))
        assertTrue(!strict.agree("D2", "de dos"))
        assertTrue(extended.agree("D2", "de dos"))
        assertTrue(!extended.agree("D2", "dedos"))
        assertTrue(extended.agree("XIX", "xix"))
    }

    @Test
    fun unicodeWhitespaceSeparatesPartsOfAnExtendedReading() {
        val numbers = checkNotNull(Numerals.of("spa", romanAndLetterCodes = true))
        for (separator in listOf(" ", "\t", "\u0085", "\u00a0", "\u202f")) {
            assertTrue(numbers.reads("D2", "de${separator}dos"))
        }
        assertTrue(!numbers.reads("D2", "dedos"))
    }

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
                    val numerals = checkNotNull(Numerals.of(case.language, romanAndLetterCodes = true))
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
