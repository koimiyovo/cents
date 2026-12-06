package com.kyovo.cents.ui.transaction

import com.kyovo.cents.domain.model.ModelDownloadProgress
import com.kyovo.cents.domain.model.ReceiptDraft
import com.kyovo.cents.domain.port.input.DownloadReceiptModelUseCase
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

internal class FakeDownloadReceiptModel(
    private val outcome: suspend ((ModelDownloadProgress) -> Unit) -> Unit
) : DownloadReceiptModelUseCase
{
    var downloadCount = 0

    override suspend fun download(onProgress: (ModelDownloadProgress) -> Unit)
    {
        downloadCount++
        outcome(onProgress)
    }
}

internal object NoReceiptModelDownload : DownloadReceiptModelUseCase
{
    override suspend fun download(onProgress: (ModelDownloadProgress) -> Unit)
    {
        error("not used")
    }
}
