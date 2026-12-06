package com.kyovo.cents.ui.transaction

import org.junit.jupiter.api.extension.ExtendWith
import com.kyovo.cents.MainDispatcherExtension
import com.kyovo.cents.domain.exception.AccountNotFoundException
import com.kyovo.cents.domain.exception.CannotDeleteInitialDepositException
import com.kyovo.cents.domain.exception.CannotDeleteTransferException
import com.kyovo.cents.domain.exception.CannotRecordTransactionOnArchivedAccountException
import com.kyovo.cents.domain.exception.CannotUpdateInitialDepositException
import com.kyovo.cents.domain.exception.CannotUpdateTransferException
import com.kyovo.cents.domain.exception.TransactionNotFoundException
import com.kyovo.cents.domain.model.Account
import com.kyovo.cents.domain.model.AccountCurrency
import com.kyovo.cents.domain.model.AccountId
import com.kyovo.cents.domain.model.AccountName
import com.kyovo.cents.domain.model.AccountType
import com.kyovo.cents.domain.model.BudgetAlert
import com.kyovo.cents.domain.model.Money
import com.kyovo.cents.domain.model.RecordableTransactionCategory
import com.kyovo.cents.domain.model.Subcategory
import com.kyovo.cents.domain.model.SubcategoryId
import com.kyovo.cents.domain.model.Transaction
import com.kyovo.cents.domain.model.TransactionId
import com.kyovo.cents.domain.model.TransactionTitle
import com.kyovo.cents.domain.model.TransferResult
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
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.YearMonth
import java.util.Currency
import java.util.UUID

private val NOW = Instant.parse("2026-09-23T12:00:00Z")

private fun anAccount(archived: Boolean = false, currency: AccountCurrency = AccountCurrency.EUR) = Account(
    id = AccountId(UUID.randomUUID()),
    name = AccountName("Account ${UUID.randomUUID()}"),
    type = AccountType.CHECKING,
    currency = currency,
    createdAt = NOW,
    archivedAt = if (archived) NOW else null,
)

/** Records what it is asked to save; can be told to fail instead. */
private class FakeRecordTransaction : RecordTransactionUseCase
{
    val commands = mutableListOf<RecordTransactionCommand>()
    var failWith: RuntimeException? = null

    override suspend fun record(command: RecordTransactionCommand): Transaction
    {
        failWith?.let { throw it }
        commands += command
        return command.toTransaction(
            TransactionId(UUID.randomUUID()),
            subcategoryFor(command.subcategoryId)
        )
    }
}

private class FakeRecordTransfer : RecordTransferUseCase
{
    val commands = mutableListOf<RecordTransferCommand>()
    var failWith: RuntimeException? = null

    override suspend fun record(command: RecordTransferCommand): TransferResult
    {
        failWith?.let { throw it }
        commands += command
        return TransferResult(
            Transaction.transferOut(
                TransactionId(UUID.randomUUID()),
                command.fromAccountId,
                command.amount,
                command.title,
                command.date
            ),
            Transaction.transferIn(
                TransactionId(UUID.randomUUID()),
                command.toAccountId,
                command.amount,
                command.title,
                command.date
            ),
        )
    }
}

/** Records what it is asked to update; can be told to fail instead. */
private class FakeUpdateTransaction : UpdateTransactionUseCase
{
    val commands = mutableListOf<UpdateTransactionCommand>()
    var failWith: RuntimeException? = null

    override suspend fun update(command: UpdateTransactionCommand): Transaction
    {
        failWith?.let { throw it }
        commands += command
        return Transaction.recorded(
            command.id, command.accountId, command.amount, command.title, command.category,
            subcategoryFor(command.subcategoryId), command.description, command.date,
        )
    }
}

/** Records the ids it is asked to delete; can be told to refuse instead. */
private class FakeDeleteTransaction : DeleteTransactionUseCase
{
    val deleted = mutableListOf<TransactionId>()
    var failWith: RuntimeException? = null

    override suspend fun delete(id: TransactionId)
    {
        failWith?.let { throw it }
        deleted += id
    }
}

/** Not what these tests are about (see [TransactionFormNewSubcategoryTest]): only has to exist. */
private class FakeCreateSubcategory : CreateSubcategoryUseCase
{
    override suspend fun create(command: CreateSubcategoryCommand): Subcategory =
        Subcategory(SubcategoryId(UUID.randomUUID()), command.kind, command.name, command.emoji)
}

/** These tests are not about budgets: nothing ever crosses a threshold. */
private object NoAlerts : CheckBudgetAlertsUseCase
{
    override suspend fun check(month: YearMonth): List<BudgetAlert> = emptyList()
}

private fun anExistingExpense(date: Instant = NOW.minusSeconds(3 * 3600)) = Transaction.recorded(
    id = TransactionId(UUID.randomUUID()),
    accountId = AccountId(UUID.randomUUID()),
    amount = Money(1_250),
    title = TransactionTitle("Courses"),
    category = RecordableTransactionCategory.EXPENSE,
    subcategory = GROCERIES_SUBCATEGORY,
    description = null,
    date = date,
)

@ExtendWith(MainDispatcherExtension::class)
class TransactionFormViewModelTest
{
    private val recordTransaction = FakeRecordTransaction()
    private val recordTransfer = FakeRecordTransfer()
    private val updateTransaction = FakeUpdateTransaction()
    private val deleteTransaction = FakeDeleteTransaction()
    private val createSubcategory = FakeCreateSubcategory()
    private val createRecurring = FakeCreateRecurring()
    private val viewModel = TransactionFormViewModel(
        recordTransaction,
        recordTransfer,
        updateTransaction,
        deleteTransaction,
        createSubcategory,
        NoAlerts,
        createRecurring,
        FakeGenerateRecurring(createRecurring),
        FakeCreateProject(),
        NoProjectProgress,
        getBudgetCalendar = CalendarMonths,
        readReceipt = NoReceiptRead,
        downloadReceiptModel = NoReceiptModelDownload,
        now = { NOW },
    )

    private val checking = anAccount()
    private val savings = anAccount()
    private val archived = anAccount(archived = true)

    private val form get() = viewModel.uiState.value.form

    private fun openAndFillExpense(accountId: AccountId = checking.id)
    {
        viewModel.open(listOf(checking, savings), preselectedAccountId = accountId)
        viewModel.update(form!!.copy(amountText = "12,50", title = "Courses"))
    }

    @Test
    fun `is closed until a form is opened`()
    {
        assertThat(viewModel.uiState.value.form).isNull()
    }

    @Test
    fun `opening starts a form on the preselected account, dated now`()
    {
        // WHEN
        viewModel.open(listOf(checking, savings), preselectedAccountId = savings.id)

        // THEN
        assertThat(form!!.accountId).isEqualTo(savings.id)
        assertThat(form!!.date).isEqualTo(NOW)
        assertThat(viewModel.uiState.value.showErrors).isFalse()
    }

    @Test
    fun `opening with a single active account selects it without being asked`()
    {
        // WHEN
        viewModel.open(listOf(checking, archived), preselectedAccountId = null)

        // THEN
        assertThat(form!!.accountId).isEqualTo(checking.id)
    }

    @Test
    fun `opening with several accounts and no preselection leaves the choice to the user`()
    {
        // WHEN
        viewModel.open(listOf(checking, savings), preselectedAccountId = null)

        // THEN
        assertThat(form!!.accountId).isNull()
    }

    @Test
    fun `a valid form is recorded and the sheet closes`()
    {
        // GIVEN
        openAndFillExpense()
        viewModel.update(form!!.copy(subcategory = GROCERIES_SUBCATEGORY))

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(recordTransaction.commands).containsExactly(
            RecordTransactionCommand(
                accountId = checking.id,
                amount = Money(1250),
                title = TransactionTitle("Courses"),
                category = RecordableTransactionCategory.EXPENSE,
                subcategoryId = GROCERIES_SUBCATEGORY.id,
                description = null,
                date = NOW,
            ),
        )
        assertThat(form).isNull()
    }

    @Test
    fun `a transfer goes to the transfer use case`()
    {
        // GIVEN
        viewModel.open(listOf(checking, savings), preselectedAccountId = checking.id)
        viewModel.update(
            form!!.withType(TransactionFormType.TRANSFER)
                .copy(toAccountId = savings.id, amountText = "50", title = "Épargne"),
        )

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(recordTransfer.commands).hasSize(1)
        assertThat(recordTransfer.commands.single().fromAccountId).isEqualTo(checking.id)
        assertThat(recordTransfer.commands.single().toAccountId).isEqualTo(savings.id)
        assertThat(recordTransaction.commands).isEmpty()
    }

    @Test
    fun `an invalid form records nothing, stays open and starts showing its errors`()
    {
        // GIVEN
        viewModel.open(listOf(checking, savings), preselectedAccountId = null)

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(recordTransaction.commands).isEmpty()
        assertThat(form).isNotNull()
        assertThat(viewModel.uiState.value.showErrors).isTrue()
    }

    @Test
    fun `a day picked on purpose is saved as picked, not moved to today`()
    {
        // GIVEN
        openAndFillExpense()
        val threeDaysAgo = NOW.minusSeconds(3 * 24 * 3600)
        viewModel.update(form!!.copy(date = threeDaysAgo))

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(recordTransaction.commands.single().date).isEqualTo(threeDaysAgo)
    }

    @Test
    fun `a day in the future is saved as picked`()
    {
        // GIVEN
        openAndFillExpense()
        val nextWeek = NOW.plusSeconds(7 * 24 * 3600)
        viewModel.update(form!!.copy(date = nextWeek))

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(recordTransaction.commands.single().date).isEqualTo(nextWeek)
        assertThat(form).isNull()
    }

    @Test
    fun `a rule only the use case can check keeps the sheet open and says why`()
    {
        // GIVEN
        openAndFillExpense()
        recordTransaction.failWith = CannotRecordTransactionOnArchivedAccountException()

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(viewModel.uiState.value.failure).isEqualTo(SubmitFailure.ARCHIVED_ACCOUNT)
        assertThat(form).isNotNull()
    }

    @Test
    fun `a missing account is reported as such`()
    {
        // GIVEN
        openAndFillExpense()
        recordTransaction.failWith = AccountNotFoundException()

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(viewModel.uiState.value.failure).isEqualTo(SubmitFailure.ACCOUNT_NOT_FOUND)
    }

    @Test
    fun `editing the form clears a previous failure`()
    {
        // GIVEN
        openAndFillExpense()
        recordTransaction.failWith = AccountNotFoundException()
        viewModel.submit()

        // WHEN
        viewModel.update(form!!.copy(title = "Autre titre"))

        // THEN
        assertThat(viewModel.uiState.value.failure).isNull()
        assertThat(form!!.title).isEqualTo("Autre titre")
    }

    @Test
    fun `editing while closed does nothing`()
    {
        // WHEN
        viewModel.update(
            TransactionFormState(type = TransactionFormType.EXPENSE, accountId = null, date = NOW),
        )

        // THEN
        assertThat(form).isNull()
    }

    @Test
    fun `closing throws the form away, so the next one starts clean`()
    {
        // GIVEN
        openAndFillExpense()
        viewModel.submit() // valid: records and closes
        viewModel.open(listOf(checking, savings), preselectedAccountId = null)
        viewModel.update(form!!.copy(title = "Brouillon"))

        // WHEN
        viewModel.close()
        viewModel.open(listOf(checking, savings), preselectedAccountId = null)

        // THEN
        assertThat(form!!.title).isEmpty()
        assertThat(viewModel.uiState.value.showErrors).isFalse()
    }

    @Test
    fun `opening for edit pre-fills the form from the transaction`()
    {
        // GIVEN
        val transaction = anExistingExpense()

        // WHEN
        viewModel.openForEdit(transaction)

        // THEN
        assertThat(form).isEqualTo(TransactionFormState.editing(transaction))
        assertThat(viewModel.uiState.value.showErrors).isFalse()
    }

    @Test
    fun `a transfer leg or an opening deposit is not opened for editing`()
    {
        // GIVEN
        val leg = Transaction.transferOut(
            TransactionId(UUID.randomUUID()),
            checking.id,
            Money(100),
            TransactionTitle("Retrait"),
            NOW
        )
        val deposit =
            Transaction.openingDeposit(TransactionId(UUID.randomUUID()), checking.id, Money(100), NOW)

        // WHEN
        viewModel.openForEdit(leg)
        viewModel.openForEdit(deposit)

        // THEN
        assertThat(form).isNull()
    }

    @Test
    fun `a valid edit updates the transaction instead of recording one and closes`()
    {
        // GIVEN
        val transaction = anExistingExpense()
        viewModel.openForEdit(transaction)
        viewModel.update(form!!.copy(amountText = "20"))

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(recordTransaction.commands).isEmpty()
        assertThat(updateTransaction.commands).hasSize(1)
        assertThat(updateTransaction.commands.single().id).isEqualTo(transaction.id)
        assertThat(updateTransaction.commands.single().amount).isEqualTo(Money(2_000))
        assertThat(form).isNull()
    }

    @Test
    fun `saving an edit keeps the transaction's own date instead of stamping it with now`()
    {
        // GIVEN a transaction of this morning, while the clock says midday
        val morning = NOW.minusSeconds(4 * 3600)
        viewModel.openForEdit(anExistingExpense(date = morning))

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(updateTransaction.commands.single().date).isEqualTo(morning)
    }

    @Test
    fun `an edit with a blank title updates nothing, stays open and starts showing its errors`()
    {
        // GIVEN
        viewModel.openForEdit(anExistingExpense())
        viewModel.update(form!!.copy(title = " "))

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(updateTransaction.commands).isEmpty()
        assertThat(form).isNotNull()
        assertThat(viewModel.uiState.value.showErrors).isTrue()
    }

    @Test
    fun `an edit of a transaction that no longer exists keeps the sheet open and says why`()
    {
        // GIVEN
        viewModel.openForEdit(anExistingExpense())
        updateTransaction.failWith = TransactionNotFoundException()

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(viewModel.uiState.value.failure).isEqualTo(SubmitFailure.TRANSACTION_UNAVAILABLE)
        assertThat(form).isNotNull()
    }

    @Test
    fun `an edit refused because the transaction cannot be changed says the same`()
    {
        // GIVEN
        viewModel.openForEdit(anExistingExpense())
        updateTransaction.failWith = CannotUpdateInitialDepositException()

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(viewModel.uiState.value.failure).isEqualTo(SubmitFailure.TRANSACTION_UNAVAILABLE)
        assertThat(form).isNotNull()
    }

    @Test
    fun `opening a new transaction after an edit starts from a clean form`()
    {
        // GIVEN
        viewModel.openForEdit(anExistingExpense())
        viewModel.close()

        // WHEN
        viewModel.open(listOf(checking), preselectedAccountId = null)

        // THEN
        assertThat(form!!.isEditing).isFalse()
        assertThat(form!!.title).isEmpty()
    }

    @Test
    fun `an edit that changes the account moves the transaction to it`()
    {
        // GIVEN
        viewModel.openForEdit(anExistingExpense())
        viewModel.update(form!!.copy(accountId = savings.id))

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(updateTransaction.commands.single().accountId).isEqualTo(savings.id)
        assertThat(form).isNull()
    }

    @Test
    fun `moving a transaction to an archived account keeps the sheet open and says why`()
    {
        // GIVEN
        viewModel.openForEdit(anExistingExpense())
        viewModel.update(form!!.copy(accountId = archived.id))
        updateTransaction.failWith = CannotRecordTransactionOnArchivedAccountException()

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(viewModel.uiState.value.failure).isEqualTo(SubmitFailure.ARCHIVED_ACCOUNT)
        assertThat(form).isNotNull()
    }

    @Test
    fun `moving a transaction to an account that no longer exists keeps the sheet open and says why`()
    {
        // GIVEN
        viewModel.openForEdit(anExistingExpense())
        updateTransaction.failWith = AccountNotFoundException()

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(viewModel.uiState.value.failure).isEqualTo(SubmitFailure.ACCOUNT_NOT_FOUND)
        assertThat(form).isNotNull()
    }

    @Test
    fun `asking to delete an edited expense asks for confirmation, naming it and its amount`()
    {
        // GIVEN
        viewModel.openForEdit(anExistingExpense())

        // WHEN
        viewModel.askToDelete()

        // THEN an expense weighs negatively
        assertThat(viewModel.uiState.value.confirmingDelete).isEqualTo(
            TransactionToDelete(
                "Courses",
                -1_250
            )
        )
        assertThat(form).isNotNull()
        assertThat(deleteTransaction.deleted).isEmpty()
    }

    @Test
    fun `an income is named with a positive amount`()
    {
        // GIVEN
        val income = Transaction.recorded(
            id = TransactionId(UUID.randomUUID()), accountId = checking.id, amount = Money(245_000),
            title = TransactionTitle("Salaire"), category = RecordableTransactionCategory.INCOME,
            subcategory = null, description = null, date = NOW,
        )
        viewModel.openForEdit(income)

        // WHEN
        viewModel.askToDelete()

        // THEN
        assertThat(viewModel.uiState.value.confirmingDelete).isEqualTo(
            TransactionToDelete(
                "Salaire",
                245_000
            )
        )
    }

    @Test
    fun `the confirmation names the transaction as it was, not as the form was changed`()
    {
        // GIVEN the user retitled and re-priced it without saving, then changed their mind
        viewModel.openForEdit(anExistingExpense())
        viewModel.update(form!!.copy(title = "Autre chose", amountText = "999"))

        // WHEN
        viewModel.askToDelete()

        // THEN what would be erased is the stored transaction
        assertThat(viewModel.uiState.value.confirmingDelete).isEqualTo(
            TransactionToDelete(
                "Courses",
                -1_250
            )
        )
    }

    @Test
    fun `there is nothing to delete in a new transaction`()
    {
        // GIVEN
        viewModel.open(listOf(checking), preselectedAccountId = null)

        // WHEN
        viewModel.askToDelete()

        // THEN
        assertThat(viewModel.uiState.value.confirmingDelete).isNull()
    }

    @Test
    fun `dismissing the confirmation keeps the form open and deletes nothing`()
    {
        // GIVEN
        viewModel.openForEdit(anExistingExpense())
        viewModel.askToDelete()

        // WHEN
        viewModel.dismissDeleteConfirmation()

        // THEN
        assertThat(viewModel.uiState.value.confirmingDelete).isNull()
        assertThat(form).isNotNull()
        assertThat(deleteTransaction.deleted).isEmpty()
    }

    @Test
    fun `confirming deletes the transaction and closes everything`()
    {
        // GIVEN
        val transaction = anExistingExpense()
        viewModel.openForEdit(transaction)
        viewModel.askToDelete()

        // WHEN
        viewModel.confirmDelete()

        // THEN
        assertThat(deleteTransaction.deleted).containsExactly(transaction.id)
        assertThat(form).isNull()
        assertThat(viewModel.uiState.value.confirmingDelete).isNull()
    }

    @Test
    fun `a refused deletion keeps the form open and says why`()
    {
        // GIVEN
        viewModel.openForEdit(anExistingExpense())
        viewModel.askToDelete()
        deleteTransaction.failWith = CannotDeleteInitialDepositException()

        // WHEN
        viewModel.confirmDelete()

        // THEN
        assertThat(viewModel.uiState.value.failure).isEqualTo(SubmitFailure.TRANSACTION_UNAVAILABLE)
        assertThat(viewModel.uiState.value.confirmingDelete).isNull()
        assertThat(form).isNotNull()
    }

    @Test
    fun `confirming with no form open deletes nothing`()
    {
        // WHEN
        viewModel.confirmDelete()

        // THEN
        assertThat(deleteTransaction.deleted).isEmpty()
    }

    @Test
    fun `closing the sheet drops a pending confirmation`()
    {
        // GIVEN
        viewModel.openForEdit(anExistingExpense())
        viewModel.askToDelete()

        // WHEN
        viewModel.close()

        // THEN
        assertThat(viewModel.uiState.value.confirmingDelete).isNull()
    }

    @Test
    fun `a later edit is about its own transaction, not a previous one`()
    {
        // GIVEN a first edit that was abandoned
        viewModel.openForEdit(anExistingExpense())
        viewModel.close()
        val second = Transaction.recorded(
            id = TransactionId(UUID.randomUUID()), accountId = checking.id, amount = Money(500),
            title = TransactionTitle("Café"), category = RecordableTransactionCategory.EXPENSE,
            subcategory = null, description = null, date = NOW,
        )

        // WHEN
        viewModel.openForEdit(second)
        viewModel.askToDelete()
        viewModel.confirmDelete()

        // THEN
        assertThat(deleteTransaction.deleted).containsExactly(second.id)
    }

    @Test
    fun `an edit refused because the transaction is a transfer leg is an answer on screen, not a crash`()
    {
        // GIVEN
        viewModel.openForEdit(anExistingExpense())
        updateTransaction.failWith = CannotUpdateTransferException()

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(viewModel.uiState.value.failure).isEqualTo(SubmitFailure.TRANSACTION_UNAVAILABLE)
        assertThat(form).isNotNull()
    }

    @Test
    fun `a deletion refused because the transaction is a transfer leg is an answer on screen, not a crash`()
    {
        // GIVEN
        viewModel.openForEdit(anExistingExpense())
        viewModel.askToDelete()
        deleteTransaction.failWith = CannotDeleteTransferException()

        // WHEN
        viewModel.confirmDelete()

        // THEN
        assertThat(viewModel.uiState.value.failure).isEqualTo(SubmitFailure.TRANSACTION_UNAVAILABLE)
        assertThat(viewModel.uiState.value.confirmingDelete).isNull()
        assertThat(form).isNotNull()
    }

    // With no account, the form offers to create one; once it exists there is nothing left to choose.
    @Test
    fun `an account created while the form is open is chosen when it is the only one`()
    {
        // GIVEN a form opened when there was no account at all
        viewModel.open(emptyList(), preselectedAccountId = null)
        assertThat(form!!.accountId).isNull()

        // WHEN an account appears
        viewModel.accountsChanged(listOf(checking))

        // THEN
        assertThat(form!!.accountId).isEqualTo(checking.id)
    }

    @Test
    fun `does not choose for the user when several accounts can be chosen`()
    {
        // GIVEN
        viewModel.open(emptyList(), preselectedAccountId = null)

        // WHEN
        viewModel.accountsChanged(listOf(checking, savings))

        // THEN
        assertThat(form!!.accountId).isNull()
    }

    @Test
    fun `an archived account is not chosen, it takes no transaction`()
    {
        // GIVEN
        viewModel.open(emptyList(), preselectedAccountId = null)

        // WHEN
        viewModel.accountsChanged(listOf(archived))

        // THEN
        assertThat(form!!.accountId).isNull()
    }

    @Test
    fun `an account already chosen is left alone`()
    {
        // GIVEN the user chose the second of two accounts
        viewModel.open(listOf(checking, savings), preselectedAccountId = savings.id)

        // WHEN the list changes to a single, other account
        viewModel.accountsChanged(listOf(checking))

        // THEN
        assertThat(form!!.accountId).isEqualTo(savings.id)
    }

    @Test
    fun `choosing the new account keeps what was typed`()
    {
        // GIVEN an amount and a title typed before the account was created
        viewModel.open(emptyList(), preselectedAccountId = null)
        viewModel.update(form!!.copy(amountText = "12,50", title = "Courses"))

        // WHEN
        viewModel.accountsChanged(listOf(checking))

        // THEN
        assertThat(form!!.amountText).isEqualTo("12,50")
        assertThat(form!!.title).isEqualTo("Courses")
    }

    @Test
    fun `an account appearing while no form is open opens nothing`()
    {
        // WHEN
        viewModel.accountsChanged(listOf(checking))

        // THEN
        assertThat(form).isNull()
    }

    @Test
    fun `the form can then be saved on the new account`()
    {
        // GIVEN
        viewModel.open(emptyList(), preselectedAccountId = null)
        viewModel.update(form!!.copy(amountText = "12,50", title = "Courses"))
        viewModel.accountsChanged(listOf(checking))

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(recordTransaction.commands.single().accountId).isEqualTo(checking.id)
        assertThat(form).isNull()
    }

    // "+ Créer un compte" sits in the accounts dropdown itself: the account that appears is the one the
    // user meant, whether or not other accounts already exist.
    @Test
    fun `an account created from the dropdown is chosen, though other accounts exist`()
    {
        // GIVEN a form with two accounts and none chosen
        viewModel.open(listOf(checking, savings), preselectedAccountId = null)
        viewModel.askToCreateAccount(AccountField.SOURCE, listOf(checking, savings))
        val created = anAccount()

        // WHEN the account appears
        viewModel.accountsChanged(listOf(checking, savings, created))

        // THEN
        assertThat(form!!.accountId).isEqualTo(created.id)
    }

    @Test
    fun `it replaces the account that was chosen, since the user asked for another`()
    {
        // GIVEN
        viewModel.open(listOf(checking, savings), preselectedAccountId = checking.id)
        viewModel.askToCreateAccount(AccountField.SOURCE, listOf(checking, savings))
        val created = anAccount()

        // WHEN
        viewModel.accountsChanged(listOf(checking, savings, created))

        // THEN
        assertThat(form!!.accountId).isEqualTo(created.id)
    }

    @Test
    fun `for a transfer, an account created for the destination becomes the destination`()
    {
        // GIVEN a transfer from checking, asking for the destination
        viewModel.open(listOf(checking, savings), preselectedAccountId = checking.id)
        viewModel.update(form!!.withType(TransactionFormType.TRANSFER))
        viewModel.askToCreateAccount(AccountField.DESTINATION, listOf(checking, savings))
        val created = anAccount()

        // WHEN
        viewModel.accountsChanged(listOf(checking, savings, created))

        // THEN the source is untouched
        assertThat(form!!.toAccountId).isEqualTo(created.id)
        assertThat(form!!.accountId).isEqualTo(checking.id)
    }

    @Test
    fun `nothing changes while no new account has appeared`()
    {
        // GIVEN the user asked, then backed out of the account form
        viewModel.open(listOf(checking, savings), preselectedAccountId = checking.id)
        viewModel.askToCreateAccount(AccountField.SOURCE, listOf(checking, savings))

        // WHEN the accounts are read again, unchanged
        viewModel.accountsChanged(listOf(checking, savings))

        // THEN
        assertThat(form!!.accountId).isEqualTo(checking.id)
    }

    @Test
    fun `a new archived account is not chosen, it takes no transaction`()
    {
        // GIVEN
        viewModel.open(listOf(checking, savings), preselectedAccountId = checking.id)
        viewModel.askToCreateAccount(AccountField.SOURCE, listOf(checking, savings))

        // WHEN
        viewModel.accountsChanged(listOf(checking, savings, archived))

        // THEN
        assertThat(form!!.accountId).isEqualTo(checking.id)
    }

    @Test
    fun `an account that appears without having been asked for does not change the choice`()
    {
        // GIVEN
        viewModel.open(listOf(checking, savings), preselectedAccountId = checking.id)

        // WHEN
        viewModel.accountsChanged(listOf(checking, savings, anAccount()))

        // THEN
        assertThat(form!!.accountId).isEqualTo(checking.id)
    }

    @Test
    fun `closing the form forgets what was asked`()
    {
        // GIVEN a request left over from a form that was closed
        viewModel.open(listOf(checking, savings), preselectedAccountId = null)
        viewModel.askToCreateAccount(AccountField.SOURCE, listOf(checking, savings))
        viewModel.close()
        viewModel.open(listOf(checking, savings), preselectedAccountId = null)

        // WHEN an account appears in the new form
        viewModel.accountsChanged(listOf(checking, savings, anAccount()))

        // THEN it is not chosen for a request the user no longer has
        assertThat(form!!.accountId).isNull()
    }

    @Test
    fun `the request is used once`()
    {
        // GIVEN one account created for the form
        viewModel.open(listOf(checking, savings), preselectedAccountId = null)
        viewModel.askToCreateAccount(AccountField.SOURCE, listOf(checking, savings))
        val first = anAccount()
        viewModel.accountsChanged(listOf(checking, savings, first))
        viewModel.update(form!!.copy(accountId = savings.id))

        // WHEN another account appears later, on its own
        viewModel.accountsChanged(listOf(checking, savings, first, anAccount()))

        // THEN the user's later choice stands
        assertThat(form!!.accountId).isEqualTo(savings.id)
    }

    @Test
    fun `an expense on a CFA franc account is saved as a count of francs`()
    {
        // GIVEN
        val francs = anAccount(currency = AccountCurrency.XOF)
        viewModel.open(listOf(francs), preselectedAccountId = francs.id)
        viewModel.update(form!!.copy(amountText = "1500", title = "Marché"))

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(recordTransaction.commands.single().amount).isEqualTo(Money(1_500))
    }

    @Test
    fun `an expense on a dollar account keeps its cents`()
    {
        // GIVEN
        val dollars = anAccount(currency = AccountCurrency.USD)
        viewModel.open(listOf(dollars), preselectedAccountId = dollars.id)
        viewModel.update(form!!.copy(amountText = "12,50", title = "Café"))

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(recordTransaction.commands.single().amount).isEqualTo(Money(1_250))
    }

    @Test
    fun `a decimal amount on a CFA franc account is refused and nothing is saved`()
    {
        // GIVEN
        val francs = anAccount(currency = AccountCurrency.XOF)
        viewModel.open(listOf(francs), preselectedAccountId = francs.id)
        viewModel.update(form!!.copy(amountText = "12,50", title = "Marché"))

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(recordTransaction.commands).isEmpty()
        assertThat(viewModel.uiState.value.showErrors).isTrue()
    }

    @Test
    fun `the amount follows the account chosen after the form was opened`()
    {
        // GIVEN a form opened with a euro account, then an account in francs picked
        val francs = anAccount(currency = AccountCurrency.XOF)
        viewModel.open(listOf(checking, francs), preselectedAccountId = checking.id)
        viewModel.update(form!!.copy(accountId = francs.id, amountText = "1500", title = "Marché"))

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(recordTransaction.commands.single().amount).isEqualTo(Money(1_500))
    }

    private fun openATransfer(from: Account, to: Account)
    {
        viewModel.open(listOf(from, to), preselectedAccountId = from.id)
        viewModel.update(
            form!!.withType(TransactionFormType.TRANSFER).copy(toAccountId = to.id, amountText = "100", title = "Change")
        )
    }

    @Test
    fun `a transfer between two currencies carries the amount received that was typed`()
    {
        // GIVEN 100,00 EUR sent to a dollar account, and what the bank gave typed in
        val dollars = anAccount(currency = AccountCurrency.USD)
        openATransfer(checking, dollars)
        viewModel.update(form!!.withDestinationAmount("109,50", fractionDigits = 2))

        // WHEN
        viewModel.submit()

        // THEN
        val command = recordTransfer.commands.single()
        assertThat(command.amount).isEqualTo(Money(10_000))
        assertThat(command.destinationAmount).isEqualTo(Money(10_950))
    }

    @Test
    fun `an amount received in CFA francs is read as whole francs`()
    {
        // GIVEN
        val francs = anAccount(currency = AccountCurrency.XOF)
        openATransfer(checking, francs)
        viewModel.update(form!!.withDestinationAmount("65000", fractionDigits = 0))

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(recordTransfer.commands.single().destinationAmount).isEqualTo(Money(65_000))
    }

    @Test
    fun `a transfer between two currencies with no amount typed leaves it to the exchange rates`()
    {
        // GIVEN
        val dollars = anAccount(currency = AccountCurrency.USD)
        openATransfer(checking, dollars)

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(recordTransfer.commands.single().destinationAmount).isNull()
    }

    @Test
    fun `an amount left in the field is ignored when both accounts are in the same currency`()
    {
        // GIVEN a transfer that was between two currencies, then the destination changed to a euro account
        val dollars = anAccount(currency = AccountCurrency.USD)
        viewModel.open(listOf(checking, savings, dollars), preselectedAccountId = checking.id)
        viewModel.update(
            form!!.withType(TransactionFormType.TRANSFER)
                .copy(toAccountId = dollars.id, amountText = "100", title = "Change")
                .withDestinationAmount("109,50", fractionDigits = 2)
        )
        viewModel.update(form!!.copy(toAccountId = savings.id))

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(recordTransfer.commands.single().destinationAmount).isNull()
    }

    @Test
    fun `an invalid amount received keeps the form open and says so`()
    {
        // GIVEN
        val dollars = anAccount(currency = AccountCurrency.USD)
        openATransfer(checking, dollars)
        viewModel.update(form!!.copy(destinationAmountText = "0"))

        // WHEN
        viewModel.submit()

        // THEN
        assertThat(recordTransfer.commands).isEmpty()
        assertThat(viewModel.uiState.value.showErrors).isTrue()
        assertThat(form).isNotNull()
    }

    @Test
    fun `a transfer that needs a rate nobody has is explained on screen`()
    {
        // GIVEN the use case cannot convert: no amount typed, and no rate for the currency
        val canadian = anAccount(currency = AccountCurrency.CAD)
        openATransfer(checking, canadian)
        recordTransfer.failWith = com.kyovo.cents.domain.exception.ExchangeRateUnavailableException()

        // WHEN
        viewModel.submit()

        // THEN the sheet stays open and asks for the amount received
        assertThat(viewModel.uiState.value.failure).isEqualTo(SubmitFailure.RATE_UNAVAILABLE)
        assertThat(form).isNotNull()
    }

    @Test
    fun `editing a transaction on a CFA franc account shows its amount as a whole number`()
    {
        // GIVEN
        val francs = anAccount(currency = AccountCurrency.XOF)
        val francExpense = Transaction.recorded(
            id = TransactionId(UUID.randomUUID()),
            accountId = francs.id,
            amount = Money(1_500),
            title = TransactionTitle("Marché"),
            category = RecordableTransactionCategory.EXPENSE,
            subcategory = null,
            description = null,
            date = NOW.minusSeconds(3600),
        )

        // WHEN
        viewModel.openForEdit(francExpense, subcategory = null, project = null, accounts = listOf(francs))

        // THEN
        assertThat(form!!.amountText).isEqualTo("1500")
    }

    @Test
    fun `the deletion question words the amount in the account's currency`()
    {
        // GIVEN
        val francs = anAccount(currency = AccountCurrency.XOF)
        val francExpense = Transaction.recorded(
            id = TransactionId(UUID.randomUUID()),
            accountId = francs.id,
            amount = Money(1_500),
            title = TransactionTitle("Marché"),
            category = RecordableTransactionCategory.EXPENSE,
            subcategory = null,
            description = null,
            date = NOW.minusSeconds(3600),
        )
        viewModel.openForEdit(francExpense, subcategory = null, project = null, accounts = listOf(francs))

        // WHEN
        viewModel.askToDelete()

        // THEN
        assertThat(viewModel.uiState.value.confirmingDelete)
            .isEqualTo(TransactionToDelete("Marché", -1_500, AccountCurrency.XOF))
    }
}
