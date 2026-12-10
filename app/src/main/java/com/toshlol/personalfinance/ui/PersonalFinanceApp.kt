package com.toshlol.personalfinance.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.toshlol.personalfinance.data.AccountType
import com.toshlol.personalfinance.data.BackupImportMode
import com.toshlol.personalfinance.data.FinanceCategory
import com.toshlol.personalfinance.data.FinanceTag
import com.toshlol.personalfinance.data.FinanceTransaction
import com.toshlol.personalfinance.data.FinanceTransfer
import com.toshlol.personalfinance.data.RecurringBudgetProgress
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.ui.viewmodel.FirstRunUiState
import com.toshlol.personalfinance.ui.viewmodel.TransactionsUiState
import kotlinx.coroutines.launch

internal val NavigationBlue: Color = Color(0xFF2878B8)
internal const val BACKUP_IMPORT_SUCCESS_MESSAGE: String = "Successfully imported data"

data class LedgerNavigationActions(
    val selectArea: (String) -> Unit = {},
    val monthChanged: (String) -> Unit = {},
    val accountChanged: (String?) -> Unit = {},
    val categoryChanged: (String?) -> Unit = {},
    val tagChanged: (String?) -> Unit = {},
    val overviewAccountToggled: (String) -> Unit = {},
    val accountDrawerChanged: (Boolean) -> Unit = {},
    val overviewAllAccountsToggled: () -> Unit = {},
    val accountOrderChanged: (List<String>) -> Unit = {},
)

data class SetupActions(
    val currencyChanged: (String) -> Unit,
    val accountNameChanged: (String) -> Unit,
    val accountTypeChanged: (AccountType) -> Unit,
    val submit: () -> Unit,
    val retry: () -> Unit,
)

data class TransactionActions(
    val create: (TransactionDirection) -> Unit,
    val edit: (FinanceTransaction) -> Unit,
    val delete: (String) -> Unit,
    val form: TransactionFormActions,
    val deleteConfirmation: TransactionDeleteActions,
    val split: TransactionSplitActions = TransactionSplitActions(),
    val unsplit: (FinanceTransaction) -> Unit = {},
)

data class TransferActions(
    val create: () -> Unit,
    val edit: (FinanceTransfer) -> Unit,
    val form: TransferFormActions,
)

data class CategoryActions(
    val nameChanged: (String) -> Unit,
    val directionChanged: (TransactionDirection) -> Unit,
    val save: () -> Unit,
    val edit: (FinanceCategory) -> Unit,
    val archive: (String) -> Unit,
    val cancelEditing: () -> Unit,
)

data class TagActions(
    val nameChanged: (String) -> Unit,
    val categoryChanged: (String?) -> Unit,
    val save: () -> Unit,
    val edit: (FinanceTag) -> Unit,
    val archive: (String) -> Unit,
    val cancelEditing: () -> Unit,
)

data class AccountEditorActions(
    val nameChanged: (String) -> Unit,
    val openEditor: (String) -> Unit,
    val beginCreate: () -> Unit,
    val closeEditor: () -> Unit,
    val save: () -> Unit,
    val openingBalanceChanged: (String) -> Unit,
    val openingDateChanged: (String) -> Unit,
    val newNameChanged: (String) -> Unit,
    val typeChanged: (AccountType) -> Unit,
    val newOpeningBalanceChanged: (String) -> Unit,
    val newOpeningDateChanged: (String) -> Unit,
    val create: () -> Unit,
    val archive: (String) -> Unit,
)

data class OrganizerActions(
    val open: () -> Unit,
    val close: () -> Unit,
    val categories: CategoryActions,
    val tags: TagActions,
    val accounts: AccountEditorActions,
    val clearError: () -> Unit = {},
)

data class BudgetScopeActions(
    val accountToggled: (String) -> Unit,
    val categoryToggled: (String) -> Unit,
    val tagToggled: (String) -> Unit,
)

data class BudgetActions(
    val open: () -> Unit,
    val close: () -> Unit,
    val monthChanged: (String) -> Unit,
    val nameChanged: (String) -> Unit,
    val amountChanged: (String) -> Unit,
    val scope: BudgetScopeActions,
    val create: () -> Unit,
    val edit: (RecurringBudgetProgress) -> Unit,
    val save: () -> Unit,
    val closeEditor: () -> Unit = {},
    val accountDrawerChanged: (Boolean) -> Unit = {},
    val overviewAccountToggled: (String) -> Unit = {},
    val overviewAllAccountsToggled: () -> Unit = {},
    val openNavigationDrawer: () -> Unit = {},
    val accountOrderChanged: (List<String>) -> Unit = {},
)

data class AccountHistoryActions(
    val open: (String) -> Unit,
    val screen: AccountHistoryScreenActions,
)

private enum class AccountHistoryOrigin {
    OVERVIEW,
    ACCOUNTS,
}

data class PersonalFinanceActions(
    val setup: SetupActions,
    val transactions: TransactionActions,
    val transfers: TransferActions,
    val organizer: OrganizerActions,
    val budgets: BudgetActions,
    val accountHistory: AccountHistoryActions,
    val navigation: LedgerNavigationActions,
    val exportBackup: () -> Unit,
    val importBackup: (BackupImportMode) -> Unit,
    val resetData: () -> Unit,
    val backupStatus: String,
)

@Composable
@Suppress("ktlint:standard:no-unit-return")
fun PersonalFinanceApp(
    uiState: FirstRunUiState,
    transactionsState: TransactionsUiState,
    actions: PersonalFinanceActions,
): Unit {
    var selectedTransactionDetailsId: String? by rememberSaveable { mutableStateOf(null) }
    var accountHistoryOrigin: AccountHistoryOrigin by rememberSaveable { mutableStateOf(AccountHistoryOrigin.OVERVIEW) }
    var selectedAccountsView: String by rememberSaveable { mutableStateOf("Active") }
    var isLedgerCategoryView: Boolean by rememberSaveable(transactionsState.selectedArea) { mutableStateOf(false) }
    var selectedLedgerCategoryKey: String? by rememberSaveable(transactionsState.selectedArea) { mutableStateOf(null) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    val backupSnackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actions.backupStatus) {
        if (actions.backupStatus == BACKUP_IMPORT_SUCCESS_MESSAGE) {
            backupSnackbarHostState.showSnackbar(BACKUP_IMPORT_SUCCESS_MESSAGE)
        }
    }
    val navigationDrawerButtonColors = ButtonDefaults.textButtonColors(contentColor = Color.Black)
    val isOverviewFullyVisible: Boolean =
        uiState.isLoaded &&
            uiState.isSetupComplete &&
            transactionsState.isLoaded &&
            !isAppBackHandled(
                transactionsState,
                selectedTransactionDetailsId,
                selectedLedgerCategoryKey,
                drawerState.isOpen,
                isStateLoading = false,
            )
    BackHandler(
        enabled = !isOverviewFullyVisible,
    ) {
        when {
            !uiState.isSetupComplete -> Unit
            !uiState.isLoaded -> Unit
            !transactionsState.isLoaded -> Unit
            drawerState.isOpen -> coroutineScope.launch { drawerState.close() }
            transactionsState.isAccountDrawerOpen -> actions.navigation.accountDrawerChanged(false)
            selectedTransactionDetailsId != null -> selectedTransactionDetailsId = null
            selectedLedgerCategoryKey != null -> selectedLedgerCategoryKey = null
            transactionsState.pendingDelete != null -> actions.transactions.deleteConfirmation.cancelDelete()
            transactionsState.pendingTransferDeleteId != null -> actions.transfers.form.cancelDelete()
            transactionsState.isDiscardConfirmationVisible -> actions.transactions.form.cancelDiscard()
            transactionsState.transactionPicker != null -> actions.transactions.form.closePicker()
            transactionsState.isNoteEditorVisible -> actions.transactions.form.closeNote()
            transactionsState.transferPicker != null -> actions.transfers.form.closePicker()
            transactionsState.accountHistoryAccountId != null -> {
                actions.accountHistory.screen.back()
                if (accountHistoryOrigin == AccountHistoryOrigin.ACCOUNTS) selectedAccountsView = "Archived"
            }
            transactionsState.isAccountEditorVisible -> actions.organizer.accounts.closeEditor()
            transactionsState.isBudgetEditorVisible -> actions.budgets.closeEditor()
            transactionsState.isOrganizerVisible -> actions.organizer.close()
            transactionsState.isFormVisible -> actions.transactions.form.close()
            transactionsState.isTransferFormVisible -> actions.transfers.form.close()
            transactionsState.selectedArea != "Overview" -> actions.navigation.selectArea("Overview")
        }
    }
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = uiState.isSetupComplete && !(transactionsState.isOrganizerVisible && transactionsState.isSaving),
        drawerContent = {
            BackHandler(enabled = drawerState.isOpen) { coroutineScope.launch { drawerState.close() } }
            ModalDrawerSheet(
                modifier = Modifier.fillMaxWidth(0.86f),
                drawerContainerColor = Color.White,
                drawerContentColor = Color.Black,
            ) {
                if (uiState.isSetupComplete) {
                    Column(Modifier.fillMaxSize()) {
                        val selectedArea: String =
                            when {
                                transactionsState.isOrganizerVisible -> "Categories & Tags"
                                transactionsState.selectedArea == "Income" -> "Incomes"
                                else -> transactionsState.selectedArea
                            }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Navigate", style = MaterialTheme.typography.titleLarge)
                            TextButton(
                                onClick = { coroutineScope.launch { drawerState.close() } },
                                colors = navigationDrawerButtonColors,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("navigation-drawer-close"),
                            ) { Text("Close") }
                        }
                        listOf("Overview", "Expenses", "Incomes", "Budgets", "Categories & Tags", "Accounts").forEach { destination ->
                            TextButton(
                                onClick = {
                                    coroutineScope.launch { drawerState.close() }
                                    when (destination) {
                                        "Categories & Tags" -> actions.organizer.open()
                                        "Incomes" -> actions.navigation.selectArea("Income")
                                        else -> actions.navigation.selectArea(destination)
                                    }
                                },
                                colors = navigationDrawerButtonColors,
                                modifier =
                                    Modifier.fillMaxWidth().testTag("drawer-$destination").semantics {
                                        stateDescription = if (selectedArea == destination) "Current section" else "Section"
                                    },
                            ) { Text(destination, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) }
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = {
                                coroutineScope.launch { drawerState.close() }
                                actions.navigation.selectArea("Settings")
                            },
                            colors = navigationDrawerButtonColors,
                            modifier =
                                Modifier.fillMaxWidth().testTag("drawer-Settings").semantics {
                                    stateDescription = if (selectedArea == "Settings") "Current section" else "Section"
                                },
                        ) { Text("Settings", modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) }
                    }
                }
            }
        },
    ) {
        Surface(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (uiState.isSetupComplete &&
                    transactionsState.selectedArea != "Overview" &&
                    transactionsState.transactions.none { it.id == selectedTransactionDetailsId } &&
                    transactionsState.isLoaded &&
                    transactionsState.accountHistoryAccountId == null &&
                    !transactionsState.isOrganizerVisible &&
                    transactionsState.selectedArea != "Budgets"
                ) {
                    ShowPersonalFinanceTopNavigation(
                        transactionsState.selectedArea,
                        onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                    )
                }
                BackupStatusNotice(actions.backupStatus)
                androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                    when {
                        transactionsState.transactions.any { it.id == selectedTransactionDetailsId } -> {
                            val transaction: FinanceTransaction =
                                transactionsState.transactions.first {
                                    it.id ==
                                        selectedTransactionDetailsId
                                }
                            TransactionDetailsScreen(
                                transaction = transaction,
                                currency = uiState.currency,
                                categories = transactionsState.categories,
                                tags = transactionsState.tags,
                                canModify = transactionsState.accounts.any { it.id == transaction.accountId && !it.isArchived },
                                relatedParts =
                                    transactionsState.transactions.filter {
                                        transaction.splitGroupId != null &&
                                            it.splitGroupId == transaction.splitGroupId
                                    },
                                actions =
                                    TransactionDetailsActions(
                                        back = { selectedTransactionDetailsId = null },
                                        edit = {
                                            actions.transactions.edit(it)
                                        },
                                        delete = actions.transactions.delete,
                                        split = actions.transactions.split.begin,
                                        unsplit = actions.transactions.unsplit,
                                        openRelated = { selectedTransactionDetailsId = it.id },
                                    ),
                            )
                        }
                        !uiState.isLoaded ->
                            ShowLoading(
                                hasFailed = uiState.hasLoadFailed,
                                onRetry = actions.setup.retry,
                                loadingMessage = "Loading your setup…",
                                failureMessage = "Could not load your setup. Your saved data has not been changed.",
                            )
                        uiState.isSetupComplete && !transactionsState.isLoaded -> ShowLoading(false, {})
                        uiState.isSetupComplete && transactionsState.accountHistoryAccountId != null ->
                            AccountHistoryScreen(
                                state = transactionsState.copy(currency = uiState.currency),
                                actions =
                                    actions.accountHistory.screen.copy(
                                        back = {
                                            actions.accountHistory.screen.back()
                                            if (accountHistoryOrigin == AccountHistoryOrigin.ACCOUNTS) selectedAccountsView = "Archived"
                                        },
                                        editTransaction = { selectedTransactionDetailsId = it.id },
                                    ),
                            )
                        uiState.isSetupComplete && transactionsState.isOrganizerVisible ->
                            CategoryTagScreen(
                                state = transactionsState,
                                actions =
                                    actions.organizer.copy(
                                        close = {
                                            actions.organizer.close()
                                            actions.navigation.selectArea("Overview")
                                        },
                                    ),
                                onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                            )
                        uiState.isSetupComplete && transactionsState.selectedArea == "Budgets" ->
                            BudgetsScreen(
                                state = transactionsState.copy(currency = uiState.currency),
                                actions =
                                    actions.budgets.copy(
                                        openNavigationDrawer = { coroutineScope.launch { drawerState.open() } },
                                    ),
                                onAddTransaction = { actions.transactions.create(TransactionDirection.EXPENSE) },
                            )
                        uiState.isSetupComplete && transactionsState.selectedArea == "Accounts" ->
                            AccountsScreen(
                                state = transactionsState.copy(currency = uiState.currency),
                                actions =
                                    AccountsScreenActions(
                                        back = { actions.navigation.selectArea("Overview") },
                                        monthChanged = actions.navigation.monthChanged,
                                        openHistory = { accountId: String ->
                                            accountHistoryOrigin = AccountHistoryOrigin.ACCOUNTS
                                            selectedAccountsView = "Archived"
                                            actions.accountHistory.open(accountId)
                                        },
                                        edit = actions.organizer.accounts.openEditor,
                                        archive = actions.organizer.accounts.archive,
                                        addAccount = actions.organizer.accounts.beginCreate,
                                        closeEditor = actions.organizer.accounts.closeEditor,
                                        accountEditor = actions.organizer.accounts,
                                    ),
                                selectedView = selectedAccountsView,
                                onSelectedViewChanged = { view: String -> selectedAccountsView = view },
                            )
                        uiState.isSetupComplete && transactionsState.selectedArea == "Transactions" ->
                            TransactionsScreen(
                                transactionsState.copy(currency = uiState.currency),
                                TransactionsScreenActions(
                                    create = actions.transactions.create,
                                    edit = actions.transactions.edit,
                                    openDetails = { selectedTransactionDetailsId = it.id },
                                    delete = actions.transactions.delete,
                                    monthChanged = actions.navigation.monthChanged,
                                    accountChanged = actions.navigation.accountChanged,
                                    categoryChanged = actions.navigation.categoryChanged,
                                    tagChanged = actions.navigation.tagChanged,
                                    createTransfer = actions.transfers.create,
                                    editTransfer = actions.transfers.edit,
                                    deleteTransfer = actions.transfers.form.delete,
                                ),
                            )
                        uiState.isSetupComplete && transactionsState.selectedArea == "Expenses" ->
                            MonthlyLedgerScreen(
                                transactionsState.copy(currency = uiState.currency),
                                TransactionDirection.EXPENSE,
                                MonthlyLedgerActions(
                                    actions.navigation.monthChanged,
                                    actions.navigation.categoryChanged,
                                    actions.navigation.tagChanged,
                                    actions.transactions.create,
                                    actions.transactions.edit,
                                    { selectedTransactionDetailsId = it.id },
                                    actions.transactions.delete,
                                    actions.transfers.edit,
                                    actions.transfers.form.delete,
                                    actions.transfers.create,
                                    actions.navigation.overviewAccountToggled,
                                    actions.navigation.accountDrawerChanged,
                                    actions.navigation.overviewAllAccountsToggled,
                                    accountOrderChanged = actions.navigation.accountOrderChanged,
                                    openNavigationDrawer = { coroutineScope.launch { drawerState.open() } },
                                ),
                                isLedgerCategoryView,
                                selectedLedgerCategoryKey,
                                onViewChanged = { isCategoryView ->
                                    isLedgerCategoryView = isCategoryView
                                    selectedLedgerCategoryKey = null
                                },
                                onCategorySelected = { categoryKey -> selectedLedgerCategoryKey = categoryKey },
                                onCategoryBack = { selectedLedgerCategoryKey = null },
                            )
                        uiState.isSetupComplete && transactionsState.selectedArea == "Income" ->
                            MonthlyLedgerScreen(
                                transactionsState.copy(currency = uiState.currency),
                                TransactionDirection.INCOME,
                                MonthlyLedgerActions(
                                    actions.navigation.monthChanged,
                                    actions.navigation.categoryChanged,
                                    actions.navigation.tagChanged,
                                    actions.transactions.create,
                                    actions.transactions.edit,
                                    { selectedTransactionDetailsId = it.id },
                                    actions.transactions.delete,
                                    actions.transfers.edit,
                                    actions.transfers.form.delete,
                                    actions.transfers.create,
                                    actions.navigation.overviewAccountToggled,
                                    actions.navigation.accountDrawerChanged,
                                    actions.navigation.overviewAllAccountsToggled,
                                    accountOrderChanged = actions.navigation.accountOrderChanged,
                                    openNavigationDrawer = { coroutineScope.launch { drawerState.open() } },
                                ),
                                isLedgerCategoryView,
                                selectedLedgerCategoryKey,
                                onViewChanged = { isCategoryView ->
                                    isLedgerCategoryView = isCategoryView
                                    selectedLedgerCategoryKey = null
                                },
                                onCategorySelected = { categoryKey -> selectedLedgerCategoryKey = categoryKey },
                                onCategoryBack = { selectedLedgerCategoryKey = null },
                            )
                        uiState.isSetupComplete && transactionsState.selectedArea == "Settings" ->
                            SettingsScreen(
                                state = transactionsState,
                                actions =
                                    SettingsActions(
                                        openOrganizer = actions.organizer.open,
                                        createTransaction = { actions.transactions.create(TransactionDirection.EXPENSE) },
                                        createTransfer = actions.transfers.create,
                                        exportBackup = actions.exportBackup,
                                        importBackup = actions.importBackup,
                                        resetData = actions.resetData,
                                    ),
                            )
                        uiState.isSetupComplete ->
                            OverviewScreen(
                                state = transactionsState.copy(currency = uiState.currency),
                                actions =
                                    OverviewScreenActions(
                                        create = actions.transactions.create,
                                        edit = actions.transactions.edit,
                                        openDetails = { selectedTransactionDetailsId = it.id },
                                        delete = actions.transactions.delete,
                                        createTransfer = actions.transfers.create,
                                        editTransfer = actions.transfers.edit,
                                        openAccountHistory = { accountId: String ->
                                            accountHistoryOrigin = AccountHistoryOrigin.OVERVIEW
                                            actions.accountHistory.open(accountId)
                                        },
                                        monthChanged = actions.navigation.monthChanged,
                                        overviewAccountToggled = actions.navigation.overviewAccountToggled,
                                        accountDrawerChanged = actions.navigation.accountDrawerChanged,
                                        openNavigationDrawer = { coroutineScope.launch { drawerState.open() } },
                                        overviewAllAccountsToggled = actions.navigation.overviewAllAccountsToggled,
                                        accountOrderChanged = actions.navigation.accountOrderChanged,
                                    ),
                            )
                        else ->
                            SetupScreen(
                                uiState,
                                actions.setup.currencyChanged,
                                actions.setup.accountNameChanged,
                                actions.setup.accountTypeChanged,
                                actions.setup.submit,
                            )
                    }
                    if (uiState.isSetupComplete && transactionsState.isLoaded) {
                        TransactionDialogs(
                            transactionsState,
                            TransactionDialogActions(
                                form =
                                    TransactionFormActions(
                                        close = actions.transactions.form.close,
                                        discard = actions.transactions.form.discard,
                                        cancelDiscard = actions.transactions.form.cancelDiscard,
                                        openPicker = actions.transactions.form.openPicker,
                                        closePicker = actions.transactions.form.closePicker,
                                        closeNote = actions.transactions.form.closeNote,
                                        amountChanged = actions.transactions.form.amountChanged,
                                        dateChanged = actions.transactions.form.dateChanged,
                                        noteChanged = actions.transactions.form.noteChanged,
                                        save = actions.transactions.form.save,
                                        categoryChanged = actions.transactions.form.categoryChanged,
                                        tagToggled = actions.transactions.form.tagToggled,
                                        accountChanged = actions.transactions.form.accountChanged,
                                    ),
                                delete =
                                    TransactionDeleteActions(
                                        actions.transactions.deleteConfirmation.cancelDelete,
                                        actions.transactions.deleteConfirmation.confirmDelete,
                                    ),
                            ),
                        )
                        if (transactionsState.splitOriginal != null) {
                            TransactionSplitEditor(transactionsState, actions.transactions.split, actions.transactions.form)
                        }
                        TransferEntryDialogs(
                            transactionsState,
                            actions.transfers.form,
                        )
                        SnackbarHost(
                            hostState = backupSnackbarHostState,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun isAppBackHandled(
    state: TransactionsUiState,
    selectedTransactionDetailsId: String?,
    selectedLedgerCategoryKey: String?,
    isNavigationDrawerOpen: Boolean,
    isStateLoading: Boolean,
): Boolean =
    isStateLoading ||
        isNavigationDrawerOpen ||
        state.isAccountDrawerOpen ||
        selectedTransactionDetailsId != null ||
        selectedLedgerCategoryKey != null ||
        state.accountHistoryAccountId != null ||
        state.isAccountEditorVisible ||
        state.isBudgetEditorVisible ||
        state.isOrganizerVisible ||
        state.isFormVisible ||
        state.isTransferFormVisible ||
        state.pendingDelete != null ||
        state.pendingTransferDeleteId != null ||
        state.transactionPicker != null ||
        state.transferPicker != null ||
        state.isNoteEditorVisible ||
        state.isDiscardConfirmationVisible ||
        state.selectedArea != "Overview"

internal data class SettingsActions(
    val openOrganizer: () -> Unit,
    val createTransaction: () -> Unit,
    val createTransfer: () -> Unit,
    val exportBackup: () -> Unit,
    val importBackup: (BackupImportMode) -> Unit,
    val resetData: () -> Unit,
)

@Composable
@Suppress("ktlint:standard:no-unit-return")
internal fun ShowPersonalFinanceTopNavigation(
    selectedArea: String,
    onOpenDrawer: () -> Unit,
    onBack: (() -> Unit)? = null,
    enabled: Boolean = true,
): Unit {
    val areaLabel: String = if (selectedArea == "Income") "Incomes" else selectedArea
    Row(
        Modifier.fillMaxWidth().background(NavigationBlue).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(
            onClick = onOpenDrawer,
            enabled = enabled,
            modifier =
                Modifier.heightIn(min = 48.dp).testTag("open-navigation-drawer").semantics {
                    contentDescription = "Open navigation drawer"
                },
        ) { Text("☰", color = Color.White, style = MaterialTheme.typography.titleLarge) }
        Text(
            areaLabel,
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            modifier =
                Modifier.weight(1f).testTag("current-area").semantics {
                    if (selectedArea == "Expenses" || selectedArea == "Income") heading()
                    stateDescription = "Current section"
                },
        )
        if (onBack != null) {
            TextButton(
                onClick = onBack,
                enabled = enabled,
                modifier =
                    Modifier.heightIn(min = 48.dp).testTag("section-back").semantics {
                        contentDescription = "Back to previous screen"
                    },
            ) { Text("‹", color = Color.White, style = MaterialTheme.typography.titleLarge) }
        }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
internal fun SettingsScreen(
    state: TransactionsUiState,
    actions: SettingsActions,
): Unit {
    var confirmation: String by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            "Settings",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() }.testTag("settings-title"),
        )
        SettingsCard(title = "Finance profile", description = "Your local ledger context.") {
            Text("Currency: ${state.currency}", style = MaterialTheme.typography.bodyLarge)
            Text("Account: ${state.accountName}", style = MaterialTheme.typography.bodyLarge)
            Text("Viewing month: ${state.selectedMonth}", style = MaterialTheme.typography.bodyLarge)
        }
        SettingsCard(title = "Quick actions", description = "Record a movement in your ledger.") {
            SettingsActionButton("Add transaction", actions.createTransaction)
            SettingsActionButton("Transfer", actions.createTransfer)
        }
        SettingsCard(title = "Categories and tags", description = "Organize the labels used by your transactions.") {
            SettingsActionButton("Manage categories and tags", actions.openOrganizer)
        }
        SettingsCard(
            title = "Back up and restore",
            description = "Backups include your Accounts, activity, Budgets, classifications, and currency.",
        ) {
            SettingsActionButton("Export Backup", actions.exportBackup)
            SettingsActionButton(
                label = "Import Backup (Merge)",
                onClick = { actions.importBackup(BackupImportMode.MERGE) },
            )
        }
        SettingsCard(title = "Replace or clear data", description = "These actions require confirmation before they change your ledger.") {
            SettingsActionButton("Import Backup (Overwrite)", onClick = { confirmation = "overwrite" }, isDestructive = true)
            SettingsActionButton("Delete all local data", onClick = { confirmation = "reset" }, isDestructive = true)
        }
    }
    if (confirmation.isNotEmpty()) {
        val isOverwrite: Boolean = confirmation == "overwrite"
        AlertDialog(
            onDismissRequest = { confirmation = "" },
            title = { Text(if (isOverwrite) "Overwrite local data?" else "Delete all local data?") },
            text = {
                Text(
                    if (isOverwrite) {
                        "The selected Backup will replace all local data, including currency. This cannot be undone."
                    } else {
                        "All accounts, transactions, transfers, budgets, categories, tags, and settings will be deleted. This cannot be undone."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmation = ""
                        if (isOverwrite) actions.importBackup(BackupImportMode.OVERWRITE) else actions.resetData()
                    },
                ) { Text(if (isOverwrite) "Choose Backup" else "Delete all data") }
            },
            dismissButton = { TextButton(onClick = { confirmation = "" }) { Text("Cancel") } },
        )
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun SettingsCard(
    title: String,
    description: String? = null,
    content: @Composable ColumnScope.() -> Unit,
): Unit {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (description != null) Text(description, style = MaterialTheme.typography.bodyMedium)
            content()
        }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun SettingsActionButton(
    label: String,
    onClick: () -> Unit,
    isDestructive: Boolean = false,
): Unit {
    if (isDestructive) {
        TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(label, color = MaterialTheme.colorScheme.error)
        }
    } else {
        Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(label)
        }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
internal fun BackupStatusNotice(message: String): Unit {
    if (message.isBlank() || message == BACKUP_IMPORT_SUCCESS_MESSAGE) return
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("backup-status")
                .semantics {
                    liveRegion = LiveRegionMode.Polite
                    stateDescription = "Latest data management result"
                },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Data management result", style = MaterialTheme.typography.titleSmall)
            Text(message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
internal fun ShowLoading(
    hasFailed: Boolean,
    onRetry: () -> Unit,
    loadingMessage: String = "Loading your ledger…",
    failureMessage: String = "Could not load your ledger. Your saved data has not been changed.",
): Unit {
    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (hasFailed) {
                    Text(
                        failureMessage,
                        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Button(onClick = onRetry, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Try again") }
                } else {
                    CircularProgressIndicator()
                    Text(
                        loadingMessage,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
    }
}
