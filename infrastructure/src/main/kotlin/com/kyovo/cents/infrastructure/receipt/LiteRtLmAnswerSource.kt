package com.kyovo.cents.infrastructure.receipt

import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.LiteRtLmJniException
import com.google.ai.edge.litertlm.SamplerConfig
import com.kyovo.cents.domain.exception.ReceiptModelNotDownloadedException
import com.kyovo.cents.domain.exception.ReceiptReaderUnavailableException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class LiteRtLmAnswerSource(private val modelFile: File, private val cacheDirectory: File) : ReceiptAnswerSource
{
    override suspend fun answerTo(prompt: String): String
    {
        if (!modelFile.isFile) throw ReceiptModelNotDownloadedException()

        return withContext(Dispatchers.Default) { generateAnswer(prompt) }
    }

    private fun generateAnswer(prompt: String): String
    {
        try
        {
            Engine(engineConfig()).use { engine ->
                engine.initialize()
                engine.createConversation(conversationConfig()).use { conversation ->
                    return ask(conversation, prompt)
                }
            }
        }
        catch (failure: LiteRtLmJniException)
        {
            throw ReceiptReaderUnavailableException(failure)
        }
    }

    private fun ask(conversation: Conversation, prompt: String): String
    {
        return conversation.sendMessage(prompt).toString()
    }

    private fun engineConfig(): EngineConfig
    {
        return EngineConfig(modelPath = modelFile.absolutePath, cacheDir = cacheDirectory.absolutePath)
    }

    private fun conversationConfig(): ConversationConfig
    {
        return ConversationConfig(samplerConfig = SamplerConfig(topK = 10, topP = 0.95, temperature = 0.1, seed = 0))
    }
}
