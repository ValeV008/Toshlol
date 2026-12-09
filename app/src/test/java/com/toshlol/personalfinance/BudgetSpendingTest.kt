package com.toshlol.personalfinance

import com.toshlol.personalfinance.data.BudgetSpending
import com.toshlol.personalfinance.data.BudgetSpendingDefinition
import com.toshlol.personalfinance.data.BudgetSpendingPeriod
import com.toshlol.personalfinance.data.BudgetSpendingTransaction
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class BudgetSpendingTest {
    @Test
    @Suppress("ktlint:standard:no-unit-return")
    fun calculateCountsMatchingExpensesIndependentlyForEachBudgetAndMonth(): Unit {
        val january: YearMonth = YearMonth.of(2026, 1)
        val february: YearMonth = january.plusMonths(1)
        val transactions: List<BudgetSpendingTransaction> =
            listOf(
                createTransaction(
                    "cash",
                    200,
                    "food",
                    setOf("work"),
                    LocalDate.of(2026, 1, 5),
                    true,
                ),
                createTransaction(
                    "cash",
                    300,
                    "food",
                    setOf("personal"),
                    LocalDate.of(2026, 1, 6),
                    true,
                ),
                createTransaction(
                    "bank",
                    500,
                    "food",
                    setOf("work"),
                    LocalDate.of(2026, 1, 7),
                    true,
                ),
                createTransaction(
                    "cash",
                    600,
                    "travel",
                    setOf("work"),
                    LocalDate.of(2026, 1, 8),
                    true,
                ),
                createTransaction(
                    "cash",
                    900,
                    "food",
                    setOf("work"),
                    LocalDate.of(2026, 1, 9),
                    false,
                ),
                createTransaction(
                    "cash",
                    700,
                    "food",
                    setOf("work"),
                    LocalDate.of(2026, 2, 1),
                    true,
                ),
            )
        val budgets: List<BudgetSpendingDefinition> =
            listOf(
                BudgetSpendingDefinition("all-cash", setOf("cash"), 1_000, emptySet(), emptySet()),
                BudgetSpendingDefinition("work-food", setOf("cash"), 500, setOf("food"), setOf("work")),
            )
        val actual: List<BudgetSpendingPeriod> =
            BudgetSpending.calculate(transactions, budgets, listOf(january, february))
        assertEquals(2, actual.size)
        assertEquals(1_500L, actual[0].limitMinor)
        assertEquals(1_300L, actual[0].spentMinor)
        assertEquals(mapOf("all-cash" to 1_100L, "work-food" to 200L), actual[0].spentByBudgetId)
        assertEquals(1_500L, actual[1].limitMinor)
        assertEquals(1_400L, actual[1].spentMinor)
        assertEquals(mapOf("all-cash" to 700L, "work-food" to 700L), actual[1].spentByBudgetId)
    }

    private fun createTransaction(
        accountId: String,
        amountMinor: Long,
        categoryId: String,
        tagIds: Set<String>,
        date: LocalDate,
        isExpense: Boolean,
    ): BudgetSpendingTransaction = BudgetSpendingTransaction(accountId, amountMinor, isExpense, date.toEpochDay(), categoryId, tagIds)
}
