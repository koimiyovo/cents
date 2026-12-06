package com.kyovo.cents.application.usecase

import com.kyovo.cents.domain.model.ModelDownloadProgress
import com.kyovo.cents.domain.port.output.ReceiptModelStore
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class DownloadReceiptModelServiceTest
{
    private class FakeReceiptModelStore : ReceiptModelStore
    {
        var downloadCount = 0
        val progresses = listOf(ModelDownloadProgress(500, 1000), ModelDownloadProgress(1000, 1000))

        override suspend fun download(onProgress: (ModelDownloadProgress) -> Unit)
        {
            downloadCount++
            progresses.forEach(onProgress)
        }
    }

    private val store = FakeReceiptModelStore()
    private val service = DownloadReceiptModelService(store)

    @Test
    fun `given a model store when downloading then the store downloads the model`() = runTest()
    {
        // Given
        val progresses = mutableListOf<ModelDownloadProgress>()

        // When
        service.download { progresses += it }

        // Then
        assertThat(store.downloadCount).isEqualTo(1)
    }

    @Test
    fun `given a model store when downloading then the progress of the store is reported`() = runTest()
    {
        // Given
        val progresses = mutableListOf<ModelDownloadProgress>()

        // When
        service.download { progresses += it }

        // Then
        assertThat(progresses).isEqualTo(store.progresses)
    }
}
