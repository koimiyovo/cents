package com.kyovo.cents.infrastructure.receipt

import com.kyovo.cents.domain.exception.ReceiptNotReadableException
import com.kyovo.cents.domain.exception.ReceiptReaderUnavailableException
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class FallbackReceiptAnswerSourceTest
{
    private class ScriptedAnswerSource(private val outcome: () -> String) : ReceiptAnswerSource
    {
        var callCount = 0

        override suspend fun answerTo(prompt: String): String
        {
            callCount++
            return outcome()
        }
    }

    private fun answering(answer: String): ScriptedAnswerSource
    {
        return ScriptedAnswerSource { answer }
    }

    private fun unavailable(): ScriptedAnswerSource
    {
        return ScriptedAnswerSource { throw ReceiptReaderUnavailableException(null) }
    }

    private fun unreadable(): ScriptedAnswerSource
    {
        return ScriptedAnswerSource { throw ReceiptNotReadableException("The model gave no answer", null) }
    }

    @Test
    fun `given a primary source that answers when asking then its answer is returned and the secondary is not asked`() = runTest()
    {
        // Given
        val primary = answering("from the primary")
        val secondary = answering("from the secondary")
        val source = FallbackReceiptAnswerSource(primary, secondary)

        // When
        val answer = source.answerTo("prompt")

        // Then
        assertThat(answer).isEqualTo("from the primary")
        assertThat(secondary.callCount).isZero()
    }

    @Test
    fun `given an unavailable primary source when asking then the secondary's answer is returned`() = runTest()
    {
        // Given
        val source = FallbackReceiptAnswerSource(unavailable(), answering("from the secondary"))

        // When
        val answer = source.answerTo("prompt")

        // Then
        assertThat(answer).isEqualTo("from the secondary")
    }

    @Test
    fun `given a primary source that gave no readable answer when asking then the failure is kept and the secondary is not asked`() = runTest()
    {
        // Given
        val secondary = answering("from the secondary")
        val source = FallbackReceiptAnswerSource(unreadable(), secondary)

        // When
        val failure = runCatching { source.answerTo("prompt") }.exceptionOrNull()

        // Then
        assertThat(failure).isInstanceOf(ReceiptNotReadableException::class.java)
        assertThat(secondary.callCount).isZero()
    }

    @Test
    fun `given two unavailable sources when asking then the reader is unavailable`() = runTest()
    {
        // Given
        val source = FallbackReceiptAnswerSource(unavailable(), unavailable())

        // When
        val failure = runCatching { source.answerTo("prompt") }.exceptionOrNull()

        // Then
        assertThat(failure).isInstanceOf(ReceiptReaderUnavailableException::class.java)
    }
}
