package com.kyovo.cents.infrastructure.receipt

import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.kyovo.cents.domain.exception.ReceiptNotReadableException
import com.kyovo.cents.domain.exception.ReceiptReaderUnavailableException

class GeminiNanoAnswerSource : ReceiptAnswerSource
{
    override suspend fun answerTo(prompt: String): String
    {
        val model = Generation.getClient()
        try
        {
            requireAvailable(model)
            return generate(model, prompt)
        }
        finally
        {
            model.close()
        }
    }

    private suspend fun requireAvailable(model: GenerativeModel)
    {
        val status = try
        {
            model.checkStatus()
        }
        catch (failure: GenAiException)
        {
            throw ReceiptReaderUnavailableException(failure)
        }
        if (status != FeatureStatus.AVAILABLE) throw ReceiptReaderUnavailableException(null)
    }

    private suspend fun generate(model: GenerativeModel, prompt: String): String
    {
        val response = try
        {
            model.generateContent(prompt)
        }
        catch (failure: GenAiException)
        {
            throw ReceiptReaderUnavailableException(failure)
        }
        return response.candidates.firstOrNull()?.text
            ?: throw ReceiptNotReadableException("The model gave no answer", null)
    }
}
