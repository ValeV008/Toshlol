@file:Suppress("ktlint:standard:filename", "ktlint:standard:no-unit-return")

package com.toshlol.personalfinance

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.toshlol.personalfinance.data.Account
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
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class TransactionSplitUiTest {
    private val composeRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity> = createAndroidComposeRule()
    private val ui: FinanceUiDriver = FinanceUiDriver(composeRule)
    private val seed: SeedSplitRule = SeedSplitRule()

    @get:Rule
    val rules: RuleChain =
        RuleChain
            .outerRule(
                ResetFinanceDataRule(),
            ).around(seed)
            .around(composeRule)
            .around(UiFailureArtifactsRule(composeRule))

    @Test
    fun showSeparatePartsAndRelatedDetails(): Unit {
        openOriginal("Expenses", "Expense original")
        ui.clickText("Split", "transaction-details")
        capture("expense-creation-empty")
        composeRule.onNodeWithTag("split-save").performClick()
        ui.showText("Enter a positive amount for every part.", "split-parts")
        capture("allocation-validation")
        fillPart(0, "4000", "Groceries", "Food note", "Shared purchase")
        composeRule.onNodeWithTag("split-save").performClick()
        ui.showText("Enter a positive amount for every part.", "split-parts")
        fillPart(1, "2000", "Household", "Home note")
        composeRule.onNodeWithTag("split-remaining").performScrollTo().assertTextContains("0.00 € remaining", substring = true)
        capture("expense-creation-complete")
        composeRule.onNodeWithTag("split-save").performClick()
        composeRule.waitUntil(15000) { composeRule.onAllNodesWithTag("transaction-split-form").fetchSemanticsNodes().isEmpty() }
        composeRule.onNodeWithTag("transaction-details-edit").assertIsDisplayed()
        composeRule.onNodeWithTag("transaction-details-delete").assertIsDisplayed()
        composeRule.onNodeWithTag("transaction-detail-Note").performScrollTo().assertTextContains("Food note")
        composeRule.onNodeWithTag("split-combined-total").performScrollTo().assertTextContains("60.00 €", substring = true)
        val parts: List<FinanceTransaction> = loadParts(TransactionDirection.EXPENSE)
        assertEquals(listOf(2000L, 4000L), parts.map { it.amountMinor }.sorted())
        val relatedId: String = parts.first { it.note == "Home note" }.id
        composeRule.onNodeWithTag("related-part-$relatedId").performScrollTo().performClick()
        composeRule.onNodeWithTag("transaction-detail-amount").assertIsDisplayed().assertTextContains("20.00 €")
        capture("expense-part-details-top")
        composeRule.onNodeWithTag("transaction-detail-Note").performScrollTo().assertTextContains("Home note")
        capture("expense-related-details")
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onAllNodesWithContentDescription("Transaction split part", useUnmergedTree = true).assertCountEquals(2)
        ui.showText("Home note")
        composeRule.onNodeWithTag("ledger-day-subtotal-${LocalDate.now().toEpochDay()}").assertTextContains("60.00 €")
        capture("expense-marked-rows")
        composeRule.onNodeWithTag("ledger-tab-by-category").performClick()
        composeRule.onNodeWithTag("ledger-category-groceries").assertTextContains("40.00 €")
        composeRule.onNodeWithTag("ledger-category-household").assertTextContains("20.00 €")
        capture("part-category-summary")
        openArea("Budgets")
        val budgetId: String =
            runBlocking {
                RoomRecurringBudgetRepository(AppDatabase.getInstance(ApplicationProvider.getApplicationContext()))
                    .load(YearMonth.now())
                    .single { it.name == "Groceries" }
                    .id
            }
        composeRule.onNodeWithTag("budget-card-$budgetId").assertTextContains("Remaining  60.00 €")
        capture("part-budget-cards")
    }

    @Test
    fun createIncomeAndDiscardAllocationWithoutMutation(): Unit {
        openOriginal("Incomes", "Income original")
        ui.clickText("Split", "transaction-details")
        fillPart(0, "4000", null, "First income")
        composeRule.onNodeWithContentDescription("Cancel split").performClick()
        ui.clickText("Keep editing")
        composeRule.onNodeWithTag("transaction-split-form").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Cancel split").performClick()
        ui.clickText("Discard")
        assertEquals(1, loadParts(TransactionDirection.INCOME).size)
        ui.clickText("Split", "transaction-details")
        fillPart(0, "4000", null, "First income")
        fillPart(1, "2000", null, "Second income")
        composeRule.onNodeWithTag("split-add-part").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Remove part 3").performScrollTo().performClick()
        composeRule.onNodeWithTag("split-remaining").performScrollTo().assertTextContains("0.00 € remaining", substring = true)
        capture("income-creation-complete")
        composeRule.onNodeWithTag("split-save").performClick()
        composeRule.waitUntil(15000) { composeRule.onAllNodesWithTag("transaction-split-form").fetchSemanticsNodes().isEmpty() }
        composeRule.onNodeWithTag("split-combined-total").performScrollTo().assertTextContains("60.00 €", substring = true)
        capture("income-related-details")
        composeRule.onNodeWithContentDescription("Back").performClick()
        ui.showText("First income")
        capture("income-marked-rows")
        assertEquals(6000L, loadParts(TransactionDirection.INCOME).sumOf { it.amountMinor })
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        assertEquals(2, loadParts(TransactionDirection.INCOME).size)
    }

    private fun openOriginal(
        area: String,
        note: String,
        tag: String? = null,
    ): Unit {
        ui.showOverview()
        openArea(area)
        ui.clickText(note)
        ui.showText("Split", "transaction-details")
    }

    private fun openArea(area: String): Unit {
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-$area").performClick()
    }

    private fun fillPart(
        index: Int,
        digits: String,
        category: String?,
        note: String,
        tag: String? = null,
    ): Unit {
        composeRule.onNodeWithTag("split-part-$index-amount").performScrollTo().performClick()
        digits.forEach { digit: Char -> composeRule.onNodeWithTag("amount-key-$digit").performClick() }
        ui.clickText("Done")
        if (category != null) {
            composeRule.onNodeWithTag("split-part-$index-category").performScrollTo().performClick()
            ui.clickText(category, "transaction-category-picker")
        }
        if (tag != null) {
            composeRule.onNodeWithTag("split-part-$index-tags").performScrollTo().performClick()
            ui.clickText(tag, "transaction-tags-picker")
            ui.clickText("Done", "transaction-tags-picker")
        }
        composeRule.onNodeWithTag("split-part-$index-note").performScrollTo().performClick()
        ui.enterText("Note (optional)", note)
        ui.clickText("Done")
    }

    private fun loadParts(direction: TransactionDirection): List<FinanceTransaction> =
        runBlocking {
            RoomTransactionRepository(AppDatabase.getInstance(ApplicationProvider.getApplicationContext())).loadTransactions().filter {
                it.direction ==
                    direction
            }
        }

    private fun capture(name: String): Unit {
        composeRule.waitForIdle()
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).waitForIdle()
        val screenshot: Bitmap? =
            if (name == "expense-creation-empty") {
                composeRule.onNodeWithTag("transaction-split-form").captureToImage().asAndroidBitmap()
            } else {
                null
            }
        saveTestScreenshot(TestScreenshotEvidence("ui-reference-refresh-08", "$name.png", screenshot))
    }

    private class SeedSplitRule : ExternalResource() {
        var foodId: String = ""
        var homeId: String = ""

        override fun before(): Unit {
            val context: Context = ApplicationProvider.getApplicationContext()
            runBlocking {
                val database: AppDatabase = AppDatabase.getInstance(context)
                val fixtures: FinanceTestFixtures = FinanceTestFixtures(database)
                val account: Account = fixtures.createFirstAccount()
                fixtures.organization.saveTag(TagDraft(name = "Shared purchase"))
                foodId =
                    fixtures.organization
                        .saveCategory(
                            CategoryDraft(name = "Groceries", direction = TransactionDirection.EXPENSE),
                        ).categories
                        .single()
                        .id
                homeId =
                    fixtures.organization
                        .saveCategory(
                            CategoryDraft(name = "Household", direction = TransactionDirection.EXPENSE),
                        ).categories
                        .first {
                            it.name ==
                                "Household"
                        }.id
                TransactionDirection.entries.forEach { direction ->
                    fixtures.transactions.save(
                        TransactionDraft(
                            accountId = account.id,
                            amountMinor = 6000,
                            direction = direction,
                            date = LocalDate.now().toEpochDay(),
                            note =
                                if (direction ==
                                    TransactionDirection.EXPENSE
                                ) {
                                    "Expense original"
                                } else {
                                    "Income original"
                                },
                        ),
                    )
                }
                RoomRecurringBudgetRepository(
                    database,
                ).save(
                    RecurringBudgetDraft(
                        id = null,
                        name = "Groceries",
                        limitMinor = 10000,
                        accountIds = setOf(account.id),
                        categoryIds = setOf(foodId),
                    ),
                    YearMonth.now(),
                )
                AppPreferences(context).saveOverviewAccountIds(setOf(account.id))
            }
        }
    }
}
