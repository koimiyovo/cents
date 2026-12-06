package com.kyovo.cents.ui.transaction

import com.kyovo.cents.domain.model.AccountId
import com.kyovo.cents.domain.model.ReceiptDraft
import com.kyovo.cents.domain.model.TransactionId
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class TransactionFormReceiptTest
{
    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-12-06T10:30:00Z")
    private val emptyForm = TransactionFormState(
        type = TransactionFormType.EXPENSE,
        accountId = null,
        date = now,
    )

    private fun receipt(merchant: String?, date: LocalDate?, total: BigDecimal?): ReceiptDraft
    {
        return ReceiptDraft(merchant, date, total)
    }

    @Test
    fun `fills the amount with the receipt total`()
    {
        // Given
        val receipt = receipt(merchant = null, date = null, total = BigDecimal("12.5"))

        // When
        val form = emptyForm.withReceipt(receipt, fractionDigits = 2, now = now, zone = zone)

        // Then
        assertThat(form.amountText).isEqualTo("12,50")
    }

    @Test
    fun `fills the title with the merchant`()
    {
        // Given
        val receipt = receipt(merchant = "Boulangerie Dupont", date = null, total = null)

        // When
        val form = emptyForm.withReceipt(receipt, fractionDigits = 2, now = now, zone = zone)

        // Then
        assertThat(form.title).isEqualTo("Boulangerie Dupont")
    }

    @Test
    fun `puts the transaction on the day of the receipt`()
    {
        // Given
        val receipt = receipt(merchant = null, date = LocalDate.of(2026, 12, 3), total = null)

        // When
        val form = emptyForm.withReceipt(receipt, fractionDigits = 2, now = now, zone = zone)

        // Then
        assertThat(form.day(zone)).isEqualTo(LocalDate.of(2026, 12, 3))
    }

    @Test
    fun `reads the amount with the decimals of the currency`()
    {
        // Given
        val receipt = receipt(merchant = null, date = null, total = BigDecimal("1500"))

        // When
        val form = emptyForm.withReceipt(receipt, fractionDigits = 0, now = now, zone = zone)

        // Then
        assertThat(form.amountText).isEqualTo("1500")
    }

    @Test
    fun `turns a form on another kind of movement into an expense`()
    {
        // Given
        val transferForm = emptyForm.copy(type = TransactionFormType.TRANSFER)
        val receipt = receipt(merchant = "Carrefour", date = null, total = BigDecimal("8.90"))

        // When
        val form = transferForm.withReceipt(receipt, fractionDigits = 2, now = now, zone = zone)

        // Then
        assertThat(form.type).isEqualTo(TransactionFormType.EXPENSE)
    }

    @Test
    fun `leaves what the user chose alone`()
    {
        // Given
        val account = AccountId(UUID.fromString("11111111-1111-1111-1111-111111111111"))
        val chosen = emptyForm.copy(
            accountId = account,
            subcategory = GROCERIES_SUBCATEGORY,
            project = JAPAN_PROJECT,
            description = "Pour le week-end",
        )
        val receipt = receipt(merchant = "Carrefour", date = null, total = BigDecimal("8.90"))

        // When
        val form = chosen.withReceipt(receipt, fractionDigits = 2, now = now, zone = zone)

        // Then
        assertThat(form).usingRecursiveComparison()
            .comparingOnlyFields("accountId", "subcategory", "project", "description")
            .isEqualTo(chosen)
    }

    @Test
    fun `leaves the form as it was when the receipt gave nothing`()
    {
        // Given
        val typed = emptyForm.copy(amountText = "5,00", title = "Café")
        val receipt = receipt(merchant = null, date = null, total = null)

        // When
        val form = typed.withReceipt(receipt, fractionDigits = 2, now = now, zone = zone)

        // Then
        assertThat(form).isEqualTo(typed)
    }

    @Test
    fun `ignores a blank merchant`()
    {
        // Given
        val typed = emptyForm.copy(title = "Café")
        val receipt = receipt(merchant = "   ", date = null, total = null)

        // When
        val form = typed.withReceipt(receipt, fractionDigits = 2, now = now, zone = zone)

        // Then
        assertThat(form.title).isEqualTo("Café")
    }

    @Test
    fun `trims the merchant`()
    {
        // Given
        val receipt = receipt(merchant = "  Boulangerie Dupont \n", date = null, total = null)

        // When
        val form = emptyForm.withReceipt(receipt, fractionDigits = 2, now = now, zone = zone)

        // Then
        assertThat(form.title).isEqualTo("Boulangerie Dupont")
    }

    @Test
    fun `does not fill a total with more decimals than the currency has`()
    {
        // Given
        val receipt = receipt(merchant = null, date = null, total = BigDecimal("12.345"))

        // When
        val form = emptyForm.withReceipt(receipt, fractionDigits = 2, now = now, zone = zone)

        // Then
        assertThat(form.amountText).isEmpty()
    }

    @Test
    fun `does not fill a total that is zero or negative`()
    {
        // Given
        val zero = receipt(merchant = null, date = null, total = BigDecimal.ZERO)
        val negative = receipt(merchant = null, date = null, total = BigDecimal("-4.20"))

        // When
        val fromZero = emptyForm.withReceipt(zero, fractionDigits = 2, now = now, zone = zone)
        val fromNegative = emptyForm.withReceipt(negative, fractionDigits = 2, now = now, zone = zone)

        // Then
        assertThat(listOf(fromZero.amountText, fromNegative.amountText)).containsOnly("")
    }

    @Test
    fun `refuses to fill the form of an existing transaction`()
    {
        // Given
        val editing = emptyForm.copy(editingId = TransactionId(UUID.fromString("33333333-3333-3333-3333-333333333333")))
        val receipt = receipt(merchant = "Carrefour", date = null, total = BigDecimal("8.90"))

        // When / Then
        assertThatThrownBy { editing.withReceipt(receipt, fractionDigits = 2, now = now, zone = zone) }
            .isInstanceOf(IllegalArgumentException::class.java)
    }
}
