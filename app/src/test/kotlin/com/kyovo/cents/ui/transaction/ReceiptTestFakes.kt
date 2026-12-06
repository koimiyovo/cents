package com.kyovo.cents.ui.transaction

import com.kyovo.cents.domain.model.ReceiptDraft
import com.kyovo.cents.domain.port.input.ReadReceiptUseCase

internal class FakeReadReceipt(private val outcome: suspend () -> ReceiptDraft) : ReadReceiptUseCase
{
    val imageUris = mutableListOf<String>()

    override suspend fun read(imageUri: String): ReceiptDraft
    {
        imageUris += imageUri
        return outcome()
    }
}

internal object NoReceiptRead : ReadReceiptUseCase
{
    override suspend fun read(imageUri: String): ReceiptDraft
    {
        error("not used")
    }
}
