package com.kyovo.cents.domain.port.output

import com.kyovo.cents.domain.model.ModelDownloadProgress

interface ReceiptModelStore
{
    suspend fun download(onProgress: (ModelDownloadProgress) -> Unit)
}
