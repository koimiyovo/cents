package com.kyovo.cents.ui.transaction

import com.kyovo.cents.domain.model.AccountId
import com.kyovo.cents.domain.model.ReceiptDraft
import com.kyovo.cents.domain.model.TransactionId
import org.assertj.core.api.Assertions.assertThat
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
    fun `given a receipt with a total when filling the form then the amount is the total`()
    {
        // Given
        val receipt = receipt(merchant = null, date = null, total = BigDecimal("12.5"))

        // When
        val form = emptyForm.withReceipt(receipt, fractionDigits = 2, now = now, zone = zone)

        // Then
        assertThat(form.amountText).isEqualTo("12,50")
    }

    @Test
    fun `given a receipt with a merchant when filling the form then the title is the merchant`()
    {
        // Given
        val receipt = receipt(merchant = "Boulangerie Dupont", date = null, total = null)

        // When
        val form = emptyForm.withReceipt(receipt, fractionDigits = 2, now = now, zone = zone)

        // Then
        assertThat(form.title).isEqualTo("Boulangerie Dupont")
    }

    @Test
    fun `given a receipt with a date when filling the form then the transaction is on that day`()
    {
        // Given
        val receipt = receipt(merchant = null, date = LocalDate.of(2026, 12, 3), total = null)

        // When
        val form = emptyForm.withReceipt(receipt, fractionDigits = 2, now = now, zone = zone)

        // Then
        assertThat(form.day(zone)).isEqualTo(LocalDate.of(2026, 12, 3))
    }

    @Test
    fun `given a currency without decimals when filling the form then the amount has no decimals`()
    {
        // Given
        val receipt = receipt(merchant = null, date = null, total = BigDecimal("1500"))

        // When
        val form = emptyForm.withReceipt(receipt, fractionDigits = 0, now = now, zone = zone)

        // Then
        assertThat(form.amountText).isEqualTo("1500")
    }

    @Test
    fun `given a transfer form when filling it from a receipt then it becomes an expense`()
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
    fun `given an account and a subcategory and a project and a description when filling the form then they are left alone`()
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
    fun `given a receipt that gave nothing when filling the form then the form is unchanged`()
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
    fun `given a blank merchant when filling the form then the title is kept`()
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
    fun `given a merchant with surrounding spaces when filling the form then the title is trimmed`()
    {
        // Given
        val receipt = receipt(merchant = "  Boulangerie Dupont \n", date = null, total = null)

        // When
        val form = emptyForm.withReceipt(receipt, fractionDigits = 2, now = now, zone = zone)

        // Then
        assertThat(form.title).isEqualTo("Boulangerie Dupont")
    }

    @Test
    fun `given a total with more decimals than the currency when filling the form then the amount is left empty`()
    {
        // Given
        val receipt = receipt(merchant = null, date = null, total = BigDecimal("12.345"))

        // When
        val form = emptyForm.withReceipt(receipt, fractionDigits = 2, now = now, zone = zone)

        // Then
        assertThat(form.amountText).isEmpty()
    }

    @Test
    fun `given a zero or a negative total when filling the form then the amount is left empty`()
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
    fun `given the form of an existing transaction when filling it from a receipt then it is refused`()
    {
        // Given
        val editing = emptyForm.copy(editingId = TransactionId(UUID.fromString("33333333-3333-3333-3333-333333333333")))
        val receipt = receipt(merchant = "Carrefour", date = null, total = BigDecimal("8.90"))

        // When
        val failure = runCatching { editing.withReceipt(receipt, fractionDigits = 2, now = now, zone = zone) }.exceptionOrNull()

        // Then
        assertThat(failure).isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `given a new expense when asking if a receipt can be scanned then it can`()
    {
        // Given
        val form = emptyForm

        // When
        val canScan = form.canScanReceipt

        // Then
        assertThat(canScan).isTrue()
    }

    @Test
    fun `given a new income when asking if a receipt can be scanned then it cannot`()
    {
        // Given
        val form = emptyForm.copy(type = TransactionFormType.INCOME)

        // When
        val canScan = form.canScanReceipt

        // Then
        assertThat(canScan).isFalse()
    }

    @Test
    fun `given a new transfer when asking if a receipt can be scanned then it cannot`()
    {
        // Given
        val form = emptyForm.copy(type = TransactionFormType.TRANSFER)

        // When
        val canScan = form.canScanReceipt

        // Then
        assertThat(canScan).isFalse()
    }

    @Test
    fun `given an expense being edited when asking if a receipt can be scanned then it cannot`()
    {
        // Given
        val form = emptyForm.copy(editingId = TransactionId(UUID.randomUUID()))

        // When
        val canScan = form.canScanReceipt

        // Then
        assertThat(canScan).isFalse()
    }
}
