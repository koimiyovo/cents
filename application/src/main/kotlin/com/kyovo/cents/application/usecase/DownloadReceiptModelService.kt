package com.kyovo.cents.application.usecase

import com.kyovo.cents.domain.model.ModelDownloadProgress
import com.kyovo.cents.domain.port.input.DownloadReceiptModelUseCase
import com.kyovo.cents.domain.port.output.ReceiptModelStore

class DownloadReceiptModelService(private val receiptModelStore: ReceiptModelStore) : DownloadReceiptModelUseCase
{
    override suspend fun download(onProgress: (ModelDownloadProgress) -> Unit)
    {
        receiptModelStore.download(onProgress)
    }
}
