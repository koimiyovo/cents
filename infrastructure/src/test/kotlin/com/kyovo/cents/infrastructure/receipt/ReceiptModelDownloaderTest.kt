package com.kyovo.cents.infrastructure.receipt

import com.kyovo.cents.domain.exception.ReceiptModelDownloadFailedException
import com.kyovo.cents.domain.model.ModelDownloadProgress
import com.kyovo.cents.infrastructure.persistence.realTime
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okio.Buffer
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.security.MessageDigest

class ReceiptModelDownloaderTest
{
    private val server = MockWebServer()
    private val model = ByteArray(1000) { index -> (index % 251).toByte() }
    private val modelSha256 = sha256Of(model)

    @TempDir
    lateinit var directory: File

    @BeforeEach
    fun startServer()
    {
        server.start()
    }

    @AfterEach
    fun stopServer()
    {
        server.close()
    }

    private fun sha256Of(bytes: ByteArray): String
    {
        return MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }

    private fun modelFile(): File
    {
        return File(directory, "receipt-model.litertlm")
    }

    private fun partialFile(): File
    {
        return File(directory, "receipt-model.litertlm.part")
    }

    private fun downloader(sha256: String): ReceiptModelDownloader
    {
        return ReceiptModelDownloader(OkHttpClient(), server.url("/model").toString(), sha256, modelFile())
    }

    private fun answer(code: Int, body: ByteArray)
    {
        server.enqueue(MockResponse.Builder().code(code).body(Buffer().write(body)).build())
    }

    @Test
    fun `given a server with the model when downloading then the model file has its bytes`() = realTime()
    {
        // Given
        answer(200, model)

        // When
        downloader(modelSha256).download { }

        // Then
        assertThat(modelFile().readBytes()).isEqualTo(model)
    }

    @Test
    fun `given a model that was downloaded when downloading then no partial file is left`() = realTime()
    {
        // Given
        answer(200, model)

        // When
        downloader(modelSha256).download { }

        // Then
        assertThat(partialFile()).doesNotExist()
    }

    @Test
    fun `given a downloaded model when asking if it is downloaded then it is`() = realTime()
    {
        // Given
        answer(200, model)
        val downloader = downloader(modelSha256)

        // When
        downloader.download { }

        // Then
        assertThat(downloader.isDownloaded).isTrue()
    }

    @Test
    fun `given no download when asking if the model is downloaded then it is not`()
    {
        // Given
        val downloader = downloader(modelSha256)

        // When
        val isDownloaded = downloader.isDownloaded

        // Then
        assertThat(isDownloaded).isFalse()
    }

    @Test
    fun `given a model already downloaded when downloading then the server is not asked`() = realTime()
    {
        // Given
        modelFile().writeBytes(model)

        // When
        downloader(modelSha256).download { }

        // Then
        assertThat(server.requestCount).isZero()
    }

    @Test
    fun `given bytes that do not match the checksum when downloading then the download fails and nothing is kept`() = realTime()
    {
        // Given
        answer(200, model)

        // When
        val failure = runCatching { downloader(sha256Of(byteArrayOf(1))).download { } }.exceptionOrNull()

        // Then
        assertThat(failure).isInstanceOf(ReceiptModelDownloadFailedException::class.java)
        assertThat(failure!!.cause).isInstanceOf(ReceiptModelCorruptedException::class.java)
        assertThat(modelFile()).doesNotExist()
        assertThat(partialFile()).doesNotExist()
    }

    @Test
    fun `given a server that answers with an error when downloading then the download fails and nothing is kept`() = realTime()
    {
        // Given
        server.enqueue(MockResponse.Builder().code(404).build())

        // When
        val failure = runCatching { downloader(modelSha256).download { } }.exceptionOrNull()

        // Then
        assertThat(failure).isInstanceOf(ReceiptModelDownloadFailedException::class.java)
        assertThat(failure!!.cause).isInstanceOf(ReceiptModelServerException::class.java)
        assertThat(modelFile()).doesNotExist()
    }

    @Test
    fun `given the first bytes already downloaded when downloading then the rest is asked for and the model is complete`() = realTime()
    {
        // Given
        partialFile().writeBytes(model.copyOfRange(0, 400))
        answer(206, model.copyOfRange(400, model.size))

        // When
        downloader(modelSha256).download { }

        // Then
        assertThat(server.takeRequest().headers["Range"]).isEqualTo("bytes=400-")
        assertThat(modelFile().readBytes()).isEqualTo(model)
    }

    @Test
    fun `given a partial file and a server that ignores the range when downloading then the whole model replaces it`() = realTime()
    {
        // Given
        partialFile().writeBytes(ByteArray(400) { 9 })
        answer(200, model)

        // When
        downloader(modelSha256).download { }

        // Then
        assertThat(modelFile().readBytes()).isEqualTo(model)
    }

    @Test
    fun `given a download when it progresses then the last progress is the whole model`() = realTime()
    {
        // Given
        answer(200, model)
        val progresses = mutableListOf<ModelDownloadProgress>()

        // When
        downloader(modelSha256).download { progresses += it }

        // Then
        assertThat(progresses.last()).isEqualTo(ModelDownloadProgress(downloadedBytes = 1000, totalBytes = 1000))
    }

    @Test
    fun `given a partial file longer than the model when downloading then it is dropped so that the next attempt starts over`() = realTime()
    {
        // Given
        partialFile().writeBytes(ByteArray(5000) { 9 })
        server.enqueue(MockResponse.Builder().code(416).build())

        // When
        val failure = runCatching { downloader(modelSha256).download { } }.exceptionOrNull()

        // Then
        assertThat(failure).isInstanceOf(ReceiptModelDownloadFailedException::class.java)
        assertThat(partialFile()).doesNotExist()
    }

    @Test
    fun `given a server that cannot be reached when downloading then the download fails`() = realTime()
    {
        // Given
        server.close()

        // When
        val failure = runCatching { downloader(modelSha256).download { } }.exceptionOrNull()

        // Then
        assertThat(failure).isInstanceOf(ReceiptModelDownloadFailedException::class.java)
    }
}
