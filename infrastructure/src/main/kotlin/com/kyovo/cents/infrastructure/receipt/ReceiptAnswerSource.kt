package com.kyovo.cents.infrastructure.receipt

interface ReceiptAnswerSource
{
    suspend fun answerTo(prompt: String): String
}
