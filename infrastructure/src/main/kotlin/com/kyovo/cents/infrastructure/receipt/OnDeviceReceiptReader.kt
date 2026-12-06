package com.kyovo.cents.infrastructure.receipt

import com.kyovo.cents.domain.exception.ReceiptNotReadableException
import com.kyovo.cents.domain.model.ReceiptDraft
import com.kyovo.cents.domain.port.output.ReceiptReader

class OnDeviceReceiptReader(
    private val textSource: ReceiptTextSource,
    private val answerSource: ReceiptAnswerSource,
    private val prompt: ReceiptPrompt,
    private val parser: ReceiptDraftParser,
    private val verifier: ReceiptDraftVerifier
) : ReceiptReader
{
    override suspend fun read(imageUri: String): ReceiptDraft
    {
        val receiptText = textSource.textOf(imageUri)
        if (receiptText.isBlank())
        {
            throw ReceiptNotReadableException("No text was found on the picture", null)
        }

        val answer = answerSource.answerTo(prompt.build(receiptText))
        return verifier.verify(parseAnswer(answer), receiptText)
    }

    private fun parseAnswer(answer: String): ReceiptDraft
    {
        try
        {
            return parser.parse(answer)
        }
        catch (malformed: MalformedReceiptAnswerException)
        {
            throw ReceiptNotReadableException("The model's answer could not be read", malformed)
        }
    }
}
