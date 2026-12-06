package com.kyovo.cents.infrastructure.receipt

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class ReceiptPromptTest
{
    private val receiptPrompt = ReceiptPrompt()

    @Test
    fun `given the text of a receipt when building the prompt then it holds that text`()
    {
        // Given
        val receiptText = "CARREFOUR\n03/12/2026\nTOTAL 23,40"

        // When
        val prompt = receiptPrompt.build(receiptText)

        // Then
        assertThat(prompt).contains(receiptText)
    }

    @Test
    fun `when building the prompt then it asks for the merchant and the date and the total as JSON`()
    {
        // When
        val prompt = receiptPrompt.build("CARREFOUR")

        // Then
        assertThat(prompt).contains("JSON", "merchant", "date", "total")
    }

    @Test
    fun `when building the prompt then it says that dates are written day first`()
    {
        // When
        val prompt = receiptPrompt.build("CARREFOUR")

        // Then
        assertThat(prompt).contains("day/month/year", "03/12/2026 is 3 December 2026")
    }

    @Test
    fun `given a text longer than the limit when building the prompt then its start and its end are kept`()
    {
        // Given
        val start = "MERCHANT-AT-THE-TOP"
        val end = "TOTAL-AT-THE-BOTTOM"
        val receiptText = start + "x".repeat(ReceiptPrompt.MAX_TEXT_LENGTH * 2) + end

        // When
        val prompt = receiptPrompt.build(receiptText)

        // Then
        assertThat(prompt).contains(start, end)
    }

    @Test
    fun `given a text longer than the limit when building the prompt then the receipt text is cut to the limit`()
    {
        // Given
        val receiptText = "x".repeat(ReceiptPrompt.MAX_TEXT_LENGTH * 2)
        val instructionsOnly = receiptPrompt.build("")

        // When
        val prompt = receiptPrompt.build(receiptText)

        // Then
        assertThat(prompt.length - instructionsOnly.length).isLessThanOrEqualTo(ReceiptPrompt.MAX_TEXT_LENGTH)
    }
}
