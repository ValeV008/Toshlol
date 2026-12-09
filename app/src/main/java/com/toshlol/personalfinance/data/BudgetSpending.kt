package com.toshlol.personalfinance.data

import java.time.LocalDate
import java.time.YearMonth

data class BudgetSpendingTransaction(
    val accountId: String,
    val amountMinor: Long,
    val isExpense: Boolean,
    val date: Long,
    val categoryId: String?,
    val tagIds: Set<String>,
)

data class BudgetSpendingDefinition(
    val id: String,
    val accountIds: Set<String>,
    val limitMinor: Long,
    val categoryIds: Set<String>,
    val tagIds: Set<String>,
)

data class BudgetSpendingPeriod(
    val month: YearMonth,
    val limitMinor: Long,
    val spentMinor: Long,
    val spentByBudgetId: Map<String, Long>,
)

object BudgetSpending {
    fun calculate(
        transactions: List<BudgetSpendingTransaction>,
        budgets: List<BudgetSpendingDefinition>,
        months: List<YearMonth>,
    ): List<BudgetSpendingPeriod> {
        val expensesByMonth: Map<YearMonth, List<BudgetSpendingTransaction>> =
            transactions
                .filter(BudgetSpendingTransaction::isExpense)
                .groupBy { transaction -> YearMonth.from(LocalDate.ofEpochDay(transaction.date)) }
        return months.map { month ->
            val expenses: List<BudgetSpendingTransaction> = expensesByMonth[month].orEmpty()
            val spentByBudgetId: Map<String, Long> =
                budgets.associate { budget ->
                    budget.id to
                        expenses
                            .filter { transaction -> transaction.matches(budget) }
                            .sumOf(BudgetSpendingTransaction::amountMinor)
                }
            BudgetSpendingPeriod(
                month = month,
                limitMinor = budgets.sumOf(BudgetSpendingDefinition::limitMinor),
                spentMinor = spentByBudgetId.values.sum(),
                spentByBudgetId = spentByBudgetId,
            )
        }
    }

    private fun BudgetSpendingTransaction.matches(budget: BudgetSpendingDefinition): Boolean =
        accountId in budget.accountIds &&
            (budget.categoryIds.isEmpty() || categoryId in budget.categoryIds) &&
            (budget.tagIds.isEmpty() || tagIds.any(budget.tagIds::contains))
}
