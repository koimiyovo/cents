package com.kyovo.cents.application.usecase

import com.kyovo.cents.domain.model.ReceiptDraft
import com.kyovo.cents.domain.port.output.ReceiptReader
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate

class ReadReceiptServiceTest
{
    private class FakeReceiptReader(private val draft: ReceiptDraft) : ReceiptReader
    {
        val readUris = mutableListOf<String>()

        override suspend fun read(imageUri: String): ReceiptDraft
        {
            readUris += imageUri
            return draft
        }
    }

    private val draft = ReceiptDraft("Carrefour", LocalDate.of(2026, 12, 3), BigDecimal("23.40"))
    private val reader = FakeReceiptReader(draft)
    private val service = ReadReceiptService(reader)

    @Test
    fun `given a picture when reading then the draft of the reader is returned`() = runTest()
    {
        // Given
        val imageUri = "content://receipt/1"

        // When
        val result = service.read(imageUri)

        // Then
        assertThat(result).isEqualTo(draft)
    }

    @Test
    fun `given a picture when reading then the reader is asked about that picture`() = runTest()
    {
        // Given
        val imageUri = "content://receipt/1"

        // When
        service.read(imageUri)

        // Then
        assertThat(reader.readUris).containsExactly(imageUri)
    }
}
