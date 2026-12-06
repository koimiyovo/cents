package com.kyovo.cents.infrastructure.receipt

import com.kyovo.cents.domain.exception.ReceiptModelNotDownloadedException
import com.kyovo.cents.domain.exception.ReceiptReaderUnavailableException
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class LiteRtLmAnswerSourceTest
{
    @TempDir
    lateinit var directory: File

    @Test
    fun `given a model file that was never downloaded when asking then the model is not downloaded`() = runTest()
    {
        // Given
        val source = LiteRtLmAnswerSource(File(directory, "missing.litertlm"), directory)

        // When
        val failure = runCatching { source.answerTo("prompt") }.exceptionOrNull()

        // Then
        assertThat(failure).isInstanceOf(ReceiptModelNotDownloadedException::class.java)
    }

    @Test
    fun `given a model file that was never downloaded when asking then the reader is also unavailable`() = runTest()
    {
        // Given
        val source = LiteRtLmAnswerSource(File(directory, "missing.litertlm"), directory)

        // When
        val failure = runCatching { source.answerTo("prompt") }.exceptionOrNull()

        // Then
        assertThat(failure).isInstanceOf(ReceiptReaderUnavailableException::class.java)
    }
}
