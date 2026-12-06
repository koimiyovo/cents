package com.kyovo.cents.domain.port.output

import com.kyovo.cents.domain.model.ReceiptDraft

interface ReceiptReader
{
    // On-device only: the picture must never leave the phone.
    suspend fun read(imageUri: String): ReceiptDraft
}
