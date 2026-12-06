package com.kyovo.cents.ui.transaction

import com.kyovo.cents.domain.model.AccountCurrency
import com.kyovo.cents.domain.model.Account
import com.kyovo.cents.domain.model.AccountId
import com.kyovo.cents.domain.model.Money
import com.kyovo.cents.domain.model.Project
import com.kyovo.cents.domain.model.RecordableTransactionCategory
import com.kyovo.cents.domain.model.RecurrenceFrequency
import com.kyovo.cents.domain.model.Subcategory
import com.kyovo.cents.domain.model.Transaction
import com.kyovo.cents.domain.model.TransactionCategory
import com.kyovo.cents.domain.model.TransactionDescription
import com.kyovo.cents.domain.model.TransactionId
import com.kyovo.cents.domain.model.TransactionTitle
import com.kyovo.cents.domain.port.input.CreateRecurringTransactionCommand
import com.kyovo.cents.domain.port.input.RecordTransactionCommand
import com.kyovo.cents.domain.port.input.RecordTransferCommand
import com.kyovo.cents.domain.port.input.UpdateTransactionCommand
import com.kyovo.cents.ui.common.acceptsAmountInput
import com.kyovo.cents.ui.common.formatCentsForInput
import com.kyovo.cents.ui.common.parseAmountToCents
import com.kyovo.cents.ui.recurring.INTERVAL_INPUT_PATTERN
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Which account of the form is meant: the one money leaves from (or the only one), or the one a transfer goes to. */
enum class AccountField
{ SOURCE, DESTINATION }

/** Archived accounts can't receive new transactions (domain rule), so the form never offers them. */
fun selectableAccounts(accounts: List<Account>): List<Account>
{
    return accounts.filter { it.archivedAt == null }
}

/**
 * The accounts a form offers: the active ones, plus — when editing — the account the transaction
 * currently sits on even if it is archived, so that it stays visible (and selectable again after
 * trying another). An archived account is otherwise never offered: it takes no new transaction.
 */
fun accountChoicesFor(accounts: List<Account>, originalAccountId: AccountId?): List<Account>
{
    return accounts.filter { it.archivedAt == null || it.id == originalAccountId }
}

/**
 * Only an income or an expense can be edited here. An opening deposit is refused by the domain; a
 * transfer is two legs that nothing links together, and the update command only knows income and
 * expense — editing one leg would turn it into a plain movement and leave the other orphaned.
 */
fun canEditTransaction(transaction: Transaction): Boolean
{
    return transaction.category == TransactionCategory.EXPENSE || transaction.category == TransactionCategory.INCOME
}

/**
 * The pace asked for with "Répéter": the same choices as the recurring form (frequency, "every N" and an optional end
 * date). The start date is the form's own date, so it is not here.
 */
data class RepeatSettings(
    val frequency: RecurrenceFrequency = RecurrenceFrequency.MONTHLY,
    val intervalText: String = "1",
    val endDate: LocalDate? = null,
)

/**
 * What the user has typed so far, as raw text: validation and parsing happen in [submit], not while
 * typing, so a half-typed "12," is never treated as an error. Stricter than the domain in places
 * (see [parseAmountToCents]); whatever it lets through is still re-checked by the domain types.
 */
data class TransactionFormState(
    val type: TransactionFormType,
    val accountId: AccountId?,
    val toAccountId: AccountId? = null,
    val amountText: String = "",
    /**
     * For a transfer between two currencies: what the destination receives, typed by the user (their bank's rate,
     * which is not the ECB's). Empty leaves it to the exchange rates. Ignored when both accounts have the same currency.
     */
    val destinationAmountText: String = "",
    val title: String = "",
    val subcategory: Subcategory? = null,
    val description: String = "",
    val date: Instant,
    /** Set when an existing transaction is being edited instead of a new one recorded. */
    val editingId: TransactionId? = null,
    /** The account the edited transaction sat on when the form was opened. */
    val originalAccountId: AccountId? = null,
    /**
     * The project the transaction is filed under, next to its subcategory. Only an income or an expense
     * that does not repeat can have one (see [canHaveProject]); the others forget it.
     */
    val project: Project? = null,
    /**
     * Set when the form was opened from a project's page: the transaction is that project's, so the project
     * cannot be changed, and what makes no sense there (repeating, a transfer) is not offered.
     */
    val projectLocked: Boolean = false,
    /** Set when "Répéter" is on: saving then creates a recurring rule instead of recording one transaction. */
    val repeat: RepeatSettings? = null,
)
{
    val isEditing: Boolean get() = editingId != null

    /** Whether there is already something in what sits behind "Plus de détails" (the description). */
    val hasDetails: Boolean get() = description.isNotBlank()

    /** Only a new income or expense can repeat: an existing transaction is not turned into a rule, a transfer has none. */
    val canRepeat: Boolean get() = !isEditing && type != TransactionFormType.TRANSFER && !projectLocked

    val isRepeating: Boolean get() = repeat != null && canRepeat

    val canScanReceipt: Boolean get() = !isEditing && type == TransactionFormType.EXPENSE

    /** A transfer has no project, and a rule is not tied to one: neither the form of a transfer nor a repeating one offers it. */
    val canHaveProject: Boolean get() = type != TransactionFormType.TRANSFER && !isRepeating

    /**
     * The project field waits for the account (several accounts, none chosen yet): a project created from here takes
     * the account's currency, so there is nothing to pick or create before. A project fixed by the page the form was
     * opened from does not wait.
     */
    val projectWaitsForAccount: Boolean get() = accountId == null && !projectLocked

    companion object
    {
        /**
         * A form pre-filled with [transaction]'s values, saving as an update. The account is
         * pre-selected but can be changed: the transaction is then moved to the other one.
         * [subcategory] and [project] are the ones the transaction points to (null when it has none). They are
         * required arguments, not defaults: forgetting one would silently drop it on saving.
         */
        fun editing(
            transaction: Transaction,
            subcategory: Subcategory?,
            project: Project?,
            // The currency of the account the transaction sits on: its amount is shown with that many decimals.
            fractionDigits: Int = 2,
        ): TransactionFormState
        {
            require(canEditTransaction(transaction)) { "Only an income or an expense can be edited" }
            return TransactionFormState(
                type = if (transaction.category == TransactionCategory.INCOME) TransactionFormType.INCOME
                else TransactionFormType.EXPENSE,
                accountId = transaction.accountId,
                amountText = formatCentsForInput(transaction.amount.value, fractionDigits),
                title = transaction.title.value,
                subcategory = subcategory,
                description = transaction.description?.value.orEmpty(),
                date = transaction.date,
                editingId = transaction.id,
                originalAccountId = transaction.accountId,
                project = project,
            )
        }

        fun initial(
            accounts: List<Account>,
            preselectedAccountId: AccountId?,
            now: Instant,
            project: Project? = null
        ): TransactionFormState
        {
            val preselected = preselectedAccountId?.takeIf { id ->
                selectableAccounts(accounts).any { it.id == id }
            }
            return TransactionFormState(
                type = TransactionFormType.EXPENSE,
                accountId = preselected,
                date = now,
                project = project,
                projectLocked = project != null,
            )
        }
    }

    /**
     * [fractionDigits] is the number of decimals of the chosen account's currency (2 for the euro, 0 for the
     * CFA franc): what the amount is read with.
     */
    fun submit(
        zone: ZoneId = ZoneId.systemDefault(),
        fractionDigits: Int = 2,
        // The decimals of the destination's currency when it is not the source's (a transfer between two
        // currencies): null means the same currency on both sides, where there is no amount received of its own.
        destinationFractionDigits: Int? = null,
    ): FormSubmission
    {
        val errors = mutableSetOf<FormError>()

        val amountCents = parseAmountToCents(amountText, fractionDigits = fractionDigits)
        if (amountCents == null) errors += FormError.AMOUNT_INVALID
        if (title.isBlank()) errors += FormError.TITLE_REQUIRED
        if (accountId == null) errors += FormError.ACCOUNT_REQUIRED

        val category = type.recordableCategory()
        val readsDestinationAmount =
            category == null && destinationFractionDigits != null && destinationAmountText.isNotBlank()
        val destinationAmountCents =
            if (readsDestinationAmount) parseAmountToCents(
                destinationAmountText,
                fractionDigits = destinationFractionDigits
            ) else null
        if (readsDestinationAmount && destinationAmountCents == null) errors += FormError.DESTINATION_AMOUNT_INVALID

        if (category == null)
        {
            if (toAccountId == null) errors += FormError.DESTINATION_ACCOUNT_REQUIRED
            else if (toAccountId == accountId) errors += FormError.SAME_ACCOUNT
        } else if (subcategory != null && subcategory.kind != category)
        {
            errors += FormError.SUBCATEGORY_MISMATCH
        }

        val repeat = repeat.takeIf { isRepeating }
        val interval = repeat?.intervalText?.toIntOrNull()
        if (repeat != null)
        {
            if (interval == null || interval < 1) errors += FormError.INTERVAL_INVALID
            if (repeat.endDate != null && repeat.endDate.isBefore(day(zone))) errors += FormError.END_BEFORE_START
        }

        if (editingId != null)
        {
            if (errors.isNotEmpty() || amountCents == null || category == null || accountId == null)
            {
                return FormSubmission.Invalid(errors)
            }
            return FormSubmission.Update(
                UpdateTransactionCommand(
                    id = editingId,
                    accountId = accountId,
                    amount = Money(amountCents),
                    title = TransactionTitle(title),
                    category = category,
                    subcategoryId = subcategory?.id,
                    description = TransactionDescription.of(description),
                    date = date,
                    projectId = project?.id,
                ),
            )
        }

        // The extra null checks are only for smart casts: each one implies an error reported above.
        if (errors.isNotEmpty() || amountCents == null || accountId == null)
        {
            return FormSubmission.Invalid(errors)
        }

        val amount = Money(amountCents)
        val cleanTitle = TransactionTitle(title)
        if (repeat != null && category != null && interval != null)
        {
            return FormSubmission.Repeat(
                CreateRecurringTransactionCommand(
                    accountId = accountId,
                    category = category,
                    amount = amount,
                    title = cleanTitle,
                    subcategoryId = subcategory?.id,
                    description = TransactionDescription.of(description),
                    frequency = repeat.frequency,
                    interval = interval,
                    startDate = day(zone),
                    endDate = repeat.endDate,
                ),
            )
        }
        if (category == null)
        {
            return FormSubmission.Transfer(
                RecordTransferCommand(
                    fromAccountId = accountId,
                    toAccountId = requireNotNull(toAccountId),
                    amount = amount,
                    title = cleanTitle,
                    date = date,
                    destinationAmount = destinationAmountCents?.let { Money(it) },
                ),
            )
        }
        return FormSubmission.Record(
            RecordTransactionCommand(
                accountId = accountId,
                amount = amount,
                title = cleanTitle,
                category = category,
                subcategoryId = subcategory?.id,
                description = TransactionDescription.of(description),
                date = date,
                projectId = project?.id,
            ),
        )
    }

    /** The calendar day [date] falls on. */
    fun day(zone: ZoneId = ZoneId.systemDefault()): LocalDate = date.atZone(zone).toLocalDate()

    /** Moves the transaction to [day], keeping the time of day of [now] (see [dateOnDay]). */
    fun withDay(
        day: LocalDate,
        now: Instant,
        zone: ZoneId = ZoneId.systemDefault()
    ): TransactionFormState
    {
        if (editingId != null)
        {
            // An edited transaction keeps its own time of day, so it stays where it was among that
            // day's others. The day may be one ahead: a transaction can be dated in the future.
            return copy(date = dateOnDay(day, date, zone))
        }
        // A rule can't end before it starts: the end date follows the day when the day passes it.
        val keptRepeat =
            repeat?.let { if (it.endDate != null && it.endDate.isBefore(day)) it.copy(endDate = day) else it }
        return copy(date = dateOnDay(day, now, zone), repeat = keptRepeat)
    }

    /** Turns "Répéter" on (monthly, every 1, no end) or off, forgetting the pace. Ignored where [canRepeat] is false. */
    fun withRepeat(enabled: Boolean): TransactionFormState
    {
        if (!canRepeat) return this
        // A rule is not tied to a project: turning repeat on forgets it, turning it off does not bring it back.
        return if (enabled) copy(repeat = RepeatSettings(), project = null) else copy(repeat = null)
    }

    /** The project the transaction is filed under; null takes it out of any. Ignored where [canHaveProject] is false. */
    fun withProject(project: Project?): TransactionFormState
    {
        if (!canHaveProject || projectLocked) return this
        return copy(project = project)
    }

    /** The amount received of a transfer, as typed: an edit that would not be an amount is dropped, like the amount sent. */
    fun withDestinationAmount(text: String, fractionDigits: Int): TransactionFormState
    {
        if (!acceptsAmountInput(text, fractionDigits)) return this
        return copy(destinationAmountText = text)
    }

    /**
     * The projects this form offers: those in the currency of the chosen account ([accountCurrency]), none when it
     * cannot have one or no account is chosen. The project already chosen stays among them whatever its currency
     * (an edited transaction filed earlier, a project fixed by its page), so the field can still show it.
     */
    fun projectChoices(projects: List<Project>, accountCurrency: AccountCurrency?): List<Project> =
        if (!canHaveProject) emptyList()
        else projects.filter { (accountCurrency != null && it.currency == accountCurrency) || it.id == project?.id }

    /**
     * The account changed to one in [accountCurrency]: a project chosen in another currency is no longer one this
     * form offers, so it is taken away (not when the page the form was opened from fixes it).
     */
    fun withProjectIn(accountCurrency: AccountCurrency): TransactionFormState
    {
        val current = project ?: return this
        if (projectLocked || current.currency == accountCurrency) return this
        return copy(project = null)
    }

    /** Changing the unit does not reset the count: "every 2" stays "every 2" under the new unit. */
    fun withFrequency(frequency: RecurrenceFrequency): TransactionFormState =
        copy(repeat = repeat?.copy(frequency = frequency))

    /** Digits only, and no edit that would leave more than three of them (like the recurring form). */
    fun withInterval(text: String): TransactionFormState
    {
        if (!INTERVAL_INPUT_PATTERN.matches(text)) return this
        return copy(repeat = repeat?.copy(intervalText = text))
    }

    /** An end date starts on the form's own day; switching it off forgets it. */
    fun withEndDateEnabled(
        enabled: Boolean,
        zone: ZoneId = ZoneId.systemDefault()
    ): TransactionFormState =
        copy(repeat = repeat?.copy(endDate = if (enabled) day(zone) else null))

    fun withEndDate(date: LocalDate): TransactionFormState =
        copy(repeat = repeat?.copy(endDate = date))

    /**
     * The form as it should be saved at [now]: when it is still dated today, the date is refreshed
     * to the moment of saving (the sheet may have been open for a while); a day picked on purpose is
     * left alone.
     */
    fun stampedAt(now: Instant, zone: ZoneId = ZoneId.systemDefault()): TransactionFormState
    {
        // An edited transaction has a date of its own: saving must not silently move it to "now".
        if (isEditing) return this
        return if (day(zone) == now.atZone(zone).toLocalDate()) copy(date = now) else this
    }

    /**
     * Changes the type, keeping everything typed except what the new type can't take: a
     * subcategory of the wrong kind, and a transfer destination equal to the chosen account (the
     * form never lets one pick the same account twice, but a destination typed earlier may have
     * become the account since).
     */
    fun withType(type: TransactionFormType): TransactionFormState
    {
        // An income can become an expense and back, but not a transfer (see [canEditTransaction]).
        if ((isEditing || projectLocked) && type == TransactionFormType.TRANSFER) return this
        val category = type.recordableCategory()
        val keptSubcategory = subcategory?.takeIf { category != null && it.kind == category }
        val keptDestination =
            toAccountId?.takeUnless { type == TransactionFormType.TRANSFER && it == accountId }
        // A transfer can't repeat: it forgets the repetition, which does not come back by itself.
        val keptRepeat = repeat.takeUnless { type == TransactionFormType.TRANSFER }
        // Nor does a transfer have a project.
        val keptProject = project.takeUnless { type == TransactionFormType.TRANSFER }
        return copy(
            type = type,
            // The amount received only exists for a transfer.
            destinationAmountText = if (type == TransactionFormType.TRANSFER) destinationAmountText else "",
            subcategory = keptSubcategory,
            toAccountId = keptDestination,
            repeat = keptRepeat,
            project = keptProject,
        )
    }

    /**
     * The account the edited transaction sits on, if that account is archived. Editing what an
     * archived account holds is allowed (its history stays correctable), but it changes the balance
     * of an account the user considers closed, so the form says so.
     */
    fun archivedOriginalAccount(accounts: List<Account>): Account?
    {
        val original = originalAccountId ?: return null
        return accounts.firstOrNull { it.id == original && it.archivedAt != null }
    }

    /** The kind of subcategory this form takes — null for a transfer, which has none. */
    val subcategoryKind: RecordableTransactionCategory? get() = type.recordableCategory()

    /** The subcategories this form offers: those of the kind it records (a transfer has none). */
    fun subcategoryChoices(subcategories: List<Subcategory>): List<Subcategory>
    {
        val category = type.recordableCategory() ?: return emptyList()
        return subcategories.filter { it.kind == category }
    }

    /**
     * The form with [id] chosen as its [field]. Choosing a new source that is also the destination
     * clears the destination (a transfer to the same account is meaningless).
     */
    fun withAccountSelected(field: AccountField, id: AccountId): TransactionFormState = when (field)
    {
        AccountField.SOURCE      -> copy(
            accountId = id,
            toAccountId = toAccountId?.takeUnless { it == id })

        AccountField.DESTINATION -> copy(toAccountId = id)
    }

    /**
     * When no account is chosen and exactly one can be, chooses it: there is nothing to decide. What
     * makes it happen after the form is open — an account created from the form itself.
     */
    fun withSoleAccountSelected(accounts: List<Account>): TransactionFormState
    {
        if (accountId != null) return this
        val sole = selectableAccounts(accounts).filter(::offers).singleOrNull() ?: return this
        return copy(accountId = sole.id)
    }

    /**
     * The currency of the project fixed by the page the form was opened from, null otherwise: the accounts offered
     * are those in it, and an account created from the form starts in it.
     */
    val lockedProjectCurrency: AccountCurrency?
        get() = project?.currency?.takeIf { projectLocked }

    /** Whether [account] can be chosen to leave from: any, unless a fixed project asks for its own currency. */
    fun offers(account: Account): Boolean =
        lockedProjectCurrency.let { it == null || account.currency == it }

    /** The accounts this form offers (see [accountChoicesFor]). */
    fun accountChoices(accounts: List<Account>): List<Account> =
        accountChoicesFor(accounts, originalAccountId)

    /**
     * Accounts a transfer can leave from: every selectable one except the chosen destination — a
     * transfer to the same account is meaningless, so it isn't offered rather than rejected later.
     * Any other type has no destination and offers them all. A form opened from a project's page offers only the
     * accounts in the project's currency.
     */
    fun sourceChoices(selectable: List<Account>): List<Account>
    {
        val offered = selectable.filter(::offers)
        if (type != TransactionFormType.TRANSFER) return offered
        return offered.filter { it.id != toAccountId }
    }

    /** Accounts a transfer can go to: every selectable one except the chosen source. */
    fun destinationChoices(selectable: List<Account>): List<Account>
    {
        return selectable.filter { it.id != accountId }
    }
}

/** The domain category a form of this type records, or null for a transfer (recorded as two legs). */
private fun TransactionFormType.recordableCategory(): RecordableTransactionCategory? = when (this)
{
    TransactionFormType.EXPENSE  -> RecordableTransactionCategory.EXPENSE
    TransactionFormType.INCOME   -> RecordableTransactionCategory.INCOME
    TransactionFormType.TRANSFER -> null
}

/**
 * Today keeps the exact instant; any other day gets the current time of day, so an entry recorded
 * "for yesterday" sorts naturally among that day's others instead of all landing at midnight.
 */
internal fun dateOnDay(day: LocalDate, now: Instant, zone: ZoneId): Instant
{
    val nowLocal = now.atZone(zone)
    if (day == nowLocal.toLocalDate()) return now
    return day.atTime(nowLocal.toLocalTime()).atZone(zone).toInstant()
}
