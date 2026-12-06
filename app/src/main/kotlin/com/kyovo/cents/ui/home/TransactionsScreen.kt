package com.kyovo.cents.ui.home

import com.kyovo.cents.domain.model.TransactionId
import androidx.compose.ui.res.pluralStringResource
import com.kyovo.cents.ui.common.convertedTotals
import com.kyovo.cents.ui.common.unconvertedAccountCount
import com.kyovo.cents.ui.common.foreignAccountCount
import com.kyovo.cents.ui.common.ratesNote
import com.kyovo.cents.ui.common.RatesNoteText
import com.kyovo.cents.domain.port.input.GetExchangeRatesUseCase
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.kyovo.cents.ui.common.decorative
import com.kyovo.cents.ui.common.rememberSyncedTextFieldState
import com.kyovo.cents.ui.common.foldState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kyovo.cents.R
import com.kyovo.cents.domain.model.Account
import com.kyovo.cents.domain.model.AccountId
import com.kyovo.cents.domain.model.Project
import com.kyovo.cents.domain.model.ProjectId
import com.kyovo.cents.domain.model.Subcategory
import com.kyovo.cents.domain.model.SubcategoryId
import com.kyovo.cents.domain.model.Transaction
import com.kyovo.cents.domain.model.TransactionCategory
import com.kyovo.cents.domain.port.input.ListAccountsUseCase
import com.kyovo.cents.domain.port.input.ListArchivedAccountsUseCase
import com.kyovo.cents.domain.port.input.ListRecurringTransactionsUseCase
import com.kyovo.cents.domain.port.input.ListSubcategoriesUseCase
import com.kyovo.cents.ui.common.SectionSwitch
import com.kyovo.cents.ui.recurring.RecurringTransactionRow
import com.kyovo.cents.ui.recurring.RecurringTransactionsContent
import com.kyovo.cents.domain.port.input.ListTransactionsUseCase
import com.kyovo.cents.ui.common.DropdownPill
import com.kyovo.cents.ui.common.IconTone
import com.kyovo.cents.ui.common.SelectDropdown
import com.kyovo.cents.ui.common.SelectOption
import com.kyovo.cents.ui.common.SelectOptionRows
import com.kyovo.cents.ui.common.SelectableOptionRow
import com.kyovo.cents.domain.model.AccountCurrency
import com.kyovo.cents.ui.common.formatSignedMoney
import com.kyovo.cents.ui.settings.LocalMainCurrency
import com.kyovo.cents.ui.transaction.reactsToTap
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The two halves of the Transactions tab: the movements, and the rules generating some of them. */
enum class TransactionsSection
{
    MOVEMENTS,
    RECURRING,
}

@Composable
fun TransactionsScreen(
    listAccounts: ListAccountsUseCase,
    listArchivedAccounts: ListArchivedAccountsUseCase,
    listTransactions: ListTransactionsUseCase,
    listConvertedTransactions: ListTransactionsUseCase,
    getExchangeRates: GetExchangeRatesUseCase,
    listSubcategories: ListSubcategoriesUseCase,
    projects: List<Project>,
    onTransactionClick: (Transaction) -> Unit,
    onOpenSettings: () -> Unit,
    suggestedCsvFileName: String,
    onExportCsvTo: (String) -> Unit,
    // Which half is shown is held by the caller, so it survives going to another screen and coming back.
    section: TransactionsSection,
    onSelectSection: (TransactionsSection) -> Unit,
    listRecurringTransactions: ListRecurringTransactionsUseCase,
    onCreateRecurring: () -> Unit,
    onEditRecurring: (RecurringTransactionRow) -> Unit,
    modifier: Modifier = Modifier,
)
{
    val palette = if (isSystemInDarkTheme()) DarkAccountsPalette else LightAccountsPalette

    // A picker closed without choosing gives back null: nothing to do then.
    val csvPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let { onExportCsvTo(it.toString()) } }

    val accounts by remember { listAccounts.observe() }.collectAsStateWithLifecycle(initialValue = emptyList())
    // The account filter offers the active accounts only, but the list still shows the history of
    // archived ones: their names must resolve too, or those rows would lose their account.
    val archivedAccounts by remember { listArchivedAccounts.observe() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val accountsById =
        remember(accounts, archivedAccounts) { (accounts + archivedAccounts).associateBy { it.id } }
    val allTransactions by remember { listTransactions.observe() }.collectAsStateWithLifecycle(initialValue = emptyList())
    // Already ordered by name by the use case.
    val subcategories by remember { listSubcategories.observe() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val subcategoriesById = remember(subcategories) { subcategories.associateBy { it.id } }
    val projectsById = remember(projects) { projects.associateBy { it.id } }

    // Filter selection isn't saved across configuration changes: AccountId/SubcategoryId
    // aren't trivially Saveable, and losing a filter on rotation is a minor, acceptable trade-off.
    var selectedPeriod by remember { mutableStateOf(TransactionsPeriod.LAST_30_DAYS) }
    var customFrom by remember { mutableStateOf<LocalDate?>(null) }
    var customTo by remember { mutableStateOf<LocalDate?>(null) }
    var selectedAccountId by remember { mutableStateOf<AccountId?>(null) }
    var chosenSubcategory by remember { mutableStateOf<SubcategoryId?>(null) }
    // One deleted from the management screen meanwhile no longer filters: back to "all".
    val selectedSubcategory = validSubcategoryFilter(chosenSubcategory, subcategories)
    // Which of the three filter lists is unfolded below the filter bar, if any.
    var openFilter by remember { mutableStateOf<FilterMenu?>(null) }
    var showCustomRangePicker by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    // The whole point of the use case's from/to range is to scope the screen to a period instead
    // of always loading every transaction ever recorded; 30 days is the default window.
    val (periodFrom, periodTo) = remember(selectedPeriod, customFrom, customTo) {
        periodRange(selectedPeriod, customFrom, customTo, Instant.now())
    }
    val transactionsInPeriod = remember(allTransactions, periodFrom, periodTo) {
        transactionsWithinRange(allTransactions, periodFrom, periodTo)
    }
    // The totals are in the main currency: each transaction counts at its converted amount (the rows keep showing
    // their own account's currency). One whose currency has no rate is left out, and the screen says so.
    val mainCurrency = LocalMainCurrency.current
    val convertedTransactions by remember { listConvertedTransactions.observe() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val rates by remember { getExchangeRates.observe() }.collectAsStateWithLifecycle(initialValue = null)
    val convertedById = remember(convertedTransactions) { convertedTransactions.associateBy { it.id } }
    val totals = remember(transactionsInPeriod, convertedTransactions) {
        convertedTotals(transactionsInPeriod, convertedTransactions)
    }
    val totalIncomeCents = totals.incomeCents
    val totalExpenseCents = totals.expenseCents
    val netCents = totals.netCents
    val everyAccount = remember(accounts, archivedAccounts) { accounts + archivedAccounts }
    val ratesNote = ratesNote(
        foreignAccounts = foreignAccountCount(everyAccount, mainCurrency),
        unconvertedAccounts = unconvertedAccountCount(everyAccount, mainCurrency, rates),
        rates = rates,
        today = LocalDate.now(),
    )
    val subcategoriesInPeriod = remember(transactionsInPeriod, subcategories) {
        availableSubcategories(transactionsInPeriod, subcategories)
    }
    val filteredTransactions by remember(selectedAccountId, selectedSubcategory, searchQuery, periodFrom, periodTo) {
        listTransactions.observe(
            accountId = selectedAccountId,
            subcategoryId = selectedSubcategory,
            titleFilter = searchQuery,
            from = periodFrom,
            to = periodTo,
        )
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val groupedByDay = remember(filteredTransactions) { groupByDay(filteredTransactions) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = FAB_CLEARANCE),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HomeTopBar(
            palette,
            stringResource(R.string.transactions_title),
            onOpenSettings,
            onExportClick = { csvPicker.launch(suggestedCsvFileName) },
        )
        SectionSwitch(palette, TransactionsSection.entries, section, onSelect = onSelectSection, labelOf = {
            when (it)
            {
                TransactionsSection.MOVEMENTS -> R.string.transactions_section_movements
                TransactionsSection.RECURRING -> R.string.transactions_section_recurring
            }
        })
        if (section == TransactionsSection.RECURRING)
        {
            RecurringTransactionsContent(
                palette = palette,
                listRecurringTransactions = listRecurringTransactions,
                accounts = everyAccount,
                subcategories = subcategories,
                onCreate = onCreateRecurring,
                onEdit = onEditRecurring,
            )
        } else
        {
            Text(
                text = stringResource(R.string.transactions_subtitle),
                color = palette.textMuted,
                fontSize = 13.sp,
            )
            TransactionFilters(
                palette = palette,
                periodLabel = periodLabel(selectedPeriod, customFrom, customTo),
                selectedPeriod = selectedPeriod,
                accounts = accounts,
                selectedAccountId = selectedAccountId,
                allSubcategories = subcategories,
                subcategoryChoices = subcategoriesInPeriod,
                selectedSubcategory = selectedSubcategory,
                openMenu = openFilter,
                onToggleMenu = { openFilter = toggledMenu(openFilter, it) },
                onSelectPeriod = { openFilter = null; selectedPeriod = it },
                onSelectCustomPeriod = { openFilter = null; showCustomRangePicker = true },
                onSelectAccount = { openFilter = null; selectedAccountId = it },
                onSelectSubcategory = { openFilter = null; chosenSubcategory = it },
            )

            StatsRow(
                palette,
                expenseCents = totalExpenseCents,
                incomeCents = totalIncomeCents,
                netCents = netCents,
                currency = mainCurrency,
            )
            RatesNoteText(ratesNote, normal = palette.textMuted, warning = palette.error)
            if (totals.unconverted > 0)
            {
                Text(
                    text = pluralStringResource(R.plurals.transactions_unconverted, totals.unconverted, totals.unconverted),
                    color = palette.error,
                    fontSize = 12.sp,
                )
            }
            SearchField(palette, searchQuery) { searchQuery = it }
            Text(
                text = movementsCountLabel(filteredTransactions.size),
                color = palette.textMuted,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            if (groupedByDay.isEmpty())
            {
                Text(
                    text = stringResource(R.string.transactions_empty),
                    color = palette.textMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else
            {
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    groupedByDay.forEach { (date, dayTransactions) ->
                        DayGroup(
                            palette, date, dayTransactions, accountsById, subcategoriesById, onTransactionClick, projectsById,
                            convertedById = convertedById,
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.transactions_privacy_footer),
                color = palette.textMuted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
        }
    }

    if (showCustomRangePicker)
    {
        CustomDateRangePickerDialog(
            palette = palette,
            initialFrom = customFrom,
            initialTo = customTo,
            onDismiss = { showCustomRangePicker = false },
            onConfirm = { from, to ->
                customFrom = from
                customTo = to
                selectedPeriod = TransactionsPeriod.CUSTOM
                showCustomRangePicker = false
            },
        )
    }
}

internal enum class TransactionsPeriod(val labelRes: Int, val days: Long?)
{
    LAST_7_DAYS(R.string.transactions_period_7_days, 7),
    LAST_30_DAYS(R.string.transactions_period_30_days, 30),
    ALL_TIME(R.string.transactions_period_all_time, null),
    CUSTOM(R.string.transactions_period_custom, null),
}

/**
 * The from/to bounds for a period: preset periods count back from [now] and stop at the end of the current
 * month, so the list shows what is still coming this month (a recurring transaction generates its next
 * occurrence a little ahead, see GenerateRecurringTransactionsService) but not later months. CUSTOM uses the
 * picked dates (start of day to end of day, in the local zone; any date can be picked, future included), and
 * ALL_TIME has no bounds at all.
 */
internal fun periodRange(
    period: TransactionsPeriod,
    customFrom: LocalDate?,
    customTo: LocalDate?,
    now: Instant,
): Pair<Instant?, Instant?>
{
    val zone = ZoneId.systemDefault()
    if (period == TransactionsPeriod.CUSTOM)
    {
        val from = customFrom?.atStartOfDay(zone)?.toInstant()
        val to = customTo?.plusDays(1)?.atStartOfDay(zone)?.toInstant()?.minusNanos(1)
        return from to to
    }
    val from = period.days?.let { now.minus(it, ChronoUnit.DAYS) } ?: return null to null
    val endOfMonth = YearMonth.from(now.atZone(zone)).plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().minusNanos(1)
    return from to endOfMonth
}

/** Same boundary semantics as [com.kyovo.cents.application.usecase.ListTransactionsService]: inclusive on both ends. */
internal fun transactionsWithinRange(
    transactions: List<Transaction>,
    from: Instant?,
    to: Instant?
): List<Transaction> =
    transactions.filter {
        (from == null || !it.date.isBefore(from)) && (to == null || !it.date.isAfter(
            to
        ))
    }

@Composable
internal fun periodLabel(
    period: TransactionsPeriod,
    customFrom: LocalDate?,
    customTo: LocalDate?
): String
{
    if (period == TransactionsPeriod.CUSTOM && customFrom != null && customTo != null)
    {
        val formatter = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)
        return "${customFrom.format(formatter)} – ${customTo.format(formatter)}"
    }
    return stringResource(period.labelRes)
}

/**
 * A single range picker rather than two chained native date dialogs: besides being the more
 * standard "pick a period" gesture, [androidx.compose.material3.DateRangePickerState] enforces
 * end >= start on its own (tapping a date before the current start just moves the start there).
 * MaterialTheme is scoped to this dialog only — the app has no global MaterialTheme wrapper
 * elsewhere, so this doesn't affect anything outside it — with colors pulled from [palette]
 * instead of M3's default (yellow-accented) baseline theme.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CustomDateRangePickerDialog(
    palette: AccountsPalette,
    initialFrom: LocalDate?,
    initialTo: LocalDate?,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, LocalDate) -> Unit,
)
{
    val today = LocalDate.now()
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = (initialFrom ?: today.minusDays(30)).toEpochMillisUtc(),
        initialSelectedEndDateMillis = (initialTo ?: today).toEpochMillisUtc(),
    )
    val colorScheme = datePickerColorScheme(palette)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        MaterialTheme(colorScheme = colorScheme) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(28.dp),
                color = palette.background,
            ) {
                Column {
                    DateRangePicker(
                        state = state,
                        modifier = Modifier.weight(1f, fill = false),
                        title = {
                            Text(
                                text = "Sélectionnez une période",
                                modifier = Modifier.padding(
                                    start = 24.dp,
                                    end = 12.dp,
                                    top = 16.dp
                                ),
                            )
                        },
                        // The default headline uses headlineLarge — sized for a full-screen
                        // dialog — and doesn't respect a typography override at this token, so
                        // it's replaced outright with a smaller one, matched to our compact
                        // Surface (and in French, consistent with the rest of the app).
                        headline = {
                            val formatter = remember {
                                DateTimeFormatter.ofPattern(
                                    "d MMM yyyy",
                                    Locale.FRENCH
                                )
                            }
                            val startText = state.selectedStartDateMillis
                                ?.let { it.toLocalDateUtc().format(formatter) } ?: "Début"
                            val endText = state.selectedEndDateMillis
                                ?.let { it.toLocalDateUtc().format(formatter) } ?: "Fin"
                            Text(
                                text = "$startText – $endText",
                                fontSize = 16.sp,
                                modifier = Modifier.padding(
                                    start = 24.dp,
                                    end = 12.dp,
                                    bottom = 12.dp
                                ),
                            )
                        },
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onDismiss) { Text("Annuler") }
                        TextButton(
                            onClick = {
                                val start = state.selectedStartDateMillis
                                val end = state.selectedEndDateMillis
                                if (start != null && end != null)
                                {
                                    // The calendar UI can't produce end < start on its own, but the
                                    // picker's text-input mode (pencil icon) types both fields
                                    // freely, so this is enforced explicitly rather than trusted.
                                    val from = minOf(start, end).toLocalDateUtc()
                                    val to = maxOf(start, end).toLocalDateUtc()
                                    onConfirm(from, to)
                                }
                            },
                            enabled = state.selectedStartDateMillis != null && state.selectedEndDateMillis != null,
                        ) { Text("OK") }
                    }
                }
            }
        }
    }
}

/**
 * Material 3 color scheme for the date pickers, built from [palette]. The "day in range" fill uses
 * secondaryContainer, not primaryContainer (M3's DatePickerColors default), so both need overriding
 * — otherwise the range highlight stays M3's baseline purple while only the start/end anchor
 * circles pick up the palette color.
 */
internal fun datePickerColorScheme(palette: AccountsPalette): ColorScheme
{
    return lightColorScheme(
        primary = palette.iconToneGreen,
        onPrimary = palette.heroOnCardPrimary,
        primaryContainer = palette.iconToneGreen,
        onPrimaryContainer = palette.heroOnCardPrimary,
        secondary = palette.iconToneGreen,
        onSecondary = palette.heroOnCardPrimary,
        secondaryContainer = palette.iconToneGreen,
        onSecondaryContainer = palette.heroOnCardPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        onSurfaceVariant = palette.textSecondary,
        surfaceContainerHigh = palette.surface,
        outline = palette.divider,
        background = palette.background,
        onBackground = palette.textPrimary,
    )
}

internal fun LocalDate.toEpochMillisUtc(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun Long.toLocalDateUtc(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

@Composable
internal fun StatsRow(
    palette: AccountsPalette,
    expenseCents: Long,
    incomeCents: Long,
    netCents: Long,
    currency: AccountCurrency,
)
{
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatPill(
            modifier = Modifier.weight(1f),
            label = stringResource(R.string.transactions_expense_label),
            amount = formatSignedMoney(-expenseCents, currency),
            accent = palette.heroExpenseAccent,
            palette = palette,
        )
        StatPill(
            modifier = Modifier.weight(1f),
            label = stringResource(R.string.transactions_income_label),
            amount = formatSignedMoney(incomeCents, currency),
            accent = palette.heroIncomeAccent,
            palette = palette,
        )
        StatPill(
            modifier = Modifier.weight(1f),
            label = stringResource(R.string.transactions_net_label),
            amount = formatSignedMoney(netCents, currency),
            accent = palette.statusActiveColor,
            palette = palette,
        )
    }
}

@Composable
private fun StatPill(
    modifier: Modifier,
    label: String,
    amount: String,
    accent: Color,
    palette: AccountsPalette
)
{
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface)
            .padding(12.dp),
    ) {
        Text(text = label, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(4.dp))
        Text(
            text = amount,
            color = palette.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
internal fun SearchField(palette: AccountsPalette, query: String, onQueryChange: (String) -> Unit)
{
    val searchLabel = stringResource(R.string.transactions_search_placeholder)
    val textState = rememberSyncedTextFieldState(query, onQueryChange)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(palette.surface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = "🔍", fontSize = 16.sp, modifier = Modifier.decorative())
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty())
            {
                Text(
                    text = stringResource(R.string.transactions_search_placeholder),
                    color = palette.textMuted,
                    fontSize = 14.sp,
                )
            }
            BasicTextField(
                state = textState,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = TextStyle(color = palette.textPrimary, fontSize = 14.sp),
                cursorBrush = SolidColor(palette.textPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = searchLabel },
            )
        }
    }
}

@Composable
internal fun PeriodFilterRow(
    palette: AccountsPalette,
    selected: TransactionsPeriod,
    label: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onSelectPreset: (TransactionsPeriod) -> Unit,
    onSelectCustom: () -> Unit,
)
{
    Column {
        DropdownPill(
            label = "📅 $label",
            palette = palette,
            modifier = Modifier
                .clickable(role = Role.DropdownList, onClick = onToggleExpanded)
                .foldState(expanded),
        )
        if (expanded)
        {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.surface),
            ) {
                PeriodOptions(palette, selected, onSelectPreset, onSelectCustom)
            }
        }
    }
}

/** The rows of the period list: the presets, then "Personnalisée". */
@Composable
private fun PeriodOptions(
    palette: AccountsPalette,
    selected: TransactionsPeriod,
    onSelectPreset: (TransactionsPeriod) -> Unit,
    onSelectCustom: () -> Unit,
)
{
    listOf(
        TransactionsPeriod.LAST_7_DAYS,
        TransactionsPeriod.LAST_30_DAYS,
        TransactionsPeriod.ALL_TIME
    )
        .forEach { period ->
            SelectableOptionRow(
                label = stringResource(period.labelRes),
                selected = period == selected,
                palette = palette,
                onClick = { onSelectPreset(period) },
            )
        }
    SelectableOptionRow(
        label = stringResource(R.string.transactions_period_custom),
        selected = selected == TransactionsPeriod.CUSTOM,
        palette = palette,
        onClick = onSelectCustom,
    )
}

/** Which of the three filter lists of the Transactions screen is unfolded below the filter bar. */
internal enum class FilterMenu
{
    PERIOD,
    ACCOUNT,
    SUBCATEGORY,
}

/** Tapping a filter opens its list, tapping it again folds it, tapping another one switches to that one. */
internal fun toggledMenu(open: FilterMenu?, tapped: FilterMenu): FilterMenu? =
    if (open == tapped) null else tapped

/**
 * The three filters (period, account, subcategory) on one bar: side by side when the screen is wide enough
 * (landscape, a tablet), wrapping onto the next line when it is not (portrait).
 * The list of the filter being opened unfolds below the whole bar, at the full width of the screen, rather
 * than squeezed under its own pill; only one is open at a time ([openMenu]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransactionFilters(
    palette: AccountsPalette,
    periodLabel: String,
    selectedPeriod: TransactionsPeriod,
    accounts: List<Account>,
    selectedAccountId: AccountId?,
    allSubcategories: List<Subcategory>,
    subcategoryChoices: List<Subcategory>,
    selectedSubcategory: SubcategoryId?,
    openMenu: FilterMenu?,
    onToggleMenu: (FilterMenu) -> Unit,
    onSelectPeriod: (TransactionsPeriod) -> Unit,
    onSelectCustomPeriod: () -> Unit,
    onSelectAccount: (AccountId?) -> Unit,
    onSelectSubcategory: (SubcategoryId?) -> Unit,
)
{
    val allAccountsLabel = stringResource(R.string.transactions_all_accounts)
    val allSubcategoriesLabel = stringResource(R.string.transactions_all_subcategories)
    val accountLabel = accounts.firstOrNull { it.id == selectedAccountId }?.name?.value ?: allAccountsLabel
    val subcategoryLabel = allSubcategories.firstOrNull { it.id == selectedSubcategory }?.name?.value
        ?: allSubcategoriesLabel

    Column {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DropdownPill(
                label = "📅 $periodLabel",
                palette = palette,
                modifier = Modifier
                    .clickable(role = Role.DropdownList) { onToggleMenu(FilterMenu.PERIOD) }
                    .foldState(openMenu == FilterMenu.PERIOD),
            )
            DropdownPill(
                label = "💳 $accountLabel",
                palette = palette,
                modifier = Modifier
                    .clickable(role = Role.DropdownList) { onToggleMenu(FilterMenu.ACCOUNT) }
                    .foldState(openMenu == FilterMenu.ACCOUNT),
            )
            DropdownPill(
                label = "🏷️ $subcategoryLabel",
                palette = palette,
                modifier = Modifier
                    .clickable(role = Role.DropdownList) { onToggleMenu(FilterMenu.SUBCATEGORY) }
                    .foldState(openMenu == FilterMenu.SUBCATEGORY),
            )
        }
        if (openMenu != null)
        {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.surface),
            ) {
                when (openMenu)
                {
                    FilterMenu.PERIOD      -> PeriodOptions(palette, selectedPeriod, onSelectPeriod, onSelectCustomPeriod)
                    FilterMenu.ACCOUNT     -> SelectOptionRows(
                        palette,
                        listOf(SelectOption<AccountId?>(null, allAccountsLabel)) +
                            accounts.map { SelectOption<AccountId?>(it.id, it.name.value) },
                        selectedAccountId,
                        onSelectAccount,
                    )

                    FilterMenu.SUBCATEGORY -> SelectOptionRows(
                        palette,
                        listOf(SelectOption<SubcategoryId?>(null, allSubcategoriesLabel)) +
                            subcategoryChoices.map { SelectOption<SubcategoryId?>(it.id, it.name.value) },
                        selectedSubcategory,
                        onSelectSubcategory,
                    )
                }
            }
        }
    }
}

/** Subcategory filter: a dropdown rather than chips, since the list grows with the categories in use. */
@Composable
internal fun SubcategoryFilter(
    palette: AccountsPalette,
    subcategories: List<Subcategory>,
    selected: SubcategoryId?,
    onSelect: (SubcategoryId?) -> Unit,
)
{
    val allLabel = stringResource(R.string.transactions_all_subcategories)
    val options = listOf(SelectOption<SubcategoryId?>(null, allLabel)) +
            subcategories.map { SelectOption<SubcategoryId?>(it.id, it.name.value) }
    SelectDropdown(
        palette = palette,
        options = options,
        selected = selected,
        onSelect = onSelect,
        labelPrefix = "🏷️ ",
    )
}

@Composable
internal fun SubcategoryChip(
    label: String,
    selected: Boolean,
    palette: AccountsPalette,
    onClick: () -> Unit
)
{
    // Not palette.primaryButtonBackground: in light mode that's an outlined white button, which
    // is indistinguishable from an unselected chip's own (also white) surface background.
    Box(
        modifier = Modifier
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            // Grows the touch target to 48 dp without growing the chip itself.
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .background(if (selected) palette.iconToneGreen else palette.surface)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = if (selected) palette.heroOnCardPrimary else palette.textSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
internal fun DayGroup(
    palette: AccountsPalette,
    date: LocalDate,
    transactions: List<Transaction>,
    accountsById: Map<AccountId, Account>,
    subcategoriesById: Map<SubcategoryId, Subcategory>,
    onTransactionClick: ((Transaction) -> Unit)? = null,
    // Left empty on a project's own page, where every row is in that project and repeating it would be noise.
    projectsById: Map<ProjectId, Project> = emptyMap(),
    // The currency of a row whose account is not looked up (the account's own page: every row is in it).
    fallbackCurrency: AccountCurrency? = null,
    // The transactions with their amounts in the main currency, by id: what a day that mixes currencies adds up.
    convertedById: Map<TransactionId, Transaction> = emptyMap(),
)
{
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = dayLabel(date),
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() },
            )
            // The day's net: in its currency when the day has only one, in the main currency (and approximate) when
            // the day mixes several, nothing when one of its transactions cannot be converted.
            val net = dayNet(
                transactions,
                currencyOf = { accountsById[it.accountId]?.currency ?: fallbackCurrency },
                converted = convertedById
            )
            dayNetLabel(net, LocalMainCurrency.current)?.let { label ->
                Text(text = label, color = palette.textMuted, fontSize = 13.sp)
            }
        }
        TransactionListCard(palette, transactions, accountsById, subcategoriesById, projectsById, onTransactionClick, fallbackCurrency)
    }
}

/**
 * A rounded card of [transactions], one [TransactionRow] each with a hairline divider between them — a
 * day's group (its own header already says which day).
 */
@Composable
private fun TransactionListCard(
    palette: AccountsPalette,
    transactions: List<Transaction>,
    accountsById: Map<AccountId, Account>,
    subcategoriesById: Map<SubcategoryId, Subcategory>,
    projectsById: Map<ProjectId, Project>,
    onTransactionClick: ((Transaction) -> Unit)?,
    fallbackCurrency: AccountCurrency?,
)
{
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surface),
    ) {
        transactions.forEachIndexed { index, transaction ->
            TransactionRow(
                palette = palette,
                transaction = transaction,
                account = accountsById[transaction.accountId],
                currency = accountsById[transaction.accountId]?.currency ?: fallbackCurrency ?: LocalMainCurrency.current,
                subcategory = transaction.subcategoryId?.let(subcategoriesById::get),
                project = transaction.projectId?.let(projectsById::get),
                // Only what can be edited reacts to a tap: a transfer doesn't. An opening deposit
                // does, but only for its amount (it opens its own, one-field form).
                onClick = onTransactionClick
                    ?.takeIf { transaction.reactsToTap() }
                    ?.let { open -> { open(transaction) } },
            )
            if (index != transactions.lastIndex)
            {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(palette.divider),
                )
            }
        }
    }
}

@Composable
private fun TransactionRow(
    palette: AccountsPalette,
    transaction: Transaction,
    account: Account?,
    currency: AccountCurrency,
    subcategory: Subcategory?,
    project: Project?,
    onClick: (() -> Unit)?,
)
{
    val editLabel = stringResource(R.string.account_edit_action)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(
                    onClickLabel = editLabel,
                    role = Role.Button,
                    onClick = onClick
                ) else Modifier
            )
            // A row that cannot be tapped (a transfer) is still one stop, not five.
            .semantics(mergeDescendants = true) { }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val emoji = subcategory?.emoji?.value ?: categoryEmoji(transaction.category)
        val tone = when (transaction.category)
        {
            TransactionCategory.EXPENSE, TransactionCategory.TRANSFER_OUT -> IconTone.Gold
            TransactionCategory.INCOME, TransactionCategory.TRANSFER_IN   -> IconTone.Green
            TransactionCategory.INITIAL_DEPOSIT                           -> IconTone.Mint
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(toneBackground(tone, palette)),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = emoji, fontSize = 16.sp, modifier = Modifier.decorative())
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = transaction.title.value,
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            val subtitle = transactionSubtitle(subcategory, account, project)
            if (subtitle.isNotEmpty())
            {
                Text(text = subtitle, color = palette.textMuted, fontSize = 12.sp)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatSignedMoney(transaction.signedAmount, currency),
                color = if (transaction.signedAmount >= 0) palette.heroIncomeAccent else palette.heroExpenseAccent,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                // An upcoming one says so instead of an hour: a recurring transaction generated ahead carries a
                // placeholder time (noon), which would read as a real one.
                text = if (isUpcoming(transaction.date, LocalDate.now()))
                    stringResource(R.string.transactions_upcoming)
                else
                    timeLabel(transaction.date),
                color = palette.textMuted,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
    }
}

internal fun groupByDay(transactions: List<Transaction>): List<Pair<LocalDate, List<Transaction>>>
{
    val zone = ZoneId.systemDefault()
    return transactions
        .sortedByDescending { it.date }
        .groupBy { it.date.atZone(zone).toLocalDate() }
        .toList()
        .sortedByDescending { it.first }
}

@Composable
private fun dayLabel(date: LocalDate): String
{
    val today = LocalDate.now()
    return when (date)
    {
        today              -> stringResource(R.string.transactions_today)
        today.minusDays(1) -> stringResource(R.string.transactions_yesterday)
        else               -> formatDayHeader(date, today)
    }
}

/**
 * "d MMMM" for recent dates, "d MMMM yyyy" once the date is a year or more before [today]: an
 * account's full history can reach back far enough that "19 août" alone would be ambiguous.
 */
internal fun formatDayHeader(date: LocalDate, today: LocalDate): String
{
    val pattern = if (date.isAfter(today.minusYears(1))) "d MMMM" else "d MMMM yyyy"
    return date.format(DateTimeFormatter.ofPattern(pattern, Locale.FRENCH))
}

/**
 * Whether [date] falls on a day after [today] (in [zone]) — a transaction the list marks as "à venir", such
 * as a recurring transaction generated ahead (see GenerateRecurringTransactionsService). By the day, not
 * by the exact instant: one dated later today is due today, and must not read as upcoming until it has gone by.
 */
internal fun isUpcoming(date: Instant, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Boolean =
    date.atZone(zone).toLocalDate().isAfter(today)

private fun timeLabel(date: Instant): String =
    date.atZone(ZoneId.systemDefault()).toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))

private fun categoryEmoji(category: TransactionCategory): String = when (category)
{
    TransactionCategory.INCOME          -> "💰"
    TransactionCategory.EXPENSE         -> "💳"
    TransactionCategory.INITIAL_DEPOSIT -> "🏦"
    TransactionCategory.TRANSFER_OUT    -> "📤"
    TransactionCategory.TRANSFER_IN     -> "📥"
}

internal fun movementsCountLabel(count: Int): String =
    "$count mouvement${if (count > 1) "s" else ""}"
