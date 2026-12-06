package com.kyovo.cents.infrastructure.receipt

import com.kyovo.cents.domain.model.ReceiptDraft
import java.math.BigDecimal
import java.time.DateTimeException
import java.time.LocalDate

class ReceiptDraftVerifier
{
    private val amountPattern = Regex("""\d+(?:[.,]\d+)?""")
    private val dayFirstDatePattern = Regex("""(\d{1,2})[/.\-](\d{1,2})[/.\-](\d{4}|\d{2})""")
    private val isoDatePattern = Regex("""(\d{4})-(\d{2})-(\d{2})""")

    fun verify(draft: ReceiptDraft, receiptText: String): ReceiptDraft
    {
        val total = draft.total?.takeIf { amountsIn(receiptText).any { amount -> amount.compareTo(it) == 0 } }
        val datesOnReceipt = datesIn(receiptText)
        val date = draft.date?.takeIf { datesOnReceipt.contains(it) } ?: datesOnReceipt.firstOrNull()
        return draft.copy(date = date, total = total)
    }

    private fun amountsIn(receiptText: String): List<BigDecimal>
    {
        return amountPattern.findAll(receiptText).map { BigDecimal(it.value.replace(',', '.')) }.toList()
    }

    private fun datesIn(receiptText: String): List<LocalDate>
    {
        val dayFirstDates = dayFirstDatePattern.findAll(receiptText).mapNotNull { dateOf(it.groupValues[3], it.groupValues[2], it.groupValues[1]) }
        val isoDates = isoDatePattern.findAll(receiptText).mapNotNull { dateOf(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }
        return (dayFirstDates + isoDates).toList()
    }

    private fun dateOf(year: String, month: String, day: String): LocalDate?
    {
        val fullYear = if (year.length == 2) 2000 + year.toInt() else year.toInt()
        try
        {
            return LocalDate.of(fullYear, month.toInt(), day.toInt())
        }
        catch (invalid: DateTimeException)
        {
            return null
        }
    }
}
