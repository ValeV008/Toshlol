@file:Suppress("ktlint:standard:no-unit-return")

package com.toshlol.personalfinance.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.toshlol.personalfinance.data.Account
import com.toshlol.personalfinance.data.AppPreferences
import com.toshlol.personalfinance.data.BudgetRepository
import com.toshlol.personalfinance.data.CategoryBudget
import com.toshlol.personalfinance.data.CategoryDraft
import com.toshlol.personalfinance.data.CategoryTagRepository
import com.toshlol.personalfinance.data.CategoryTagSnapshot
import com.toshlol.personalfinance.data.FinanceCategory
import com.toshlol.personalfinance.data.FinanceTag
import com.toshlol.personalfinance.data.FinanceTransaction
import com.toshlol.personalfinance.data.FinanceTransfer
import com.toshlol.personalfinance.data.MonthlyOverview
import com.toshlol.personalfinance.data.RecurringBudgetDraft
import com.toshlol.personalfinance.data.RecurringBudgetProgress
import com.toshlol.personalfinance.data.RecurringBudgetRepository
import com.toshlol.personalfinance.data.RecurringBudgetRestrictions
import com.toshlol.personalfinance.data.SplitTotalOverflowException
import com.toshlol.personalfinance.data.StaleTransactionSplitException
import com.toshlol.personalfinance.data.TagDraft
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.data.TransactionDraft
import com.toshlol.personalfinance.data.TransactionRepository
import com.toshlol.personalfinance.data.TransactionSplitDraft
import com.toshlol.personalfinance.data.TransactionSplitPartDraft
import com.toshlol.personalfinance.data.TransactionUnsplitContext
import com.toshlol.personalfinance.data.TransactionUnsplitDraft
import com.toshlol.personalfinance.data.TransferDraft
import com.toshlol.personalfinance.data.filterCompatibleTagIds
import com.toshlol.personalfinance.data.projectMonthlyOverview
import com.toshlol.personalfinance.data.sumSplitAmounts
import com.toshlol.personalfinance.domain.AccountDetailsDraft
import com.toshlol.personalfinance.domain.AccountManagement
import com.toshlol.personalfinance.domain.FirstRunSetup
import com.toshlol.personalfinance.domain.NewAccountDraft
import com.toshlol.personalfinance.domain.TransferManagement
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import java.util.Currency

data class SplitPartUiState(
    val amount: String = "",
    val categoryId: String? = null,
    val tagIds: Set<String> = emptySet(),
    val note: String = "",
)

enum class SplitEditField { AMOUNT, ACCOUNT, DATE }

data class BudgetEditorScope(
    val accountIds: Set<String> = emptySet(),
    val restrictions: RecurringBudgetRestrictions = RecurringBudgetRestrictions(),
)

data class TransactionsUiState(
    val isLoaded: Boolean = false,
    val currency: String = "EUR",
    val accountId: String = "",
    val accountName: String = "",
    val editingAccountId: String? = null,
    val isAccountEditorVisible: Boolean = false,
    val accountNameDraft: String = "",
    val openingBalanceAmount: String = "0.00",
    val openingBalanceDate: String = LocalDate.now().toString(),
    val newAccountName: String = "",
    val accountTypeDraft: com.toshlol.personalfinance.data.AccountType = com.toshlol.personalfinance.data.AccountType.BANK,
    val newAccountOpeningBalance: String = "0.00",
    val newAccountOpeningDate: String = LocalDate.now().toString(),
    val accounts: List<Account> = emptyList(),
    val transactions: List<FinanceTransaction> = emptyList(),
    val transfers: List<FinanceTransfer> = emptyList(),
    val isTransferFormVisible: Boolean = false,
    val editingTransferId: String? = null,
    val transferSourceAccountId: String? = null,
    val transferDestinationAccountId: String? = null,
    val transferPicker: TransferPicker? = null,
    val pendingTransferDeleteId: String? = null,
    val categories: List<FinanceCategory> = emptyList(),
    val tags: List<FinanceTag> = emptyList(),
    val splitOriginal: FinanceTransaction? = null,
    val splitParts: List<SplitPartUiState> = emptyList(),
    val isFormVisible: Boolean = false,
    val transactionPicker: String? = null,
    val isNoteEditorVisible: Boolean = false,
    val isDiscardConfirmationVisible: Boolean = false,
    val isFormDirty: Boolean = false,
    val editingId: String? = null,
    val editingSplitPart: FinanceTransaction? = null,
    val unsplitDraft: TransactionUnsplitDraft? = null,
    val splitEditErrorField: SplitEditField? = null,
    val amount: String = "",
    val transactionAccountId: String? = null,
    val direction: TransactionDirection = TransactionDirection.EXPENSE,
    val date: String = LocalDate.now().toString(),
    val note: String = "",
    val categoryId: String? = null,
    val tagIds: Set<String> = emptySet(),
    val error: String? = null,
    val isSaving: Boolean = false,
    val pendingDelete: FinanceTransaction? = null,
    val isOrganizerVisible: Boolean = false,
    val categoryName: String = "",
    val categoryDirection: TransactionDirection = TransactionDirection.EXPENSE,
    val editingCategoryId: String? = null,
    val tagName: String = "",
    val tagCategoryId: String? = null,
    val editingTagId: String? = null,
    val isBudgetsVisible: Boolean = false,
    val isBudgetEditorVisible: Boolean = false,
    val budgets: List<CategoryBudget> = emptyList(),
    val recurringBudgets: List<RecurringBudgetProgress> = emptyList(),
    val budgetMonth: String =
        java.time.YearMonth
            .now()
            .toString(),
    val editingBudgetId: String? = null,
    val budgetName: String = "",
    val budgetAmount: String = "",
    val budgetScope: BudgetEditorScope = BudgetEditorScope(),
    val selectedMonth: String = YearMonth.now().toString(),
    val selectedOverviewAccountIds: Set<String> = emptySet(),
    val accountDisplayOrder: List<String> = emptyList(),
    val isAccountDrawerOpen: Boolean = false,
    val selectedAccountId: String? = null,
    val selectedCategoryId: String? = null,
    val selectedTagId: String? = null,
    val selectedArea: String = "Overview",
    val accountHistoryAccountId: String? = null,
) {
    val monthlyOverview: MonthlyOverview
        get() =
            projectMonthlyOverview(
                runCatching { YearMonth.parse(selectedMonth) }.getOrDefault(YearMonth.now()),
                accounts,
                transactions,
                transfers,
                selectedOverviewAccountIds,
            )
}

enum class TransferPicker {
    FROM_ACCOUNT,
    TO_ACCOUNT,
    DATE,
}

enum class TransferAccountEndpoint(
    val label: String,
    val fieldTag: String,
    val pickerTag: String,
    val accountTagPrefix: String,
) {
    FROM("From", "transfer-from-account", "transfer-from-picker", "transfer-source"),
    TO("To", "transfer-to-account", "transfer-to-picker", "transfer-destination"),
}

class TransactionsViewModel(
    private val repository: TransactionRepository,
    private val firstRunSetup: FirstRunSetup,
    private val accountManagement: AccountManagement,
    private val categoryTagRepository: CategoryTagRepository,
    private val budgetRepository: BudgetRepository,
    private val recurringBudgetRepository: RecurringBudgetRepository,
    private val transferManagement: TransferManagement,
    private val preferences: AppPreferences,
) : ViewModel() {
    private val mutableUiState: MutableStateFlow<TransactionsUiState> = MutableStateFlow(TransactionsUiState())
    val uiState = mutableUiState.asStateFlow()

    @Suppress("ktlint:standard:no-unit-return")
    fun refresh(): Unit {
        viewModelScope.launch {
            try {
                val setup: com.toshlol.personalfinance.data.FirstRunSnapshot = firstRunSetup.loadSetup()
                val account: Account? = setup.accounts.firstOrNull { !it.isArchived }
                val currency: String = setup.currency
                val transactions: List<FinanceTransaction> = repository.loadTransactions()
                val organization: com.toshlol.personalfinance.data.CategoryTagSnapshot = categoryTagRepository.load()
                val budgets: List<CategoryBudget> = budgetRepository.load()
                val accounts: List<Account> = setup.accounts
                val transfers: List<FinanceTransfer> = transferManagement.loadTransfers()
                val selectedMonth: YearMonth = runCatching { YearMonth.parse(uiState.value.selectedMonth) }.getOrDefault(YearMonth.now())
                val recurringBudgets: List<RecurringBudgetProgress> = recurringBudgetRepository.load(selectedMonth)
                val savedSelectedAccountIds: Set<String> = preferences.loadOverviewAccountIds()
                val savedAccountDisplayOrder: List<String> = preferences.loadAccountDisplayOrder()
                val accountDisplayOrder: List<String> = appendMissingAccountIds(savedAccountDisplayOrder, accounts)
                if (accountDisplayOrder != savedAccountDisplayOrder) preferences.saveAccountDisplayOrder(accountDisplayOrder)
                val activeAccountIds: Set<String> = accounts.filterNot(Account::isArchived).map(Account::id).toSet()
                val selectedAccountIds: Set<String> = savedSelectedAccountIds.intersect(activeAccountIds)
                if (selectedAccountIds != savedSelectedAccountIds) preferences.saveOverviewAccountIds(selectedAccountIds)
                val lastTransactionAccountId: String? = preferences.loadLastTransactionAccountId()
                mutableUiState.value =
                    uiState.value.copy(
                        accountId = account?.id.orEmpty(),
                        accountName = account?.name.orEmpty(),
                        editingAccountId = accounts.firstOrNull { !it.isArchived }?.id,
                        accountNameDraft = account?.name.orEmpty(),
                        openingBalanceAmount = formatAmount(accounts.firstOrNull { !it.isArchived }?.openingBalanceMinor ?: 0L, currency),
                        openingBalanceDate =
                            accounts.firstOrNull { !it.isArchived }?.openingBalanceDate?.let { LocalDate.ofEpochDay(it).toString() }
                                ?: LocalDate.now().toString(),
                        isLoaded = true,
                        currency = currency,
                        transactions = transactions,
                        categories = organization.categories,
                        tags = organization.tags,
                        budgets = budgets,
                        recurringBudgets = recurringBudgets,
                        accounts = accounts,
                        transfers = transfers,
                        selectedOverviewAccountIds = selectedAccountIds,
                        accountDisplayOrder = accountDisplayOrder,
                        transactionAccountId =
                            lastTransactionAccountId?.takeIf { id -> accounts.any { it.id == id && !it.isArchived } }
                                ?: accounts.firstOrNull { !it.isArchived }?.id,
                    )
            } catch (
                exception: IOException,
            ) {
                mutableUiState.value =
                    uiState.value.copy(isLoaded = true, error = "Could not load transactions.")
            }
        }
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun selectArea(area: String): Unit {
        mutableUiState.value =
            uiState.value.copy(
                selectedArea = area,
                accountHistoryAccountId = null,
                isAccountEditorVisible = false,
                isOrganizerVisible = false,
                error = uiState.value.error.takeUnless { uiState.value.isOrganizerVisible },
            )
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun openAccountHistory(id: String): Unit {
        if (uiState.value.accounts.none { it.id == id }) return
        mutableUiState.value = uiState.value.copy(accountHistoryAccountId = id)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun closeAccountHistory(): Unit {
        mutableUiState.value = uiState.value.copy(accountHistoryAccountId = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun showAccountEditor(id: String): Unit {
        selectAccountForEditing(id)
        mutableUiState.value = uiState.value.copy(isAccountEditorVisible = true)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun beginCreateAccount(): Unit {
        mutableUiState.value =
            uiState.value.copy(
                isAccountEditorVisible = true,
                editingAccountId = null,
                newAccountName = "",
                accountTypeDraft = com.toshlol.personalfinance.data.AccountType.BANK,
                newAccountOpeningBalance = "0.00",
                newAccountOpeningDate = LocalDate.now().toString(),
                error = null,
            )
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun closeAccountEditor(): Unit {
        mutableUiState.value = uiState.value.copy(isAccountEditorVisible = false, error = null)
    }

    fun updateSelectedMonth(value: String) {
        mutableUiState.value = uiState.value.copy(selectedMonth = value, budgetMonth = value)
        loadRecurringBudgets(value, isBudgetMonth = false)
    }

    fun toggleOverviewAccount(id: String) {
        val state: TransactionsUiState = uiState.value
        if (state.accounts.none { it.id == id && !it.isArchived }) return
        val selectedAccountIds: Set<String> = state.selectedOverviewAccountIds
        val updatedAccountIds: Set<String> = if (id in selectedAccountIds) selectedAccountIds - id else selectedAccountIds + id
        mutableUiState.value = uiState.value.copy(selectedOverviewAccountIds = updatedAccountIds)
        viewModelScope.launch { preferences.saveOverviewAccountIds(updatedAccountIds) }
    }

    fun toggleAllOverviewAccounts() {
        val state: TransactionsUiState = uiState.value
        val activeAccountIds: Set<String> =
            state.accounts
                .filterNot(Account::isArchived)
                .map(Account::id)
                .toSet()
        val selectedAccountIds: Set<String> =
            if (activeAccountIds.isNotEmpty() && activeAccountIds.all { it in state.selectedOverviewAccountIds }) {
                emptySet()
            } else {
                activeAccountIds
            }
        mutableUiState.value = state.copy(selectedOverviewAccountIds = selectedAccountIds)
        viewModelScope.launch { preferences.saveOverviewAccountIds(selectedAccountIds) }
    }

    fun updateAccountDisplayOrder(accountIds: List<String>): Unit {
        val state: TransactionsUiState = uiState.value
        val updatedOrder: List<String> = appendMissingAccountIds(accountIds, state.accounts)
        if (updatedOrder == state.accountDisplayOrder) return
        mutableUiState.value = state.copy(accountDisplayOrder = updatedOrder)
        viewModelScope.launch { preferences.saveAccountDisplayOrder(updatedOrder) }
    }

    fun setAccountDrawerOpen(isOpen: Boolean) {
        mutableUiState.value = uiState.value.copy(isAccountDrawerOpen = isOpen)
    }

    fun updateSelectedAccount(id: String?) {
        mutableUiState.value = uiState.value.copy(selectedAccountId = id)
    }

    fun updateSelectedCategory(id: String?) {
        mutableUiState.value = uiState.value.copy(selectedCategoryId = id)
    }

    fun updateSelectedTag(id: String?) {
        mutableUiState.value = uiState.value.copy(selectedTagId = id)
    }

    fun beginCreate(direction: TransactionDirection) {
        val state: TransactionsUiState = uiState.value
        val activeAccountIds: Set<String> =
            state.accounts
                .filterNot(Account::isArchived)
                .map(Account::id)
                .toSet()
        val selectedAccountId: String? =
            state.transactionAccountId?.takeIf { it in activeAccountIds }
                ?: state.accounts.firstOrNull { !it.isArchived }?.id
        mutableUiState.value =
            state.copy(
                isFormVisible = true,
                transactionPicker = null,
                isNoteEditorVisible = false,
                isDiscardConfirmationVisible = false,
                isFormDirty = false,
                editingId = null,
                editingSplitPart = null,
                splitEditErrorField = null,
                amount = "",
                direction = direction,
                date = LocalDate.now().toString(),
                note = "",
                categoryId = null,
                tagIds = emptySet(),
                transactionAccountId = selectedAccountId,
                error = null,
            )
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun beginTransfer(): Unit {
        mutableUiState.value =
            uiState.value.copy(
                isTransferFormVisible = true,
                editingTransferId = null,
                amount = "",
                date = LocalDate.now().toString(),
                transferSourceAccountId = null,
                transferDestinationAccountId = null,
                transferPicker = null,
                error = null,
            )
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun beginEditTransfer(transfer: FinanceTransfer): Unit {
        val state: TransactionsUiState = uiState.value
        val isSourceEditable: Boolean = state.accounts.any { it.id == transfer.sourceAccountId && !it.isArchived }
        val isDestinationEditable: Boolean = state.accounts.any { it.id == transfer.destinationAccountId && !it.isArchived }
        if (!isSourceEditable || !isDestinationEditable) return
        val fractionDigits: Int = fractionDigits(state.currency)
        mutableUiState.value =
            state.copy(
                isTransferFormVisible = true,
                editingTransferId = transfer.id,
                amount =
                    java.math.BigDecimal
                        .valueOf(transfer.amountMinor, fractionDigits)
                        .toPlainString(),
                date = LocalDate.ofEpochDay(transfer.date).toString(),
                transferSourceAccountId = transfer.sourceAccountId,
                transferDestinationAccountId = transfer.destinationAccountId,
                transferPicker = null,
                error = null,
            )
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun closeTransferForm(): Unit {
        mutableUiState.value = uiState.value.copy(isTransferFormVisible = false, transferPicker = null, error = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun openTransferPicker(picker: TransferPicker): Unit {
        mutableUiState.value = uiState.value.copy(transferPicker = picker)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun closeTransferPicker(): Unit {
        mutableUiState.value = uiState.value.copy(transferPicker = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun selectTransferSource(id: String): Unit {
        mutableUiState.value = uiState.value.copy(transferSourceAccountId = id, transferPicker = null, error = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun selectTransferDestination(id: String): Unit {
        mutableUiState.value = uiState.value.copy(transferDestinationAccountId = id, transferPicker = null, error = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun saveTransfer(): Unit {
        val state: TransactionsUiState = uiState.value
        val amountMinor: Long? =
            state.amount
                .toBigDecimalOrNull()
                ?.movePointRight(fractionDigits(state.currency))
                ?.longValueExactOrNull()
        val localDate: LocalDate? = runCatching { LocalDate.parse(state.date) }.getOrNull()
        val activeAccountIds: Set<String> =
            state.accounts
                .filterNot { it.isArchived }
                .map { it.id }
                .toSet()
        val sourceId: String? = state.transferSourceAccountId?.takeIf { it in activeAccountIds }
        val destinationId: String? = state.transferDestinationAccountId?.takeIf { it in activeAccountIds }
        if (amountMinor == null || amountMinor <= 0 || localDate == null) {
            mutableUiState.value = state.copy(error = "Enter a positive amount and a valid date.")
            return
        }
        if (sourceId == null || destinationId == null || sourceId == destinationId) {
            mutableUiState.value = state.copy(error = "Choose two different Accounts.")
            return
        }
        viewModelScope.launch {
            try {
                val transfers: List<FinanceTransfer> =
                    transferManagement.saveTransfer(
                        TransferDraft(state.editingTransferId, sourceId, destinationId, amountMinor, localDate.toEpochDay()),
                    )
                mutableUiState.value =
                    uiState.value.copy(
                        transfers = transfers,
                        accounts = accountManagement.loadAccounts(),
                        isTransferFormVisible = false,
                        error = null,
                    )
            } catch (exception: Exception) {
                mutableUiState.value = uiState.value.copy(error = exception.message ?: "Could not save Transfer.")
            }
        }
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun requestDeleteTransfer(id: String): Unit {
        mutableUiState.value = uiState.value.copy(pendingTransferDeleteId = id)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun cancelDeleteTransfer(): Unit {
        mutableUiState.value = uiState.value.copy(pendingTransferDeleteId = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun confirmDeleteTransfer(): Unit {
        val id: String = uiState.value.pendingTransferDeleteId ?: return
        viewModelScope.launch {
            try {
                val transfers: List<FinanceTransfer> = transferManagement.deleteTransfer(id)
                mutableUiState.value =
                    uiState.value.copy(
                        transfers = transfers,
                        accounts = accountManagement.loadAccounts(),
                        pendingTransferDeleteId = null,
                        isTransferFormVisible = false,
                    )
            } catch (exception: IOException) {
                mutableUiState.value = uiState.value.copy(pendingTransferDeleteId = null, error = "Could not delete Transfer.")
            }
        }
    }

    fun beginSplit(transaction: FinanceTransaction): Unit {
        if (transaction.splitGroupId != null || uiState.value.accounts.none { it.id == transaction.accountId && !it.isArchived }) return
        mutableUiState.value =
            uiState.value.copy(
                splitOriginal = transaction,
                splitParts = listOf(SplitPartUiState(), SplitPartUiState()),
                isFormDirty = false,
                isDiscardConfirmationVisible = false,
                error = null,
            )
    }

    fun updateSplitPart(
        index: Int,
        part: SplitPartUiState,
    ): Unit {
        mutableUiState.value =
            uiState.value.copy(
                splitParts = uiState.value.splitParts.mapIndexed { partIndex, existing -> if (partIndex == index) part else existing },
                isFormDirty = true,
                error = null,
            )
    }

    fun addSplitPart(): Unit {
        mutableUiState.value =
            uiState.value.copy(splitParts = uiState.value.splitParts + SplitPartUiState(), isFormDirty = true, error = null)
    }

    fun removeSplitPart(index: Int): Unit {
        mutableUiState.value =
            uiState.value.copy(
                splitParts = uiState.value.splitParts.filterIndexed { partIndex, _ -> partIndex != index },
                isFormDirty = true,
                error = null,
            )
    }

    fun saveSplit(): Unit {
        val state: TransactionsUiState = uiState.value
        val original: FinanceTransaction = state.splitOriginal ?: return
        val parts: List<TransactionSplitPartDraft> =
            state.splitParts.map { part ->
                TransactionSplitPartDraft(
                    part.amount
                        .toBigDecimalOrNull()
                        ?.movePointRight(fractionDigits(state.currency))
                        ?.longValueExactOrNull(),
                    part.categoryId,
                    part.tagIds,
                    part.note,
                )
            }
        mutableUiState.value = state.copy(isSaving = true, error = null)
        viewModelScope.launch {
            try {
                val transactions: List<FinanceTransaction> =
                    repository.createSplit(
                        TransactionSplitDraft(original.id, original.updatedAt, parts),
                    )
                mutableUiState.value =
                    uiState.value.copy(
                        transactions = transactions,
                        splitOriginal = null,
                        splitParts = emptyList(),
                        isFormDirty = false,
                        isSaving = false,
                    )
                refresh()
            } catch (exception: IllegalArgumentException) {
                mutableUiState.value =
                    uiState.value.copy(isSaving = false, error = exception.message ?: "Check every part amount and classification.")
            } catch (exception: ArithmeticException) {
                mutableUiState.value = uiState.value.copy(isSaving = false, error = "Parts must total the original amount exactly.")
            } catch (exception: IOException) {
                mutableUiState.value =
                    uiState.value.copy(isSaving = false, error = "Could not save split. Your original Transaction is unchanged.")
            }
        }
    }

    fun beginEdit(transaction: FinanceTransaction) {
        if (uiState.value.accounts.none { it.id == transaction.accountId && !it.isArchived }) return
        mutableUiState.value = createTransactionEditorState(transaction)
    }

    fun beginUnsplit(transaction: FinanceTransaction): Unit {
        val state: TransactionsUiState = uiState.value
        val groupId: String = transaction.splitGroupId ?: return
        if (state.accounts.none { it.id == transaction.accountId && !it.isArchived }) return
        val parts: List<FinanceTransaction> = state.transactions.filter { it.splitGroupId == groupId }
        if (parts.size < 2 || parts.none { it.id == transaction.id }) return
        val total: Long = sumSplitAmounts(parts, FinanceTransaction::amountMinor)
        mutableUiState.value =
            createTransactionEditorState(transaction)
                .copy(
                    editingSplitPart = null,
                    amount = formatAmount(total, state.currency),
                    categoryId = null,
                    tagIds = emptySet(),
                    note = "",
                    unsplitDraft =
                        TransactionUnsplitDraft(
                            transaction.id,
                            groupId,
                            parts.associate { it.id to it.updatedAt },
                            TransactionUnsplitContext(transaction.accountId, transaction.date, transaction.direction, total),
                        ),
                )
    }

    private fun createTransactionEditorState(transaction: FinanceTransaction): TransactionsUiState =
        uiState.value.copy(
            isFormVisible = true,
            transactionPicker = null,
            isNoteEditorVisible = false,
            isDiscardConfirmationVisible = false,
            isFormDirty = false,
            editingId = transaction.id,
            editingSplitPart = transaction.takeIf { it.splitGroupId != null },
            unsplitDraft = null,
            splitEditErrorField = null,
            amount =
                java.math.BigDecimal
                    .valueOf(transaction.amountMinor, fractionDigits(uiState.value.currency))
                    .toPlainString(),
            direction = transaction.direction,
            date = LocalDate.ofEpochDay(transaction.date).toString(),
            note = transaction.note.orEmpty(),
            categoryId = transaction.categoryId,
            tagIds = transaction.tagIds.toSet(),
            transactionAccountId = transaction.accountId,
            error = null,
        )

    fun closeForm() {
        val state: TransactionsUiState = uiState.value
        if (state.isSaving) return
        if (state.isFormDirty) {
            mutableUiState.value = state.copy(isDiscardConfirmationVisible = true, transactionPicker = null, isNoteEditorVisible = false)
            return
        }
        discardForm()
    }

    fun cancelDiscardForm() {
        mutableUiState.value = uiState.value.copy(isDiscardConfirmationVisible = false)
    }

    fun discardForm() {
        if (uiState.value.isSaving) return
        mutableUiState.value =
            uiState.value.copy(
                isFormVisible = false,
                unsplitDraft = null,
                splitOriginal = null,
                splitParts = emptyList(),
                transactionPicker = null,
                isNoteEditorVisible = false,
                isDiscardConfirmationVisible = false,
                isFormDirty = false,
                error = null,
            )
    }

    fun openTransactionPicker(picker: String) {
        if (uiState.value.isSaving) return
        if (picker == "Note") {
            mutableUiState.value = uiState.value.copy(isNoteEditorVisible = true)
            return
        }
        mutableUiState.value = uiState.value.copy(transactionPicker = picker)
    }

    fun closeTransactionPicker() {
        mutableUiState.value = uiState.value.copy(transactionPicker = null)
    }

    fun closeNoteEditor() {
        mutableUiState.value = uiState.value.copy(isNoteEditorVisible = false)
    }

    fun updateAmount(value: String) {
        val state: TransactionsUiState = uiState.value
        mutableUiState.value = state.copy(amount = value, isFormDirty = state.isFormDirty || value != state.amount, error = null)
    }

    fun updateTransactionAccount(id: String) {
        val state: TransactionsUiState = uiState.value
        mutableUiState.value =
            state.copy(transactionAccountId = id, isFormDirty = state.isFormDirty || id != state.transactionAccountId, error = null)
    }

    fun updateDate(value: String) {
        val state: TransactionsUiState = uiState.value
        mutableUiState.value = state.copy(date = value, isFormDirty = state.isFormDirty || value != state.date, error = null)
    }

    fun updateNote(value: String) {
        val state: TransactionsUiState = uiState.value
        mutableUiState.value = state.copy(note = value, isFormDirty = state.isFormDirty || value != state.note, error = null)
    }

    fun updateCategory(value: String?) {
        val state: TransactionsUiState = uiState.value
        mutableUiState.value =
            state.copy(
                categoryId = value,
                tagIds = filterCompatibleTagIds(state.tagIds, state.tags, value),
                isFormDirty = state.isFormDirty || value != state.categoryId,
                transactionPicker = null,
                error = null,
            )
    }

    fun toggleTag(id: String) {
        val state: TransactionsUiState = uiState.value
        val selected: Set<String> = state.tagIds
        mutableUiState.value = state.copy(tagIds = if (id in selected) selected - id else selected + id, isFormDirty = true, error = null)
    }

    fun showOrganizer() {
        mutableUiState.value = uiState.value.copy(isOrganizerVisible = true, error = null)
    }

    fun clearClassificationError(): Unit {
        mutableUiState.value = uiState.value.copy(error = null)
    }

    fun updateAccountName(value: String) {
        mutableUiState.value = uiState.value.copy(accountNameDraft = value, error = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun selectAccountForEditing(id: String): Unit {
        val state: TransactionsUiState = uiState.value
        val account: Account = state.accounts.firstOrNull { it.id == id } ?: return
        mutableUiState.value =
            state.copy(
                editingAccountId = account.id,
                accountNameDraft = account.name,
                accountTypeDraft = account.type,
                openingBalanceAmount = formatAmount(account.openingBalanceMinor, state.currency),
                openingBalanceDate = LocalDate.ofEpochDay(account.openingBalanceDate).toString(),
                error = null,
            )
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun saveAccountDetails(): Unit {
        val state: TransactionsUiState = uiState.value
        mutableUiState.value = state.copy(isSaving = true, error = null)
        viewModelScope.launch {
            try {
                val openingMinor: Long? = parseAmount(state.openingBalanceAmount, state.currency)
                val openingDate: LocalDate? = runCatching { LocalDate.parse(state.openingBalanceDate) }.getOrNull()
                require(openingMinor != null && openingDate != null) { "Enter a valid opening balance and date." }
                val accountId: String = state.editingAccountId ?: state.accountId
                val account: Account =
                    accountManagement.saveDetails(
                        AccountDetailsDraft(
                            accountId,
                            state.accountNameDraft,
                            state.accountTypeDraft,
                            openingMinor,
                            openingDate.toEpochDay(),
                        ),
                    )
                val transactions: List<FinanceTransaction> = repository.loadTransactions()
                val accounts: List<Account> = accountManagement.loadAccounts()
                val transfers: List<FinanceTransfer> = transferManagement.loadTransfers()
                val primaryAccountName: String = accounts.firstOrNull { it.id == state.accountId }?.name ?: state.accountName
                mutableUiState.value =
                    uiState.value.copy(
                        accountName = primaryAccountName,
                        editingAccountId = account.id,
                        accountNameDraft = account.name,
                        accountTypeDraft = account.type,
                        openingBalanceAmount = formatAmount(account.openingBalanceMinor, state.currency),
                        openingBalanceDate = LocalDate.ofEpochDay(account.openingBalanceDate).toString(),
                        accounts = accounts,
                        transactions = transactions,
                        transfers = transfers,
                        isAccountEditorVisible = false,
                        isSaving = false,
                        error = null,
                    )
            } catch (exception: IllegalArgumentException) {
                mutableUiState.value = uiState.value.copy(isSaving = false, error = exception.message ?: "Could not save Account details.")
            } catch (exception: IOException) {
                mutableUiState.value = uiState.value.copy(isSaving = false, error = "Could not save Account details.")
            }
        }
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun updateOpeningBalanceAmount(value: String): Unit {
        mutableUiState.value = uiState.value.copy(openingBalanceAmount = value, error = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun updateOpeningBalanceDate(value: String): Unit {
        mutableUiState.value = uiState.value.copy(openingBalanceDate = value, error = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun updateNewAccountName(value: String): Unit {
        mutableUiState.value = uiState.value.copy(newAccountName = value, error = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun updateAccountTypeDraft(value: com.toshlol.personalfinance.data.AccountType): Unit {
        mutableUiState.value =
            uiState.value.copy(accountTypeDraft = value, error = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun updateNewAccountOpeningBalance(value: String): Unit {
        mutableUiState.value =
            uiState.value.copy(newAccountOpeningBalance = value, error = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun updateNewAccountOpeningDate(value: String): Unit {
        mutableUiState.value = uiState.value.copy(newAccountOpeningDate = value, error = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun createAccount(): Unit {
        val state: TransactionsUiState = uiState.value
        val amountMinor: Long? = parseAmount(state.newAccountOpeningBalance, state.currency)
        val date: LocalDate? = runCatching { LocalDate.parse(state.newAccountOpeningDate) }.getOrNull()
        if (amountMinor == null || date == null || state.newAccountName.isBlank()) {
            mutableUiState.value = state.copy(error = "Enter an account name, signed opening balance, and valid date.")
            return
        }
        mutableUiState.value = state.copy(isSaving = true, error = null)
        viewModelScope.launch {
            try {
                val account: Account =
                    accountManagement.createAccount(
                        NewAccountDraft(state.newAccountName, state.accountTypeDraft, amountMinor, date.toEpochDay()),
                    )
                val accounts: List<Account> = accountManagement.loadAccounts()
                val accountDisplayOrder: List<String> = appendMissingAccountIds(uiState.value.accountDisplayOrder, accounts)
                if (accountDisplayOrder != uiState.value.accountDisplayOrder) preferences.saveAccountDisplayOrder(accountDisplayOrder)
                mutableUiState.value =
                    uiState.value.copy(
                        accounts = accounts,
                        accountDisplayOrder = accountDisplayOrder,
                        editingAccountId = account.id,
                        accountNameDraft = account.name,
                        openingBalanceAmount = formatAmount(account.openingBalanceMinor, state.currency),
                        openingBalanceDate = LocalDate.ofEpochDay(account.openingBalanceDate).toString(),
                        newAccountName = "",
                        newAccountOpeningBalance = "0.00",
                        newAccountOpeningDate = LocalDate.now().toString(),
                        isAccountEditorVisible = false,
                        isSaving = false,
                        error = null,
                    )
            } catch (exception: Exception) {
                mutableUiState.value = uiState.value.copy(isSaving = false, error = exception.message ?: "Could not create Account.")
            }
        }
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun archiveAccount(id: String): Unit {
        viewModelScope.launch {
            try {
                accountManagement.archiveAccount(id)
                val accounts: List<Account> = accountManagement.loadAccounts()
                val activeAccount: Account? = accounts.firstOrNull { !it.isArchived }
                val currentState: TransactionsUiState = uiState.value
                val selectedAccountIds: Set<String> = currentState.selectedOverviewAccountIds - id
                preferences.saveOverviewAccountIds(selectedAccountIds)
                mutableUiState.value =
                    currentState.copy(
                        accounts = accounts,
                        selectedOverviewAccountIds = selectedAccountIds,
                        accountId = activeAccount?.id.orEmpty(),
                        accountName = activeAccount?.name.orEmpty(),
                        error = null,
                    )
            } catch (exception: Exception) {
                mutableUiState.value = uiState.value.copy(error = exception.message ?: "Could not archive Account.")
            }
        }
    }

    private fun parseAmount(
        value: String,
        currency: String,
    ): Long? = value.toBigDecimalOrNull()?.movePointRight(fractionDigits(currency))?.longValueExactOrNull()

    private fun formatAmount(
        amountMinor: Long,
        currency: String,
    ): String =
        java.math.BigDecimal
            .valueOf(amountMinor, fractionDigits(currency))
            .toPlainString()

    @Suppress("ktlint:standard:no-unit-return")
    fun closeOrganizer(): Unit {
        if (uiState.value.isSaving) return
        mutableUiState.value = uiState.value.copy(isSaving = true, error = null)
        viewModelScope.launch {
            try {
                refreshClassificationReferences(categoryTagRepository.load(), shouldCloseOrganizer = true)
            } catch (exception: IOException) {
                mutableUiState.value =
                    uiState.value.copy(
                        isOrganizerVisible = false,
                        isSaving = false,
                        error = "Could not refresh category and tag references.",
                    )
            }
        }
    }

    @Suppress("ktlint:standard:no-unit-return")
    private suspend fun refreshClassificationReferences(
        snapshot: CategoryTagSnapshot,
        shouldCloseOrganizer: Boolean = false,
    ): Unit {
        mutableUiState.value = uiState.value.copy(categories = snapshot.categories, tags = snapshot.tags)
        try {
            val transactions: List<FinanceTransaction> = repository.loadTransactions()
            val budgets: List<CategoryBudget> = budgetRepository.load()
            val month: YearMonth = runCatching { YearMonth.parse(uiState.value.selectedMonth) }.getOrDefault(YearMonth.now())
            val recurringBudgets: List<RecurringBudgetProgress> = recurringBudgetRepository.load(month)
            mutableUiState.value =
                uiState.value.copy(
                    transactions = transactions,
                    budgets = budgets,
                    recurringBudgets = recurringBudgets,
                    isOrganizerVisible = if (shouldCloseOrganizer) false else uiState.value.isOrganizerVisible,
                    isSaving = false,
                    error = null,
                )
        } catch (exception: IOException) {
            mutableUiState.value =
                uiState.value.copy(
                    isOrganizerVisible = if (shouldCloseOrganizer) false else uiState.value.isOrganizerVisible,
                    isSaving = false,
                    error =
                        if (shouldCloseOrganizer) {
                            "Could not refresh category and tag references."
                        } else {
                            "Classification saved, but related views could not refresh."
                        },
                )
        }
    }

    fun showBudgets() {
        val currentState: TransactionsUiState = uiState.value
        mutableUiState.value = currentState.copy(selectedArea = "Budgets", budgetMonth = currentState.selectedMonth)
        viewModelScope.launch {
            try {
                val month: YearMonth = YearMonth.parse(uiState.value.selectedMonth)
                mutableUiState.value =
                    uiState.value.copy(
                        isBudgetsVisible = true,
                        isBudgetEditorVisible = false,
                        budgets = budgetRepository.load(),
                        recurringBudgets = recurringBudgetRepository.load(month),
                        budgetMonth = month.toString(),
                        editingBudgetId = null,
                        budgetName = "",
                        budgetAmount = "",
                        budgetScope = BudgetEditorScope(),
                        error = null,
                    )
            } catch (exception: IOException) {
                mutableUiState.value = uiState.value.copy(error = "Could not load budgets.")
            }
        }
    }

    fun closeBudgets() {
        mutableUiState.value = uiState.value.copy(isBudgetsVisible = false, selectedArea = "Overview", error = null)
    }

    fun closeBudgetEditor() {
        mutableUiState.value =
            uiState.value.copy(
                isBudgetEditorVisible = false,
                editingBudgetId = null,
                budgetName = "",
                budgetAmount = "",
                budgetScope = BudgetEditorScope(),
                error = null,
            )
    }

    fun updateBudgetMonth(value: String) {
        mutableUiState.value = uiState.value.copy(budgetMonth = value, selectedMonth = value, error = null)
        loadRecurringBudgets(value, isBudgetMonth = true)
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun loadRecurringBudgets(
        value: String,
        isBudgetMonth: Boolean,
    ): Unit {
        val month: YearMonth = runCatching { YearMonth.parse(value) }.getOrNull() ?: return
        viewModelScope.launch {
            try {
                val recurringBudgets: List<RecurringBudgetProgress> = recurringBudgetRepository.load(month)
                val currentState: TransactionsUiState = uiState.value
                val currentMonth: String = if (isBudgetMonth) currentState.budgetMonth else currentState.selectedMonth
                if (currentMonth == value) {
                    mutableUiState.value = currentState.copy(recurringBudgets = recurringBudgets)
                }
            } catch (exception: IOException) {
                mutableUiState.value = uiState.value.copy(error = "Could not load budgets.")
            }
        }
    }

    fun updateBudgetName(value: String) {
        mutableUiState.value = uiState.value.copy(budgetName = value, error = null)
    }

    fun updateBudgetAmount(value: String) {
        mutableUiState.value = uiState.value.copy(budgetAmount = value, error = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun toggleBudgetAccount(accountId: String): Unit {
        val budgetScope: BudgetEditorScope = uiState.value.budgetScope
        val selectedAccountIds: Set<String> = budgetScope.accountIds
        val updatedAccountIds: Set<String> =
            if (accountId in selectedAccountIds) selectedAccountIds - accountId else selectedAccountIds + accountId
        mutableUiState.value = uiState.value.copy(budgetScope = budgetScope.copy(accountIds = updatedAccountIds), error = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun toggleBudgetCategory(categoryId: String): Unit {
        val budgetScope: BudgetEditorScope = uiState.value.budgetScope
        val restrictions: RecurringBudgetRestrictions = budgetScope.restrictions
        val selectedCategoryIds: Set<String> = restrictions.categoryIds
        val updatedCategoryIds: Set<String> =
            if (categoryId in selectedCategoryIds) selectedCategoryIds - categoryId else selectedCategoryIds + categoryId
        mutableUiState.value =
            uiState.value.copy(
                budgetScope = budgetScope.copy(restrictions = restrictions.copy(categoryIds = updatedCategoryIds)),
                error = null,
            )
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun toggleBudgetTag(tagId: String): Unit {
        val budgetScope: BudgetEditorScope = uiState.value.budgetScope
        val restrictions: RecurringBudgetRestrictions = budgetScope.restrictions
        val selectedTagIds: Set<String> = restrictions.tagIds
        val updatedTagIds: Set<String> = if (tagId in selectedTagIds) selectedTagIds - tagId else selectedTagIds + tagId
        mutableUiState.value =
            uiState.value.copy(budgetScope = budgetScope.copy(restrictions = restrictions.copy(tagIds = updatedTagIds)), error = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun beginBudgetCreate(): Unit {
        mutableUiState.value =
            uiState.value.copy(
                editingBudgetId = null,
                isBudgetEditorVisible = true,
                budgetName = "",
                budgetAmount = "",
                budgetScope = BudgetEditorScope(),
                error = null,
            )
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun beginBudgetEdit(budget: RecurringBudgetProgress): Unit {
        mutableUiState.value =
            uiState.value.copy(
                editingBudgetId = budget.id,
                isBudgetEditorVisible = true,
                budgetName = budget.name,
                budgetAmount = formatAmount(budget.totals.limitMinor, uiState.value.currency),
                budgetScope = BudgetEditorScope(budget.accountIds, budget.restrictions),
                error = null,
            )
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun saveBudget(): Unit {
        val state: TransactionsUiState = uiState.value
        val amountMinor: Long? =
            state.budgetAmount
                .toBigDecimalOrNull()
                ?.movePointRight(
                    fractionDigits(state.currency),
                )?.longValueExactOrNull()
        val budgetMonth: YearMonth? = runCatching { YearMonth.parse(state.budgetMonth) }.getOrNull()
        if (amountMinor == null || budgetMonth == null) {
            mutableUiState.value = state.copy(error = "Enter a positive limit and select a valid month.")
            return
        }
        viewModelScope.launch {
            try {
                val recurringBudgets: List<RecurringBudgetProgress> =
                    recurringBudgetRepository.save(
                        RecurringBudgetDraft(
                            state.editingBudgetId,
                            state.budgetName,
                            amountMinor,
                            state.budgetScope.accountIds,
                            state.budgetScope.restrictions.categoryIds,
                            state.budgetScope.restrictions.tagIds,
                        ),
                        budgetMonth,
                    )
                mutableUiState.value =
                    uiState.value.copy(
                        recurringBudgets = recurringBudgets,
                        editingBudgetId = null,
                        isBudgetEditorVisible = false,
                        budgetName = "",
                        budgetAmount = "",
                        budgetScope = BudgetEditorScope(),
                        error = null,
                    )
            } catch (exception: Exception) {
                mutableUiState.value = uiState.value.copy(error = exception.message ?: "Could not save budget.")
            }
        }
    }

    fun updateCategoryName(value: String) {
        mutableUiState.value = uiState.value.copy(categoryName = value, error = null)
    }

    fun updateCategoryDirection(value: TransactionDirection) {
        mutableUiState.value = uiState.value.copy(categoryDirection = value, error = null)
    }

    fun beginCategoryEdit(category: FinanceCategory) {
        mutableUiState.value =
            uiState.value.copy(
                editingCategoryId = category.id,
                categoryName = category.name,
                categoryDirection = category.direction,
                error = null,
            )
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun cancelCategoryEdit(): Unit {
        mutableUiState.value = uiState.value.copy(editingCategoryId = null, categoryName = "", error = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun saveCategory(): Unit {
        val state: TransactionsUiState = uiState.value
        if (state.isSaving) return
        mutableUiState.value = state.copy(isSaving = true, error = null)
        viewModelScope.launch {
            try {
                val result: CategoryTagSnapshot =
                    categoryTagRepository.saveCategory(CategoryDraft(state.editingCategoryId, state.categoryName, state.categoryDirection))
                mutableUiState.value = uiState.value.copy(categoryName = "", editingCategoryId = null)
                refreshClassificationReferences(result)
            } catch (exception: IllegalArgumentException) {
                mutableUiState.value = uiState.value.copy(isSaving = false, error = exception.message ?: "Could not save category.")
            } catch (exception: IOException) {
                mutableUiState.value = uiState.value.copy(isSaving = false, error = "Could not save category.")
            }
        }
    }

    fun archiveCategory(id: String): Unit =
        archiveClassification("Could not archive category.") { categoryTagRepository.archiveCategory(id) }

    fun updateTagName(value: String) {
        mutableUiState.value = uiState.value.copy(tagName = value, error = null)
    }

    fun updateTagCategory(value: String?) {
        mutableUiState.value = uiState.value.copy(tagCategoryId = value, error = null)
    }

    fun beginTagEdit(tag: FinanceTag) {
        mutableUiState.value = uiState.value.copy(editingTagId = tag.id, tagName = tag.name, tagCategoryId = tag.categoryId, error = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun cancelTagEdit(): Unit {
        mutableUiState.value = uiState.value.copy(editingTagId = null, tagName = "", tagCategoryId = null, error = null)
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun saveTag(): Unit {
        val state: TransactionsUiState = uiState.value
        if (state.isSaving) return
        mutableUiState.value = state.copy(isSaving = true, error = null)
        viewModelScope.launch {
            try {
                val result: CategoryTagSnapshot =
                    categoryTagRepository.saveTag(
                        TagDraft(state.editingTagId, state.tagName, state.tagCategoryId),
                    )
                mutableUiState.value = uiState.value.copy(tagName = "", tagCategoryId = null, editingTagId = null)
                refreshClassificationReferences(result)
            } catch (exception: IllegalArgumentException) {
                mutableUiState.value = uiState.value.copy(isSaving = false, error = exception.message ?: "Could not save tag.")
            } catch (exception: IOException) {
                mutableUiState.value = uiState.value.copy(isSaving = false, error = "Could not save tag.")
            }
        }
    }

    fun archiveTag(id: String): Unit = archiveClassification("Could not archive tag.") { categoryTagRepository.archiveTag(id) }

    @Suppress("ktlint:standard:no-unit-return")
    private fun archiveClassification(
        errorMessage: String,
        archive: suspend () -> CategoryTagSnapshot,
    ): Unit {
        if (uiState.value.isSaving) return
        mutableUiState.value = uiState.value.copy(isSaving = true, error = null)
        viewModelScope.launch {
            try {
                val result: CategoryTagSnapshot = archive()
                refreshClassificationReferences(result)
            } catch (exception: IllegalArgumentException) {
                showArchiveError(errorMessage)
            } catch (exception: IOException) {
                showArchiveError(errorMessage)
            }
        }
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun showArchiveError(message: String): Unit {
        mutableUiState.value = uiState.value.copy(isSaving = false, error = message)
    }

    fun requestDelete(id: String) {
        val state: TransactionsUiState = uiState.value
        val transaction: FinanceTransaction = state.transactions.firstOrNull { it.id == id } ?: return
        if (state.accounts.none { it.id == transaction.accountId && !it.isArchived }) return
        mutableUiState.value = state.copy(pendingDelete = transaction, error = null)
    }

    fun cancelDelete() {
        if (uiState.value.isSaving) return
        mutableUiState.value = uiState.value.copy(pendingDelete = null, error = null)
    }

    fun confirmDelete() {
        val state: TransactionsUiState = uiState.value
        val transaction: FinanceTransaction = state.pendingDelete ?: return
        if (state.isSaving) return
        mutableUiState.value = state.copy(isSaving = true, error = null)
        viewModelScope.launch {
            val transactions: List<FinanceTransaction> =
                try {
                    if (transaction.splitGroupId == null) {
                        repository.delete(transaction.id)
                    } else {
                        repository.deleteSplitPart(transaction.id, transaction.updatedAt)
                    }
                } catch (exception: IllegalArgumentException) {
                    mutableUiState.value = uiState.value.copy(isSaving = false, error = exception.message)
                    return@launch
                } catch (exception: IOException) {
                    mutableUiState.value = uiState.value.copy(isSaving = false, error = "Could not delete transaction.")
                    return@launch
                }
            finishTransactionMutation(transactions)
        }
    }

    fun save() {
        val state: TransactionsUiState = uiState.value
        if (state.isSaving) return
        if (state.unsplitDraft != null) {
            saveUnsplit(state, state.unsplitDraft)
            return
        }
        val minorAmount: Long? =
            state.amount
                .toBigDecimalOrNull()
                ?.movePointRight(fractionDigits(state.currency))
                ?.longValueExactOrNull()
        val localDate: LocalDate? = runCatching { LocalDate.parse(state.date) }.getOrNull()
        if (minorAmount ==
            null ||
            minorAmount <= 0 ||
            localDate == null
        ) {
            mutableUiState.value =
                when {
                    state.editingSplitPart == null -> state.copy(error = "Enter a positive amount and a valid date.")
                    minorAmount == null || minorAmount <= 0 ->
                        state.copy(error = "Enter a positive amount.", splitEditErrorField = SplitEditField.AMOUNT)
                    else -> state.copy(error = "Choose a valid date.", splitEditErrorField = SplitEditField.DATE)
                }
            return
        }
        val transactionAccountId: String? =
            state.transactionAccountId?.takeIf { id -> state.accounts.any { it.id == id && !it.isArchived } }
        if (transactionAccountId == null) {
            mutableUiState.value = state.copy(error = "Choose an active Account.", splitEditErrorField = SplitEditField.ACCOUNT)
            return
        }
        mutableUiState.value =
            state.copy(isSaving = true, error = null, splitEditErrorField = null)
        val draft: TransactionDraft =
            TransactionDraft(
                state.editingId,
                transactionAccountId,
                minorAmount,
                state.direction,
                localDate.toEpochDay(),
                state.note,
                state.categoryId,
                state.tagIds,
            )
        viewModelScope.launch {
            val transactions: List<FinanceTransaction> =
                try {
                    state.editingSplitPart?.let { repository.editSplitPart(draft, it.updatedAt) } ?: repository.save(draft)
                } catch (exception: SplitTotalOverflowException) {
                    mutableUiState.value =
                        uiState.value.copy(isSaving = false, error = exception.message, splitEditErrorField = SplitEditField.AMOUNT)
                    return@launch
                } catch (exception: IllegalArgumentException) {
                    mutableUiState.value = uiState.value.copy(isSaving = false, error = exception.message)
                    return@launch
                } catch (exception: IOException) {
                    mutableUiState.value = uiState.value.copy(isSaving = false, error = "Could not save transaction. Please try again.")
                    return@launch
                }
            finishTransactionMutation(transactions, transactionAccountId)
            try {
                preferences.saveLastTransactionAccountId(transactionAccountId)
            } catch (exception: IOException) {
                mutableUiState.value =
                    uiState.value.copy(error = "Transaction saved. Could not remember the last used Account.")
            }
        }
    }

    private fun saveUnsplit(
        state: TransactionsUiState,
        draft: TransactionUnsplitDraft,
    ): Unit {
        mutableUiState.value = state.copy(isSaving = true, error = null)
        viewModelScope.launch {
            val transactions: List<FinanceTransaction> =
                try {
                    repository.unsplit(draft.copy(categoryId = state.categoryId, tagIds = state.tagIds, note = state.note))
                } catch (_: StaleTransactionSplitException) {
                    refreshStaleUnsplit()
                    return@launch
                } catch (exception: IllegalArgumentException) {
                    mutableUiState.value = uiState.value.copy(isSaving = false, error = exception.message)
                    return@launch
                } catch (_: IOException) {
                    mutableUiState.value =
                        uiState.value.copy(isSaving = false, error = "Could not unsplit Transaction. Your parts are unchanged.")
                    return@launch
                }
            finishTransactionMutation(transactions)
        }
    }

    private suspend fun refreshStaleUnsplit(): Unit {
        try {
            val transactions: List<FinanceTransaction> = repository.loadTransactions()
            val accounts: List<Account> = accountManagement.loadAccounts()
            val classification: CategoryTagSnapshot = categoryTagRepository.load()
            mutableUiState.value =
                uiState.value.copy(
                    transactions = transactions,
                    accounts = accounts,
                    categories = classification.categories,
                    tags = classification.tags,
                    isSaving = false,
                    error = "Split changed. Reopen it before continuing.",
                )
        } catch (_: IOException) {
            mutableUiState.value = uiState.value.copy(isSaving = false, error = "Split changed and could not be refreshed. Try again.")
        }
    }

    private suspend fun finishTransactionMutation(
        transactions: List<FinanceTransaction>,
        lastAccountId: String? = null,
    ): Unit {
        val state: TransactionsUiState =
            try {
                val budgets: List<CategoryBudget> = budgetRepository.load()
                val month: YearMonth = runCatching { YearMonth.parse(uiState.value.selectedMonth) }.getOrDefault(YearMonth.now())
                val recurringBudgets: List<RecurringBudgetProgress> = recurringBudgetRepository.load(month)
                val accounts: List<Account> = accountManagement.loadAccounts()
                uiState.value.copy(budgets = budgets, recurringBudgets = recurringBudgets, accounts = accounts)
            } catch (exception: IOException) {
                uiState.value.copy(error = "Transaction updated. Could not refresh Accounts and Budgets.")
            }
        mutableUiState.value =
            state.copy(
                transactions = transactions,
                transactionAccountId = lastAccountId ?: state.transactionAccountId,
                isFormVisible = false,
                isFormDirty = false,
                isSaving = false,
                editingSplitPart = null,
                unsplitDraft = null,
                pendingDelete = null,
            )
    }

    private fun fractionDigits(currency: String): Int =
        runCatching {
            Currency.getInstance(currency).defaultFractionDigits.coerceAtLeast(0)
        }.getOrDefault(2)

    private fun appendMissingAccountIds(
        savedOrder: List<String>,
        accounts: List<Account>,
    ): List<String> {
        val allAccountIds: List<String> = accounts.map(Account::id)
        return (savedOrder.filter { it in allAccountIds }.distinct() + allAccountIds.filterNot { it in savedOrder }).distinct()
    }

    private fun java.math.BigDecimal.longValueExactOrNull(): Long? = runCatching { longValueExact() }.getOrNull()
}
