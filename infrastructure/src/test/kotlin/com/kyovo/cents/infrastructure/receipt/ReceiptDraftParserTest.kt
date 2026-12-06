package com.kyovo.cents.infrastructure.receipt

import com.kyovo.cents.domain.model.ReceiptDraft
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate

class ReceiptDraftParserTest
{
    private val parser = ReceiptDraftParser()

    @Test
    fun `given an answer with a merchant and a date and a total when parsing then the draft holds them`()
    {
        // Given
        val answer = """{"merchant":"Boulangerie Dupont","date":"2026-12-03","total":12.5}"""

        // When
        val draft = parser.parse(answer)

        // Then
        assertThat(draft).isEqualTo(ReceiptDraft("Boulangerie Dupont", LocalDate.of(2026, 12, 3), BigDecimal("12.5")))
    }

    @Test
    fun `given an answer inside a markdown code fence when parsing then it is read all the same`()
    {
        // Given
        val answer = "```json\n{\"merchant\":\"Carrefour\",\"date\":\"2026-11-30\",\"total\":8.9}\n```"

        // When
        val draft = parser.parse(answer)

        // Then
        assertThat(draft).isEqualTo(ReceiptDraft("Carrefour", LocalDate.of(2026, 11, 30), BigDecimal("8.9")))
    }

    @Test
    fun `given a total written as text with a decimal comma when parsing then it is read`()
    {
        // Given
        val answer = """{"merchant":"Carrefour","date":"2026-11-30","total":"23,40"}"""

        // When
        val draft = parser.parse(answer)

        // Then
        assertThat(draft.total).isEqualByComparingTo(BigDecimal("23.40"))
    }

    @Test
    fun `given an answer without a date when parsing then the date is missing and the rest is kept`()
    {
        // Given
        val answer = """{"merchant":"Carrefour","total":8.9}"""

        // When
        val draft = parser.parse(answer)

        // Then
        assertThat(draft).isEqualTo(ReceiptDraft("Carrefour", null, BigDecimal("8.9")))
    }

    @Test
    fun `given null fields when parsing then they are missing`()
    {
        // Given
        val answer = """{"merchant":null,"date":null,"total":8.9}"""

        // When
        val draft = parser.parse(answer)

        // Then
        assertThat(draft).isEqualTo(ReceiptDraft(null, null, BigDecimal("8.9")))
    }

    @Test
    fun `given a date that is not written as year-month-day when parsing then the date is missing`()
    {
        // Given
        val answer = """{"merchant":"Carrefour","date":"3 décembre","total":8.9}"""

        // When
        val draft = parser.parse(answer)

        // Then
        assertThat(draft.date).isNull()
    }

    @Test
    fun `given a total that is not a number when parsing then the total is missing`()
    {
        // Given
        val answer = """{"merchant":"Carrefour","date":"2026-11-30","total":"environ 9 euros"}"""

        // When
        val draft = parser.parse(answer)

        // Then
        assertThat(draft.total).isNull()
    }

    @Test
    fun `given a blank merchant when parsing then the merchant is missing`()
    {
        // Given
        val answer = """{"merchant":"   ","date":"2026-11-30","total":8.9}"""

        // When
        val draft = parser.parse(answer)

        // Then
        assertThat(draft.merchant).isNull()
    }

    @Test
    fun `given an answer where nothing can be read when parsing then it is refused`()
    {
        // Given
        val answer = """{"merchant":null,"date":"hier","total":"?"}"""

        // When
        val failure = runCatching { parser.parse(answer) }.exceptionOrNull()

        // Then
        assertThat(failure).isInstanceOf(MalformedReceiptAnswerException::class.java)
    }

    @Test
    fun `given an answer that is not JSON when parsing then it is refused`()
    {
        // Given
        val answer = "Je n'ai pas pu lire ce reçu."

        // When
        val failure = runCatching { parser.parse(answer) }.exceptionOrNull()

        // Then
        assertThat(failure).isInstanceOf(MalformedReceiptAnswerException::class.java)
    }

    @Test
    fun `given an empty answer when parsing then it is refused`()
    {
        // When
        val failure = runCatching { parser.parse("") }.exceptionOrNull()

        // Then
        assertThat(failure).isInstanceOf(MalformedReceiptAnswerException::class.java)
    }
}
