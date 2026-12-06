package com.kyovo.cents.infrastructure.receipt

class ReceiptPrompt
{
    companion object
    {
        const val MAX_TEXT_LENGTH = 6000
        private const val CUT_MARK = "\n...\n"
        private const val INSTRUCTIONS =
            "Extract the merchant name, the purchase date and the total amount paid from this receipt text. " +
                "Answer with only a JSON object, with no other text: " +
                "{\"merchant\": string, \"date\": \"YYYY-MM-DD\", \"total\": number}. " +
                "Use null for what you cannot find. " +
                "Dates on the receipt are written day/month/year: 03/12/2026 is 3 December 2026. " +
                "The total is the final amount paid, written with a decimal point.\n\nReceipt:\n"
    }

    fun build(receiptText: String): String
    {
        return INSTRUCTIONS + withinLimit(receiptText)
    }

    private fun withinLimit(receiptText: String): String
    {
        if (receiptText.length <= MAX_TEXT_LENGTH) return receiptText

        val keptLength = MAX_TEXT_LENGTH - CUT_MARK.length
        val startLength = keptLength / 2
        val endLength = keptLength - startLength
        return receiptText.take(startLength) + CUT_MARK + receiptText.takeLast(endLength)
    }
}
