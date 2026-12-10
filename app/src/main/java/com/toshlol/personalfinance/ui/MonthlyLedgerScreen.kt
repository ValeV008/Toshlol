package com.toshlol.personalfinance.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toshlol.personalfinance.data.FinanceTransaction
import com.toshlol.personalfinance.data.FinanceTransfer
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.ui.viewmodel.TransactionsUiState
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val LedgerExpenseRed: Color = Color(0xFFC9515D)
private val LedgerExpenseAmount: Color = Color(0xFFAA405E)
private val LedgerIncomeGreen: Color = Color(0xFF4D956E)
private val LedgerPage: Color = Color(0xFFF7F7F3)
private val LedgerBand: Color = Color(0xFFF2F2ED)
private val LedgerSecondary: Color = Color(0xFF85878A)

data class MonthlyLedgerActions(
    val monthChanged: (String) -> Unit,
    val categoryChanged: (String?) -> Unit,
    val tagChanged: (String?) -> Unit,
    val create: (TransactionDirection) -> Unit,
    val edit: (FinanceTransaction) -> Unit,
    val openDetails: (FinanceTransaction) -> Unit,
    val delete: (String) -> Unit,
    val editTransfer: (FinanceTransfer) -> Unit,
    val deleteTransfer: (String) -> Unit,
    val createTransfer: () -> Unit,
    val overviewAccountToggled: (String) -> Unit,
    val accountDrawerChanged: (Boolean) -> Unit,
    val overviewAllAccountsToggled: () -> Unit = {},
    val accountOrderChanged: (List<String>) -> Unit = {},
    val openNavigationDrawer: () -> Unit = {},
)

private data class LedgerDayActivity(
    val date: LocalDate,
    val activities: List<LedgerActivity>,
    val transactionSubtotalMinor: Long,
)

private data class LedgerActivity(
    val date: Long,
    val createdAt: Long,
    val id: String,
    val transaction: FinanceTransaction? = null,
    val transfer: FinanceTransfer? = null,
)

private data class LedgerCategorySummary(
    val id: String?,
    val name: String,
    val amountMinor: Long,
    val transactions: List<FinanceTransaction>,
)

private fun getCategorySummaryKey(summary: LedgerCategorySummary): String = summary.id ?: "uncategorized"

@Composable
@Suppress("ktlint:standard:no-unit-return")
fun MonthlyLedgerScreen(
    state: TransactionsUiState,
    direction: TransactionDirection,
    actions: MonthlyLedgerActions,
    isCategoryView: Boolean,
    selectedCategoryKey: String?,
    onViewChanged: (Boolean) -> Unit,
    onCategorySelected: (String) -> Unit,
    onCategoryBack: () -> Unit,
): Unit {
    val month: YearMonth = runCatching { YearMonth.parse(state.selectedMonth) }.getOrDefault(YearMonth.now())
    val isExpense: Boolean = direction == TransactionDirection.EXPENSE
    val accent: Color = if (isExpense) LedgerExpenseRed else LedgerIncomeGreen
    val selectedTransactions: List<FinanceTransaction> =
        state.monthlyOverview.transactions
            .filter { it.direction == direction }
            .filter { state.selectedCategoryId == null || it.categoryId == state.selectedCategoryId }
            .filter { state.selectedTagId == null || state.selectedTagId in it.tagIds }
            .sortedWith(compareByDescending<FinanceTransaction> { it.date }.thenByDescending { it.createdAt }.thenByDescending { it.id })
    val selectedTransfers: List<FinanceTransfer> =
        state.monthlyOverview.transfers
            .filter { transfer ->
                val relevantAccountId: String = if (isExpense) transfer.sourceAccountId else transfer.destinationAccountId
                relevantAccountId in state.selectedOverviewAccountIds && state.selectedCategoryId == null && state.selectedTagId == null
            }.sortedWith(compareByDescending<FinanceTransfer> { it.date }.thenByDescending { it.createdAt }.thenByDescending { it.id })
    val totalMinor: Long = selectedTransactions.sumOf { it.amountMinor }
    val categorySummaries: List<LedgerCategorySummary> =
        selectedTransactions
            .groupBy(FinanceTransaction::categoryId)
            .map { (categoryId, categoryTransactions) ->
                LedgerCategorySummary(
                    categoryId,
                    categoryId?.let { id -> state.categories.firstOrNull { it.id == id }?.name } ?: "Uncategorized",
                    categoryTransactions.sumOf(FinanceTransaction::amountMinor),
                    categoryTransactions,
                )
            }.sortedWith(compareByDescending<LedgerCategorySummary> { it.amountMinor }.thenBy { it.name.lowercase() })
    val days: List<LedgerDayActivity> = buildLedgerDays(selectedTransactions, selectedTransfers)
    val selectedAccountNames: String =
        state.accounts
            .filter { it.id in state.selectedOverviewAccountIds }
            .joinToString { it.name }
            .ifEmpty { "No Accounts selected" }
    Box(
        Modifier
            .fillMaxSize()
            .background(LedgerPage)
            .detectDrawerEdgeGestures(
                state.isAccountDrawerOpen,
                actions.accountDrawerChanged,
                onOpenNavigationDrawer = actions.openNavigationDrawer,
            ),
    ) {
        Column(Modifier.fillMaxSize()) {
            LedgerHeader(month, accent, selectedAccountNames, totalMinor, state, actions)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                LedgerViewTabs(isCategoryView, accent, { onViewChanged(false) }, { onViewChanged(true) })
                LedgerFilters(state, actions)
                val selectedCategorySummary: LedgerCategorySummary? =
                    categorySummaries.firstOrNull { getCategorySummaryKey(it) == selectedCategoryKey }
                if (isCategoryView && selectedCategoryKey == null) {
                    if (categorySummaries.isEmpty()) {
                        LedgerEmptyState(isExpense)
                    } else {
                        categorySummaries.forEach { summary ->
                            LedgerCategoryRow(summary, state, accent) { onCategorySelected(getCategorySummaryKey(summary)) }
                        }
                    }
                } else if (isCategoryView) {
                    selectedCategorySummary?.let { summary ->
                        LedgerCategoryDrillDown(summary, isExpense, state, actions, onCategoryBack)
                    } ?: LedgerEmptyState(isExpense)
                } else if (days.isEmpty()) {
                    LedgerEmptyState(isExpense)
                } else {
                    days.forEach { day -> LedgerDayRows(day, isExpense, state, actions) }
                }
            }
            ReferenceQuickActions(actions.create, actions.createTransfer, LocalDensity.current.fontScale >= 1.2f)
        }
        ReferenceAccountDrawer(
            state,
            ReferenceAccountDrawerActions(
                close = { actions.accountDrawerChanged(false) },
                monthChanged = actions.monthChanged,
                accountToggled = actions.overviewAccountToggled,
                allAccountsToggled = actions.overviewAllAccountsToggled,
                accountOrderChanged = actions.accountOrderChanged,
            ),
            isVisible = state.isAccountDrawerOpen,
        )
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun LedgerViewTabs(
    isCategoryView: Boolean,
    accent: Color,
    showDateView: () -> Unit,
    showCategoryView: () -> Unit,
): Unit {
    Row(Modifier.fillMaxWidth().background(accent), horizontalArrangement = Arrangement.SpaceEvenly) {
        TextButton(
            onClick = showDateView,
            modifier =
                Modifier.weight(1f).testTag("ledger-tab-by-date").semantics {
                    contentDescription = if (isCategoryView) "By date" else "By date, selected"
                },
        ) {
            Text("By date", color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
        TextButton(
            onClick = showCategoryView,
            modifier =
                Modifier.weight(1f).testTag("ledger-tab-by-category").semantics {
                    contentDescription = if (isCategoryView) "By category, selected" else "By category"
                },
        ) {
            Text("By category", color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun LedgerEmptyState(isExpense: Boolean): Unit {
    val emptyMessage: String =
        if (isExpense) {
            "No Expenses activity for this month and Account selection."
        } else {
            "No Income activity for this month and Account selection."
        }
    Text(
        emptyMessage,
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp).testTag("ledger-empty-state"),
        color = LedgerSecondary,
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun LedgerCategoryRow(
    summary: LedgerCategorySummary,
    state: TransactionsUiState,
    accent: Color,
    onClick: () -> Unit,
): Unit {
    TextButton(
        onClick = onClick,
        modifier =
            Modifier
                .fillMaxWidth()
                .background(Color.White)
                .heightIn(min = 72.dp)
                .padding(horizontal = 18.dp, vertical = 5.dp)
                .testTag("ledger-category-${summary.name.lowercase().replace(' ', '-')}"),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(summary.name, Modifier.weight(1f), color = Color(0xFF292B2F), style = MaterialTheme.typography.titleMedium)
            Text(
                formatDisplayAmount(summary.amountMinor, state.currency),
                color = accent,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun LedgerCategoryDrillDown(
    summary: LedgerCategorySummary,
    isExpense: Boolean,
    state: TransactionsUiState,
    actions: MonthlyLedgerActions,
    onBack: () -> Unit,
): Unit {
    Row(Modifier.fillMaxWidth().background(LedgerBand).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack, modifier = Modifier.testTag("ledger-category-back")) { Text("Categories") }
        Text(summary.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text(
            formatDisplayAmount(summary.amountMinor, state.currency),
            Modifier.testTag("ledger-category-total"),
            color = if (isExpense) LedgerExpenseAmount else LedgerIncomeGreen,
        )
    }
    buildLedgerDays(summary.transactions, emptyList()).forEach { day -> LedgerDayRows(day, isExpense, state, actions) }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun LedgerHeader(
    month: YearMonth,
    accent: Color,
    selectedAccountNames: String,
    totalMinor: Long,
    state: TransactionsUiState,
    actions: MonthlyLedgerActions,
): Unit {
    Column(Modifier.fillMaxWidth().background(accent).padding(horizontal = 18.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = { actions.monthChanged(month.minusMonths(1).toString()) },
                modifier = Modifier.testTag("ledger-previous-month"),
            ) { Text("‹", color = Color.White, fontSize = 28.sp) }
            Text(
                month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
                Modifier.weight(1f),
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
            )
            TextButton(
                onClick = { actions.monthChanged(month.plusMonths(1).toString()) },
                modifier = Modifier.testTag("ledger-next-month"),
            ) { Text("›", color = Color.White, fontSize = 28.sp) }
        }
        val isLargeFont: Boolean = LocalDensity.current.fontScale >= 1.2f
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    selectedAccountNames,
                    Modifier.testTag("ledger-account-summary"),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (isLargeFont) {
                    Text(
                        "${formatDisplayAmount(totalMinor, state.currency)} this month",
                        Modifier.testTag("ledger-month-total").padding(top = 4.dp, bottom = 8.dp),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            if (!isLargeFont) {
                Text(
                    "${formatDisplayAmount(totalMinor, state.currency)} this month",
                    Modifier.testTag("ledger-month-total").padding(horizontal = 8.dp),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            TextButton(
                onClick = { actions.accountDrawerChanged(true) },
                modifier =
                    Modifier.heightIn(min = 48.dp).testTag("open-account-drawer").semantics {
                        contentDescription = "Open account selection"
                    },
            ) { Text("◷", color = Color.White, style = MaterialTheme.typography.titleLarge) }
        }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun LedgerFilters(
    state: TransactionsUiState,
    actions: MonthlyLedgerActions,
): Unit {
    val isLargeFont: Boolean = LocalDensity.current.fontScale >= 1.2f
    val filterModifier: Modifier = if (isLargeFont) Modifier.fillMaxWidth() else Modifier
    val rowModifier: Modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
    if (isLargeFont) {
        Column(rowModifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LedgerFilter(
                "Category",
                state.categories.map {
                    it.id to (it.name + if (it.archived) " (Archived)" else "")
                },
                state.selectedCategoryId,
                actions.categoryChanged,
                filterModifier,
            )
            LedgerFilter(
                "Tag",
                state.tags.map {
                    it.id to (it.name + if (it.archived) " (Archived)" else "")
                },
                state.selectedTagId,
                actions.tagChanged,
                filterModifier,
            )
        }
    } else {
        Row(rowModifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            LedgerFilter(
                "Category",
                state.categories.map {
                    it.id to (it.name + if (it.archived) " (Archived)" else "")
                },
                state.selectedCategoryId,
                actions.categoryChanged,
            )
            LedgerFilter(
                "Tag",
                state.tags.map { it.id to (it.name + if (it.archived) " (Archived)" else "") },
                state.selectedTagId,
                actions.tagChanged,
            )
        }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun LedgerDayRows(
    day: LedgerDayActivity,
    isExpense: Boolean,
    state: TransactionsUiState,
    actions: MonthlyLedgerActions,
): Unit {
    val dayTag: String = "ledger-day-${day.date.toEpochDay()}"
    Column(Modifier.fillMaxWidth().testTag(dayTag)) {
        Row(
            Modifier.fillMaxWidth().background(LedgerBand).padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                day.date.format(DateTimeFormatter.ofPattern("EEE, MMMM d, yyyy", Locale.getDefault())),
                Modifier.weight(1f),
                color = LedgerSecondary,
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                formatDisplayAmount(day.transactionSubtotalMinor, state.currency),
                Modifier.testTag("ledger-day-subtotal-${day.date.toEpochDay()}"),
                color = LedgerSecondary,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        day.activities.forEach { activity ->
            val transaction: FinanceTransaction? = activity.transaction
            val transfer: FinanceTransfer? = activity.transfer
            if (transaction != null) LedgerTransactionRow(transaction, isExpense, state, actions)
            if (transfer != null) LedgerTransferRow(transfer, isExpense, state, actions)
        }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun LedgerTransactionRow(
    transaction: FinanceTransaction,
    isExpense: Boolean,
    state: TransactionsUiState,
    actions: MonthlyLedgerActions,
): Unit {
    val canEdit: Boolean = state.accounts.firstOrNull { it.id == transaction.accountId }?.isArchived == false
    val categoryName: String = formatTransactionCategory(transaction, state.categories) ?: "Uncategorized"
    val tagNames: List<String> = formatTransactionTags(transaction, state.tags)
    val amountColor: Color = if (isExpense) LedgerExpenseAmount else LedgerIncomeGreen
    TextButton(
        onClick = { actions.openDetails(transaction) },
        enabled = canEdit,
        modifier =
            Modifier
                .fillMaxWidth()
                .background(Color.White)
                .heightIn(min = 72.dp)
                .padding(horizontal = 18.dp, vertical = 5.dp)
                .testTag("ledger-transaction-${transaction.id}"),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(categoryName, color = Color(0xFF292B2F), style = MaterialTheme.typography.titleMedium)
                if (tagNames.isNotEmpty()) {
                    Text(
                        tagNames.joinToString(),
                        color = LedgerSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                transaction.note?.takeIf(String::isNotBlank)?.let { note: String ->
                    Text(note, color = LedgerSecondary, style = MaterialTheme.typography.bodyMedium)
                }
                Text(transaction.accountName, color = LedgerSecondary, style = MaterialTheme.typography.bodySmall)
            }
            if (transaction.splitGroupId != null) TransactionSplitMarker()
            Spacer(Modifier.width(12.dp))
            Text(
                formatDisplayAmount(transaction.amountMinor, state.currency),
                color = amountColor,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun LedgerTransferRow(
    transfer: FinanceTransfer,
    isExpense: Boolean,
    state: TransactionsUiState,
    actions: MonthlyLedgerActions,
): Unit {
    val canEdit: Boolean =
        state.accounts.filter { it.id == transfer.sourceAccountId || it.id == transfer.destinationAccountId }.all { !it.isArchived }
    val label: String = if (isExpense) "Transfer out" else "Transfer in"
    val sign: String = if (isExpense) "-" else "+"
    TextButton(
        onClick = { actions.editTransfer(transfer) },
        enabled = canEdit,
        modifier =
            Modifier
                .fillMaxWidth()
                .background(Color.White)
                .heightIn(min = 72.dp)
                .padding(horizontal = 18.dp, vertical = 5.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "$sign${formatDisplayAmount(transfer.amountMinor, state.currency)} \u00B7 $label",
                    color = Color(0xFF34363A),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "${transfer.sourceAccountName} to ${transfer.destinationAccountName}",
                    color = LedgerSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun LedgerFilter(
    label: String,
    options: List<Pair<String, String>>,
    selectedId: String?,
    onSelected: (String?) -> Unit,
    modifier: Modifier = Modifier,
): Unit {
    var isExpanded: Boolean by remember { mutableStateOf(false) }
    val selectedName: String = options.firstOrNull { it.first == selectedId }?.second ?: "All $label"
    Column(modifier) {
        TextButton(onClick = {
            isExpanded = true
        }, modifier = modifier.heightIn(min = 48.dp).testTag("ledger-filter-$label")) { Text("$label: $selectedName") }
        DropdownMenu(expanded = isExpanded, onDismissRequest = { isExpanded = false }) {
            DropdownMenuItem(modifier = Modifier.testTag("ledger-filter-option-$label-all"), text = { Text("All $label") }, onClick = {
                onSelected(null)
                isExpanded = false
            })
            options.forEach { option ->
                DropdownMenuItem(
                    modifier =
                        Modifier.testTag(
                            "ledger-filter-option-$label-${option.second}",
                        ),
                    text = { Text(option.second) },
                    onClick = {
                        onSelected(option.first)
                        isExpanded = false
                    },
                )
            }
        }
    }
}

private fun buildLedgerDays(
    transactions: List<FinanceTransaction>,
    transfers: List<FinanceTransfer>,
): List<LedgerDayActivity> {
    val activities: List<LedgerActivity> =
        transactions.map { LedgerActivity(it.date, it.createdAt, it.id, transaction = it) } +
            transfers.map { LedgerActivity(it.date, it.createdAt, it.id, transfer = it) }
    return activities
        .groupBy { LocalDate.ofEpochDay(it.date) }
        .map { (date, dayActivities) ->
            val orderedActivities: List<LedgerActivity> =
                dayActivities.sortedWith(compareByDescending<LedgerActivity> { it.createdAt }.thenByDescending { it.id })
            val dailyTransactionTotal: Long =
                orderedActivities
                    .mapNotNull(
                        LedgerActivity::transaction,
                    ).sumOf(FinanceTransaction::amountMinor)
            LedgerDayActivity(date, orderedActivities, dailyTransactionTotal)
        }.sortedByDescending(LedgerDayActivity::date)
}
