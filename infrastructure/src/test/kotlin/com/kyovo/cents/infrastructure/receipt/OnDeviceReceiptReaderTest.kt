package com.kyovo.cents.infrastructure.receipt

import com.kyovo.cents.domain.exception.ReceiptNotReadableException
import com.kyovo.cents.domain.exception.ReceiptReaderUnavailableException
import com.kyovo.cents.domain.model.ReceiptDraft
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate

class OnDeviceReceiptReaderTest
{
    private class FakeTextSource(private val text: String) : ReceiptTextSource
    {
        override suspend fun textOf(imageUri: String): String
        {
            return text
        }
    }

    private class FakeAnswerSource(private val answer: String) : ReceiptAnswerSource
    {
        val prompts = mutableListOf<String>()

        override suspend fun answerTo(prompt: String): String
        {
            prompts += prompt
            return answer
        }
    }

    private class UnavailableAnswerSource : ReceiptAnswerSource
    {
        override suspend fun answerTo(prompt: String): String
        {
            throw ReceiptReaderUnavailableException(null)
        }
    }

    private val answer = """{"merchant":"Carrefour","date":"2026-12-03","total":23.4}"""

    private fun readerOf(textSource: ReceiptTextSource, answerSource: ReceiptAnswerSource): OnDeviceReceiptReader
    {
        return OnDeviceReceiptReader(textSource, answerSource, ReceiptPrompt(), ReceiptDraftParser(), ReceiptDraftVerifier())
    }

    @Test
    fun `given a picture and the model's answer when reading then the draft is what the answer says`() = runTest()
    {
        // Given
        val reader = readerOf(FakeTextSource("CARREFOUR 03/12/2026 TOTAL 23,40"), FakeAnswerSource(answer))

        // When
        val draft = reader.read("content://receipt/1")

        // Then
        assertThat(draft).isEqualTo(ReceiptDraft("Carrefour", LocalDate.of(2026, 12, 3), BigDecimal("23.4")))
    }

    @Test
    fun `given a total that the receipt does not show when reading then the draft has no total`() = runTest()
    {
        // Given
        val wrongTotal = """{"merchant":"Carrefour","date":"2026-12-03","total":2340}"""
        val reader = readerOf(FakeTextSource("CARREFOUR 03/12/2026 TOTAL 23,40"), FakeAnswerSource(wrongTotal))

        // When
        val draft = reader.read("content://receipt/1")

        // Then
        assertThat(draft.total).isNull()
    }

    @Test
    fun `given the text of a picture when reading then the model is asked about that text`() = runTest()
    {
        // Given
        val answerSource = FakeAnswerSource(answer)
        val reader = readerOf(FakeTextSource("CARREFOUR TOTAL 23,40"), answerSource)

        // When
        reader.read("content://receipt/1")

        // Then
        assertThat(answerSource.prompts.single()).contains("CARREFOUR TOTAL 23,40")
    }

    @Test
    fun `given a picture without any text when reading then the receipt is not readable`() = runTest()
    {
        // Given
        val reader = readerOf(FakeTextSource("  \n "), FakeAnswerSource(answer))

        // When
        val failure = runCatching { reader.read("content://receipt/1") }.exceptionOrNull()

        // Then
        assertThat(failure).isInstanceOf(ReceiptNotReadableException::class.java)
    }

    @Test
    fun `given a picture without any text when reading then the model is not asked`() = runTest()
    {
        // Given
        val answerSource = FakeAnswerSource(answer)
        val reader = readerOf(FakeTextSource("  \n "), answerSource)

        // When
        try
        {
            reader.read("content://receipt/1")
        }
        catch (notReadable: ReceiptNotReadableException)
        {
            assertThat(notReadable).isNotNull()
        }

        // Then
        assertThat(answerSource.prompts).isEmpty()
    }

    @Test
    fun `given an answer that cannot be read when reading then the receipt is not readable`() = runTest()
    {
        // Given
        val reader = readerOf(FakeTextSource("CARREFOUR"), FakeAnswerSource("Je ne sais pas."))

        // When
        val failure = runCatching { reader.read("content://receipt/1") }.exceptionOrNull()

        // Then
        assertThat(failure).isInstanceOf(ReceiptNotReadableException::class.java)
    }

    @Test
    fun `given a model that is not available when reading then it says so`() = runTest()
    {
        // Given
        val reader = readerOf(FakeTextSource("CARREFOUR"), UnavailableAnswerSource())

        // When
        val failure = runCatching { reader.read("content://receipt/1") }.exceptionOrNull()

        // Then
        assertThat(failure).isInstanceOf(ReceiptReaderUnavailableException::class.java)
    }
}
