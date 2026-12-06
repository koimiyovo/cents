package com.kyovo.cents.ui.home

import com.kyovo.cents.domain.port.input.GetExchangeRatesUseCase
import com.kyovo.cents.domain.port.input.GetTotalBalanceUseCase
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import com.kyovo.cents.ui.common.decorative
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyovo.cents.R
import com.kyovo.cents.domain.exception.AccountAlreadyArchivedException
import com.kyovo.cents.domain.exception.AccountNotArchivedException
import com.kyovo.cents.domain.exception.AccountNotFoundException
import com.kyovo.cents.domain.exception.CannotDeleteAccountWithTransactionsException
import com.kyovo.cents.domain.exception.DuplicateAccountNameException
import com.kyovo.cents.domain.model.AccountId
import com.kyovo.cents.domain.model.BudgetAlertLevel
import com.kyovo.cents.domain.model.Transaction
import com.kyovo.cents.notification.NotificationTarget
import com.kyovo.cents.domain.port.input.ArchiveAccountUseCase
import com.kyovo.cents.domain.port.input.DeleteAccountUseCase
import com.kyovo.cents.domain.port.input.GetAccountBalanceUseCase
import com.kyovo.cents.domain.port.input.GetAccountUseCase
import com.kyovo.cents.domain.port.input.ListAccountsUseCase
import com.kyovo.cents.domain.port.input.ListArchivedAccountsUseCase
import com.kyovo.cents.domain.port.input.ListRecurringTransactionsUseCase
import com.kyovo.cents.domain.port.input.ListSubcategoriesUseCase
import com.kyovo.cents.domain.port.input.ListTransactionsUseCase
import com.kyovo.cents.domain.port.input.ReorderAccountsUseCase
import com.kyovo.cents.domain.port.input.UnarchiveAccountUseCase
import com.kyovo.cents.ui.settings.LocalMainCurrency
import com.kyovo.cents.ui.account.AccountFormSheet
import com.kyovo.cents.ui.account.AccountFormViewModel
import com.kyovo.cents.ui.budget.BudgetFormSheet
import com.kyovo.cents.ui.budget.BudgetCycleScreen
import com.kyovo.cents.ui.budget.BudgetCycleViewModel
import com.kyovo.cents.ui.budget.BudgetLimitsScreen
import com.kyovo.cents.ui.budget.MonthSelector
import com.kyovo.cents.ui.budget.BudgetScreen
import com.kyovo.cents.ui.budget.BudgetsViewModel
import com.kyovo.cents.ui.budget.budgetAlertNotice
import com.kyovo.cents.ui.recurring.DeleteRecurringTransactionDialog
import com.kyovo.cents.ui.recurring.RecurringTransactionFormSheet
import com.kyovo.cents.ui.recurring.RecurringTransactionsViewModel
import com.kyovo.cents.ui.backup.BackupResult
import com.kyovo.cents.ui.backup.backupResultMessage
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import com.kyovo.cents.ui.backup.AutomaticBackupOutcome
import com.kyovo.cents.ui.backup.AutomaticBackupViewModel
import com.kyovo.cents.ui.backup.DataBackupScreen
import com.kyovo.cents.ui.backup.DataBackupViewModel
import com.kyovo.cents.ui.settings.SettingsScreen
import com.kyovo.cents.domain.model.ProjectId
import com.kyovo.cents.domain.port.input.GetProjectProgressUseCase
import com.kyovo.cents.domain.port.input.ListProjectTransactionsUseCase
import com.kyovo.cents.domain.port.input.ListProjectsUseCase
import com.kyovo.cents.ui.budget.BudgetSection
import com.kyovo.cents.ui.project.DeleteProjectDialog
import com.kyovo.cents.ui.project.ProjectAnalysisTab
import com.kyovo.cents.ui.project.ProjectDetailsScreen
import com.kyovo.cents.ui.project.ProjectFormSheet
import com.kyovo.cents.ui.project.ProjectsScreen
import com.kyovo.cents.ui.project.ProjectsViewModel
import com.kyovo.cents.ui.project.projectAlertNotice
import com.kyovo.cents.ui.subcategory.DeleteSubcategoryDialog
import com.kyovo.cents.ui.subcategory.SubcategoriesScreen
import com.kyovo.cents.ui.subcategory.SubcategoriesViewModel
import com.kyovo.cents.ui.subcategory.SubcategoryFormSheet
import com.kyovo.cents.ui.transaction.AddTransactionFab
import com.kyovo.cents.ui.transaction.DeleteTransactionDialog
import com.kyovo.cents.ui.transaction.InitialDepositFormSheet
import com.kyovo.cents.ui.transaction.InitialDepositFormViewModel
import com.kyovo.cents.ui.transaction.NewSubcategoryDialog
import com.kyovo.cents.ui.transaction.TransactionFormSheet
import com.kyovo.cents.ui.transaction.TransactionFormViewModel
import com.kyovo.cents.ui.transaction.TransactionTapTarget
import com.kyovo.cents.ui.transaction.transactionTapTarget
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

private enum class HomeTab
{ Accounts, Transactions, Budget }


/**
 * Hosts the app's two bottom-nav destinations. Owns the safe-drawing insets for both: the tab
 * content only needs to worry about being inside this frame, not the status/gesture bars.
 * A HorizontalPager backs the tabs so they can be reached either by tapping the nav bar or by
 * swiping, the same way the onboarding carousel works.
 */
@Composable
fun HomeScreen(
    listAccounts: ListAccountsUseCase,
    listArchivedAccounts: ListArchivedAccountsUseCase,
    archiveAccount: ArchiveAccountUseCase,
    unarchiveAccount: UnarchiveAccountUseCase,
    deleteAccount: DeleteAccountUseCase,
    reorderAccounts: ReorderAccountsUseCase,
    getAccount: GetAccountUseCase,
    getAccountBalance: GetAccountBalanceUseCase,
    listTransactions: ListTransactionsUseCase,
    listConvertedTransactions: ListTransactionsUseCase,
    getTotalBalance: GetTotalBalanceUseCase,
    getExchangeRates: GetExchangeRatesUseCase,
    listSubcategories: ListSubcategoriesUseCase,
    listRecurringTransactions: ListRecurringTransactionsUseCase,
    listProjects: ListProjectsUseCase,
    getProjectProgress: GetProjectProgressUseCase,
    listProjectTransactions: ListProjectTransactionsUseCase,
    formViewModel: TransactionFormViewModel,
    initialDepositFormViewModel: InitialDepositFormViewModel,
    accountFormViewModel: AccountFormViewModel,
    subcategoriesViewModel: SubcategoriesViewModel,
    budgetsViewModel: BudgetsViewModel,
    budgetCycleViewModel: BudgetCycleViewModel,
    recurringTransactionsViewModel: RecurringTransactionsViewModel,
    projectsViewModel: ProjectsViewModel,
    dataBackupViewModel: DataBackupViewModel,
    automaticBackupViewModel: AutomaticBackupViewModel,
    notificationTarget: NotificationTarget? = null,
    onNotificationTargetHandled: () -> Unit = {},
    modifier: Modifier = Modifier,
)
{
    val palette = if (isSystemInDarkTheme()) DarkAccountsPalette else LightAccountsPalette
    val mainCurrency = LocalMainCurrency.current
    val exchangeRates by remember { getExchangeRates.observe() }.collectAsStateWithLifecycle(initialValue = null)
    val pagerState = rememberPagerState(pageCount = { HomeTab.entries.size })
    val coroutineScope = rememberCoroutineScope()
    val formState by formViewModel.uiState.collectAsStateWithLifecycle()
    val initialDepositFormState by initialDepositFormViewModel.uiState.collectAsStateWithLifecycle()
    val accountFormState by accountFormViewModel.uiState.collectAsStateWithLifecycle()
    val subcategoriesState by subcategoriesViewModel.uiState.collectAsStateWithLifecycle()
    val budgetsState by budgetsViewModel.uiState.collectAsStateWithLifecycle()
    val budgetCycleState by budgetCycleViewModel.uiState.collectAsStateWithLifecycle()
    val recurringTransactionsState by recurringTransactionsViewModel.uiState.collectAsStateWithLifecycle()
    val projectsState by projectsViewModel.uiState.collectAsStateWithLifecycle()
    val dataBackupState by dataBackupViewModel.uiState.collectAsStateWithLifecycle()
    val automaticBackupState by automaticBackupViewModel.uiState.collectAsStateWithLifecycle()
    val accounts by remember { listAccounts.observe() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val archivedAccounts by remember { listArchivedAccounts.observe() }.collectAsStateWithLifecycle(
        initialValue = emptyList()
    )
    val subcategories by remember { listSubcategories.observe() }.collectAsStateWithLifecycle(
        initialValue = emptyList()
    )
    val projects by remember { listProjects.observe() }.collectAsStateWithLifecycle(initialValue = emptyList())
    // The opened project is kept the same way, as its UUID string, to survive rotation.
    var openedProjectUuid by rememberSaveable { mutableStateOf<String?>(null) }
    // The Budget tab's own state, held here so it is still there when the user comes back from a project's page.
    var budgetSection by rememberSaveable { mutableStateOf(BudgetSection.MONTH) }
    var transactionsSection by rememberSaveable { mutableStateOf(TransactionsSection.MOVEMENTS) }
    var analysedProjectUuid by rememberSaveable { mutableStateOf<String?>(null) }
    // Set when the page was opened from the Budget tab: Back then returns there, not to the list of projects.
    var projectOpenedFromTab by rememberSaveable { mutableStateOf(false) }
    val openedProjectId = openedProjectUuid?.let { ProjectId(UUID.fromString(it)) }
    // The opened account is kept as its UUID string: AccountId (a value class over java.util.UUID)
    // isn't Saveable, whereas a String is, so the details screen survives rotation.
    var openedAccountUuid by rememberSaveable { mutableStateOf<String?>(null) }
    var destination by rememberSaveable { mutableStateOf(HomeDestination.Tabs) }
    val closeProjectPage = {
        openedProjectUuid = null
        if (projectOpenedFromTab)
        {
            projectOpenedFromTab = false
            destination = HomeDestination.Tabs
        }
    }
    val openedAccountId = openedAccountUuid?.let { AccountId(UUID.fromString(it)) }

    // A tap on a row goes to the form that fits it: an opening deposit only has its amount to
    // correct, an income or an expense has the full form (a transfer leg never reaches here).
    val openTransaction: (Transaction) -> Unit = { transaction ->
        when (transactionTapTarget(transaction))
        {
            TransactionTapTarget.INITIAL_DEPOSIT_FORM -> initialDepositFormViewModel.openForEdit(
                transaction,
                (accounts + archivedAccounts).find { it.id == transaction.accountId }?.currency ?: mainCurrency,
            )

            TransactionTapTarget.TRANSACTION_FORM     ->
                formViewModel.openForEdit(
                    transaction,
                    subcategories.find { it.id == transaction.subcategoryId },
                    projects.find { it.id == transaction.projectId },
                    accounts + archivedAccounts,
                )

            TransactionTapTarget.NONE                 -> Unit
        }
    }

    // Archiving and unarchiving are idempotent from the user's side: a gesture that fires twice,
    // or on an account that already is in the wanted state, must not crash the app — the wanted
    // state is reached either way, so there is nothing to report.
    val archive: (AccountId) -> Unit = { id ->
        coroutineScope.launch {
            try
            {
                archiveAccount.archive(id)
            } catch (e: AccountAlreadyArchivedException)
            {
                // already archived: nothing to do
            }
        }
    }
    val reorder: (List<AccountId>) -> Unit = { ids ->
        coroutineScope.launch {
            try
            {
                reorderAccounts.reorder(ids)
            } catch (e: AccountNotFoundException)
            {
                // An account vanished since the list was read: nothing to reorder.
            }
        }
    }
    val delete: (AccountId, Boolean) -> Unit = { id, deleteTransactions ->
        // Deleting is a suspend call: launched in the screen's scope, the page it leaves does not wait for it.
        coroutineScope.launch {
            try
            {
                deleteAccount.delete(id, deleteTransactions)
            } catch (e: CannotDeleteAccountWithTransactionsException)
            {
                // Transactions appeared after the dialog was built (it said there were none): refuse
                // rather than erase what the user was never told about. The screens show
                // the account as it is now.
            }
        }
    }
    // The name of the account whose unarchiving was refused, while its dialog is up. Refusals
    // come from one rule only: an active account took the name in the meantime. Shared by the
    // details button and the list swipe, hence held here rather than in either screen.
    var unarchiveBlockedName by rememberSaveable { mutableStateOf<String?>(null) }
    val unarchive: (AccountId) -> Unit = { id ->
        coroutineScope.launch {
            try
            {
                unarchiveAccount.unarchive(id)
            } catch (e: AccountNotArchivedException)
            {
                // already active: nothing to do
            } catch (e: DuplicateAccountNameException)
            {
                unarchiveBlockedName = getAccount.get(id)?.name?.value
            }
        }
    }

    // Both a saved budget and a created recurring transaction lead to a notification, so both end in the same
    // ask; only its wording differs. Whichever raised it is the one to clear.
    val dismissNotificationAsk = {
        budgetsViewModel.dismissNotificationPermissionAsk()
        recurringTransactionsViewModel.dismissNotificationPermissionAsk()
        formViewModel.dismissNotificationPermissionAsk()
    }
    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            dismissNotificationAsk()
        }

    if (budgetsState.askNotificationPermission || recurringTransactionsState.askNotificationPermission ||
        formState.askNotificationPermission
    )
    {
        // The system dialog never re-asks once granted, but this rationale dialog is ours: without
        // this check it would reappear on every save even after the user already said yes.
        val notificationContext = LocalContext.current
        val notificationsAlreadyGranted = ContextCompat.checkSelfPermission(
            notificationContext, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED

        if (notificationsAlreadyGranted)
        {
            LaunchedEffect(Unit) { dismissNotificationAsk() }
        } else
        {
            val forBudgets = budgetsState.askNotificationPermission
            NotificationPermissionDialog(
                title = stringResource(
                    if (forBudgets) R.string.budgets_notification_title else R.string.recurring_notification_title
                ),
                body = stringResource(
                    if (forBudgets) R.string.budgets_notification_body else R.string.recurring_notification_body
                ),
                palette = palette,
                onConfirm = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                    {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else
                    {
                        dismissNotificationAsk()
                    }
                },
                onDismiss = dismissNotificationAsk
            )
        }
    }

    // A budget the expense just saved has newly reached a threshold: said right here, in a snackbar, since
    // the user just did it. rememberUpdatedState: the collector below lives as long as the screen, but must
    // read the subcategories as they are when an alert arrives, not as they were when it started.
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val latestSubcategories by rememberUpdatedState(subcategories)
    LaunchedEffect(formViewModel)
    {
        formViewModel.budgetAlerts.collect { alert ->
            val notice = budgetAlertNotice(alert, latestSubcategories) ?: return@collect
            val bodyRes = when (notice.level)
            {
                BudgetAlertLevel.CLOSE_TO_LIMIT -> R.string.budget_alert_close_body
                BudgetAlertLevel.OVER           -> R.string.budget_alert_over_body
            }
            // Suspends until this one is gone, so several alerts show one after the other.
            snackbarHostState.showSnackbar(resources.getString(bodyRes, notice.emoji, notice.subcategoryName))
        }
    }

    // An income recorded close to where a budget cycle usually starts may be the pay that opens it: one question,
    // with the answer one touch away. Ignoring it leaves the cycles as they are.
    LaunchedEffect(formViewModel)
    {
        formViewModel.cycleStartSuggestions.collect { suggestion ->
            val result = snackbarHostState.showSnackbar(
                message = resources.getString(
                    R.string.budget_cycle_suggestion,
                    MonthSelector(suggestion.month).label,
                    suggestion.date.format(DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)),
                ),
                actionLabel = resources.getString(R.string.budget_cycle_suggestion_action),
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) budgetCycleViewModel.declareStart(suggestion.date)
        }
    }

    // A project that the transaction just saved has brought close to its target, or over it: same snackbar.
    LaunchedEffect(formViewModel)
    {
        formViewModel.projectAlerts.collect { alert ->
            val notice = projectAlertNotice(alert)
            val bodyRes = when (notice.level)
            {
                BudgetAlertLevel.CLOSE_TO_LIMIT -> R.string.project_alert_close_body
                BudgetAlertLevel.OVER           -> R.string.project_alert_over_body
            }
            snackbarHostState.showSnackbar(resources.getString(bodyRes, notice.emoji, notice.projectName))
        }
    }

    // A successful export is always said in a snackbar. A failure is said in one too when the export started
    // from the Transactions tab, away from the backup screen; there the result card keeps it on screen.
    LaunchedEffect(dataBackupViewModel)
    {
        dataBackupViewModel.uiState.map { it.result }
            .filterNotNull()
            .filter {
                it == BackupResult.Exported || it == BackupResult.CsvExported || it == BackupResult.ExportFailed
            }
            .collect {
                if (it != BackupResult.ExportFailed || destination == HomeDestination.Tabs)
                {
                    dataBackupViewModel.dismissResult()
                    snackbarHostState.showSnackbar(resources.getString(backupResultMessage(it)))
                }
            }
    }

    // The outcome of a backup started from the backup screen's folder card, said in a snackbar like an export.
    // A success is then dismissed (the card would only repeat it); a failure also stays as a card, which keeps
    // the way out ("choose another folder") on screen after the snackbar is gone.
    LaunchedEffect(automaticBackupViewModel)
    {
        automaticBackupViewModel.uiState.map { it.outcome }
            .filterNotNull()
            .collect {
                if (it == AutomaticBackupOutcome.BACKED_UP)
                {
                    automaticBackupViewModel.dismissOutcome()
                    snackbarHostState.showSnackbar(resources.getString(R.string.backup_auto_done))
                } else
                {
                    snackbarHostState.showSnackbar(resources.getString(R.string.backup_auto_failed))
                }
            }
    }

    // A tapped notification: leave whatever is open (a settings screen, an account page) and show the tab it
    // is about. Held by the activity until shown, so it also works when the app was not running.
    LaunchedEffect(notificationTarget)
    {
        val target = notificationTarget ?: return@LaunchedEffect
        destination = HomeDestination.Tabs
        openedAccountUuid = null
        openedProjectUuid = null
        projectOpenedFromTab = false
        analysedProjectUuid = null
        when (target)
        {
            NotificationTarget.Budget ->
            {
                budgetSection = BudgetSection.MONTH
                pagerState.scrollToPage(HomeTab.Budget.ordinal)
            }

            NotificationTarget.Transactions -> pagerState.scrollToPage(HomeTab.Transactions.ordinal)
        }
        onNotificationTargetHandled()
    }

    // After an import everything the screens pointed to may be gone (the opened account, the project being
    // analysed): back to the first tab, with nothing opened, and the outcome said in a snackbar since the
    // backup screen is left. The result is dismissed first so it is announced once. Collected from the flow,
    // not keyed on the state: dismissing changes the state, which would cancel an effect keyed on it before
    // the snackbar was shown.
    LaunchedEffect(dataBackupViewModel)
    {
        dataBackupViewModel.uiState.map { it.result }.filterIsInstance<BackupResult.Imported>().collect { imported ->
            dataBackupViewModel.dismissResult()
            destination = HomeDestination.Tabs
            openedAccountUuid = null
            openedProjectUuid = null
            projectOpenedFromTab = false
            analysedProjectUuid = null
            pagerState.scrollToPage(HomeTab.Accounts.ordinal)
            val summary = imported.summary
            if (summary.isEmpty)
            {
                // Said for longer: the user may have picked the wrong file, and everything is gone.
                snackbarHostState.showSnackbar(
                    message = resources.getString(R.string.backup_result_imported_empty),
                    duration = SnackbarDuration.Long,
                )
            } else
            {
                snackbarHostState.showSnackbar(
                    resources.getString(
                        R.string.backup_result_imported_summary,
                        resources.getQuantityString(R.plurals.backup_count_accounts, summary.accounts, summary.accounts),
                        resources.getQuantityString(
                            R.plurals.backup_count_transactions, summary.transactions, summary.transactions
                        ),
                    )
                )
            }
        }
    }

    // An account created from the transaction form (when there was none) is chosen in it at once.
    LaunchedEffect(accounts) { formViewModel.accountsChanged(accounts) }

    // Back closes the details screen instead of leaving the app. In the old View system this was
    // onBackPressed() overridden in the Activity; here it's declarative and only active while
    // there is something to close.
    BackHandler(enabled = openedAccountId != null) { openedAccountUuid = null }
    // One level up at a time: the subcategories go back to the settings, the settings to the tabs.
    BackHandler(enabled = destination.back() != null) {
        destination.back()?.let { destination = it }
    }
    // Registered after the one above, so it wins: a project page goes back to the list of projects first.
    BackHandler(enabled = openedProjectId != null) { closeProjectPage() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // A simple state-driven switch rather than a Navigation library: there is a single
        // drill-down so far. Worth revisiting (Navigation Compose) once there are more destinations.
        if (openedAccountId != null)
        {
            // An archived account can't receive transactions (domain rule): no button rather than
            // a button leading to an error.
            val openedAccount = (accounts + archivedAccounts).find { it.id == openedAccountId }
            val canAddTransaction = canAddTransactionTo(openedAccount)
            Box(modifier = Modifier.weight(1f)) {
                AccountDetailsScreen(
                    accountId = openedAccountId,
                    getAccount = getAccount,
                    getAccountBalance = getAccountBalance,
                    listTransactions = listTransactions,
                    listSubcategories = listSubcategories,
                    projects = projects,
                    onBack = { openedAccountUuid = null },
                    // Back to the list afterwards: that is where the account has just moved
                    // (into "Comptes archivés"), and an archived account gets no "+" button.
                    onArchive = {
                        archive(openedAccountId)
                        openedAccountUuid = null
                    },
                    // Stays on the page: the account is active again, so the "+" button reappears.
                    onUnarchive = { unarchive(openedAccountId) },
                    onEdit = { openedAccount?.let(accountFormViewModel::openForEdit) },
                    // The account is gone: back to the list.
                    onDelete = { deleteTransactions ->
                        delete(openedAccountId, deleteTransactions)
                        openedAccountUuid = null
                    },
                    onTransactionClick = openTransaction,
                    modifier = Modifier.fillMaxSize(),
                )
                if (canAddTransaction)
                {
                    AddTransactionFab(
                        onClick = { formViewModel.open(accounts, openedAccountId) },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp),
                    )
                }
            }
        } else if (destination == HomeDestination.Settings)
        {
            SettingsScreen(
                onBack = { destination = HomeDestination.Tabs },
                onOpenSubcategories = { destination = HomeDestination.Subcategories },
                onOpenBudgets = { destination = HomeDestination.Budgets },
                onOpenProjects = { destination = HomeDestination.Projects },
                onOpenBackup = { destination = HomeDestination.Backup },
                modifier = Modifier.weight(1f),
            )
        } else if (destination == HomeDestination.Backup)
        {
            DataBackupScreen(
                state = dataBackupState,
                suggestedFileName = dataBackupViewModel.exportFileName(),
                onBack = { destination = HomeDestination.Settings },
                onExportTo = dataBackupViewModel::exportTo,
                suggestedCsvFileName = dataBackupViewModel.csvFileName(),
                onExportCsvTo = dataBackupViewModel::exportCsvTo,
                onAskToImport = dataBackupViewModel::askToImport,
                onDismissImportConfirmation = dataBackupViewModel::dismissImportConfirmation,
                onImportFrom = dataBackupViewModel::importFrom,
                onDismissResult = dataBackupViewModel::dismissResult,
                automatic = automaticBackupState,
                onChooseAutomaticFolder = automaticBackupViewModel::chooseFolder,
                onBackUpNow = automaticBackupViewModel::backUpNow,
                onDisableAutomatic = automaticBackupViewModel::disable,
                onDismissAutomaticOutcome = automaticBackupViewModel::dismissOutcome,
                modifier = Modifier.weight(1f),
            )
        } else if (destination == HomeDestination.Projects)
        {
            if (openedProjectId != null)
            {
                Box(modifier = Modifier.weight(1f)) {
                    ProjectDetailsScreen(
                        projectId = openedProjectId,
                        listProjects = listProjects,
                        getProjectProgress = getProjectProgress,
                        listTransactions = listTransactions,
                        listConvertedTransactions = listConvertedTransactions,
                        accounts = accounts + archivedAccounts,
                        subcategories = subcategories,
                        onBack = closeProjectPage,
                        onEdit = projectsViewModel::openForEdit,
                        onTransactionClick = openTransaction,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // The form opens already filed under this project.
                    AddTransactionFab(
                        onClick = {
                            formViewModel.open(
                                accounts,
                                preselectedAccountId = null,
                                project = projects.find { it.id == openedProjectId },
                            )
                        },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp),
                    )
                }
            } else
            {
                ProjectsScreen(
                    listProjects = listProjects,
                    getProjectProgress = getProjectProgress,
                    onBack = { destination = HomeDestination.Settings },
                    onCreate = projectsViewModel::openCreate,
                    onOpen = {
                        projectOpenedFromTab = false
                        openedProjectUuid = it.project.id.value.toString()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        } else if (destination == HomeDestination.BudgetCycle)
        {
            BudgetCycleScreen(
                state = budgetCycleState,
                onBack = { destination = HomeDestination.Budgets },
                onChangeDefaultDay = budgetCycleViewModel::changeDefaultStartDay,
                onDeclare = budgetCycleViewModel::declareStart,
                onClear = budgetCycleViewModel::clearStart,
                modifier = Modifier.weight(1f),
            )
        } else if (destination == HomeDestination.Budgets)
        {
            BudgetLimitsScreen(
                state = budgetsState,
                onBack = { destination = HomeDestination.Settings },
                onPreviousMonth = budgetsViewModel::previousMonth,
                onNextMonth = budgetsViewModel::nextMonth,
                onToday = budgetsViewModel::goToCurrentMonth,
                onEdit = budgetsViewModel::openForm,
                onOpenCycle = { destination = HomeDestination.BudgetCycle },
                modifier = Modifier.weight(1f),
            )
        } else if (destination == HomeDestination.Subcategories)
        {
            SubcategoriesScreen(
                listSubcategories = listSubcategories,
                listTransactions = listTransactions,
                onBack = { destination = HomeDestination.Settings },
                onCreate = subcategoriesViewModel::openCreate,
                onEdit = subcategoriesViewModel::openForEdit,
                modifier = Modifier.weight(1f),
            )
        } else
        {
            Box(modifier = Modifier.weight(1f)) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    when (HomeTab.entries[page])
                    {
                        HomeTab.Accounts -> AccountsScreen(
                            listAccounts,
                            listArchivedAccounts,
                            getAccountBalance,
                            listTransactions,
                            listConvertedTransactions,
                            getTotalBalance,
                            getExchangeRates,
                            onAccountClick = { openedAccountUuid = it.value.toString() },
                            onNewAccountClick = { accountFormViewModel.open(mainCurrency) },
                            onArchiveAccount = archive,
                            onUnarchiveAccount = unarchive,
                            onEditAccount = accountFormViewModel::openForEdit,
                            onReorderAccounts = reorder,
                            onDeleteAccount = delete,
                            onOpenSettings = { destination = HomeDestination.Settings },
                        )

                        HomeTab.Transactions ->
                            TransactionsScreen(
                                listAccounts,
                                listArchivedAccounts,
                                listTransactions,
                                listConvertedTransactions,
                                getExchangeRates,
                                listSubcategories,
                                projects = projects,
                                onTransactionClick = openTransaction,
                                onOpenSettings = { destination = HomeDestination.Settings },
                                suggestedCsvFileName = dataBackupViewModel.csvFileName(),
                                onExportCsvTo = dataBackupViewModel::exportCsvTo,
                                section = transactionsSection,
                                onSelectSection = { transactionsSection = it },
                                listRecurringTransactions = listRecurringTransactions,
                                onCreateRecurring = {
                                    val only = accounts.singleOrNull()
                                    recurringTransactionsViewModel.openCreate(only?.id, currency = only?.currency ?: mainCurrency)
                                },
                                onEditRecurring = { row ->
                                    recurringTransactionsViewModel.openForEdit(
                                        row,
                                        subcategories.find { it.id == row.recurringTransaction.subcategoryId },
                                    )
                                },
                            )

                        HomeTab.Budget ->
                            BudgetScreen(
                                state = budgetsState,
                                accounts = accounts,
                                onPreviousMonth = budgetsViewModel::previousMonth,
                                onNextMonth = budgetsViewModel::nextMonth,
                                onToday = budgetsViewModel::goToCurrentMonth,
                                onSelectTab = budgetsViewModel::selectTab,
                                onSelectAccount = budgetsViewModel::selectAccount,
                                onOpenSettings = { destination = HomeDestination.Settings },
                                onMessage = { message ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(resources.getString(message)) }
                                },
                                section = budgetSection,
                                onSelectSection = { budgetSection = it },
                                projectsTab = {
                                    ProjectAnalysisTab(
                                        palette = palette,
                                        listProjects = listProjects,
                                        getProjectProgress = getProjectProgress,
                                        listTransactions = listTransactions,
                                        listProjectTransactions = listProjectTransactions,
                                        subcategories = subcategories,
                                        chosenProjectUuid = analysedProjectUuid,
                                        onChooseProject = { analysedProjectUuid = it.value.toString() },
                                        onCreateProject = projectsViewModel::openCreate,
                                        // The project's page, then back to this tab rather than to the list of projects.
                                        onOpenProject = { id ->
                                            projectOpenedFromTab = true
                                            openedProjectUuid = id.value.toString()
                                            destination = HomeDestination.Projects
                                        },
                                        onMessage = { message ->
                                            coroutineScope.launch { snackbarHostState.showSnackbar(resources.getString(message)) }
                                        },
                                    )
                                },
                            )
                    }
                }
                AddTransactionFab(
                    onClick = { formViewModel.open(accounts, preselectedAccountId = null) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp),
                )
            }
            BottomNavBar(
                palette = palette,
                selected = HomeTab.entries[pagerState.currentPage],
                onSelect = { tab ->
                    coroutineScope.launch { pagerState.animateScrollToPage(tab.ordinal) }
                },
            )
        }
    }

    // Over whichever screen is shown, above the bottom bar when there is one (about its height).
    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing))
    {
        val bottomBarShown = openedAccountId == null && destination == HomeDestination.Tabs
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (bottomBarShown) 80.dp else 16.dp),
        )
    }

    unarchiveBlockedName?.let { name ->
        UnarchiveBlockedDialog(
            palette = palette,
            accountName = name,
            onDismiss = { unarchiveBlockedName = null })
    }

    // Outside the Column: the sheet floats over whichever screen (tabs or account details) is shown.
    formState.form?.let { form ->
        TransactionFormSheet(
            // Archived ones too: an edited transaction may sit on one (the form decides which are offered).
            accounts = accounts + archivedAccounts,
            subcategories = subcategories,
            projects = projects,
            form = form,
            exchangeRates = exchangeRates,
            showErrors = formState.showErrors,
            failure = formState.failure,
            receiptScan = formState.receiptScan,
            receiptModelPercent = formState.receiptModelPercent,
            onScanReceipt = formViewModel::scanReceipt,
            onDownloadReceiptModel = formViewModel::downloadModel,
            onDeclineReceiptModel = formViewModel::dismissModelOffer,
            onFormChange = formViewModel::update,
            onSubmit = formViewModel::submit,
            onDelete = formViewModel::askToDelete,
            onCreateSubcategory = formViewModel::askToCreateSubcategory,
            onCreateProject = formViewModel::askToCreateProject,
            onCreateAccount = { field ->
                // Remember which accounts exist, to recognise the new one and choose it for that field.
                formViewModel.askToCreateAccount(field, accounts + archivedAccounts)
                // From a project's page, the new account starts in the project's currency (the only ones offered).
                accountFormViewModel.open(form.lockedProjectCurrency ?: mainCurrency)
            },
            onDismiss = formViewModel::close,
        )
    }
    formState.newSubcategory?.let { draft ->
        formState.form?.subcategoryKind?.let { kind ->
            NewSubcategoryDialog(
                palette = palette,
                kind = kind,
                draft = draft,
                onNameChange = formViewModel::updateNewSubcategoryName,
                onEmojiChange = formViewModel::selectNewSubcategoryEmoji,
                onConfirm = formViewModel::confirmNewSubcategory,
                onDismiss = formViewModel::dismissNewSubcategory,
            )
        }
    }
    // The "new project" form of the transaction form, over it; the same sheet as the projects screen.
    formState.newProject?.let { draft ->
        ProjectFormSheet(
            form = draft.form,
            errors = draft.errors,
            onFormChange = formViewModel::updateNewProject,
            onSubmit = formViewModel::confirmNewProject,
            onDismiss = formViewModel::dismissNewProject,
        )
    }
    formState.confirmingDelete?.let { transaction ->
        DeleteTransactionDialog(
            palette = palette,
            transaction = transaction,
            onConfirm = formViewModel::confirmDelete,
            onDismiss = formViewModel::dismissDeleteConfirmation,
        )
    }
    initialDepositFormState.form?.let { form ->
        InitialDepositFormSheet(
            form = form,
            showErrors = initialDepositFormState.showErrors,
            failure = initialDepositFormState.failure,
            onFormChange = initialDepositFormViewModel::update,
            onSubmit = initialDepositFormViewModel::submit,
            onDismiss = initialDepositFormViewModel::close,
        )
    }
    budgetsState.form?.let { form ->
        BudgetFormSheet(
            form = form,
            error = budgetsState.error,
            onLimitChange = budgetsViewModel::updateLimit,
            onThresholdChange = budgetsViewModel::updateThreshold,
            onSubmit = budgetsViewModel::submit,
            onDismiss = budgetsViewModel::closeForm,
        )
    }
    subcategoriesState.form?.let { form ->
        SubcategoryFormSheet(
            form = form,
            errors = subcategoriesState.errors,
            editedTransactionCount = subcategoriesState.editedTransactionCount,
            onFormChange = subcategoriesViewModel::update,
            onSubmit = subcategoriesViewModel::submit,
            onDelete = subcategoriesViewModel::askToDelete,
            onDismiss = subcategoriesViewModel::close,
        )
    }
    subcategoriesState.confirmingDelete?.let { subcategory ->
        DeleteSubcategoryDialog(
            palette = palette,
            subcategory = subcategory,
            onConfirm = subcategoriesViewModel::confirmDelete,
            onDismiss = subcategoriesViewModel::dismissDelete,
        )
    }
    projectsState.form?.let { form ->
        ProjectFormSheet(
            form = form,
            errors = projectsState.errors,
            onFormChange = projectsViewModel::update,
            onSubmit = projectsViewModel::submit,
            onDismiss = projectsViewModel::close,
            onDelete = if (form.isEditing) projectsViewModel::askToDelete else null,
        )
    }
    projectsState.confirmingDelete?.let { project ->
        DeleteProjectDialog(
            palette = palette,
            project = project,
            onConfirm = projectsViewModel::confirmDelete,
            onDismiss = projectsViewModel::dismissDelete,
        )
    }
    recurringTransactionsState.form?.let { form ->
        RecurringTransactionFormSheet(
            accounts = accounts,
            subcategories = subcategories,
            form = form,
            errors = recurringTransactionsState.errors,
            onFormChange = recurringTransactionsViewModel::update,
            onSubmit = recurringTransactionsViewModel::submit,
            onDelete = recurringTransactionsViewModel::askToDelete,
            onDismiss = recurringTransactionsViewModel::close,
        )
    }
    recurringTransactionsState.confirmingDelete?.let { rule ->
        DeleteRecurringTransactionDialog(
            palette = palette,
            rule = rule,
            onConfirm = recurringTransactionsViewModel::confirmDelete,
            onDismiss = recurringTransactionsViewModel::dismissDelete,
        )
    }
    accountFormState.form?.let { form ->
        AccountFormSheet(
            form = form,
            showErrors = accountFormState.showErrors,
            failure = accountFormState.failure,
            onFormChange = accountFormViewModel::update,
            onSubmit = accountFormViewModel::submit,
            onDismiss = accountFormViewModel::close,
        )
    }
}

@Composable
private fun BottomNavBar(
    palette: AccountsPalette,
    selected: HomeTab,
    onSelect: (HomeTab) -> Unit,
)
{
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BottomNavItem(
            emoji = "💳",
            label = stringResource(R.string.nav_accounts),
            selected = selected == HomeTab.Accounts,
            palette = palette,
            onClick = { onSelect(HomeTab.Accounts) },
            modifier = Modifier.weight(1f),
        )
        BottomNavItem(
            emoji = "🧾",
            label = stringResource(R.string.nav_transactions),
            selected = selected == HomeTab.Transactions,
            palette = palette,
            onClick = { onSelect(HomeTab.Transactions) },
            modifier = Modifier.weight(1f),
        )
        BottomNavItem(
            emoji = "🎯",
            label = stringResource(R.string.nav_budget),
            selected = selected == HomeTab.Budget,
            palette = palette,
            onClick = { onSelect(HomeTab.Budget) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun BottomNavItem(
    emoji: String,
    label: String,
    selected: Boolean,
    palette: AccountsPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
)
{
    // Same solid-fill treatment as SubcategoryChip/SelectableOptionRow, so the current tab is
    // unambiguous rather than relying only on a label color change. The clickable area spans the
    // whole item (via the caller's weight(1f)), not just the tight bounds of the emoji + label.
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) palette.iconToneGreen else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = emoji, fontSize = 20.sp, modifier = Modifier.decorative())
        Text(
            text = label,
            color = if (selected) palette.heroOnCardPrimary else palette.textMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
