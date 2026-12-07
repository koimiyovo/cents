package com.kyovo.cents.ui.transaction

import com.kyovo.cents.domain.exception.ReceiptModelDownloadFailedException
import com.kyovo.cents.domain.exception.ReceiptModelNotDownloadedException
import com.kyovo.cents.domain.exception.ReceiptNotReadableException
import com.kyovo.cents.domain.exception.ReceiptReaderUnavailableException
import com.kyovo.cents.domain.model.ModelDownloadProgress
import com.kyovo.cents.domain.model.ReceiptDraft
import com.kyovo.cents.domain.port.input.DownloadReceiptModelUseCase
import com.kyovo.cents.domain.port.input.ReadReceiptUseCase
import kotlinx.coroutines.Job

private val BUSY_STATUSES = setOf(ReceiptScanStatus.READING, ReceiptScanStatus.DOWNLOADING_MODEL)
private val OFFERING_MODEL_STATUSES = setOf(ReceiptScanStatus.MODEL_MISSING, ReceiptScanStatus.MODEL_DOWNLOAD_FAILED)

internal class ReceiptScanController(
    private val launch: (suspend () -> Unit) -> Job,
    private val readReceipt: ReadReceiptUseCase,
    private val downloadReceiptModel: DownloadReceiptModelUseCase,
    private val currentStatus: () -> ReceiptScanStatus,
    private val showStatus: (ReceiptScanStatus) -> Unit,
    private val showModelPercent: (Int) -> Unit,
    private val fillForm: (ReceiptDraft) -> Unit,
)
{
    private var reading: Job? = null
    private var pendingImageUri: String? = null

    fun scan(imageUri: String)
    {
        if (currentStatus() in BUSY_STATUSES) return

        pendingImageUri = imageUri
        showStatus(ReceiptScanStatus.READING)
        reading = launch { read(imageUri) }
    }

    fun downloadModel()
    {
        val imageUri = pendingImageUri ?: return
        if (currentStatus() !in OFFERING_MODEL_STATUSES) return

        showModelPercent(0)
        showStatus(ReceiptScanStatus.DOWNLOADING_MODEL)
        reading = launch { downloadThenRead(imageUri) }
    }

    fun dismissModelOffer()
    {
        if (currentStatus() !in OFFERING_MODEL_STATUSES) return

        pendingImageUri = null
        showStatus(ReceiptScanStatus.IDLE)
    }

    fun stop()
    {
        reading?.cancel()
        reading = null
        pendingImageUri = null
    }

    private suspend fun read(imageUri: String)
    {
        try
        {
            fillForm(readReceipt.read(imageUri))
        }
        catch (notReadable: ReceiptNotReadableException)
        {
            showStatus(ReceiptScanStatus.NOT_READABLE)
        }
        catch (notDownloaded: ReceiptModelNotDownloadedException)
        {
            showStatus(ReceiptScanStatus.MODEL_MISSING)
        }
        catch (unavailable: ReceiptReaderUnavailableException)
        {
            showStatus(ReceiptScanStatus.UNAVAILABLE)
        }
    }

    private suspend fun downloadThenRead(imageUri: String)
    {
        try
        {
            downloadReceiptModel.download { progress -> showModelPercent(percentOf(progress)) }
        }
        catch (failed: ReceiptModelDownloadFailedException)
        {
            showStatus(ReceiptScanStatus.MODEL_DOWNLOAD_FAILED)
            return
        }
        showStatus(ReceiptScanStatus.READING)
        read(imageUri)
    }

    private fun percentOf(progress: ModelDownloadProgress): Int
    {
        if (progress.totalBytes <= 0) return 0
        return (progress.downloadedBytes * 100 / progress.totalBytes).toInt()
    }
}
