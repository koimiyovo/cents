package com.kyovo.cents

import com.kyovo.cents.infrastructure.exchange.FrankfurterExchangeRateProvider
import com.kyovo.cents.domain.port.input.RefreshExchangeRatesUseCase
import com.kyovo.cents.domain.port.input.GetTotalBalanceUseCase
import com.kyovo.cents.domain.port.input.GetExchangeRatesUseCase
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import com.kyovo.cents.domain.model.AccountCurrency
import android.content.Context
import com.kyovo.cents.application.usecase.SetDefaultBudgetStartDayService
import com.kyovo.cents.application.usecase.SetBudgetCycleStartService
import com.kyovo.cents.application.usecase.ClearBudgetCycleStartService
import com.kyovo.cents.application.usecase.ArchiveAccountService
import com.kyovo.cents.application.usecase.CheckBudgetAlertsService
import com.kyovo.cents.application.usecase.CreateProjectService
import com.kyovo.cents.application.usecase.CreateRecurringTransactionService
import com.kyovo.cents.application.usecase.CreateSubcategoryService
import com.kyovo.cents.application.usecase.DeleteAccountService
import com.kyovo.cents.application.usecase.DeleteProjectService
import com.kyovo.cents.application.usecase.DeleteRecurringTransactionService
import com.kyovo.cents.application.usecase.DeleteSubcategoryService
import com.kyovo.cents.application.usecase.DeleteTransactionService
import com.kyovo.cents.application.usecase.DownloadReceiptModelService
import com.kyovo.cents.application.usecase.GenerateRecurringTransactionsService
import com.kyovo.cents.application.usecase.GetAccountBalanceService
import com.kyovo.cents.application.usecase.GetAccountService
import com.kyovo.cents.application.usecase.GetBudgetCalendarService
import com.kyovo.cents.application.usecase.GetBudgetProgressService
import com.kyovo.cents.application.usecase.GetProjectProgressService
import com.kyovo.cents.application.usecase.GetIncomeBreakdownService
import com.kyovo.cents.application.usecase.GetSpendingBreakdownService
import com.kyovo.cents.application.usecase.GetSpendingTrendService
import com.kyovo.cents.application.usecase.ListAccountsService
import com.kyovo.cents.application.usecase.ConvertedTransactionRepository
import com.kyovo.cents.application.usecase.GetExchangeRatesService
import com.kyovo.cents.application.usecase.GetTotalBalanceService
import com.kyovo.cents.application.usecase.RefreshExchangeRatesService
import com.kyovo.cents.application.usecase.ListArchivedAccountsService
import com.kyovo.cents.application.usecase.ListProjectTransactionsService
import com.kyovo.cents.application.usecase.ListProjectsService
import com.kyovo.cents.application.usecase.ListRecurringTransactionsService
import com.kyovo.cents.application.usecase.ListSubcategoriesService
import com.kyovo.cents.application.usecase.ListTransactionsService
import com.kyovo.cents.application.usecase.NotifyBudgetAlertsService
import com.kyovo.cents.application.usecase.NotifyDueRecurringTransactionsService
import com.kyovo.cents.application.usecase.OpenAccountService
import com.kyovo.cents.application.usecase.ReadReceiptService
import com.kyovo.cents.application.usecase.RecordTransactionService
import com.kyovo.cents.application.usecase.RecordTransferService
import com.kyovo.cents.application.usecase.ReorderAccountsService
import com.kyovo.cents.application.usecase.SetBudgetService
import com.kyovo.cents.application.usecase.UnarchiveAccountService
import com.kyovo.cents.application.usecase.UpdateAccountService
import com.kyovo.cents.application.usecase.UpdateInitialDepositService
import com.kyovo.cents.application.usecase.UpdateProjectService
import com.kyovo.cents.application.usecase.UpdateRecurringTransactionService
import com.kyovo.cents.application.usecase.UpdateSubcategoryService
import com.kyovo.cents.application.usecase.UpdateTransactionService
import com.kyovo.cents.domain.port.input.SetDefaultBudgetStartDayUseCase
import com.kyovo.cents.domain.port.input.SetBudgetCycleStartUseCase
import com.kyovo.cents.domain.port.input.ClearBudgetCycleStartUseCase
import com.kyovo.cents.domain.port.input.ArchiveAccountUseCase
import com.kyovo.cents.domain.port.input.CheckBudgetAlertsUseCase
import com.kyovo.cents.domain.port.input.CreateProjectUseCase
import com.kyovo.cents.domain.port.input.CreateRecurringTransactionUseCase
import com.kyovo.cents.domain.port.input.CreateSubcategoryUseCase
import com.kyovo.cents.domain.port.input.DeleteAccountUseCase
import com.kyovo.cents.domain.port.input.DeleteProjectUseCase
import com.kyovo.cents.domain.port.input.DeleteRecurringTransactionUseCase
import com.kyovo.cents.domain.port.input.DeleteSubcategoryUseCase
import com.kyovo.cents.domain.port.input.DeleteTransactionUseCase
import com.kyovo.cents.domain.port.input.DownloadReceiptModelUseCase
import com.kyovo.cents.domain.port.input.GenerateRecurringTransactionsUseCase
import com.kyovo.cents.domain.port.input.GetAccountBalanceUseCase
import com.kyovo.cents.domain.port.input.GetAccountUseCase
import com.kyovo.cents.domain.port.input.GetBudgetCalendarUseCase
import com.kyovo.cents.domain.port.input.GetBudgetProgressUseCase
import com.kyovo.cents.domain.port.input.GetProjectProgressUseCase
import com.kyovo.cents.domain.port.input.GetIncomeBreakdownUseCase
import com.kyovo.cents.domain.port.input.GetSpendingBreakdownUseCase
import com.kyovo.cents.domain.port.input.GetSpendingTrendUseCase
import com.kyovo.cents.domain.port.input.ListAccountsUseCase
import com.kyovo.cents.domain.port.input.ListArchivedAccountsUseCase
import com.kyovo.cents.domain.port.input.ListProjectTransactionsUseCase
import com.kyovo.cents.domain.port.input.ListProjectsUseCase
import com.kyovo.cents.domain.port.input.ListRecurringTransactionsUseCase
import com.kyovo.cents.domain.port.input.ListSubcategoriesUseCase
import com.kyovo.cents.domain.port.input.ListTransactionsUseCase
import com.kyovo.cents.domain.port.input.NotifyBudgetAlertUseCase
import com.kyovo.cents.domain.port.input.NotifyDueRecurringTransactionsUseCase
import com.kyovo.cents.domain.port.input.OpenAccountUseCase
import com.kyovo.cents.domain.port.input.ReadReceiptUseCase
import com.kyovo.cents.domain.port.input.RecordTransactionUseCase
import com.kyovo.cents.domain.port.input.RecordTransferUseCase
import com.kyovo.cents.domain.port.input.ReorderAccountsUseCase
import com.kyovo.cents.domain.port.input.SetBudgetUseCase
import com.kyovo.cents.domain.port.input.UnarchiveAccountUseCase
import com.kyovo.cents.domain.port.input.UpdateAccountUseCase
import com.kyovo.cents.domain.port.input.UpdateInitialDepositUseCase
import com.kyovo.cents.domain.port.input.UpdateProjectUseCase
import com.kyovo.cents.domain.port.input.UpdateRecurringTransactionUseCase
import com.kyovo.cents.domain.port.input.UpdateSubcategoryUseCase
import com.kyovo.cents.domain.port.input.UpdateTransactionUseCase
import com.kyovo.cents.infrastructure.id.UuidAccountIdGenerator
import com.kyovo.cents.infrastructure.id.UuidProjectIdGenerator
import com.kyovo.cents.infrastructure.id.UuidRecurringTransactionIdGenerator
import com.kyovo.cents.infrastructure.id.UuidSubcategoryIdGenerator
import com.kyovo.cents.infrastructure.id.UuidTransactionIdGenerator
import com.kyovo.cents.infrastructure.persistence.room.RoomPersistence
import com.kyovo.cents.infrastructure.receipt.FallbackReceiptAnswerSource
import com.kyovo.cents.infrastructure.receipt.GeminiNanoAnswerSource
import com.kyovo.cents.infrastructure.receipt.LiteRtLmAnswerSource
import com.kyovo.cents.infrastructure.receipt.MlKitTextSource
import com.kyovo.cents.infrastructure.receipt.OnDeviceReceiptReader
import com.kyovo.cents.infrastructure.receipt.ReceiptDraftParser
import com.kyovo.cents.infrastructure.receipt.ReceiptDraftVerifier
import com.kyovo.cents.infrastructure.receipt.ReceiptModelDownloader
import com.kyovo.cents.infrastructure.receipt.ReceiptPrompt
import java.io.File
import com.kyovo.cents.application.usecase.ExportDataService
import com.kyovo.cents.application.usecase.ExportTransactionsCsvService
import com.kyovo.cents.application.usecase.ImportDataService
import com.kyovo.cents.domain.port.input.ExportDataUseCase
import com.kyovo.cents.domain.port.input.ExportTransactionsCsvUseCase
import com.kyovo.cents.domain.port.input.ImportDataUseCase
import com.kyovo.cents.infrastructure.backup.JsonBackupSerializer
import com.kyovo.cents.application.usecase.AutomaticBackupService
import com.kyovo.cents.domain.port.input.RunAutomaticBackupUseCase
import com.kyovo.cents.ui.backup.AndroidBackupFiles
import com.kyovo.cents.ui.backup.AndroidBackupFolder
import com.kyovo.cents.ui.backup.BackupFiles
import com.kyovo.cents.ui.backup.DataStoreAutomaticBackupSettings
import com.kyovo.cents.ui.backup.automaticBackupDataStore
import com.kyovo.cents.domain.port.output.MainCurrencyRepository
import com.kyovo.cents.domain.port.output.ReceiptReader
import com.kyovo.cents.domain.port.output.TransactionRepository
import com.kyovo.cents.ui.settings.DataStoreMainCurrency
import com.kyovo.cents.ui.settings.mainCurrencyDataStore
import com.kyovo.cents.notification.SystemBudgetAlertNotifier
import com.kyovo.cents.notification.SystemRecurringTransactionNotifier
import java.time.Clock
import java.time.ZoneId

/**
 * Manual wiring for the app's single-Activity shell: takes the storage (the Room database's
 * repositories and unit of work) and exposes the application services the UI reads from.
 * Held by [CentsApplication] so it survives Activity recreation; real DI can replace it later.
 * [context] is only for [SystemBudgetAlertNotifier] (a notification channel, posting) and the backup files (the content resolver) — kept last and
 * unstored beyond that, everything else here works from the domain's ports alone.
 */
class AppContainer(context: Context, persistence: RoomPersistence)
{
    private companion object
    {
        const val FRANKFURTER_URL = "https://api.frankfurter.dev"
        const val RECEIPT_MODEL_FILE_NAME = "receipt-model.litertlm"
        const val PROVISIONAL_RECEIPT_MODEL_URL = "https://centimes.fr/models/gemma3-1b-it-int4.litertlm"
        const val PROVISIONAL_RECEIPT_MODEL_SHA256 = "0000000000000000000000000000000000000000000000000000000000000000"
    }

    private val accountRepository = persistence.accounts
    private val transactionRepository = persistence.transactions
    private val subcategoryRepository = persistence.subcategories
    private val budgetRepository = persistence.budgets
    private val budgetAlertRepository = persistence.budgetAlerts
    private val recurringTransactionRepository = persistence.recurringTransactions
    private val projectRepository = persistence.projects
    private val transactionIdGenerator = UuidTransactionIdGenerator()
    private val unitOfWork = persistence.unitOfWork

    val mainCurrency: MainCurrencyRepository = DataStoreMainCurrency(context.mainCurrencyDataStore)

    // The main currency as a value, for the view models that need it when a form opens (the euro until it is read).
    val mainCurrencyState: StateFlow<AccountCurrency> = mainCurrency.observe()
        .map { it ?: AccountCurrency.EUR }
        .stateIn(CoroutineScope(SupervisorJob() + Dispatchers.Default), SharingStarted.Eagerly, AccountCurrency.EUR)

    private val exchangeRateRepository = persistence.exchangeRates

    // What the totals (budgets, spending, projects) read: every transaction with its amount in the main currency,
    // converted with the exchange rates kept on the device.
    private val totalsTransactionRepository: TransactionRepository =
        ConvertedTransactionRepository(transactionRepository, accountRepository, mainCurrency, exchangeRateRepository)

    val getExchangeRates: GetExchangeRatesUseCase = GetExchangeRatesService(exchangeRateRepository)
    val getTotalBalance: GetTotalBalanceUseCase =
        GetTotalBalanceService(accountRepository, transactionRepository, mainCurrency, exchangeRateRepository)
    val refreshExchangeRates: RefreshExchangeRatesUseCase =
        RefreshExchangeRatesService(FrankfurterExchangeRateProvider.create(FRANKFURTER_URL), exchangeRateRepository)

    private val receiptModelFile = File(context.noBackupFilesDir, RECEIPT_MODEL_FILE_NAME)
    private val receiptReader: ReceiptReader = OnDeviceReceiptReader(
        MlKitTextSource(context),
        FallbackReceiptAnswerSource(
            GeminiNanoAnswerSource(),
            LiteRtLmAnswerSource(receiptModelFile, context.cacheDir)
        ),
        ReceiptPrompt(),
        ReceiptDraftParser(),
        ReceiptDraftVerifier()
    )
    val readReceipt: ReadReceiptUseCase = ReadReceiptService(receiptReader)
    val downloadReceiptModel: DownloadReceiptModelUseCase = DownloadReceiptModelService(
        ReceiptModelDownloader.create(PROVISIONAL_RECEIPT_MODEL_URL, PROVISIONAL_RECEIPT_MODEL_SHA256, receiptModelFile)
    )

    val listAccounts: ListAccountsUseCase = ListAccountsService(accountRepository)
    val listArchivedAccounts: ListArchivedAccountsUseCase =
        ListArchivedAccountsService(accountRepository)
    val archiveAccount: ArchiveAccountUseCase =
        ArchiveAccountService(accountRepository, Clock.systemUTC())
    val unarchiveAccount: UnarchiveAccountUseCase = UnarchiveAccountService(accountRepository)
    val updateAccount: UpdateAccountUseCase = UpdateAccountService(accountRepository)
    val deleteTransaction: DeleteTransactionUseCase =
        DeleteTransactionService(transactionRepository)
    val updateTransaction: UpdateTransactionUseCase =
        UpdateTransactionService(
            accountRepository,
            transactionRepository,
            subcategoryRepository,
            projectRepository
        )
    val updateInitialDeposit: UpdateInitialDepositUseCase =
        UpdateInitialDepositService(transactionRepository)
    val reorderAccounts: ReorderAccountsUseCase = ReorderAccountsService(accountRepository)
    val deleteAccount: DeleteAccountUseCase =
        DeleteAccountService(accountRepository, transactionRepository, unitOfWork)
    val getAccount: GetAccountUseCase = GetAccountService(accountRepository)
    val getAccountBalance: GetAccountBalanceUseCase =
        GetAccountBalanceService(accountRepository, transactionRepository)
    val listTransactions: ListTransactionsUseCase = ListTransactionsService(transactionRepository)

    // The same transactions with their amounts in the main currency (the ones that cannot be converted are left
    // out): what a total adds up, while the rows keep showing each transaction in its own account's currency.
    val listConvertedTransactions: ListTransactionsUseCase = ListTransactionsService(totalsTransactionRepository)
    val listSubcategories: ListSubcategoriesUseCase =
        ListSubcategoriesService(subcategoryRepository)
    val createSubcategory: CreateSubcategoryUseCase =
        CreateSubcategoryService(subcategoryRepository, UuidSubcategoryIdGenerator())
    val updateSubcategory: UpdateSubcategoryUseCase =
        UpdateSubcategoryService(subcategoryRepository)
    val deleteSubcategory: DeleteSubcategoryUseCase =
        DeleteSubcategoryService(
            subcategoryRepository,
            transactionRepository,
            budgetRepository,
            budgetAlertRepository,
            unitOfWork,
        )
    val setBudget: SetBudgetUseCase = SetBudgetService(budgetRepository, subcategoryRepository)

    // A month runs from midnight to midnight in the zone the transaction form dates things in (the
    // device's), so an expense lands in the same month for both.
    val getBudgetProgress: GetBudgetProgressUseCase =
        GetBudgetProgressService(
            budgetRepository, totalsTransactionRepository, persistence.budgetCalendar, ZoneId.systemDefault()
        )
    val getBudgetCalendar: GetBudgetCalendarUseCase = GetBudgetCalendarService(persistence.budgetCalendar)
    val setDefaultBudgetStartDay: SetDefaultBudgetStartDayUseCase = SetDefaultBudgetStartDayService(persistence.budgetCalendar)
    val setBudgetCycleStart: SetBudgetCycleStartUseCase = SetBudgetCycleStartService(persistence.budgetCalendar)
    val clearBudgetCycleStart: ClearBudgetCycleStartUseCase = ClearBudgetCycleStartService(persistence.budgetCalendar)
    val checkBudgetAlerts: CheckBudgetAlertsUseCase =
        CheckBudgetAlertsService(getBudgetProgress, budgetAlertRepository)
    val notifyBudgetAlerts: NotifyBudgetAlertUseCase =
        NotifyBudgetAlertsService(
            checkBudgetAlerts,
            SystemBudgetAlertNotifier(context, subcategoryRepository)
        )
    val getSpendingBreakdown: GetSpendingBreakdownUseCase =
        GetSpendingBreakdownService(totalsTransactionRepository, persistence.budgetCalendar, ZoneId.systemDefault())
    val getIncomeBreakdown: GetIncomeBreakdownUseCase =
        GetIncomeBreakdownService(totalsTransactionRepository, persistence.budgetCalendar, ZoneId.systemDefault())
    val getSpendingTrend: GetSpendingTrendUseCase =
        GetSpendingTrendService(totalsTransactionRepository, persistence.budgetCalendar, ZoneId.systemDefault())
    val openAccount: OpenAccountUseCase = OpenAccountService(
        accountRepository,
        UuidAccountIdGenerator(),
        transactionRepository,
        transactionIdGenerator,
        unitOfWork,
        Clock.systemUTC(),
    )
    val recordTransaction: RecordTransactionUseCase =
        RecordTransactionService(
            accountRepository,
            transactionRepository,
            transactionIdGenerator,
            projectRepository,
            subcategoryRepository,
        )
    val recordTransfer: RecordTransferUseCase = RecordTransferService(
        accountRepository,
        transactionRepository,
        transactionIdGenerator,
        unitOfWork,
        exchangeRateRepository,
    )

    val listProjects: ListProjectsUseCase = ListProjectsService(projectRepository)
    val createProject: CreateProjectUseCase =
        CreateProjectService(projectRepository, UuidProjectIdGenerator())
    val updateProject: UpdateProjectUseCase = UpdateProjectService(projectRepository)
    val deleteProject: DeleteProjectUseCase =
        DeleteProjectService(projectRepository, transactionRepository, unitOfWork)
    // In each project's own currency: the real transactions, converted per project (not the main-currency ones).
    val getProjectProgress: GetProjectProgressUseCase =
        GetProjectProgressService(projectRepository, transactionRepository, accountRepository, exchangeRateRepository)
    val listProjectTransactions: ListProjectTransactionsUseCase =
        ListProjectTransactionsService(projectRepository, transactionRepository, accountRepository, exchangeRateRepository)

    val listRecurringTransactions: ListRecurringTransactionsUseCase =
        ListRecurringTransactionsService(recurringTransactionRepository)
    val createRecurringTransaction: CreateRecurringTransactionUseCase =
        CreateRecurringTransactionService(
            recurringTransactionRepository,
            accountRepository,
            subcategoryRepository,
            UuidRecurringTransactionIdGenerator()
        )
    val updateRecurringTransaction: UpdateRecurringTransactionUseCase =
        UpdateRecurringTransactionService(recurringTransactionRepository, subcategoryRepository)
    val deleteRecurringTransaction: DeleteRecurringTransactionUseCase =
        DeleteRecurringTransactionService(recurringTransactionRepository)

    // Uses the device's own time zone, like the budgets: a rule's due date is a calendar day where the
    // user lives, not in UTC.
    val generateRecurringTransactions: GenerateRecurringTransactionsUseCase =
        GenerateRecurringTransactionsService(
            recurringTransactionRepository,
            transactionRepository,
            accountRepository,
            subcategoryRepository,
            transactionIdGenerator,
            unitOfWork,
            persistence.budgetCalendar,
            Clock.system(ZoneId.systemDefault()),
            notifyBudgetAlerts,
        )
    val notifyDueRecurringTransactions: NotifyDueRecurringTransactionsUseCase =
        NotifyDueRecurringTransactionsService(
            recurringTransactionRepository,
            accountRepository,
            SystemRecurringTransactionNotifier(context)
        )

    private val backupSerializer = JsonBackupSerializer()
    val exportData: ExportDataUseCase = ExportDataService(
        accountRepository,
        subcategoryRepository,
        transactionRepository,
        budgetRepository,
        persistence.budgetCalendar,
        recurringTransactionRepository,
        projectRepository,
        unitOfWork,
        backupSerializer,
    )
    val exportTransactionsCsv: ExportTransactionsCsvUseCase = ExportTransactionsCsvService(
        accountRepository,
        subcategoryRepository,
        transactionRepository,
        projectRepository,
        unitOfWork,
        ZoneId.systemDefault(),
    )
    val importData: ImportDataUseCase = ImportDataService(backupSerializer, persistence.backupRestorer, mainCurrency)
    val backupFiles: BackupFiles = AndroidBackupFiles(context.contentResolver)

    // The automatic backup: the chosen folder lives in DataStore (the screen will read and change it
    // through this same object), the copies are written with the content resolver.
    val automaticBackupSettings =DataStoreAutomaticBackupSettings(context.automaticBackupDataStore)
    val runAutomaticBackup: RunAutomaticBackupUseCase = AutomaticBackupService(
        exportData,
        automaticBackupSettings,
        AndroidBackupFolder(context.contentResolver),
        Clock.system(ZoneId.systemDefault()),
    )
}
