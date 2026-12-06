package com.kyovo.cents.infrastructure.receipt

import com.kyovo.cents.domain.model.ReceiptDraft
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate

class ReceiptDraftVerifierTest
{
    private val verifier = ReceiptDraftVerifier()

    private fun draftOf(date: LocalDate?, total: String?): ReceiptDraft
    {
        return ReceiptDraft("Carrefour", date, total?.let { BigDecimal(it) })
    }

    @Test
    fun `given a total written on the receipt with a comma when verifying then the total is kept`()
    {
        // Given
        val draft = draftOf(null, "23.40")

        // When
        val verified = verifier.verify(draft, "TOTAL A PAYER 23,40 EUR")

        // Then
        assertThat(verified.total).isEqualByComparingTo(BigDecimal("23.40"))
    }

    @Test
    fun `given a whole total written with decimals on the receipt when verifying then the total is kept`()
    {
        // Given
        val draft = draftOf(null, "49")

        // When
        val verified = verifier.verify(draft, "TOTAL 49,00 EUR")

        // Then
        assertThat(verified.total).isEqualByComparingTo(BigDecimal("49"))
    }

    @Test
    fun `given a total that is not written on the receipt when verifying then the total is dropped`()
    {
        // Given
        val draft = draftOf(null, "2340")

        // When
        val verified = verifier.verify(draft, "TOTAL A PAYER 23,40 EUR")

        // Then
        assertThat(verified.total).isNull()
    }

    @Test
    fun `given a date written as day month year when verifying then the date is kept`()
    {
        // Given
        val draft = draftOf(LocalDate.of(2026, 12, 3), null)

        // When
        val verified = verifier.verify(draft, "Le 03/12/2026 a 08:14")

        // Then
        assertThat(verified.date).isEqualTo(LocalDate.of(2026, 12, 3))
    }

    @Test
    fun `given a date written with a two digit year when verifying then the date is kept`()
    {
        // Given
        val draft = draftOf(LocalDate.of(2026, 12, 3), null)

        // When
        val verified = verifier.verify(draft, "03.12.26 08:14")

        // Then
        assertThat(verified.date).isEqualTo(LocalDate.of(2026, 12, 3))
    }

    @Test
    fun `given a date written in the ISO format when verifying then the date is kept`()
    {
        // Given
        val draft = draftOf(LocalDate.of(2026, 12, 3), null)

        // When
        val verified = verifier.verify(draft, "2026-12-03 08:14")

        // Then
        assertThat(verified.date).isEqualTo(LocalDate.of(2026, 12, 3))
    }

    @Test
    fun `given a date that the receipt does not show when verifying then the date written on the receipt replaces it`()
    {
        // Given
        val draft = draftOf(LocalDate.of(2026, 3, 12), null)

        // When
        val verified = verifier.verify(draft, "Le 03/12/2026 a 08:14")

        // Then
        assertThat(verified.date).isEqualTo(LocalDate.of(2026, 12, 3))
    }

    @Test
    fun `given no date from the model when verifying then the date written on the receipt is used`()
    {
        // Given
        val draft = draftOf(null, null)

        // When
        val verified = verifier.verify(draft, "Le 03/12/2026 a 08:14")

        // Then
        assertThat(verified.date).isEqualTo(LocalDate.of(2026, 12, 3))
    }

    @Test
    fun `given a receipt with two dates and the model's date among them when verifying then the model's date is kept`()
    {
        // Given
        val draft = draftOf(LocalDate.of(2026, 12, 3), null)

        // When
        val verified = verifier.verify(draft, "Valable jusqu'au 31/12/2026\nAchat du 03/12/2026")

        // Then
        assertThat(verified.date).isEqualTo(LocalDate.of(2026, 12, 3))
    }

    @Test
    fun `given a receipt with two dates and a date from the model that is none of them when verifying then the first date of the receipt is used`()
    {
        // Given
        val draft = draftOf(LocalDate.of(2026, 3, 12), null)

        // When
        val verified = verifier.verify(draft, "Achat du 03/12/2026\nValable jusqu'au 31/12/2026")

        // Then
        assertThat(verified.date).isEqualTo(LocalDate.of(2026, 12, 3))
    }

    @Test
    fun `given a receipt without any date when verifying then there is no date`()
    {
        // Given
        val draft = draftOf(LocalDate.of(2026, 12, 8), null)

        // When
        val verified = verifier.verify(draft, "CARREFOUR TOTAL 9,10")

        // Then
        assertThat(verified.date).isNull()
    }

    @Test
    fun `given a merchant when verifying then the merchant is kept`()
    {
        // Given
        val draft = draftOf(null, null)

        // When
        val verified = verifier.verify(draft, "CARREFOUR MARKET")

        // Then
        assertThat(verified.merchant).isEqualTo("Carrefour")
    }
}
