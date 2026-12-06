package com.kyovo.cents.infrastructure.receipt

import com.kyovo.cents.domain.exception.ReceiptReaderUnavailableException

class FallbackReceiptAnswerSource(
    private val primary: ReceiptAnswerSource,
    private val secondary: ReceiptAnswerSource
) : ReceiptAnswerSource
{
    override suspend fun answerTo(prompt: String): String
    {
        try
        {
            return primary.answerTo(prompt)
        }
        catch (unavailable: ReceiptReaderUnavailableException)
        {
            return secondary.answerTo(prompt)
        }
    }
}
