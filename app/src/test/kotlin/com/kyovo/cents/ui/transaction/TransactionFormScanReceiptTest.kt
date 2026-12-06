package com.kyovo.cents.ui.transaction

import com.kyovo.cents.MainDispatcherExtension
import com.kyovo.cents.domain.exception.ReceiptNotReadableException
import com.kyovo.cents.domain.exception.ReceiptReaderUnavailableException
import com.kyovo.cents.domain.model.Account
import com.kyovo.cents.domain.model.AccountCurrency
import com.kyovo.cents.domain.model.AccountId
import com.kyovo.cents.domain.model.AccountName
import com.kyovo.cents.domain.model.AccountType
import com.kyovo.cents.domain.model.Money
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

private object UnusedByScanning : RecordTransactionUseCase, RecordTransferUseCase, UpdateTransactionUseCase,
    DeleteTransactionUseCase, CreateSubcategoryUseCase, CheckBudgetAlertsUseCase
{
    override suspend fun record(command: RecordTransactionCommand): Transaction
    {
        error("not used")
    }

    override suspend fun record(command: RecordTransferCommand): TransferResult
    {
        error("not used")
    }

    override suspend fun update(command: UpdateTransactionCommand): Transaction
    {
        error("not used")
    }

    override suspend fun delete(id: TransactionId)
    {
        error("not used")
    }

    override suspend fun create(command: CreateSubcategoryCommand): Subcategory
    {
        error("not used")
    }

    override suspend fun check(month: YearMonth): List<BudgetAlert>
    {
        return emptyList()
    }
}

@ExtendWith(MainDispatcherExtension::class)
class TransactionFormScanReceiptTest
{
    private val carrefour = ReceiptDraft("Carrefour", LocalDate.of(2026, 12, 3), BigDecimal("23.40"))
    private val account = anAccountIn("EUR")
    private val pendingDraft = CompletableDeferred<ReceiptDraft>()

    private fun viewModelReading(readReceipt: FakeReadReceipt): TransactionFormViewModel
    {
        val createRecurring = FakeCreateRecurring()
        return TransactionFormViewModel(
            UnusedByScanning, UnusedByScanning, UnusedByScanning, UnusedByScanning, UnusedByScanning, UnusedByScanning,
            createRecurring,
            FakeGenerateRecurring(createRecurring),
            FakeCreateProject(),
            NoProjectProgress,
            getBudgetCalendar = CalendarMonths,
            readReceipt = readReceipt,
            downloadReceiptModel = NoReceiptModelDownload,
            now = { NOW },
            zone = ZoneOffset.UTC,
        )
    }

    private fun openedViewModelReading(readReceipt: FakeReadReceipt): TransactionFormViewModel
    {
        val viewModel = viewModelReading(readReceipt)
        viewModel.open(listOf(account), preselectedAccountId = account.id)
        return viewModel
    }

    @Test
    fun `given a readable receipt when scanning then the form is filled from the receipt`()
    {
        // Given
        val viewModel = openedViewModelReading(FakeReadReceipt { carrefour })

        // When
        viewModel.scanReceipt("content://receipt/1")

        // Then
        val form = viewModel.uiState.value.form!!
        assertThat(form.amountText).isEqualTo("23,40")
        assertThat(form.title).isEqualTo("Carrefour")
        assertThat(form.date.atZone(ZoneOffset.UTC).toLocalDate()).isEqualTo(LocalDate.of(2026, 12, 3))
    }

    @Test
    fun `given a readable receipt when scanning then the scan is over`()
    {
        // Given
        val viewModel = openedViewModelReading(FakeReadReceipt { carrefour })

        // When
        viewModel.scanReceipt("content://receipt/1")

        // Then
        assertThat(viewModel.uiState.value.receiptScan).isEqualTo(ReceiptScanStatus.IDLE)
    }

    @Test
    fun `given a receipt that is being read when scanning then the form says it is reading`()
    {
        // Given
        val viewModel = openedViewModelReading(FakeReadReceipt { pendingDraft.await() })

        // When
        viewModel.scanReceipt("content://receipt/1")

        // Then
        assertThat(viewModel.uiState.value.receiptScan).isEqualTo(ReceiptScanStatus.READING)
    }

    @Test
    fun `given a receipt that is being read when scanning another then the second picture is ignored`()
    {
        // Given
        val readReceipt = FakeReadReceipt { pendingDraft.await() }
        val viewModel = openedViewModelReading(readReceipt)
        viewModel.scanReceipt("content://receipt/1")

        // When
        viewModel.scanReceipt("content://receipt/2")

        // Then
        assertThat(readReceipt.imageUris).containsExactly("content://receipt/1")
    }

    @Test
    fun `given no open form when scanning then the picture is not read`()
    {
        // Given
        val readReceipt = FakeReadReceipt { carrefour }
        val viewModel = viewModelReading(readReceipt)

        // When
        viewModel.scanReceipt("content://receipt/1")

        // Then
        assertThat(readReceipt.imageUris).isEmpty()
    }

    @Test
    fun `given a transaction being edited when scanning then the picture is not read`()
    {
        // Given
        val readReceipt = FakeReadReceipt { carrefour }
        val viewModel = viewModelReading(readReceipt)
        viewModel.openForEdit(anExistingExpenseOn(account.id), subcategory = null)

        // When
        viewModel.scanReceipt("content://receipt/1")

        // Then
        assertThat(readReceipt.imageUris).isEmpty()
    }

    @Test
    fun `given a receipt that cannot be read when scanning then the form says so and is left as it was`()
    {
        // Given
        val viewModel = openedViewModelReading(FakeReadReceipt { throw ReceiptNotReadableException("blurry", null) })
        val formBefore = viewModel.uiState.value.form

        // When
        viewModel.scanReceipt("content://receipt/1")

        // Then
        assertThat(viewModel.uiState.value.receiptScan).isEqualTo(ReceiptScanStatus.NOT_READABLE)
        assertThat(viewModel.uiState.value.form).isEqualTo(formBefore)
    }

    @Test
    fun `given a reader that is not available when scanning then the form says so`()
    {
        // Given
        val viewModel = openedViewModelReading(FakeReadReceipt { throw ReceiptReaderUnavailableException(null) })

        // When
        viewModel.scanReceipt("content://receipt/1")

        // Then
        assertThat(viewModel.uiState.value.receiptScan).isEqualTo(ReceiptScanStatus.UNAVAILABLE)
    }

    @Test
    fun `given a failed scan when scanning again then the new picture is read`()
    {
        // Given
        var attempts = 0
        val viewModel = openedViewModelReading(FakeReadReceipt {
            attempts++
            if (attempts == 1) throw ReceiptNotReadableException("blurry", null)
            carrefour
        })
        viewModel.scanReceipt("content://receipt/1")

        // When
        viewModel.scanReceipt("content://receipt/2")

        // Then
        assertThat(viewModel.uiState.value.receiptScan).isEqualTo(ReceiptScanStatus.IDLE)
        assertThat(viewModel.uiState.value.form!!.title).isEqualTo("Carrefour")
    }

    @Test
    fun `given an account in a currency without decimals when scanning then the amount has no decimals`()
    {
        // Given
        val yen = anAccountIn("JPY")
        val viewModel = viewModelReading(FakeReadReceipt { ReceiptDraft("Lawson", null, BigDecimal("1200")) })
        viewModel.open(listOf(yen), preselectedAccountId = yen.id)

        // When
        viewModel.scanReceipt("content://receipt/1")

        // Then
        assertThat(viewModel.uiState.value.form!!.amountText).isEqualTo("1200")
    }

    @Test
    fun `given a receipt that is being read when the user types then the receipt is applied to what was typed`()
    {
        // Given
        val viewModel = openedViewModelReading(FakeReadReceipt { pendingDraft.await() })
        viewModel.scanReceipt("content://receipt/1")
        val typed = viewModel.uiState.value.form!!.copy(description = "Courses de la semaine")
        viewModel.update(typed)

        // When
        pendingDraft.complete(carrefour)

        // Then
        assertThat(viewModel.uiState.value.form!!.description).isEqualTo("Courses de la semaine")
        assertThat(viewModel.uiState.value.form!!.title).isEqualTo("Carrefour")
    }

    @Test
    fun `given a receipt that is being read when the form is closed then the late result does not reopen it`()
    {
        // Given
        val viewModel = openedViewModelReading(FakeReadReceipt { pendingDraft.await() })
        viewModel.scanReceipt("content://receipt/1")
        viewModel.close()

        // When
        pendingDraft.complete(carrefour)

        // Then
        assertThat(viewModel.uiState.value.form).isNull()
        assertThat(viewModel.uiState.value.receiptScan).isEqualTo(ReceiptScanStatus.IDLE)
    }

    @Test
    fun `given a receipt that is being read when another form is opened then the late result is not applied to it`()
    {
        // Given
        val viewModel = openedViewModelReading(FakeReadReceipt { pendingDraft.await() })
        viewModel.scanReceipt("content://receipt/1")
        viewModel.open(listOf(account), preselectedAccountId = account.id)

        // When
        pendingDraft.complete(carrefour)

        // Then
        assertThat(viewModel.uiState.value.form!!.title).isEmpty()
        assertThat(viewModel.uiState.value.receiptScan).isEqualTo(ReceiptScanStatus.IDLE)
    }
}
