package com.kyovo.cents.infrastructure.receipt

import com.kyovo.cents.domain.model.ReceiptDraft
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeParseException

class ReceiptDraftParser
{
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(answer: String): ReceiptDraft
    {
        val fields = fieldsOf(answer)
        val draft = ReceiptDraft(
            merchant = fields.text("merchant")?.takeIf { it.isNotBlank() },
            date = fields.text("date")?.let { toDateOrNull(it) },
            total = fields.text("total")?.let { toAmountOrNull(it) }
        )
        if (draft.merchant == null && draft.date == null && draft.total == null)
        {
            throw MalformedReceiptAnswerException("Nothing could be read from the answer", null)
        }
        return draft
    }

    private fun fieldsOf(answer: String): JsonObject
    {
        try
        {
            return json.parseToJsonElement(objectIn(answer)).jsonObject
        }
        catch (failure: RuntimeException)
        {
            throw MalformedReceiptAnswerException("The answer is not a JSON object", failure)
        }
    }

    private fun objectIn(answer: String): String
    {
        val start = answer.indexOf('{')
        val end = answer.lastIndexOf('}')
        require(start in 0 until end) { "The answer holds no object" }
        return answer.substring(start, end + 1)
    }

    private fun JsonObject.text(key: String): String?
    {
        return (this[key] as? JsonPrimitive)?.contentOrNull
    }

    private fun toDateOrNull(text: String): LocalDate?
    {
        try
        {
            return LocalDate.parse(text.trim())
        }
        catch (notADate: DateTimeParseException)
        {
            return null
        }
    }

    private fun toAmountOrNull(text: String): BigDecimal?
    {
        return text.trim().replace(',', '.').toBigDecimalOrNull()
    }
}
