package com.kyovo.cents.domain.port.input

import com.kyovo.cents.domain.model.ReceiptDraft

interface ReadReceiptUseCase
{
    suspend fun read(imageUri: String): ReceiptDraft
}
