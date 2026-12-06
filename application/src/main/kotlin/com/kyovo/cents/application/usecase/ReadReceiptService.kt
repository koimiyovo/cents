package com.kyovo.cents.application.usecase

import com.kyovo.cents.domain.model.ReceiptDraft
import com.kyovo.cents.domain.port.input.ReadReceiptUseCase
import com.kyovo.cents.domain.port.output.ReceiptReader

class ReadReceiptService(private val receiptReader: ReceiptReader) : ReadReceiptUseCase
{
    override suspend fun read(imageUri: String): ReceiptDraft
    {
        return receiptReader.read(imageUri)
    }
}
