package com.kyovo.cents.ui.transaction

import com.kyovo.cents.MainDispatcherExtension
import com.kyovo.cents.domain.exception.ReceiptModelDownloadFailedException
import com.kyovo.cents.domain.exception.ReceiptModelNotDownloadedException
import com.kyovo.cents.domain.model.Account
import com.kyovo.cents.domain.model.AccountCurrency
import com.kyovo.cents.domain.model.AccountId
import com.kyovo.cents.domain.model.AccountName
import com.kyovo.cents.domain.model.AccountType
import com.kyovo.cents.domain.model.Money
import com.kyovo.cents.domain.model.ModelDownloadProgress
import com.kyovo.cents.domain.model.ReceiptDraft
import com.kyovo.cents.domain.model.RecordableTransactionCategory
import com.kyovo.cents.domain.model.TransactionTitle
import com.kyovo.cents.domain.model.Transaction
import com.kyovo.cents.domain.model.TransactionId
import com.kyovo.cents.domain.model.TransferResult
import com.kyovo.cents.domain.model.BudgetAlert
import com.kyovo.cents.domain.model.Subcategory
import com.kyovo.cents.domain.port.input.CheckBudgetAlertsUseCase
import com.kyovo.cents.domain.port.input.CreateSubcategoryCommand
import com.kyovo.cents.domain.port.input.CreateSubcategoryUseCase
import com.kyovo.cents.domain.port.input.DeleteTransactionUseCase
import com.kyovo.cents.domain.port.input.RecordTransactionCommand
import com.kyovo.cents.domain.port.input.RecordTransactionUseCase
import com.kyovo.cents.domain.port.input.RecordTransferCommand
import com.kyovo.cents.domain.port.input.RecordTransferUseCase
import com.kyovo.cents.domain.port.input.UpdateTransactionCommand
import com.kyovo.cents.domain.port.input.UpdateTransactionUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.Currency
import java.util.UUID

private val NOW = Instant.parse("2026-12-06T12:00:00Z")

private fun anAccountIn(currencyCode: String): Account
{
    return Account(
        id = AccountId(UUID.randomUUID()),
        name = AccountName("Compte"),
        type = AccountType.CHECKING,
        currency = AccountCurrency(Currency.getInstance(currencyCode)),
        createdAt = NOW,
    )
}

private fun anExistingExpenseOn(accountId: AccountId): Transaction
{
    return Transaction.recorded(
        id = TransactionId(UUID.randomUUID()),
        accountId = accountId,
        amount = Money(1_250),
        title = TransactionTitle("Courses"),
        category = RecordableTransactionCategory.EXPENSE,
        subcategory = null,
        description = null,
        date = NOW,
    )
}

private object UnusedByModelDownload : RecordTransactionUseCase, RecordTransferUseCase, UpdateTransactionUseCase,
    DeleteTransactionUseCase, CreateSubcategoryUseCase, CheckBudgetAlertsUseCase
{
    override suspend fun record(command: RecordTransactionCommand): Transaction = error("not used")
    override suspend fun record(command: RecordTransferCommand): TransferResult = error("not used")
    override suspend fun update(command: UpdateTransactionCommand): Transaction = error("not used")
    override suspend fun delete(id: TransactionId) = error("not used")
    override suspend fun create(command: CreateSubcategoryCommand): Subcategory = error("not used")
    override suspend fun check(month: YearMonth): List<BudgetAlert> = emptyList()
}

@ExtendWith(MainDispatcherExtension::class)
class TransactionFormReceiptModelTest
{
    private val carrefour = ReceiptDraft("Carrefour", LocalDate.of(2026, 12, 3), BigDecimal("23.40"))
    private val account = anAccountIn("EUR")
    private var isModelDownloaded = false
    private val readReceipt = FakeReadReceipt {
        if (!isModelDownloaded) throw ReceiptModelNotDownloadedException()
        carrefour
    }

    private fun viewModelDownloading(downloadReceiptModel: FakeDownloadReceiptModel): TransactionFormViewModel
    {
        val createRecurring = FakeCreateRecurring()
        val viewModel = TransactionFormViewModel(
            UnusedByModelDownload, UnusedByModelDownload, UnusedByModelDownload, UnusedByModelDownload,
            UnusedByModelDownload, UnusedByModelDownload,
            createRecurring,
            FakeGenerateRecurring(createRecurring),
            FakeCreateProject(),
            NoProjectProgress,
            getBudgetCalendar = CalendarMonths,
            readReceipt = readReceipt,
            downloadReceiptModel = downloadReceiptModel,
            now = { NOW },
            zone = ZoneOffset.UTC,
        )
        viewModel.open(listOf(account), preselectedAccountId = account.id)
        return viewModel
    }

    private fun succeedingDownload(): FakeDownloadReceiptModel
    {
        return FakeDownloadReceiptModel { isModelDownloaded = true }
    }

    private fun missingModelViewModel(downloadReceiptModel: FakeDownloadReceiptModel): TransactionFormViewModel
    {
        val viewModel = viewModelDownloading(downloadReceiptModel)
        viewModel.scanReceipt("content://receipt/1")
        return viewModel
    }

    @Test
    fun `given a model that is not downloaded when scanning then the form offers to download it`()
    {
        // Given
        val viewModel = viewModelDownloading(succeedingDownload())

        // When
        viewModel.scanReceipt("content://receipt/1")

        // Then
        assertThat(viewModel.uiState.value.receiptScan).isEqualTo(ReceiptScanStatus.MODEL_MISSING)
    }

    @Test
    fun `given an offer to download when downloading then the form is filled from the picture that was chosen`()
    {
        // Given
        val viewModel = missingModelViewModel(succeedingDownload())

        // When
        viewModel.downloadModel()

        // Then
        assertThat(viewModel.uiState.value.form!!.title).isEqualTo("Carrefour")
        assertThat(viewModel.uiState.value.receiptScan).isEqualTo(ReceiptScanStatus.IDLE)
        assertThat(readReceipt.imageUris).containsExactly("content://receipt/1", "content://receipt/1")
    }

    @Test
    fun `given a download that is running when it progresses then the form says how far it is`()
    {
        // Given
        val gate = CompletableDeferred<Unit>()
        val download = FakeDownloadReceiptModel { onProgress ->
            onProgress(ModelDownloadProgress(downloadedBytes = 500, totalBytes = 1000))
            gate.await()
        }
        val viewModel = missingModelViewModel(download)

        // When
        viewModel.downloadModel()

        // Then
        assertThat(viewModel.uiState.value.receiptScan).isEqualTo(ReceiptScanStatus.DOWNLOADING_MODEL)
        assertThat(viewModel.uiState.value.receiptModelPercent).isEqualTo(50)
    }

    @Test
    fun `given a download of unknown size when it progresses then the percent stays at zero`()
    {
        // Given
        val gate = CompletableDeferred<Unit>()
        val download = FakeDownloadReceiptModel { onProgress ->
            onProgress(ModelDownloadProgress(downloadedBytes = 500, totalBytes = -1))
            gate.await()
        }
        val viewModel = missingModelViewModel(download)

        // When
        viewModel.downloadModel()

        // Then
        assertThat(viewModel.uiState.value.receiptModelPercent).isZero()
    }

    @Test
    fun `given a download that fails when downloading then the form says so`()
    {
        // Given
        val download = FakeDownloadReceiptModel { throw ReceiptModelDownloadFailedException(RuntimeException("offline")) }
        val viewModel = missingModelViewModel(download)

        // When
        viewModel.downloadModel()

        // Then
        assertThat(viewModel.uiState.value.receiptScan).isEqualTo(ReceiptScanStatus.MODEL_DOWNLOAD_FAILED)
    }

    @Test
    fun `given a failed download when downloading again then the picture is read once the model is there`()
    {
        // Given
        var attempts = 0
        val download = FakeDownloadReceiptModel {
            attempts++
            if (attempts == 1) throw ReceiptModelDownloadFailedException(RuntimeException("offline"))
            isModelDownloaded = true
        }
        val viewModel = missingModelViewModel(download)
        viewModel.downloadModel()

        // When
        viewModel.downloadModel()

        // Then
        assertThat(viewModel.uiState.value.form!!.title).isEqualTo("Carrefour")
    }

    @Test
    fun `given no offer to download when downloading then nothing is downloaded`()
    {
        // Given
        val download = succeedingDownload()
        val viewModel = viewModelDownloading(download)

        // When
        viewModel.downloadModel()

        // Then
        assertThat(download.downloadCount).isZero()
    }

    @Test
    fun `given a download that is running when scanning another picture then it is ignored`()
    {
        // Given
        val gate = CompletableDeferred<Unit>()
        val viewModel = missingModelViewModel(FakeDownloadReceiptModel { gate.await() })
        viewModel.downloadModel()

        // When
        viewModel.scanReceipt("content://receipt/2")

        // Then
        assertThat(readReceipt.imageUris).containsExactly("content://receipt/1")
    }

    @Test
    fun `given a download that is running when the form is closed then the download is cancelled`()
    {
        // Given
        var wasCancelled = false
        val download = FakeDownloadReceiptModel {
            try
            {
                CompletableDeferred<Unit>().await()
            }
            catch (cancellation: CancellationException)
            {
                wasCancelled = true
                throw cancellation
            }
        }
        val viewModel = missingModelViewModel(download)
        viewModel.downloadModel()

        // When
        viewModel.close()

        // Then
        assertThat(wasCancelled).isTrue()
    }

    @Test
    fun `given an offer to download when the user declines then the offer goes away and nothing is downloaded`()
    {
        // Given
        val download = succeedingDownload()
        val viewModel = missingModelViewModel(download)

        // When
        viewModel.dismissModelOffer()

        // Then
        assertThat(viewModel.uiState.value.receiptScan).isEqualTo(ReceiptScanStatus.IDLE)
        assertThat(download.downloadCount).isZero()
    }

    @Test
    fun `given a declined offer when downloading then nothing is downloaded`()
    {
        // Given
        val download = succeedingDownload()
        val viewModel = missingModelViewModel(download)
        viewModel.dismissModelOffer()

        // When
        viewModel.downloadModel()

        // Then
        assertThat(download.downloadCount).isZero()
    }
}
