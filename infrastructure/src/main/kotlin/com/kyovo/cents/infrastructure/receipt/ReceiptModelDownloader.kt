package com.kyovo.cents.infrastructure.receipt

import com.kyovo.cents.domain.exception.ReceiptModelDownloadFailedException
import com.kyovo.cents.domain.model.ModelDownloadProgress
import com.kyovo.cents.domain.port.output.ReceiptModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.coroutines.executeAsync
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class ReceiptModelDownloader(
    private val client: OkHttpClient,
    private val url: String,
    private val sha256: String,
    private val modelFile: File
) : ReceiptModelStore
{
    companion object
    {
        fun create(url: String, sha256: String, modelFile: File): ReceiptModelDownloader
        {
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .build()
            return ReceiptModelDownloader(client, url, sha256, modelFile)
        }

        private const val PARTIAL_SUFFIX = ".part"
        private const val BUFFER_SIZE = 64 * 1024
        private const val PARTIAL_CONTENT = 206
        private const val RANGE_NOT_SATISFIABLE = 416
    }

    private val partialFile = File(modelFile.parentFile, modelFile.name + PARTIAL_SUFFIX)

    val isDownloaded: Boolean
        get() = modelFile.isFile

    override suspend fun download(onProgress: (ModelDownloadProgress) -> Unit)
    {
        try
        {
            downloadIfMissing(onProgress)
        }
        catch (failure: IOException)
        {
            throw ReceiptModelDownloadFailedException(failure)
        }
    }

    private suspend fun downloadIfMissing(onProgress: (ModelDownloadProgress) -> Unit)
    {
        if (isDownloaded) return

        withContext(Dispatchers.IO) { modelFile.parentFile?.mkdirs() }
        client.newCall(requestFor(partialFile.length())).executeAsync().use { response ->
            requireSuccessful(response)
            withContext(Dispatchers.IO) { save(response, onProgress) }
        }
        withContext(Dispatchers.IO) { publishIfIntact() }
    }

    private fun requestFor(alreadyDownloadedBytes: Long): Request
    {
        val request = Request.Builder().url(url)
        if (alreadyDownloadedBytes > 0) request.header("Range", "bytes=$alreadyDownloadedBytes-")
        return request.build()
    }

    private fun requireSuccessful(response: Response)
    {
        if (response.isSuccessful) return
        if (response.code == RANGE_NOT_SATISFIABLE) partialFile.delete()
        throw ReceiptModelServerException(response.code)
    }

    private suspend fun save(response: Response, onProgress: (ModelDownloadProgress) -> Unit)
    {
        val isResumed = response.code == PARTIAL_CONTENT
        val alreadyDownloadedBytes = if (isResumed) partialFile.length() else 0L
        val totalBytes = alreadyDownloadedBytes + response.body.contentLength()
        var downloadedBytes = alreadyDownloadedBytes
        val buffer = ByteArray(BUFFER_SIZE)

        response.body.byteStream().use { input ->
            FileOutputStream(partialFile, isResumed).use { output ->
                while (true)
                {
                    currentCoroutineContext().ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                    downloadedBytes += count
                    onProgress(ModelDownloadProgress(downloadedBytes, totalBytes))
                }
            }
        }
    }

    private fun publishIfIntact()
    {
        if (checksumOfPartialFile() != sha256)
        {
            partialFile.delete()
            throw ReceiptModelCorruptedException()
        }
        if (!partialFile.renameTo(modelFile)) throw IOException("The receipt model could not be put in place")
    }

    private fun checksumOfPartialFile(): String
    {
        val digest = MessageDigest.getInstance("SHA-256")
        partialFile.inputStream().use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true)
            {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
