package com.kyovo.cents.ui.transaction

import com.kyovo.cents.domain.model.ReceiptDraft
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

fun TransactionFormState.withReceipt(
    receipt: ReceiptDraft,
    fractionDigits: Int,
    now: Instant,
    zone: ZoneId
): TransactionFormState
{
    require(!isEditing) { "Only a new transaction can be filled from a receipt" }

    return withType(TransactionFormType.EXPENSE)
        .withReceiptTotal(receipt.total, fractionDigits)
        .withReceiptMerchant(receipt.merchant)
        .withReceiptDay(receipt.date, now, zone)
}

private fun TransactionFormState.withReceiptTotal(total: BigDecimal?, fractionDigits: Int): TransactionFormState
{
    if (total == null || !total.isPositiveAmountOf(fractionDigits)) return this
    return copy(amountText = total.toAmountText(fractionDigits))
}

private fun TransactionFormState.withReceiptMerchant(merchant: String?): TransactionFormState
{
    val title = merchant?.trim()
    if (title.isNullOrEmpty()) return this
    return copy(title = title)
}

private fun TransactionFormState.withReceiptDay(day: LocalDate?, now: Instant, zone: ZoneId): TransactionFormState
{
    if (day == null) return this
    return withDay(day, now, zone)
}

private fun BigDecimal.isPositiveAmountOf(fractionDigits: Int): Boolean
{
    val isPositive = signum() > 0
    val fitsCurrencyDecimals = stripTrailingZeros().scale() <= fractionDigits
    return isPositive && fitsCurrencyDecimals
}

private fun BigDecimal.toAmountText(fractionDigits: Int): String
{
    return setScale(fractionDigits).toPlainString().replace('.', ',')
}
