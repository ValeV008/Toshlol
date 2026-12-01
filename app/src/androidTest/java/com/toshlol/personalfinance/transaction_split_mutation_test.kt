@file:Suppress("ktlint:standard:filename", "ktlint:standard:no-unit-return")

package com.toshlol.personalfinance

import android.content.Context
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.toshlol.personalfinance.data.Account
import com.toshlol.personalfinance.data.AccountType
import com.toshlol.personalfinance.data.AppDatabase
import com.toshlol.personalfinance.data.AppPreferences
import com.toshlol.personalfinance.data.CategoryDraft
import com.toshlol.personalfinance.data.FinanceTransaction
import com.toshlol.personalfinance.data.RecurringBudgetDraft
import com.toshlol.personalfinance.data.RoomRecurringBudgetRepository
import com.toshlol.personalfinance.data.RoomTransactionRepository
import com.toshlol.personalfinance.data.TagDraft
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.data.TransactionDraft
import com.toshlol.personalfinance.data.TransactionSplitDraft
import com.toshlol.personalfinance.data.TransactionSplitPartDraft
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class TransactionSplitMutationTest {
    private val composeRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity> = createAndroidComposeRule()
    private val ui: FinanceUiDriver = FinanceUiDriver(composeRule)
    private val seed: SeedExpenseParts = SeedExpenseParts()

    @get:Rule
    val rules: RuleChain =
        RuleChain
            .outerRule(
                TestRule { base, description ->
                    if (description.methodName == "showMutationControlsAtLargeFont") {
                        LargeSplitFontRule().apply(base, description)
                    } else {
                        base
                    }
                },
            ).around(ResetFinanceDataRule())
            .around(seed)
            .around(composeRule)
            .around(UiFailureArtifactsRule(composeRule))

    @Test
    fun editPartAndRecalculateCurrentTotal(): Unit {
        openFirstPart()
        composeRule.onNodeWithTag("transaction-details-edit").performClick()
        ui.showText("Edit expense part").assertHasNoClickAction()
        composeRule.onAllNodesWithTag("transaction-direction-INCOME").assertCountEquals(0)
        composeRule.onAllNodesWithTag("transaction-direction-EXPENSE").assertCountEquals(0)
        composeRule.onNodeWithTag("transaction-amount").performClick()
        composeRule.onNodeWithTag("amount-key-C").performClick()
        ui.clickText("Done")
        composeRule.onNodeWithTag("transaction-save").performClick()
        composeRule.onNodeWithTag("transaction-validation-error").assertTextContains("Enter a positive amount.")
        captureEditor("invalid-amount")
        assertEquals(6000L, loadTransactions().sumOf(FinanceTransaction::amountMinor))
        enterCorrectedAmount()
        ui.clickText("Category", "transaction-form")
        ui.clickText("Dining", "transaction-category-picker")
        ui.clickText("Tags", "transaction-form")
        ui.clickText("Lunch", "transaction-tags-picker")
        ui.clickText("Done", "transaction-tags-picker")
        composeRule.onNodeWithTag("transaction-open-note").performScrollTo().performClick()
        ui.enterText("Note (optional)", "Work lunch")
        ui.clickText("Done")
        captureEditor("edited-expense-part")
        savePart()
        composeRule.onNodeWithTag("transaction-detail-amount").assertTextContains("EUR 45.00")
        composeRule.onNodeWithTag("transaction-detail-Category").performScrollTo().assertTextContains("Dining")
        composeRule.onNodeWithTag("transaction-detail-Tags").performScrollTo().assertTextContains("Lunch")
        composeRule.onNodeWithTag("transaction-detail-Note").performScrollTo().assertTextContains("Work lunch")
        composeRule.onNodeWithTag("split-combined-total").performScrollTo().assertTextContains("EUR 65.00", substring = true)
        capture("edited-split-total")
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithTag("ledger-day-subtotal-${seed.date}").assertTextContains("EUR 65.00")
        composeRule.onNodeWithTag("ledger-filter-Tag").performClick()
        composeRule.onNodeWithTag("ledger-filter-option-Tag-Lunch").performClick()
        composeRule.onNodeWithTag("ledger-day-subtotal-${seed.date}").assertTextContains("EUR 45.00")
        composeRule.onNodeWithTag("ledger-filter-Tag").performClick()
        composeRule.onNodeWithTag("ledger-filter-option-Tag-all").performClick()
        composeRule.onNodeWithTag("ledger-tab-by-category").performClick()
        composeRule.onNodeWithTag("ledger-category-dining").assertTextContains("EUR 45.00")
        openArea("Budgets")
        ui.showText("Spent  EUR 45.00", "budgets-screen")
        val saved: List<FinanceTransaction> = loadTransactions()
        assertEquals(setOf(TransactionDirection.EXPENSE), saved.map(FinanceTransaction::direction).toSet())
        assertEquals(6500L, saved.sumOf(FinanceTransaction::amountMinor))
        assertEquals(2000L, saved.first { it.note == "Second part" }.amountMinor)
    }

    @Test
    fun changeSharedAccountOrDateAtomically(): Unit {
        openFirstPart()
        composeRule.onNodeWithTag("transaction-details-edit").performClick()
        ui.showText("Account and date changes apply to all parts of this split.", "transaction-form")
        ui.clickText("Account", "transaction-form")
        ui.clickText("Savings", "transaction-account-picker")
        ui.clickText("Date", "transaction-form")
        val nextMonth: YearMonth = seed.month.plusMonths(1)
        composeRule.onNodeWithContentDescription("Change to next month").performClick()
        val dateLabel: String = nextMonth.atDay(1).format(DateTimeFormatter.ofPattern("EEEE, MMMM d, uuuu", Locale.US))
        ui.clickText(dateLabel, "transaction-calendar")
        composeRule.onNodeWithTag("transaction-calendar-done").performClick()
        captureEditor("shared-account-and-date")
        savePart()
        composeRule.onNodeWithTag("transaction-detail-Account").performScrollTo().assertTextContains("Savings")
        composeRule.onNodeWithTag("transaction-detail-Date").performScrollTo().assertTextContains(nextMonth.atDay(1).toString())
        val saved: List<FinanceTransaction> = loadTransactions()
        assertEquals(setOf("Savings"), saved.map(FinanceTransaction::accountName).toSet())
        assertEquals(setOf(nextMonth.atDay(1).toEpochDay()), saved.map(FinanceTransaction::date).toSet())
        composeRule.onNodeWithContentDescription("Back").performClick()
        ui.showText("No Expenses activity for this month and Account selection.")
        composeRule.onNodeWithTag("ledger-next-month").performClick()
        ui.showText("Second part")
        composeRule.onNodeWithTag("ledger-day-subtotal-${nextMonth.atDay(1).toEpochDay()}").assertTextContains("EUR 60.00")
        capture("moved-split-month")
        openArea("Budgets")
        val monthLabel: String = nextMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
        composeRule.onNodeWithTag("budget-selected-month").assertTextContains(monthLabel)
        ui.showText("Spent  EUR 60.00", "budgets-screen")
        capture("moved-split-budget")
    }

    @Test
    fun deletePartAndNormalizeSoleSurvivor(): Unit {
        openFirstPart()
        val before: List<FinanceTransaction> = loadTransactions()
        composeRule.onNodeWithTag("transaction-details-delete").performClick()
        ui.showText("Only this part will be deleted. The other parts will be kept.")
        capture("delete-part-confirmation")
        ui.clickText("Cancel")
        assertEquals(before, loadTransactions())
        composeRule.onNodeWithTag("transaction-details-delete").performClick()
        confirmPartDeletion()
        ui.showText("Second part")
        composeRule.onAllNodesWithContentDescription("Transaction split part", useUnmergedTree = true).assertCountEquals(0)
        composeRule.onNodeWithTag("ledger-day-subtotal-${seed.date}").assertTextContains("EUR 20.00")
        capture("ordinary-survivor-row")
        ui.clickText("Second part")
        composeRule.onAllNodesWithTag("split-combined-total").assertCountEquals(0)
        ui.showText("Split", "transaction-details")
        capture("ordinary-survivor-details")
        ui.clickText("Split", "transaction-details")
        composeRule.onNodeWithTag("transaction-split-form").assertIsDisplayed()
        val survivor: FinanceTransaction = loadTransactions().single()
        assertEquals(before.first { it.note == "Second part" }.id, survivor.id)
        assertNull(survivor.splitGroupId)
    }

    @Test
    fun showMutationControlsAtLargeFont(): Unit {
        awaitLargeSplitFont(composeRule)
        openFirstPart()
        composeRule.onNodeWithTag("transaction-details-edit").assertIsDisplayed().performClick()
        ui.showText("Account and date changes apply to all parts of this split.", "transaction-form")
        captureEditor("shared-fields-large-font")
        enterCorrectedAmount()
        captureEditor("edited-expense-part-large-font")
        savePart()
        composeRule.onNodeWithTag("split-combined-total").performScrollTo().assertTextContains("EUR 65.00", substring = true)
        capture("edited-split-total-large-font")
        composeRule.onNodeWithTag("transaction-details-delete").assertIsDisplayed().performClick()
        ui.showText("Only this part will be deleted. The other parts will be kept.")
        capture("delete-confirmation-large-font")
        confirmPartDeletion()
        ui.clickText("Second part")
        ui.showText("Split", "transaction-details")
        capture("ordinary-survivor-large-font")
    }

    @Test
    fun showsArchivedSplitHistoryReadOnly(): Unit {
        ui.showOverview()
        openArea("Accounts")
        ui.clickText("Archive Cash")
        val accountId: String = loadTransactions().first().accountId
        val cardTag: String = "account-card-$accountId"
        composeRule.waitUntil(15000) { composeRule.onAllNodesWithTag(cardTag).fetchSemanticsNodes().isEmpty() }
        composeRule.onNodeWithTag("accounts-view-Archived").performClick()
        ui.clickText("View Cash history", cardTag)
        ui.showText("Read-only history")
        ui.showText("Expense \u00B7 -EUR 40.00").assertHasNoClickAction()
        ui.showText("Expense \u00B7 -EUR 20.00").assertHasNoClickAction()
        composeRule.onNodeWithText("Delete").assertDoesNotExist()
        assertEquals(2, loadTransactions().size)
    }

    @Test
    fun editsIncomePartWithFixedDirection(): Unit {
        openFirstPart("Incomes")
        composeRule.onNodeWithContentDescription("Edit split part").performClick()
        ui.showText("Edit income part").assertHasNoClickAction()
        composeRule.onAllNodesWithTag("transaction-direction-EXPENSE").assertCountEquals(0)
        enterCorrectedAmount()
        captureEditor("edited-income-part")
        savePart()
        composeRule.onNodeWithTag("split-combined-total").performScrollTo().assertTextContains("EUR 65.00", substring = true)
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithTag("ledger-day-subtotal-${seed.date}").assertTextContains("EUR 65.00")
        val saved: List<FinanceTransaction> = loadTransactions(TransactionDirection.INCOME)
        assertEquals(4500L, saved.first { it.note == "First part" }.amountMinor)
        assertEquals(2000L, saved.first { it.note == "Second part" }.amountMinor)
    }

    private fun enterCorrectedAmount(): Unit {
        composeRule.onNodeWithTag("transaction-amount").performScrollTo().performClick()
        composeRule.onNodeWithTag("amount-key-C").performClick()
        "4500".forEach { digit: Char -> composeRule.onNodeWithTag("amount-key-$digit").performClick() }
        ui.clickText("Done")
    }

    private fun openFirstPart(area: String = "Expenses"): Unit {
        ui.showOverview()
        openArea(area)
        ui.clickText("First part")
    }

    private fun openArea(area: String): Unit {
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-$area").performClick()
    }

    private fun savePart(): Unit {
        composeRule.onNodeWithTag("transaction-save").performClick()
        composeRule.waitUntil(15000) { composeRule.onAllNodesWithTag("transaction-form").fetchSemanticsNodes().isEmpty() }
    }

    private fun confirmPartDeletion(): Unit = ui.click(hasText("Delete") and hasAnyAncestor(isDialog()))

    private fun capture(name: String): Unit {
        composeRule.waitForIdle()
        saveTestScreenshot(TestScreenshotEvidence("ui-reference-refresh-09", "$name.png"))
    }

    private fun captureEditor(name: String): Unit =
        saveTestScreenshot(
            TestScreenshotEvidence(
                "ui-reference-refresh-09",
                "$name.png",
                composeRule.onNodeWithTag("transaction-form").captureToImage().asAndroidBitmap(),
            ),
        )

    private fun loadTransactions(direction: TransactionDirection = TransactionDirection.EXPENSE): List<FinanceTransaction> =
        runBlocking {
            RoomTransactionRepository(AppDatabase.getInstance(ApplicationProvider.getApplicationContext()))
                .loadTransactions()
                .filter { it.direction == direction }
        }

    private class SeedExpenseParts : ExternalResource() {
        val month: YearMonth = YearMonth.now()
        val date: Long = month.atDay(10).toEpochDay()

        override fun before(): Unit {
            val context: Context = ApplicationProvider.getApplicationContext()
            runBlocking {
                val database: AppDatabase = AppDatabase.getInstance(context)
                val fixtures: FinanceTestFixtures = FinanceTestFixtures(database)
                val cash: Account = fixtures.createFirstAccount()
                val savings: Account = fixtures.accounts.createAccount("Savings", AccountType.BANK, 0, 0)
                val diningId: String =
                    fixtures.organization
                        .saveCategory(CategoryDraft(name = "Dining", direction = TransactionDirection.EXPENSE))
                        .categories
                        .single()
                        .id
                val lunchId: String =
                    fixtures.organization
                        .saveTag(TagDraft(name = "Lunch", categoryId = diningId))
                        .tags
                        .single()
                        .id
                TransactionDirection.entries.forEach { direction ->
                    val original: FinanceTransaction =
                        fixtures.transactions
                            .save(
                                TransactionDraft(accountId = cash.id, amountMinor = 6000, direction = direction, date = date, note = null),
                            ).single { it.direction == direction }
                    fixtures.transactions.createSplit(
                        TransactionSplitDraft(
                            original.id,
                            original.updatedAt,
                            listOf(
                                TransactionSplitPartDraft(4000, note = "First part"),
                                TransactionSplitPartDraft(2000, note = "Second part"),
                            ),
                        ),
                    )
                }
                RoomRecurringBudgetRepository(database).save(
                    RecurringBudgetDraft(
                        id = null,
                        name = "Work lunches",
                        limitMinor = 10000,
                        accountIds = setOf(cash.id),
                        categoryIds = setOf(diningId),
                        tagIds = setOf(lunchId),
                    ),
                    month,
                )
                RoomRecurringBudgetRepository(database).save(
                    RecurringBudgetDraft(id = null, name = "Total expenses", limitMinor = 10000, accountIds = setOf(cash.id, savings.id)),
                    month,
                )
                AppPreferences(context).saveOverviewAccountIds(setOf(cash.id, savings.id))
            }
        }
    }
}
