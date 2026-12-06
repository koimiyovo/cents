package com.kyovo.cents.domain.port.input

import com.kyovo.cents.domain.model.ModelDownloadProgress

interface DownloadReceiptModelUseCase
{
    suspend fun download(onProgress: (ModelDownloadProgress) -> Unit)
}
