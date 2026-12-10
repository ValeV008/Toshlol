package com.toshlol.personalfinance.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toshlol.personalfinance.data.BudgetSpending
import com.toshlol.personalfinance.data.BudgetSpendingDefinition
import com.toshlol.personalfinance.data.BudgetSpendingPeriod
import com.toshlol.personalfinance.data.BudgetSpendingTransaction
import com.toshlol.personalfinance.data.CategoryBudget
import com.toshlol.personalfinance.data.FinanceTransaction
import com.toshlol.personalfinance.data.RecurringBudgetProgress
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.ui.viewmodel.TransactionsUiState
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val BudgetBlue: Color = Color(0xFF2878B8)

@Composable
@Suppress("ktlint:standard:no-unit-return", "UNUSED_PARAMETER")
fun BudgetsScreen(
    state: TransactionsUiState,
    actions: BudgetActions,
    onAddTransaction: () -> Unit = {},
): Unit {
    val selectedMonth: YearMonth? = runCatching { YearMonth.parse(state.budgetMonth) }.getOrNull()
    val legacyBudgets: List<CategoryBudget> = state.budgets.filter { it.month.toString() == state.budgetMonth }
    Box(
        Modifier.fillMaxSize().detectDrawerEdgeGestures(
            state.isAccountDrawerOpen,
            actions.accountDrawerChanged,
            onOpenNavigationDrawer = actions.openNavigationDrawer,
        ),
    ) {
        Column(Modifier.fillMaxSize()) {
            BudgetHeader(state, actions)
            Box(Modifier.weight(1f)) {
                if (state.isBudgetEditorVisible) {
                    BudgetEditorScreen(state, actions)
                } else {
                    BudgetListScreen(state, actions, selectedMonth, legacyBudgets)
                }
            }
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
private fun BudgetListScreen(
    state: TransactionsUiState,
    actions: BudgetActions,
    selectedMonth: YearMonth?,
    legacyBudgets: List<CategoryBudget>,
): Unit {
    Column(
        Modifier
            .fillMaxSize()
            .testTag("budgets-screen")
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BudgetMonthNavigation(selectedMonth, actions.monthChanged)
        Text("All budgets", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        state.recurringBudgets.forEach { budget ->
            BudgetProgressCard(
                state = budget.toBudgetProgressCardState(),
                currency = state.currency,
                onEdit = { actions.edit(budget) },
            )
        }
        legacyBudgets.forEach { budget ->
            BudgetProgressCard(budget.toBudgetProgressCardState(), state.currency)
        }
        if (state.recurringBudgets.isEmpty() && legacyBudgets.isEmpty()) {
            Text("No Budgets for this month.", modifier = Modifier.testTag("budget-empty-state"))
        }
        if (selectedMonth != null && state.recurringBudgets.isNotEmpty()) {
            BudgetSpendHistory(state, selectedMonth)
        }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        OutlinedButton(onClick = actions.close, modifier = Modifier.heightIn(min = 48.dp)) { Text("Back to overview") }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun BudgetSpendHistory(
    state: TransactionsUiState,
    selectedMonth: YearMonth,
): Unit {
    val months: List<YearMonth> = (0..11).map { selectedMonth.minusMonths((11 - it).toLong()) }
    val budgets: List<RecurringBudgetProgress> = state.recurringBudgets
    val definitions: List<BudgetSpendingDefinition> =
        budgets.map { budget ->
            BudgetSpendingDefinition(
                id = budget.id,
                accountIds = budget.accountIds,
                limitMinor = budget.totals.limitMinor,
                categoryIds = budget.restrictions.categoryIds,
                tagIds = budget.restrictions.tagIds,
            )
        }
    val transactions: List<BudgetSpendingTransaction> =
        state.transactions.map(FinanceTransaction::toBudgetSpendingTransaction)
    val monthly: List<BudgetSpendingPeriod> = BudgetSpending.calculate(transactions, definitions, months)
    val maxAmount: Long =
        maxOf(monthly.maxOfOrNull { period -> maxOf(period.spentMinor, period.limitMinor) } ?: 0L, 1L)
    Column(Modifier.fillMaxWidth().padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Budget spend history", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text("Monthly spending across your budgets", style = MaterialTheme.typography.bodyMedium)
        Row(
            Modifier
                .fillMaxWidth()
                .height(176.dp)
                .testTag("budget-history-chart"),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            monthly.forEach { history ->
                val spendRatio: Float = (history.spentMinor.toDouble() / maxAmount).toFloat().coerceIn(0f, 1f)
                val limitRatio: Float = (history.limitMinor.toDouble() / maxAmount).toFloat().coerceIn(0f, 1f)
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).heightIn(min = 128.dp)) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(spendRatio.coerceAtLeast(0.025f))
                                .align(Alignment.BottomCenter)
                                .background(if (history.month == selectedMonth) BudgetBlue else MaterialTheme.colorScheme.tertiary)
                                .testTag("budget-history-spent-${history.month}"),
                        )
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(
                                    min = 2.dp,
                                ).fillMaxHeight(limitRatio.coerceIn(0.025f, 1f))
                                .align(Alignment.BottomCenter),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(
                                        2.dp,
                                    ).align(Alignment.TopCenter)
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant),
                            )
                        }
                    }
                    Text(
                        history.month.month.name
                            .take(3),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun FinanceTransaction.toBudgetSpendingTransaction(): BudgetSpendingTransaction =
    BudgetSpendingTransaction(
        accountId = accountId,
        amountMinor = amountMinor,
        isExpense = direction == TransactionDirection.EXPENSE,
        date = date,
        categoryId = categoryId,
        tagIds = tagIds.toSet(),
    )

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun BudgetMonthNavigation(
    selectedMonth: YearMonth?,
    onMonthChanged: (String) -> Unit,
): Unit {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconButton(
            onClick = { selectedMonth?.minusMonths(1)?.let { onMonthChanged(it.toString()) } },
            enabled = selectedMonth != null,
            modifier =
                Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("budget-previous-month")
                    .semantics { contentDescription = "Previous month" },
        ) { Text("‹", style = MaterialTheme.typography.headlineSmall) }
        Text(
            selectedMonth?.format(DateTimeFormatter.ofPattern("MMMM yyyy")).orEmpty(),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.weight(1f).semantics { heading() }.testTag("budget-selected-month"),
        )
        IconButton(
            onClick = { selectedMonth?.plusMonths(1)?.let { onMonthChanged(it.toString()) } },
            enabled = selectedMonth != null,
            modifier =
                Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("budget-next-month")
                    .semantics { contentDescription = "Next month" },
        ) { Text("›", style = MaterialTheme.typography.headlineSmall) }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun BudgetEditorScreen(
    state: TransactionsUiState,
    actions: BudgetActions,
): Unit {
    Column(
        Modifier.fillMaxSize(),
    ) {
        Column(
            Modifier
                .weight(1f)
                .testTag("budget-editor-screen")
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BudgetEditor(state, actions)
        }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun BudgetHeader(
    state: TransactionsUiState,
    actions: BudgetActions,
): Unit {
    Row(
        Modifier.fillMaxWidth().background(BudgetBlue).padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.isBudgetEditorVisible) {
            TextButton(onClick = actions.closeEditor, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Back", color = Color.White)
            }
            Text(
                if (state.editingBudgetId == null) "New Budget" else "Edit Budget",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() }.testTag("budget-editor"),
            )
        } else {
            TextButton(
                onClick = actions.openNavigationDrawer,
                modifier =
                    Modifier.heightIn(min = 48.dp).testTag("open-navigation-drawer").semantics {
                        contentDescription = "Open navigation drawer"
                    },
            ) { Text("☰", color = Color.White, style = MaterialTheme.typography.titleLarge) }
            Text(
                "Budgets",
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                modifier =
                    Modifier
                        .testTag("current-area")
                        .semantics {
                            heading()
                            stateDescription = "Current section"
                        },
            )
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = { actions.accountDrawerChanged(true) },
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Open account selection" },
            ) { Text("◷", color = Color.White, style = MaterialTheme.typography.titleLarge) }
            IconButton(
                onClick = actions.create,
                modifier = Modifier.testTag("budget-add").semantics { contentDescription = "Create Budget" },
            ) { Text("+", color = Color.White, style = MaterialTheme.typography.headlineMedium) }
        }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun BudgetEditor(
    state: TransactionsUiState,
    actions: BudgetActions,
): Unit {
    OutlinedTextField(
        value = state.budgetName,
        onValueChange = actions.nameChanged,
        label = { Text("Budget name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("budget-name"),
    )
    OutlinedTextField(
        value = state.budgetAmount,
        onValueChange = actions.amountChanged,
        label = { Text("Monthly limit (${state.currency})") },
        keyboardOptions =
            androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
            ),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("budget-limit"),
    )
    Text("Accounts", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    state.accounts.forEach { account ->
        BudgetChoiceRow(
            BudgetChoiceState(
                account.id,
                account.name + if (account.isArchived) " · Archived" else "",
                account.id in state.budgetScope.accountIds,
                "budget-account-${account.id}",
            ),
            actions.scope.accountToggled,
        )
    }
    Text("Expense Categories", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    Text(
        "Selected: ${formatBudgetCategoryNames(state.budgetScope.restrictions.categoryIds, state.categories)}",
        style = MaterialTheme.typography.bodySmall,
    )
    state.categories.filter { it.direction == TransactionDirection.EXPENSE }.forEach { category ->
        BudgetChoiceRow(
            BudgetChoiceState(
                category.id,
                category.name + if (category.archived) " · Archived" else "",
                category.id in state.budgetScope.restrictions.categoryIds,
                "budget-category-${category.id}",
            ),
            actions.scope.categoryToggled,
        )
    }
    Text("Tags", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    Text("Selected: ${formatBudgetTagNames(state.budgetScope.restrictions.tagIds, state.tags)}", style = MaterialTheme.typography.bodySmall)
    state.tags.forEach { tag ->
        BudgetChoiceRow(
            BudgetChoiceState(
                tag.id,
                tag.name + if (tag.archived) " · Archived" else "",
                tag.id in state.budgetScope.restrictions.tagIds,
                "budget-tag-${tag.id}",
            ),
            actions.scope.tagToggled,
        )
    }
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("budget-error")) }
    Button(
        onClick = actions.save,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("budget-save"),
    ) { Text(if (state.editingBudgetId == null) "Save Budget" else "Save changes") }
    Text("Budgets repeat each month. Only Expenses in selected Accounts count.", style = MaterialTheme.typography.bodySmall)
}

private data class BudgetChoiceState(
    val id: String,
    val label: String,
    val isSelected: Boolean,
    val testTag: String,
)

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun BudgetChoiceRow(
    choice: BudgetChoiceState,
    onToggled: (String) -> Unit,
): Unit {
    androidx.compose.foundation.layout.Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag(choice.testTag)
            .selectable(selected = choice.isSelected, role = Role.Checkbox, onClick = { onToggled(choice.id) })
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = choice.isSelected, onCheckedChange = null)
        Text(choice.label, modifier = Modifier.padding(start = 8.dp))
    }
}
