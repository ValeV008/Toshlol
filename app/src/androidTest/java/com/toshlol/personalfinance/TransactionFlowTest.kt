@file:Suppress("ktlint:standard:no-unit-return")

package com.toshlol.personalfinance

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.toshlol.personalfinance.data.Account
import com.toshlol.personalfinance.data.AccountType
import com.toshlol.personalfinance.data.AppDatabase
import com.toshlol.personalfinance.data.AppPreferences
import com.toshlol.personalfinance.data.CategoryDraft
import com.toshlol.personalfinance.data.FinanceCategory
import com.toshlol.personalfinance.data.FinanceTag
import com.toshlol.personalfinance.data.FinanceTransaction
import com.toshlol.personalfinance.data.RecurringBudgetDraft
import com.toshlol.personalfinance.data.RecurringBudgetProgress
import com.toshlol.personalfinance.data.RoomAccountRepository
import com.toshlol.personalfinance.data.RoomRecurringBudgetRepository
import com.toshlol.personalfinance.data.RoomTransactionRepository
import com.toshlol.personalfinance.data.RoomTransferRepository
import com.toshlol.personalfinance.data.TagDraft
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.data.TransactionDraft
import com.toshlol.personalfinance.data.TransferDraft
import com.toshlol.personalfinance.data.projectMonthlyOverview
import com.toshlol.personalfinance.ui.viewmodel.TransferAccountEndpoint
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import java.io.File
import java.io.OutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val ACCOUNT_SELECTION_SWIPE_EDGE_INSET_PX: Float = 1f
private const val ACCOUNT_SELECTION_SWIPE_END_RATIO: Float = 0.8f
private const val ACCOUNT_SELECTION_SWIPE_DURATION_MILLIS: Long = 450L
private const val TRANSFER_LARGE_FONT_SCALE: Float = 1.3f
private const val TRANSFER_CALENDAR_SEMANTICS_TIMEOUT_MILLIS: Long = 15_000L
private const val TRANSFER_CALENDAR_WINDOW_TIMEOUT_MILLIS: Long = 5_000L

@RunWith(AndroidJUnit4::class)
class TransactionFlowTest {
    private val composeRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity> = createAndroidComposeRule()
    private val ui: FinanceUiDriver = FinanceUiDriver(composeRule)

    private data class BudgetRestrictionExpense(
        val amountMinor: Long,
        val month: YearMonth,
        val categoryId: String,
        val tagId: String,
    )

    private data class DirectionScopedCategories(
        val expense: FinanceCategory,
        val income: FinanceCategory,
    )

    private data class TagManagementFixture(
        val category: FinanceCategory,
        val independentTag: FinanceTag,
        val associatedTag: FinanceTag,
    )

    private data class ClassificationJourneyFixture(
        val month: YearMonth,
        val monthLabel: String,
        val category: FinanceCategory,
        val tag: FinanceTag,
        val originalTransaction: FinanceTransaction,
        val budgetRepository: RoomRecurringBudgetRepository,
        val budgetName: String,
    )

    private data class ClassificationRefreshFixture(
        val monthLabel: String,
        val category: FinanceCategory,
        val tag: FinanceTag,
    )

    @get:Rule
    val rules: RuleChain =
        RuleChain
            .outerRule(ResetFinanceDataRule())
            .around(SeedAccountRule())
            .around(SeedLedgerRule())
            .around(composeRule)
            .around(UiFailureArtifactsRule(composeRule))

    @Before
    fun selectCashForOverview() {
        val hasActiveCash: Boolean =
            runBlocking {
                FinanceTestFixtures(AppDatabase.getInstance(ApplicationProvider.getApplicationContext()))
                    .accounts
                    .loadSetup()
                    .accounts
                    .any { account -> account.name == "Cash" && !account.isArchived }
            }
        if (hasActiveCash) {
            ui.selectOverviewAccount("Cash")
        } else {
            ui.showOverview()
        }
    }

    @Test
    fun navigateReferenceShellAndBottomActions(): Unit {
        composeRule.onAllNodesWithTag("tab-Overview").assertCountEquals(0)
        composeRule.onAllNodesWithTag("tab-Expenses").assertCountEquals(0)
        composeRule.onAllNodesWithTag("tab-Income").assertCountEquals(0)
        verifyReferenceDrawerDestinations()
        listOf("Overview", "Expenses", "Incomes").forEach { area ->
            navigateTo(area)
            if (area == "Overview") saveEvidenceScreenshot("ui-reference-refresh-01", "overview-normal.png")
            verifyBottomActions()
        }
        navigateTo("Categories & Tags")
        ui.showText("Category name", "category-tag-list")
        ui.closeClassificationManagement()
        navigateTo("Budgets")
        ui.showText("All budgets")
        navigateTo("Accounts")
        ui.showText("Add Account")
        navigateTo("Settings")
        ui.showText("Currency: EUR")
    }

    private fun verifyReferenceDrawerDestinations(): Unit {
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        listOf("Overview", "Expenses", "Incomes", "Budgets", "Categories & Tags", "Accounts", "Settings").forEach { destination ->
            composeRule.onNodeWithTag("drawer-$destination").assertIsDisplayed()
        }
        composeRule.onNodeWithTag("drawer-Overview").assertIsDisplayed()
        saveEvidenceScreenshot("ui-reference-refresh-01", "drawer-normal.png")
        composeRule.onAllNodesWithTag("drawer-Export").assertCountEquals(0)
        composeRule.onNodeWithTag("drawer-Settings").performClick()
    }

    private fun verifyBottomActions(): Unit {
        listOf("Add expense", "Add income").forEach { action ->
            ui.clickText(action)
            val direction: String = if (action == "Add expense") "Expense" else "Income"
            composeRule.onNodeWithTag("transaction-direction-label").assert(hasText(direction))
            composeRule.onAllNodesWithTag("transaction-direction-EXPENSE").assertCountEquals(0)
            ui.clickText("Cancel")
        }
        ui.clickText("Transfer money")
        ui.showText("New Transfer")
        ui.clickText("Cancel")
    }

    @Test
    fun preserveSelectedMonthFinanceAndTransferRules(): Unit {
        seedOverviewTransferFixture()
        composeRule.activityRule.scenario.recreate()
        runBlocking {
            val fixtureState: FinanceTestFixtures = FinanceTestFixtures(AppDatabase.getInstance(getApplicationContext()))
            assertEquals(
                10_000L,
                fixtureState.accounts
                    .loadSetup()
                    .accounts
                    .single { it.name == "Cash" }
                    .openingBalanceMinor,
            )
            assertEquals(2, fixtureState.transactions.loadTransactions().size)
            assertEquals(1, RoomTransferRepository(AppDatabase.getInstance(getApplicationContext())).loadTransfers().size)
            assertEquals(
                setOf("Food", "Salary"),
                fixtureState.organization
                    .load()
                    .categories
                    .map { it.name }
                    .toSet(),
            )
            assertEquals(
                setOf("Lunch", "Income source"),
                fixtureState.organization
                    .load()
                    .tags
                    .map { it.name }
                    .toSet(),
            )
        }
        ui.showOverview()
        composeRule.onNodeWithTag("open-account-drawer").performClick()
        val cashSelection = composeRule.onNodeWithContentDescription("Cash Account selection")
        val isCashSelected: Boolean =
            runCatching {
                cashSelection.assertIsOn()
                true
            }.getOrDefault(false)
        if (!isCashSelected) cashSelection.performClick().assertIsOn()
        composeRule.onNodeWithTag("account-drawer-close").performClick()
        ui.showText("CLOSING BALANCE")
        assertOverviewSummaryValue("80.00 €")
        assertOverviewSummaryValue("30.00 €")
        assertOverviewSummaryValue("10.00 €")
        assertOverviewSummaryValue("20.00 €")
        ui.showText("Transfer \u00b7 40.00 €")
        assertOverviewSectionsAppearInReferenceOrder()
        navigateTo("Expenses")
        composeRule.onNodeWithTag("open-account-drawer").performClick()
        composeRule.onNodeWithContentDescription("Savings Account selection").performClick().assertIsOn()
        composeRule.onNodeWithTag("account-drawer-close").performClick()
        val todayEpochDay: Long = LocalDate.now().toEpochDay()
        composeRule.onNodeWithTag("ledger-day-$todayEpochDay").assertIsDisplayed()
        composeRule.onNodeWithTag("ledger-day-subtotal-$todayEpochDay").assert(hasText("10.00 €"))
        ui.showText("Meal")
        ui.showText("Food")
        ui.showText("Lunch")
        ui.showText("Cash", "ledger-day-$todayEpochDay")
        ui.showText("-40.00 € \u00B7 Transfer out")
        saveEvidenceScreenshot("ui-reference-refresh-05", "expenses-normal.png")
        composeRule.onNodeWithTag("ledger-filter-Category").performClick()
        composeRule.onNodeWithTag("ledger-filter-option-Category-Food").performClick()
        ui.showText("Meal", "ledger-day-$todayEpochDay")
        composeRule.onAllNodesWithText("-40.00 € \u00B7 Transfer out").assertCountEquals(0)
        saveEvidenceScreenshot("ui-reference-refresh-05", "expenses-filtered.png")
        composeRule.onNodeWithTag("ledger-filter-Category").performClick()
        composeRule.onNodeWithTag("ledger-filter-option-Category-all").performClick()
        composeRule.onNodeWithTag("ledger-filter-Tag").performClick()
        composeRule.onNodeWithTag("ledger-filter-option-Tag-Lunch").performClick()
        ui.showText("Meal", "ledger-day-$todayEpochDay")
        composeRule.onAllNodesWithText("-40.00 € \u00B7 Transfer out").assertCountEquals(0)
        composeRule.onNodeWithTag("ledger-filter-Tag").performClick()
        composeRule.onNodeWithTag("ledger-filter-option-Tag-all").performClick()
        ui.clickText("Meal", "ledger-day-$todayEpochDay")
        composeRule.onNodeWithTag("transaction-details").assertIsDisplayed()
        ui.showText("Meal", "transaction-details")
        composeRule.onNodeWithContentDescription("Back").performClick()
        ui.showText(YearMonth.now().format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())))
        ui.showText("Cash, Savings")
        ui.showText("10.00 € this month")
        navigateTo("Incomes")
        composeRule.onNodeWithTag("ledger-day-$todayEpochDay").assertIsDisplayed()
        composeRule.onNodeWithTag("ledger-day-subtotal-$todayEpochDay").assert(hasText("30.00 €"))
        ui.showText("Pay")
        ui.showText("Salary")
        ui.showText("Income source")
        ui.showText("Cash", "ledger-day-$todayEpochDay")
        ui.showText("+40.00 € \u00B7 Transfer in")
        saveEvidenceScreenshot("ui-reference-refresh-05", "incomes-normal.png")
        composeRule.onNodeWithTag("ledger-filter-Category").performClick()
        composeRule.onNodeWithTag("ledger-filter-option-Category-Salary").performClick()
        ui.showText("Pay", "ledger-day-$todayEpochDay")
        composeRule.onAllNodesWithText("+40.00 € \u00B7 Transfer in").assertCountEquals(0)
        saveEvidenceScreenshot("ui-reference-refresh-05", "incomes-filtered.png")
        composeRule.onNodeWithTag("ledger-filter-Category").performClick()
        composeRule.onNodeWithTag("ledger-filter-option-Category-all").performClick()
        navigateTo("Expenses")
        composeRule.onNodeWithTag("open-account-drawer").performClick()
        composeRule.onNodeWithContentDescription("All accounts selection").performClick().assertIsOff()
        composeRule.onNodeWithTag("account-drawer-close").performClick()
        ui.showText("No Expenses activity for this month and Account selection.")
        saveEvidenceScreenshot("ui-reference-refresh-05", "expenses-empty.png")
        navigateTo("Incomes")
        ui.showText("No Income activity for this month and Account selection.")
        saveEvidenceScreenshot("ui-reference-refresh-05", "incomes-empty.png")
        selectAndPersistBothLedgerAccounts()
        val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val originalFontScale: String =
            device
                .executeShellCommand("settings get system font_scale")
                .trim()
                .toFloatOrNull()
                ?.toString() ?: "1.0"
        try {
            device.executeShellCommand("settings put system font_scale 1.3")
            ui.awaitFontScale(TRANSFER_LARGE_FONT_SCALE) { composeRule.activity.resources.configuration.fontScale }
            ui.showText("30.00 € this month")
            composeRule.onNodeWithTag("open-account-drawer").performClick()
            composeRule.onNodeWithContentDescription("All accounts selection").assertIsOn().assertHasClickAction()
            composeRule.onNodeWithTag("account-drawer-close").performClick()
            navigateTo("Expenses")
            composeRule.onNodeWithText("Transfer money").assertIsDisplayed()
            saveEvidenceScreenshot("ui-reference-refresh-05", "expenses-large-font.png")
            navigateTo("Incomes")
            composeRule.onNodeWithText("Transfer money").assertIsDisplayed()
            saveEvidenceScreenshot("ui-reference-refresh-05", "incomes-large-font.png")
        } finally {
            device.executeShellCommand("settings put system font_scale $originalFontScale")
            ui.awaitFontScale(originalFontScale.toFloat()) { composeRule.activity.resources.configuration.fontScale }
        }
    }

    private fun selectAndPersistBothLedgerAccounts(): Unit {
        composeRule.onNodeWithTag("open-account-drawer").performClick()
        val bulkSelection: SemanticsMatcher = hasContentDescription("All accounts selection")
        composeRule.onNode(bulkSelection).assertIsOff()
        ui.click(bulkSelection)
        ui.show(bulkSelection and SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
        val preferences: AppPreferences = AppPreferences(getApplicationContext())
        val expectedIds: Set<String> = setOf(accountId("Cash"), accountId("Savings"))
        composeRule.waitUntil(15_000L) { runBlocking { preferences.loadOverviewAccountIds() } == expectedIds }
        composeRule.onNodeWithTag("account-drawer-close").performClick()
    }

    private fun seedOverviewTransferFixture(): Unit {
        val context: Context = getApplicationContext()
        runBlocking {
            val fixtures: FinanceTestFixtures = FinanceTestFixtures(AppDatabase.getInstance(context))
            val accounts: List<Account> = fixtures.accounts.loadSetup().accounts
            val cash: Account = accounts.single { it.name == "Cash" }
            val savings: Account = fixtures.createAdditionalAccount("Savings")
            val today: LocalDate = LocalDate.now()
            val food: FinanceCategory =
                fixtures.organization
                    .saveCategory(
                        CategoryDraft(name = "Food", direction = TransactionDirection.EXPENSE),
                    ).categories
                    .single {
                        it.name ==
                            "Food"
                    }
            val salary: FinanceCategory =
                fixtures.organization
                    .saveCategory(
                        CategoryDraft(name = "Salary", direction = TransactionDirection.INCOME),
                    ).categories
                    .single {
                        it.name ==
                            "Salary"
                    }
            val lunch: FinanceTag =
                fixtures.organization.saveTag(TagDraft(name = "Lunch", categoryId = food.id)).tags.single {
                    it.name ==
                        "Lunch"
                }
            val incomeSource: FinanceTag =
                fixtures.organization.saveTag(TagDraft(name = "Income source", categoryId = salary.id)).tags.single {
                    it.name ==
                        "Income source"
                }
            fixtures.accounts.saveAccount(cash.id, cash.name, cash.type, 10_000L, today.toEpochDay())
            assertEquals(
                10_000L,
                fixtures.accounts
                    .loadSetup()
                    .accounts
                    .single { it.id == cash.id }
                    .openingBalanceMinor,
            )
            fixtures.accounts.saveAccount(savings.id, savings.name, savings.type, 0L, today.toEpochDay())
            fixtures.transactions.save(
                TransactionDraft(
                    accountId = cash.id,
                    amountMinor = 3_000L,
                    direction = TransactionDirection.INCOME,
                    date = today.toEpochDay(),
                    note = "Pay",
                    categoryId = salary.id,
                    tagIds = setOf(incomeSource.id),
                ),
            )
            fixtures.transactions.save(
                TransactionDraft(
                    accountId = cash.id,
                    amountMinor = 1_000L,
                    direction = TransactionDirection.EXPENSE,
                    date = today.toEpochDay(),
                    note = "Meal",
                    categoryId = food.id,
                    tagIds = setOf(lunch.id),
                ),
            )
            RoomTransferRepository(AppDatabase.getInstance(context)).save(
                TransferDraft(
                    sourceAccountId = cash.id,
                    destinationAccountId = savings.id,
                    amountMinor = 4_000L,
                    date = today.toEpochDay(),
                ),
            )
            RoomRecurringBudgetRepository(AppDatabase.getInstance(context)).save(
                RecurringBudgetDraft(null, "Household", 50_000L, setOf(cash.id)),
                YearMonth.now(),
            )
        }
    }

    private fun assertOverviewSectionsAppearInReferenceOrder(): Unit {
        val accountPosition: Float =
            composeRule
                .onNodeWithTag("overview-accounts-heading")
                .fetchSemanticsNode()
                .boundsInRoot.top
        val budgetPosition: Float =
            composeRule
                .onNodeWithTag("overview-budget-heading")
                .fetchSemanticsNode()
                .boundsInRoot.top
        val activityPosition: Float =
            composeRule
                .onNodeWithTag("overview-recent-activity-heading")
                .performScrollTo()
                .fetchSemanticsNode()
                .boundsInRoot.top
        assertTrue("Account cards precede Budget progress", accountPosition < budgetPosition)
        assertTrue("Budget progress precedes recent activity", budgetPosition < activityPosition)
    }

    private fun assertOverviewSummaryValue(value: String): Unit {
        composeRule
            .onNode(hasText(value) and hasAnyAncestor(hasTestTag("overview-summary")), useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    @Suppress("ktlint:standard:no-unit-return")
    fun reviewEmptyAccountBeforeAndAfterArchiving(): Unit {
        navigateTo("Accounts")
        ui.showText("Add Account")
        ui.showText("Type \u00b7 Cash")
        ui.showText("Balance \u00b7 0.00 \u20ac")
        ui.clickText("Archive Cash")
        composeRule.onNodeWithTag("archive-confirmation-title").assertTextEquals("Archive Cash?")
        composeRule.onNodeWithTag("archive-confirmation-message").assertTextEquals(
            "Cash will remain in past records, but won't be available for new use.",
        )
        composeRule.onNodeWithTag("archive-confirmation-cancel").performClick()
        composeRule.onNodeWithTag("account-card-${accountId("Cash")}").assertIsDisplayed()
        ui.clickText("Archive Cash")
        composeRule.onNodeWithTag("archive-confirmation-title").assertTextEquals("Archive Cash?")
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressBack()
        ui.showText("Archive Cash")
        ui.clickText("Archive Cash")
        composeRule.onNodeWithTag("archive-confirmation-confirm").performClick()
        waitForAccountCardToDisappear("Cash")
        composeRule.onNodeWithTag("accounts-view-Archived").performClick()
        assertArchivedTabSelected()
        ui.showText("Type \u00b7 Cash")
        val cashCardTag: String = "account-card-${accountId("Cash")}"
        ui.showText("Archived", cashCardTag)
        ui.clickText("View Cash history", cashCardTag)
        ui.showText("Cash history")
        ui.showText("Balance  0.00 \u20ac")
        ui.showText("No account activity yet")
    }

    @Test
    @Suppress("ktlint:standard:no-unit-return")
    fun createEditAndReopenAccountKeepsOverviewSelectionAndSignedOpeningValues(): Unit {
        val openingDate: LocalDate = LocalDate.now().minusDays(1)
        val editedOpeningDate: LocalDate = openingDate.minusDays(1)
        createReserveAccount(openingDate)
        populateReserveAccount()
        editReserveAccount(editedOpeningDate)
        reopenAndVerifyTravelAccount(editedOpeningDate)
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun createReserveAccount(openingDate: LocalDate): Unit {
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Accounts").performClick()
        ui.clickText("Add Account")
        ui.enterText("Account name", "Reserve")
        ui.enterText("Opening balance (EUR)", "-2.50")
        ui.enterText("Opening date (YYYY-MM-DD)", openingDate.toString())
        composeRule
            .onNodeWithContentDescription("Account type Credit card")
            .performScrollTo()
            .performClick()
            .assertIsSelected()
        ui.clickText("Create Account")
        ui.showText("Type \u00b7 Credit card")
        ui.showText("Balance \u00b7 -2.50 \u20AC")
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun populateReserveAccount(): Unit {
        val context: Context = getApplicationContext()
        runBlocking {
            val fixtures: FinanceTestFixtures = FinanceTestFixtures(AppDatabase.getInstance(context))
            val reserve: Account =
                fixtures.accounts
                    .loadSetup()
                    .accounts
                    .single { it.name == "Reserve" }
            val savings: Account = fixtures.createAdditionalAccount("Savings")
            val today: LocalDate = LocalDate.now()
            fixtures.transactions.save(
                TransactionDraft(null, reserve.id, 1_500L, TransactionDirection.INCOME, today.toEpochDay(), "Type edit history"),
            )
            RoomTransferRepository(AppDatabase.getInstance(context)).save(
                TransferDraft(
                    sourceAccountId = reserve.id,
                    destinationAccountId = savings.id,
                    amountMinor = 200L,
                    date = today.toEpochDay(),
                ),
            )
            RoomRecurringBudgetRepository(AppDatabase.getInstance(context)).save(
                RecurringBudgetDraft(null, "Type change scope", 5_000L, setOf(reserve.id)),
                YearMonth.now(),
            )
        }
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun editReserveAccount(openingDate: LocalDate): Unit {
        val reserveId: String = accountId("Reserve")
        ui.clickText("Edit Reserve")
        composeRule.onNodeWithContentDescription("Account type Credit card").performScrollTo().assertIsSelected()
        ui.enterText("Account name", "Travel")
        ui.enterText("Opening balance (EUR)", "-4.25")
        ui.enterText("Opening date (YYYY-MM-DD)", openingDate.toString())
        composeRule
            .onNodeWithContentDescription("Account type Cash")
            .performScrollTo()
            .performClick()
            .assertIsSelected()
        ui.clickText("Save changes")
        assertEquals(reserveId, accountId("Travel"))
        ui.showText("Type \u00b7 Cash", "account-card-${accountId("Travel")}")
        ui.showText("Balance \u00b7 8.75 \u20AC")
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun reopenAndVerifyTravelAccount(openingDate: LocalDate): Unit {
        ui.clickText("Back to overview")
        assertOverviewAccountSelection("Travel", isSelected = false)
        composeRule.onNodeWithContentDescription("Cash Account selection").assertIsOn()
        composeRule.onNodeWithTag("account-drawer-close").performClick()
        composeRule.activityRule.scenario.close()
        ActivityScenario.launch(MainActivity::class.java).use {
            ui.showOverview()
            composeRule.onNodeWithTag("open-navigation-drawer").performClick()
            composeRule.onNodeWithTag("drawer-Accounts").performClick()
            ui.showText("Travel")
            ui.showText("Type \u00b7 Cash", "account-card-${accountId("Travel")}")
            ui.showText("Balance \u00b7 8.75 \u20AC")
            ui.clickText("Edit Travel")
            composeRule.onNodeWithContentDescription("Account type Cash").assertIsSelected()
            ui.showText(openingDate.toString())
            ui.clickText("Back to Accounts")
            openOverviewAccountHistory("Travel")
            ui.showText("Balance  8.75 \u20AC")
            ui.showText("Income \u00b7 +15.00 \u20AC")
            ui.showText("-2.00 \u20AC \u00b7 Transfer out")
            val travelId: String = accountId("Travel")
            val budgetAccounts: Set<String> =
                runBlocking {
                    RoomRecurringBudgetRepository(AppDatabase.getInstance(getApplicationContext()))
                        .load(YearMonth.now())
                        .single { it.name == "Type change scope" }
                        .accountIds
                }
            assertEquals(setOf(travelId), budgetAccounts)
        }
    }

    @Test
    @Suppress("ktlint:standard:no-unit-return")
    fun accountManagementWrapsArchiveActionAndKeepsArchivedHistoryReadOnly(): Unit {
        archiveReserveAndReviewHistory()
        verifyArchivedCounterpartTransferIsReadOnly()
        verifyArchivedHistoryMonthRetention()
        verifyActiveLedgerCannotEditArchivedCounterpartTransfer()
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun archiveReserveAndReviewHistory(): Unit {
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Accounts").performClick()
        ui.showText("Archive Reserve")
        ui.clickText("Archive Reserve")
        composeRule.onNodeWithTag("archive-confirmation-confirm").performClick()
        waitForAccountCardToDisappear("Reserve")
        composeRule.onNodeWithTag("accounts-view-Archived").performClick()
        assertArchivedTabSelected()
        val reserveCardTag: String = "account-card-${accountId("Reserve")}"
        ui.showText("Archived", reserveCardTag)
        composeRule.onAllNodesWithText("Edit Reserve").assertCountEquals(0)
        ui.clickText("View Reserve history", reserveCardTag)
        ui.showText("Reserve history")
        ui.showText("Balance  3.50 \u20ac")
        ui.showText("Archived")
        ui.showText("Read-only history")
        ui.showText("Income \u00b7 +2.50 \u20ac")
        ui.showText("+1.00 \u20ac \u00b7 Transfer in")
        ui.showText("From Cash", substring = true)
        ui.clickText("Back")
    }

    private fun assertArchivedTabSelected(): Unit {
        composeRule
            .onNodeWithTag("accounts-view-Archived")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Selected"))
    }

    private fun waitForAccountCardToDisappear(name: String): Unit {
        val accountCardTag: String = "account-card-${accountId(name)}"
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodesWithTag(accountCardTag).fetchSemanticsNodes().isEmpty()
        }
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun verifyArchivedCounterpartTransferIsReadOnly(): Unit {
        openOverviewAccountHistory("Cash")
        val outgoingTransfer: String = "-1.00 \u20ac \u00b7 Transfer out"
        composeRule.onNodeWithText(outgoingTransfer).assertHasNoClickAction()
        ui.clickText("Back")
    }

    private fun verifyActiveLedgerCannotEditArchivedCounterpartTransfer() {
        val outgoingTransfer: String = "-1.00 \u20ac \u00b7 Transfer out"
        navigateTo("Expenses")
        composeRule.waitUntil(15_000) {
            runCatching { !composeRule.onNodeWithText("Navigate").isDisplayed() }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("ledger-next-month").performClick()
        ui.showText(outgoingTransfer).assertIsNotEnabled()
        composeRule.onNodeWithTag("transfer-form").assertDoesNotExist()
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun verifyArchivedHistoryMonthRetention(): Unit {
        navigateTo("Accounts")
        composeRule.onNodeWithTag("accounts-view-Archived").performClick()
        assertArchivedTabSelected()
        val reserveCardTag: String = "account-card-${accountId("Reserve")}"
        ui.clickText("View Reserve history", reserveCardTag)
        val previousMonthLabel: String =
            YearMonth
                .now()
                .minusMonths(1)
                .format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
        composeRule.onNodeWithContentDescription("Previous month").performClick()
        ui.showText(previousMonthLabel)
        ui.clickText("Back")
        ui.showText("Closing balances for $previousMonthLabel")
        ui.clickText("Back to overview")
        ui.showText(previousMonthLabel)
    }

    @Test
    fun editTransactionPreservesAccountAndReusesLastAccountAcrossDirections() {
        ui.clickText("Add expense")
        ui.enterText("Amount", "8.25", "transaction-form")
        ui.clickText("Account", "transaction-form")
        composeRule.onNodeWithTag("transaction-account-${accountId("Savings")}").performClick()
        ui.clickText("Save")
        ui.selectOverviewAccount("Savings")
        ui.clickText("Expense \u00b7 8.25 €")
        ui.clickText("Edit")
        ui.enterText("Note (optional)", "kept on Savings", "transaction-form")
        ui.clickText("Save")
        composeRule.onNodeWithContentDescription("Back").performClick()
        ui.clickText("Add income")
        ui.showText("Savings", "transaction-form")
        ui.enterText("Amount", "1.00", "transaction-form")
        ui.clickText("Save")
        ui.showText("Income \u00b7 1.00 €")
    }

    @Test
    fun editTransactionKeepsIdentityAndRecalculatesBothAccountBalances() {
        ui.clickText("Add expense")
        ui.enterText("Amount", "8.25", "transaction-form")
        ui.enterText("Note (optional)", "original note", "transaction-form")
        ui.clickText("Food", "transaction-form")
        ui.clickText("Tags", "transaction-form")
        composeRule
            .onNodeWithTag("transaction-tag-${tagId("Lunch")}")
            .performScrollTo()
            .performClick()
            .assertIsOn()
        ui.clickText("Done", "transaction-tags-picker")
        ui.clickText("Save")
        ui.clickText("Expense \u00b7 8.25 €")
        ui.clickText("Edit")
        composeRule.onNodeWithTag("transaction-amount", useUnmergedTree = true).assert(hasText("8.25"))
        composeRule.onNodeWithTag("transaction-direction-label").assert(hasText("Expense"))
        composeRule.onAllNodesWithTag("transaction-direction-INCOME").assertCountEquals(0)
        ui.showText(LocalDate.now().toString(), "transaction-form")
        ui.showText("original note", "transaction-form", substring = true)
        ui.showText("Food", "transaction-form")
        ui.showText("Lunch", "transaction-form")
        val context: Context = ApplicationProvider.getApplicationContext()
        val repository: com.toshlol.personalfinance.data.RoomTransactionRepository =
            com.toshlol.personalfinance.data
                .RoomTransactionRepository(AppDatabase.getInstance(context))
        val original: com.toshlol.personalfinance.data.FinanceTransaction = runBlocking { repository.loadTransactions().single() }
        ui.enterText("Note (optional)", "edited after save", "transaction-form")
        ui.enterText("Amount", "9.00", "transaction-form")
        ui.clickText("Save")
        assertEquals(900L, runBlocking { repository.loadTransactions().single().amountMinor })
        ui.showText("9.00 €", "transaction-details")
        composeRule.activityRule.scenario.recreate()
        composeRule.onNodeWithTag("transaction-detail-amount").assert(hasText("9.00 €"))
        val edited: com.toshlol.personalfinance.data.FinanceTransaction = runBlocking { repository.loadTransactions().single() }
        assertEquals(original.id, edited.id)
        assertEquals(original.createdAt, edited.createdAt)
        assertEquals(original.accountId, edited.accountId)
        assertEquals("edited after save", edited.note)
        assertNotNull(edited.categoryId)
        assertEquals(listOf("Lunch"), edited.tagNames)
        val accountsAfterAmountEdit: List<Account> =
            runBlocking { FinanceTestFixtures(AppDatabase.getInstance(context)).accounts.loadSetup().accounts }
        assertEquals(-900L, accountsAfterAmountEdit.single { it.name == "Cash" }.balanceMinor)
        val monthlyAfterAmountEdit: com.toshlol.personalfinance.data.MonthlyOverview =
            projectMonthlyOverview(
                YearMonth.now(),
                accountsAfterAmountEdit,
                runBlocking {
                    repository.loadTransactions()
                },
                emptyList(),
                accountsAfterAmountEdit.map { it.id }.toSet(),
            )
        assertEquals(900L, monthlyAfterAmountEdit.expenseMinor)
        composeRule.onNodeWithContentDescription("Back").performClick()
        ui.clickText("Expense \u00b7 9.00 €")
        ui.clickText("Edit")
        ui.clickText("Account", "transaction-form")
        composeRule.onNodeWithTag("transaction-account-${accountId("Savings")}").performScrollTo().performClick()
        ui.clickText("Save")
        val moved: com.toshlol.personalfinance.data.FinanceTransaction = runBlocking { repository.loadTransactions().single() }
        val accounts: List<Account> = runBlocking { FinanceTestFixtures(AppDatabase.getInstance(context)).accounts.loadSetup().accounts }
        assertEquals(original.id, moved.id)
        assertEquals(original.createdAt, moved.createdAt)
        assertEquals(original.categoryId, moved.categoryId)
        assertEquals(original.tagIds, moved.tagIds)
        assertEquals(0L, accounts.single { it.name == "Cash" }.balanceMinor)
        assertEquals(-900L, accounts.single { it.name == "Savings" }.balanceMinor)
        val monthlyAfterAccountChange: com.toshlol.personalfinance.data.MonthlyOverview =
            projectMonthlyOverview(
                YearMonth.now(),
                accounts,
                runBlocking {
                    repository.loadTransactions()
                },
                emptyList(),
                accounts.map { it.id }.toSet(),
            )
        assertEquals(900L, monthlyAfterAccountChange.expenseMinor)
        composeRule.onNodeWithContentDescription("Back").performClick()
        ui.showOverview()
    }

    @Test
    fun operateReferenceEntryPickersAndDrafts(): Unit {
        ui.clickText("Add expense")
        composeRule.onNodeWithTag("transaction-form").assertIsDisplayed()
        composeRule.onNodeWithTag("transaction-direction-label").assert(hasText("Expense"))
        saveEvidenceScreenshot("ui-reference-refresh-04", "expense-editor-normal.png")
        composeRule.onAllNodesWithText("Location").assertCountEquals(0)
        composeRule.onAllNodesWithText("Repeat").assertCountEquals(0)
        composeRule.onAllNodesWithText("Reminder").assertCountEquals(0)
        composeRule.onAllNodesWithText("Photo").assertCountEquals(0)
        ui.clickText("Category")
        composeRule.onNodeWithTag("transaction-category-picker").assertIsDisplayed()
        saveDeviceEvidenceScreenshot("ui-reference-refresh-04", "category-picker-normal.png")
        ui.clickText("Food", "transaction-category-picker")
        ui.clickText("Tags")
        composeRule.onNodeWithTag("transaction-tags-picker").assertIsDisplayed()
        composeRule.onNodeWithTag("transaction-tag-${tagId("Lunch")}").performClick().assertIsOn()
        composeRule.onNodeWithTag("transaction-tag-${tagId("Reimbursable")}").performClick().assertIsOn()
        ui.clickText("Done", "transaction-tags-picker")
        ui.clickText("Account")
        composeRule.onNodeWithTag("transaction-account-picker").assertIsDisplayed()
        ui.clickText("Savings", "transaction-account-picker")
        ui.clickText("Date")
        composeRule.onNodeWithTag("transaction-calendar").assertIsDisplayed()
        saveEvidenceScreenshot("ui-reference-refresh-04", "calendar-normal.png")
        composeRule.onNodeWithTag("transaction-calendar-cancel").performClick()
        composeRule.onNodeWithTag("transaction-form").assertIsDisplayed()
        composeRule.onNodeWithTag("transaction-amount", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("amount-key-8").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("amount-key-2").performClick()
        composeRule.onNodeWithTag("amount-key-0").performClick()
        composeRule.onNodeWithTag("transaction-open-note").performScrollTo().performClick()
        composeRule.onNodeWithTag("transaction-note-editor").assertIsDisplayed()
        composeRule.onNodeWithText("Note (optional)").assertIsDisplayed()
        saveDeviceEvidenceScreenshot("ui-reference-refresh-04", "note-editor-normal.png")
        ui.enterText("Note (optional)", "picker flow note")
        ui.clickText("Done")
        composeRule.onNodeWithTag("transaction-save").assertHasClickAction().performClick()
        val saved: FinanceTransaction = runBlocking { transactionRepository().loadTransactions().single() }
        assertEquals(820L, saved.amountMinor)
        assertEquals(accountId("Savings"), saved.accountId)
        assertEquals("Food", findCategory("Food", TransactionDirection.EXPENSE).name)
        assertEquals(setOf(tagId("Lunch"), tagId("Reimbursable")), saved.tagIds.toSet())
        assertEquals("picker flow note", saved.note)
        ui.clickText("Add income")
        composeRule.onNodeWithTag("transaction-form").assertIsDisplayed()
        composeRule.onNodeWithTag("transaction-direction-label").assert(hasText("Income"))
        saveEvidenceScreenshot("ui-reference-refresh-04", "income-editor-normal.png")
        ui.enterText("Amount", "3.00", "transaction-form")
        composeRule.onNodeWithTag("transaction-cancel").performClick()
        ui.showText("Discard changes?")
        composeRule.onNodeWithTag("transaction-discard-cancel").performClick()
        composeRule.onNodeWithTag("transaction-form").assertIsDisplayed()
        composeRule.onNodeWithTag("transaction-cancel").performClick()
        ui.showText("Discard changes?")
        composeRule.onNodeWithTag("transaction-discard-confirm").performClick()
        composeRule.onAllNodesWithTag("transaction-form").assertCountEquals(0)
        assertEquals(1, runBlocking { transactionRepository().loadTransactions().size })
    }

    @Test
    fun validatesAmountAndDateWithoutMutationAndSavesWithoutOptionalFields() {
        ui.clickText("Add expense")
        ui.showText("Date", "transaction-form")
        composeRule.onNodeWithTag("transaction-save").performClick()
        ui.showText("Enter a positive amount and a valid date.", "transaction-form")
        saveEvidenceScreenshot("ui-reference-refresh-04", "validation-empty-normal.png")
        ui.enterText("Amount", "0", "transaction-form")
        composeRule.onNodeWithTag("transaction-save").performClick()
        ui.showText("Enter a positive amount and a valid date.", "transaction-form")
        assertEquals(
            0,
            runBlocking {
                FinanceTestFixtures(
                    AppDatabase.getInstance(ApplicationProvider.getApplicationContext()),
                ).transactions.loadTransactions().size
            },
        )
        ui.enterText("Amount", "12.34", "transaction-form")
        composeRule.onNodeWithTag("transaction-save").performClick()
        val saved: com.toshlol.personalfinance.data.FinanceTransaction =
            runBlocking {
                FinanceTestFixtures(
                    AppDatabase.getInstance(ApplicationProvider.getApplicationContext()),
                ).transactions.loadTransactions().single()
            }
        assertEquals(1234L, saved.amountMinor)
        assertEquals(LocalDate.now().toEpochDay(), saved.date)
        assertNull(saved.categoryId)
        assertTrue(saved.tagIds.isEmpty())
        assertNull(saved.note)
        ui.showOverview()
        ui.showText("Expense \u00b7 12.34 €")
        ui.clickText("Add income")
        composeRule.onNodeWithTag("transaction-cancel").performClick()
        assertEquals(
            1,
            runBlocking {
                FinanceTestFixtures(
                    AppDatabase.getInstance(ApplicationProvider.getApplicationContext()),
                ).transactions.loadTransactions().size
            },
        )
    }

    @Test
    fun selectsTransactionDateFromCalendarPicker() {
        val selectedDate: LocalDate = YearMonth.now().minusMonths(1).atEndOfMonth()
        ui.clickText("Add expense")
        ui.enterText("Amount", "4.00", "transaction-form")
        ui.enterText("Date (YYYY-MM-DD)", selectedDate.toString(), "transaction-form")
        composeRule.onNodeWithTag("transaction-save").performClick()
        val saved: FinanceTransaction = runBlocking { transactionRepository().loadTransactions().single() }
        assertEquals(selectedDate.toEpochDay(), saved.date)
    }

    @Test
    fun cancelAndConfirmTransactionDeletionUpdateLedger() {
        ui.clickText("Add expense")
        ui.enterText("Amount", "4.00", "transaction-form")
        ui.clickText("Save")
        ui.clickText("Expense \u00b7 4.00 €")
        ui.clickText("Delete")
        ui.showText("Delete transaction?")
        composeRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(2, runBlocking { transactionRepository().loadTransactions().size })
        ui.clickText("Delete")
        ui.click(hasText("Delete") and hasAnyAncestor(isDialog()))
        ui.showText("No activity for this month and Account selection.")
        val remainingTransactions: List<com.toshlol.personalfinance.data.FinanceTransaction> =
            runBlocking { transactionRepository().loadTransactions() }
        assertEquals(1, remainingTransactions.size)
        assertEquals("unrelated record", remainingTransactions.single().note)
        assertEquals(
            0L,
            runBlocking {
                FinanceTestFixtures(
                    AppDatabase.getInstance(ApplicationProvider.getApplicationContext()),
                ).accounts.loadSetup().accounts.single { it.name == "Cash" }.balanceMinor
            },
        )
        assertEquals(
            100L,
            runBlocking {
                FinanceTestFixtures(
                    AppDatabase.getInstance(ApplicationProvider.getApplicationContext()),
                ).accounts.loadSetup().accounts.single { it.name == "Savings" }.balanceMinor
            },
        )
    }

    @Test
    fun inspectDetailsThenEditWithFixedDirection() {
        val repository: RoomTransactionRepository = transactionRepository()
        ui.clickText("Add expense")
        composeRule.onNodeWithTag("transaction-direction-label").assert(hasText("Expense"))
        composeRule.onAllNodesWithTag("transaction-direction-INCOME").assertCountEquals(0)
        ui.enterText("Amount", "4.25", "transaction-form")
        composeRule.onNodeWithTag("transaction-open-note").performScrollTo().performClick()
        ui.enterText("Note (optional)", "market lunch")
        ui.clickText("Done")
        ui.clickText("Category")
        ui.clickText("Food", "transaction-category-picker")
        ui.clickText("Tags")
        composeRule.onNodeWithTag("transaction-tag-${tagId("Lunch")}").performScrollTo().performClick()
        ui.clickText("Done", "transaction-tags-picker")
        composeRule.onNodeWithTag("transaction-save").performClick()
        ui.clickText("Expense \u00b7 4.25 €")
        composeRule.onNodeWithTag("transaction-details").assertIsDisplayed()
        composeRule.onNodeWithTag("transaction-detail-amount").assert(hasText("4.25 €"))
        ui.showText("Cash", "transaction-details")
        ui.showText("Food", "transaction-details")
        ui.showText("Lunch", "transaction-details")
        ui.showText(LocalDate.now().toString(), "transaction-details")
        ui.showText("market lunch", "transaction-details")
        saveEvidenceScreenshot("ui-reference-refresh-03", "expense-details-normal.png")
        composeRule.onNodeWithContentDescription("Back").performClick()
        navigateTo("Expenses")
        showTransactionRow("4.25 €")
        ledgerTransactionRow("4.25 €").performClick()
        composeRule.onNodeWithTag("transaction-details").assertIsDisplayed()
        ui.showText("market lunch", "transaction-details")
        composeRule.onNodeWithContentDescription("Back").performClick()
        navigateTo("Overview")
        ui.clickText("Expense \u00b7 4.25 €")
        val original: FinanceTransaction = runBlocking { repository.loadTransactions().single() }
        composeRule.onNodeWithTag("transaction-details-edit").performClick()
        composeRule.onNodeWithTag("transaction-direction-label").assert(hasText("Expense"))
        composeRule.onAllNodesWithTag("transaction-direction-INCOME").assertCountEquals(0)
        ui.enterText("Amount", "5.00", "transaction-form")
        composeRule.onNodeWithTag("transaction-open-note").performScrollTo().performClick()
        ui.enterText("Note (optional)", "revised lunch")
        ui.clickText("Done")
        composeRule.onNodeWithTag("transaction-save").performClick()
        composeRule.waitUntil(15_000) { composeRule.onAllNodesWithTag("transaction-form").fetchSemanticsNodes().isEmpty() }
        val edited: FinanceTransaction = runBlocking { repository.loadTransactions().single() }
        assertEquals(original.id, edited.id)
        assertEquals(original.accountId, edited.accountId)
        assertEquals(TransactionDirection.EXPENSE, edited.direction)
        assertEquals(500L, edited.amountMinor)
        assertEquals("revised lunch", edited.note)
        composeRule.onNodeWithTag("transaction-details-delete").performClick()
        ui.showText("Delete transaction?")
        composeRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(edited, runBlocking { repository.loadTransactions().single() })
        composeRule.onNodeWithTag("transaction-details-delete").performClick()
        composeRule.onNode(hasText("Delete") and hasAnyAncestor(isDialog())).performClick()
        assertTrue(runBlocking { repository.loadTransactions().isEmpty() })
        ui.clickText("Add income")
        composeRule.onNodeWithTag("transaction-direction-label").assert(hasText("Income"))
        composeRule.onAllNodesWithTag("transaction-direction-EXPENSE").assertCountEquals(0)
        ui.enterText("Amount", "6.50", "transaction-form")
        composeRule.onNodeWithTag("transaction-save").performClick()
        navigateTo("Incomes")
        showTransactionRow("6.50 €", TransactionDirection.INCOME)
        ledgerTransactionRow("6.50 €", TransactionDirection.INCOME).performClick()
        composeRule.onNodeWithTag("transaction-details").assertIsDisplayed()
        ui.showText("Income details")
        ui.showText("Cash", "transaction-details")
        saveEvidenceScreenshot("ui-reference-refresh-03", "income-details-normal.png")
        composeRule.onNodeWithContentDescription("Back").performClick()
        navigateTo("Overview")
        ui.clickText("Income \u00b7 6.50 €")
        composeRule.onNodeWithTag("transaction-details").assertIsDisplayed()
        composeRule.onNodeWithTag("transaction-detail-amount").assert(hasText("6.50 €"))
        ui.showText("Income details")
        ui.showText("Cash", "transaction-details")
        composeRule.onAllNodesWithTag("transaction-detail-Category").assertCountEquals(0)
        composeRule.onAllNodesWithTag("transaction-detail-Tags").assertCountEquals(0)
        composeRule.onAllNodesWithTag("transaction-detail-Note").assertCountEquals(0)
    }

    @Test
    fun transactionDetailsRemainReadableAtLargeFontScale() {
        val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val originalFontScale: String =
            device
                .executeShellCommand("settings get system font_scale")
                .trim()
                .toFloatOrNull()
                ?.toString() ?: "1.0"
        try {
            device.executeShellCommand("settings put system font_scale 1.3")
            composeRule.activityRule.scenario.recreate()
            composeRule.activityRule.scenario.onActivity { activity -> assertTrue(activity.resources.configuration.fontScale >= 1.2f) }
            ui.showOverview()
            ui.clickText("Add expense")
            composeRule.onNodeWithTag("transaction-amount", useUnmergedTree = true).assertIsDisplayed()
            saveEvidenceScreenshot("ui-reference-refresh-04", "expense-editor-large.png")
            ui.enterText("Amount", "10.00", "transaction-form")
            composeRule.onNodeWithTag("transaction-open-note").performScrollTo().performClick()
            composeRule.onNodeWithText("Note (optional)").assertIsDisplayed()
            saveDeviceEvidenceScreenshot("ui-reference-refresh-04", "note-editor-large.png")
            ui.enterText("Note (optional)", "Large font expense")
            ui.clickText("Done")
            composeRule.onNodeWithTag("transaction-save").performClick()
            ui.clickText("Expense \u00b7 10.00 €")
            composeRule.onNodeWithTag("transaction-details").assertIsDisplayed()
            ui.showText("Large font expense", "transaction-details")
            saveEvidenceScreenshot("ui-reference-refresh-03", "expense-details-large.png")
            composeRule.onNodeWithContentDescription("Back").performClick()
            ui.clickText("Add income")
            composeRule.onNodeWithTag("transaction-amount", useUnmergedTree = true).assertIsDisplayed()
            saveEvidenceScreenshot("ui-reference-refresh-04", "income-editor-large.png")
            ui.enterText("Amount", "12.00", "transaction-form")
            composeRule.onNodeWithTag("transaction-save").performClick()
            ui.clickText("Income \u00b7 12.00 €")
            composeRule.onNodeWithTag("transaction-details").assertIsDisplayed()
            composeRule.onNodeWithTag("transaction-detail-Account").assert(hasText("Cash"))
            saveEvidenceScreenshot("ui-reference-refresh-03", "income-details-large.png")
        } finally {
            device.executeShellCommand("settings put system font_scale $originalFontScale")
        }
    }

    @Test
    fun requiresAnActiveAccountBeforeSavingTransaction() {
        ui.clickText("Add expense")
        ui.enterText("Amount", "2.00", "transaction-form")
        ui.clickText("Save")
        ui.showText("Choose an active Account.", "transaction-form")
        assertTrue(
            runBlocking {
                FinanceTestFixtures(
                    AppDatabase.getInstance(ApplicationProvider.getApplicationContext()),
                ).transactions.loadTransactions().isEmpty()
            },
        )
    }

    @Test
    fun transactionEntryPickerEditorsAreAccessibleAtNormalFontScale() {
        ui.clickText("Add income")
        composeRule.onNodeWithTag("transaction-direction-label").assert(hasText("Income"))
        composeRule.onAllNodesWithTag("transaction-direction-INCOME").assertCountEquals(0)
        composeRule.onNodeWithTag("transaction-amount", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("transaction-save").assertHasClickAction()
        composeRule.onNodeWithTag("transaction-cancel").assertHasClickAction()
        composeRule.onNodeWithTag("transaction-open-note").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("transaction-open-note").performClick()
        composeRule.onNodeWithTag("transaction-note-editor").assertIsDisplayed()
        ui.clickText("Done")
        composeRule.onNodeWithTag("transaction-cancel").performClick()
        ui.showOverview()
    }

    @Test
    @Suppress("ktlint:standard:no-unit-return")
    fun recordAndEditTransferThroughFullScreenEntry(): Unit {
        val previousMonth: YearMonth = YearMonth.now().minusMonths(1)
        prepareTransferAccounts()
        ui.clickText("Add expense")
        ui.enterText("Amount", "1.00", "transaction-form")
        ui.enterText("Date (YYYY-MM-DD)", previousMonth.atEndOfMonth().toString(), "transaction-form")
        ui.clickText("Save")
        navigateTo("Expenses")
        composeRule.onNodeWithTag("ledger-previous-month").performClick()
        ui.showText("1.00 € this month")
        showTransactionRow("1.00 €")
        composeRule.onNodeWithTag("ledger-next-month").performClick()
        ui.showText("No Expenses activity for this month and Account selection.")
        navigateTo("Overview")
        ui.selectOverviewAccount("Savings")
        composeRule.onNodeWithText("Expense \u00b7 1.00 €").assertDoesNotExist()
        ui.clickText("Transfer money")
        ui.showText("New Transfer")
        composeRule.onNodeWithTag("transfer-from-account").assertIsDisplayed()
        composeRule.onNodeWithTag("transfer-to-account").assertIsDisplayed()
        ui.showText(LocalDate.now().toString(), "transfer-form")
        composeRule.onNodeWithTag("transfer-amount").assertIsDisplayed()
        composeRule.onNodeWithTag("amount-key-1").assertIsDisplayed()
        composeRule.onNodeWithTag("transfer-save").assertHasClickAction()
        composeRule.onNodeWithTag("transfer-cancel").assertHasClickAction()
        composeRule.onNodeWithText("Note (optional)").assertDoesNotExist()
        composeRule.onNodeWithText("Category (optional)").assertDoesNotExist()
        composeRule.onNodeWithText("Tags (optional)").assertDoesNotExist()
        saveTransferEvidenceScreenshot("transfer-normal")
        ui.enterText("Amount", "0", "transfer-form")
        ui.clickText("Save")
        ui.showText("Enter a positive amount", "transfer-form", substring = true)
        saveTransferEvidenceScreenshot("transfer-validation")
        assertTrue(isTransferLedgerEmpty())
        ui.enterText("Amount", "10.00", "transfer-form")
        ui.clickText("Save")
        ui.showText("Choose two different Accounts.", "transfer-form")
        saveTransferEvidenceScreenshot("transfer-invalid-endpoints")
        assertTrue(isTransferLedgerEmpty())
        selectTransferAccount(TransferAccountEndpoint.FROM, "Cash")
        ui.clickText("Save")
        ui.showText("Choose two different Accounts.", "transfer-form")
        selectTransferAccount(TransferAccountEndpoint.TO, "Cash")
        ui.clickText("Save")
        ui.showText("Choose two different Accounts.", "transfer-form")
        selectTransferAccount(TransferAccountEndpoint.TO, "Savings")
        ui.clickText("Save")
        ui.showText("Transfer \u00b7 10.00 €")
        showOverviewAccount("Cash", "-10.00")
        showOverviewAccount("Savings", "15.00")
        ui.showOverview()
        composeRule.onAllNodesWithText("0.00 €").assertCountEquals(3)
        composeRule.onNodeWithText("Expense \u00b7 1.00 €").assertDoesNotExist()
        renameAccountAndVerifyBalance("Savings", "Reserve", "15.00")
        showOverviewAccount("Cash", "-10.00").performClick()
        ui.showText("Cash history")
        ui.showText("-10.00 € \u00b7 Transfer out")
        ui.showText("To Reserve", substring = true)
        ui.clickText("Back")
        showOverviewAccount("Reserve", "15.00").performClick()
        ui.showText("Reserve history")
        ui.showText("+10.00 € \u00b7 Transfer in")
        ui.showText("From Cash", substring = true)
        ui.clickText("Back")
        navigateTo("Income")
        ui.showText("+10.00 € \u00b7 Transfer in")
        composeRule.onAllNodesWithText("+10.00 € \u00b7 Transfer in").assertCountEquals(1)
        ui.showText("0.00 € this month")
        toggleLedgerAccount("Reserve")
        ui.showText("No Income activity for this month and Account selection.")
        toggleLedgerAccount("Reserve")
        ui.clickText("+10.00 € \u00b7 Transfer in")
        composeRule.onNodeWithTag("transfer-amount").assert(hasText("10.00"))
        assertTransferAccountSelected(TransferAccountEndpoint.FROM, "Cash")
        assertTransferAccountSelected(TransferAccountEndpoint.TO, "Reserve")
        ui.clickText("Cancel")
        navigateTo("Expenses")
        ui.showText("-10.00 € \u00b7 Transfer out")
        composeRule.onAllNodesWithText("-10.00 € \u00b7 Transfer out").assertCountEquals(1)
        ui.showText("0.00 € this month")
        toggleLedgerAccount("Cash")
        ui.showText("No Expenses activity for this month and Account selection.")
        toggleLedgerAccount("Cash")
        ui.clickText("Category: All Category")
        ui.clickText("Food")
        ui.showText("No Expenses activity for this month and Account selection.")
        ui.clickText("Category: Food")
        ui.clickText("All Category")
        ui.clickText("Tag: All Tag")
        ui.clickText("Lunch")
        ui.showText("No Expenses activity for this month and Account selection.")
        ui.clickText("Tag: Lunch")
        ui.clickText("All Tag")
        ui.clickText("-10.00 € \u00b7 Transfer out")
        ui.enterText("Amount", "4.00", "transfer-form")
        val previousMonthTransferDate: LocalDate = previousMonth.atDay(15)
        ui.enterText("Date (YYYY-MM-DD)", previousMonthTransferDate.toString(), "transfer-form")
        selectTransferAccount(TransferAccountEndpoint.FROM, "Reserve")
        selectTransferAccount(TransferAccountEndpoint.TO, "Cash")
        ui.clickText("Save")
        ui.showText("No Expenses activity for this month and Account selection.")
        ui.showText("0.00 € this month")
        navigateTo("Income")
        ui.showText("No Income activity for this month and Account selection.")
        composeRule.onNodeWithTag("ledger-previous-month").performClick()
        ui.showText("+4.00 € \u00b7 Transfer in")
        navigateTo("Expenses")
        ui.showText("-4.00 € \u00b7 Transfer out")
        ui.clickText("-4.00 € \u00b7 Transfer out")
        assertTransferAccountSelected(TransferAccountEndpoint.FROM, "Reserve")
        assertTransferAccountSelected(TransferAccountEndpoint.TO, "Cash")
        ui.showText(previousMonthTransferDate.toString(), "transfer-form")
        ui.clickText("Cancel")
        navigateTo("Income")
        ui.clickText("+4.00 € \u00b7 Transfer in")
        ui.enterText("Amount", "3.00", "transfer-form")
        ui.enterText("Date (YYYY-MM-DD)", LocalDate.now().toString(), "transfer-form")
        ui.clickText("Save")
        ui.showText("No Income activity for this month and Account selection.")
        composeRule.onNodeWithTag("ledger-next-month").performClick()
        ui.showText("+3.00 € \u00b7 Transfer in")
        navigateTo("Expenses")
        ui.showText("-3.00 € \u00b7 Transfer out")
        navigateTo("Overview")
        showOverviewAccount("Cash", "3.00")
        showOverviewAccount("Reserve", "2.00")
        navigateTo("Income")
        ui.clickText("+3.00 € \u00b7 Transfer in")
        composeRule.onNodeWithTag("transfer-delete").performClick()
        ui.showText("Delete Transfer?")
        composeRule.onNodeWithTag("cancel-transfer-delete").performClick()
        ui.clickText("Cancel")
        ui.showText("+3.00 € \u00b7 Transfer in")
        navigateTo("Expenses")
        ui.showText("-3.00 € \u00b7 Transfer out")
        navigateTo("Income")
        ui.clickText("+3.00 € \u00b7 Transfer in")
        composeRule.onNodeWithTag("transfer-delete").performClick()
        ui.showText("Delete Transfer?")
        composeRule.onNodeWithTag("confirm-transfer-delete").performClick()
        ui.showText("No Income activity for this month and Account selection.")
        navigateTo("Expenses")
        composeRule.onNodeWithText("-3.00 € \u00b7 Transfer out").assertDoesNotExist()
        navigateTo("Overview")
        showOverviewAccount("Cash", "0.00")
        showOverviewAccount("Reserve", "5.00")
    }

    @Test
    fun transferEntryRemainsUsableAtLargeFontScale(): Unit {
        val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val originalFontScale: String =
            device
                .executeShellCommand("settings get system font_scale")
                .trim()
                .toFloatOrNull()
                ?.toString() ?: "1.0"
        try {
            device.executeShellCommand("settings put system font_scale $TRANSFER_LARGE_FONT_SCALE")
            composeRule.activityRule.scenario.recreate()
            ui.awaitFontScale(TRANSFER_LARGE_FONT_SCALE) { composeRule.activity.resources.configuration.fontScale }
            composeRule.waitForIdle()
            ui.clickText("Transfer money")
            assertLargeFontTransferLayout()
            saveTransferEvidenceScreenshot("transfer-large-font")
            ui.enterText("Amount", "0", "transfer-form")
            ui.clickText("Save")
            ui.showText("Enter a positive amount", "transfer-form", substring = true)
            ui.clickText("Cancel")
            assertTrue(isTransferLedgerEmpty())
        } finally {
            device.executeShellCommand("settings put system font_scale $originalFontScale")
        }
    }

    private fun selectTransferAccount(
        endpoint: TransferAccountEndpoint,
        accountName: String,
    ): Unit {
        composeRule.onNodeWithTag(endpoint.fieldTag).performScrollTo().performClick()
        val accountTag: String = "${endpoint.accountTagPrefix}-${accountId(accountName)}"
        composeRule.onNodeWithTag(accountTag).performScrollTo().performClick()
    }

    private fun assertTransferAccountSelected(
        endpoint: TransferAccountEndpoint,
        accountName: String,
    ): Unit {
        composeRule.onNodeWithTag(endpoint.fieldTag).performClick()
        val accountTag: String = "${endpoint.accountTagPrefix}-${accountId(accountName)}"
        composeRule.onNodeWithTag(accountTag).assertIsSelected()
        composeRule.onNodeWithTag("transfer-picker-done").performClick()
    }

    @Test
    fun transferEntryUsesReferenceAccountAndDatePickers(): Unit {
        prepareTransferAccounts()
        ui.clickText("Transfer money")
        verifyTransferAccountPickers()
        verifyTransferCalendarPicker()
        assertTransferEntryHasNoClassificationFields()
        saveTransferEvidenceScreenshot("transfer-reference-entry")
        composeRule.onNodeWithTag("transfer-cancel").performClick()
    }

    private fun verifyTransferAccountPickers(): Unit {
        composeRule.onNodeWithTag("transfer-form").assertIsDisplayed()
        composeRule.onNodeWithTag("transfer-amount").assertIsDisplayed()
        composeRule.onNodeWithTag("transfer-save").assertHasClickAction()
        composeRule.onNodeWithTag("transfer-cancel").assertHasClickAction()
        composeRule.onNodeWithTag("transfer-from-account").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("transfer-from-picker").assertIsDisplayed()
        composeRule.onNodeWithTag("transfer-source-${accountId("Cash")}").assertIsNotSelected().performClick()
        composeRule.onNodeWithTag("transfer-from-picker").assertDoesNotExist()
        composeRule.onNodeWithTag("transfer-to-account").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("transfer-to-picker").assertIsDisplayed()
        composeRule.onNodeWithTag("transfer-destination-${accountId("Savings")}").assertIsNotSelected().performClick()
        composeRule.onNodeWithTag("transfer-to-picker").assertDoesNotExist()
    }

    private fun verifyTransferCalendarPicker(): Unit {
        composeRule.onNodeWithTag("transfer-date").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("transfer-calendar").assertIsDisplayed()
        composeRule.onNodeWithTag("transfer-calendar-cancel").performClick()
        composeRule.waitUntil(TRANSFER_CALENDAR_SEMANTICS_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithTag("transfer-calendar").fetchSemanticsNodes().isEmpty()
        }
        val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        assertTrue(
            "Date picker dialog remained open",
            device.wait(Until.gone(By.text("Select date")), TRANSFER_CALENDAR_WINDOW_TIMEOUT_MILLIS),
        )
        composeRule.onNodeWithTag("transfer-form").assertIsDisplayed()
    }

    private fun assertTransferEntryHasNoClassificationFields(): Unit {
        composeRule.onAllNodesWithText("Category").assertCountEquals(0)
        composeRule.onAllNodesWithText("Tags").assertCountEquals(0)
        composeRule.onAllNodesWithText("Note").assertCountEquals(0)
    }

    private fun assertLargeFontTransferLayout(): Unit {
        ui.showText("New Transfer")
        val fromAccount: SemanticsNodeInteraction = composeRule.onNodeWithTag("transfer-from-account")
        val toAccount: SemanticsNodeInteraction = composeRule.onNodeWithTag("transfer-to-account")
        val date: SemanticsNodeInteraction = composeRule.onNodeWithTag("transfer-date")
        fromAccount.performScrollTo().assertIsDisplayed().assert(hasText("From Account"))
        toAccount.performScrollTo().assertIsDisplayed().assert(hasText("To Account"))
        date.performScrollTo().assertIsDisplayed().assert(hasText("Date"))
        val fromBounds: Rect = fromAccount.fetchSemanticsNode().boundsInRoot
        val toBounds: Rect = toAccount.fetchSemanticsNode().boundsInRoot
        val dateBounds: Rect = date.fetchSemanticsNode().boundsInRoot
        assertTrue("From and To controls overlap", fromBounds.bottom <= toBounds.top)
        assertTrue("To and Date controls overlap", toBounds.bottom <= dateBounds.top)
        composeRule.onNodeWithTag("transfer-amount").assertIsDisplayed().assert(hasText("0.00"))
        ui.showText("EUR", "transfer-form-content")
        composeRule.onNodeWithTag("amount-key-1").assertIsDisplayed()
        composeRule.onNodeWithTag("transfer-cancel").assertHasClickAction()
        composeRule.onNodeWithTag("transfer-save").assertHasClickAction()
    }

    @Test
    fun recordExpenseAndReviewItOnOverview() {
        ui.clickText("Add expense")
        ui.enterText("Amount", "12.50", "transaction-form")
        ui.clickText("Save")
        ui.showText("Expense \u00b7 12.50 €")
        ui.show(hasText("Expenses") and hasAnySibling(hasText("12.50", substring = true)))
        ui.showText("12.50 €")
        ui.showText("Net")
        composeRule.onNodeWithTag("overview-summary-net-amount").assertTextEquals("-12.50 €")
        ui.clickText("Expense \u00b7 12.50 €")
        ui.clickText("Delete")
        ui.showText("Delete transaction?")
        ui.click(hasText("Delete") and hasAnyAncestor(isDialog()))
        ui.showText("No activity for this month and Account selection.")
    }

    @Test
    fun createCategoryAndTagThenAssignThemToAnExpense() {
        createFoodCategory()
        selectClassificationTab("Tags")
        ui.enterText("Tag name", "Lunch", "category-tag-list")
        composeRule.onNode(hasText("Lunch") and hasSetTextAction()).performImeAction()
        ui.clickText("Add tag", "category-tag-list")
        ui.show(hasText("Lunch") and !hasSetTextAction(), "category-tag-list")
        ui.closeClassificationManagement()
        openOrganizer()
        selectClassificationTab("Tags")
        ui.show(hasText("Lunch") and !hasSetTextAction(), "category-tag-list")
        ui.closeClassificationManagement()
        ui.clickText("Add expense")
        ui.enterText("Amount", "8.25", "transaction-form")
        ui.clickText("Food", "transaction-form")
        ui.showText("Food", "transaction-form").assertIsDisplayed()
        ui.clickText("Tags", "transaction-form")
        composeRule
            .onNodeWithTag("transaction-tag-${tagId("Lunch")}")
            .performScrollTo()
            .performClick()
        ui.clickText("Done", "transaction-tags-picker")
        composeRule.onNodeWithTag("transaction-tags-picker").assertDoesNotExist()
        ui.clickText("Save")
        ui.showText("Expense \u00b7 8.25 €")
        ui.showText("Food", substring = true)
        ui.showText("Lunch", substring = true)
        renameAccountAndVerifyBalance("Cash", "Wallet", "-8.25")
        showOverviewAccount("Wallet", "-8.25")
    }

    @Test
    fun manageTextOnlyDirectionScopedCategories(): Unit {
        openOrganizer()
        composeRule.onNodeWithText("Choose Category icon").assertDoesNotExist()
        val categories: DirectionScopedCategories = createDirectionScopedCategories()
        selectClassificationTab("Tags")
        ui.showText("Utilities Category", "tag-editor")
        composeRule.onNodeWithTag("tag-category-${categories.expense.id}").assertDoesNotExist()
        composeRule.onNodeWithTag("tag-direction-EXPENSE").performClick()
        composeRule.onNodeWithTag("tag-category-${categories.expense.id}").assertIsDisplayed()
        composeRule.onNodeWithTag("tag-category-${categories.income.id}").assertDoesNotExist()
        selectClassificationTab("Categories")
        assertDuplicateCategoryRejected()
        renameExpenseCategory(categories.expense)
        renameIncomeCategory(categories.income)
        assertCategoryDirectionsPreserved(categories)
    }

    @Test
    fun manageIndependentAndAssociatedTags(): Unit {
        val fixture: TagManagementFixture = createTagManagementFixture()
        val renamedTags: TagManagementFixture = renameTagAssociations(fixture)
        assertTagsAssignedOnTransaction(renamedTags)
    }

    @Test
    fun operateAdaptedSecondaryFlows(): Unit {
        openOrganizer()
        verifyEmptyClassificationTabs()
        ui.closeClassificationManagement()
        val fixture: ClassificationJourneyFixture = createClassificationJourneyFixture()
        showPreviousMonthBudget(fixture)
        renameJourneyClassifications(fixture)
        assertRenamedJourneyHistory(fixture)
        archiveJourneyClassifications(fixture)
        assertArchivedJourneyReferences(fixture)
        assertArchivedClassificationsUnavailableForNewEntries(fixture)
        verifyReopenedArchivedClassifications(fixture)
        verifyTransferEntryFromSecondaryFlows()
    }

    @Test
    fun verifyCategoryAndTagArchivePreservesClassificationReferences(): Unit {
        openOrganizer()
        val fixture: ClassificationJourneyFixture = createClassificationJourneyFixture()
        showPreviousMonthBudget(fixture)
        openOrganizerFromCurrentArea()
        cancelAndConfirmCategoryArchive(fixture.category)
        ui.closeClassificationManagement()
        openOrganizerFromCurrentArea()
        selectClassificationTab("Tags")
        cancelAndConfirmTagArchive(fixture.tag)
        ui.closeClassificationManagement()
        val preservedTransactions: List<FinanceTransaction> = runBlocking { transactionRepository().loadTransactions() }
        val preservedTransaction: FinanceTransaction = preservedTransactions.single()
        assertEquals(fixture.originalTransaction.id, preservedTransaction.id)
        assertEquals(fixture.category.id, preservedTransaction.categoryId)
        assertEquals(listOf(fixture.tag.id), preservedTransaction.tagIds)
        val preservedBudget: RecurringBudgetProgress = runBlocking { fixture.budgetRepository.load(fixture.month).single() }
        assertEquals(setOf(fixture.category.id), preservedBudget.restrictions.categoryIds)
        assertEquals(setOf(fixture.tag.id), preservedBudget.restrictions.tagIds)
        assertEquals(1_250L, preservedBudget.totals.spentMinor)
        navigateTo("Budgets")
        ui.showText(fixture.budgetName)
        composeRule.onNodeWithTag("budget-card-${preservedBudget.id}").performClick()
        ui.showText("Selected: Food (Archived)")
        ui.showText("Selected: Lunch (Archived)")
        ui.clickText("Back")
        openOverviewAccountHistory("Cash")
        ui.showText("Food (Archived)", substring = true)
        ui.showText("Lunch (Archived)", substring = true)
    }

    private fun cancelAndConfirmCategoryArchive(category: FinanceCategory): Unit {
        ui.click(hasTestTag("archive-category-${category.id}"), "category-tag-list")
        composeRule.onNodeWithTag("archive-confirmation-title").assertTextEquals("Archive ${category.name}?")
        composeRule.onNodeWithTag("archive-confirmation-cancel").performClick()
        composeRule.onNodeWithTag("archive-category-${category.id}").assertHasClickAction()
        ui.click(hasTestTag("archive-category-${category.id}"), "category-tag-list")
        composeRule.onNodeWithTag("archive-confirmation-confirm").performClick()
        ui.showText("${category.name} \u00b7 Archived", "category-tag-list")
    }

    private fun cancelAndConfirmTagArchive(tag: FinanceTag): Unit {
        ui.click(hasTestTag("archive-tag-${tag.id}"), "category-tag-list")
        composeRule.onNodeWithTag("archive-confirmation-title").assertTextEquals("Archive ${tag.name}?")
        composeRule.onNodeWithTag("archive-confirmation-cancel").performClick()
        composeRule.onNodeWithTag("archive-tag-${tag.id}").assertHasClickAction()
        ui.click(hasTestTag("archive-tag-${tag.id}"), "category-tag-list")
        composeRule.onNodeWithTag("archive-confirmation-confirm").performClick()
        ui.showText(tag.name, "tag-row-${tag.id}")
        ui.showText("${tag.categoryName} Category (Archived) · Archived", "tag-row-${tag.id}")
    }

    private fun verifyTransferEntryFromSecondaryFlows(): Unit {
        createTransferReserveAccount()
        prepareTransferOverview()
        validateAndSaveSecondaryFlowTransfer()
        verifySecondaryFlowTransferActivityAndBalances()
        verifySecondaryFlowTransferHistories()
    }

    private fun createTransferReserveAccount(): Unit {
        val context: Context = ApplicationProvider.getApplicationContext()
        val accounts: RoomAccountRepository =
            RoomAccountRepository(
                AppDatabase.getInstance(context),
                { "transfer-secondary-account" },
                { FinanceTestFixtures.FIXED_TIME_MILLIS },
            )
        runBlocking {
            accounts.createAccount("Transfer reserve", AccountType.BANK, 0L, LocalDate.now().toEpochDay())
        }
    }

    private fun prepareTransferOverview(): Unit {
        composeRule.activityRule.scenario.recreate()
        navigateTo("Overview")
        composeRule.onNodeWithTag("open-account-drawer").performClick()
        composeRule.onNodeWithContentDescription("Transfer reserve Account selection").performClick().assertIsOn()
        composeRule.onNodeWithTag("account-drawer-next-month").performClick()
        composeRule.onNodeWithTag("account-drawer-close").performClick()
        ui.showOverview()
        ui.clickText("Transfer money")
    }

    private fun validateAndSaveSecondaryFlowTransfer(): Unit {
        ui.enterText("Amount", "0", "transfer-form")
        ui.clickText("Save")
        ui.showText("Enter a positive amount", "transfer-form", substring = true)
        assertTrue(isTransferLedgerEmpty())
        ui.enterText("Amount", "17.50", "transfer-form")
        selectTransferAccount(TransferAccountEndpoint.FROM, "Cash")
        selectTransferAccount(TransferAccountEndpoint.TO, "Cash")
        ui.clickText("Save")
        ui.showText("Choose two different Accounts.", "transfer-form")
        assertTrue(isTransferLedgerEmpty())
        selectTransferAccount(TransferAccountEndpoint.TO, "Transfer reserve")
        ui.clickText("Save")
    }

    private fun verifySecondaryFlowTransferActivityAndBalances(): Unit {
        ui.showText("Transfer \u00b7 17.50 \u20ac")
        saveTransferEvidenceScreenshot("transfer-paired-activity")
        showOverviewAccount("Cash", "-17.50")
        showOverviewAccount("Transfer reserve", "17.50")
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Accounts").performClick()
    }

    private fun verifySecondaryFlowTransferHistories(): Unit {
        openOverviewAccountHistory("Cash")
        ui.showText("-17.50 \u20ac \u00b7 Transfer out")
        ui.showText("To Transfer reserve", substring = true)
        saveTransferEvidenceScreenshot("transfer-cash-history")
        ui.clickText("Back")
        openOverviewAccountHistory("Transfer reserve")
        ui.showText("+17.50 \u20ac \u00b7 Transfer in")
        ui.showText("From Cash", substring = true)
        saveTransferEvidenceScreenshot("transfer-reserve-history")
        ui.clickText("Back")
    }

    private fun verifyEmptyClassificationTabs(): Unit {
        composeRule.onNodeWithTag("classification-tab-Categories").assertIsSelected()
        composeRule.onNodeWithTag("tag-editor").assertDoesNotExist()
        ui.showText("No Categories yet.", "category-tag-list")
        captureClassification("categories-empty.png")
        ui.clickText("Add category", "category-tag-list")
        ui.showText("Enter a name.")
        composeRule.onNodeWithTag("classification-error").assertIsDisplayed()
        captureClassification("categories-validation.png")
        selectClassificationTab("Tags")
        composeRule.onNodeWithTag("category-editor").assertDoesNotExist()
        composeRule.onNodeWithTag("classification-error").assertDoesNotExist()
        ui.showText("No Tags yet.", "category-tag-list")
        captureClassification("tags-empty.png")
        composeRule.activityRule.scenario.recreate()
        composeRule.onNodeWithTag("classification-tab-Tags").assertIsSelected()
    }

    private fun captureClassification(fileName: String): Unit =
        saveTestScreenshot("ui-reference-refresh-11", fileName, composeRule.onNodeWithTag("classification-screen"))

    @Test
    fun refreshClassificationChoicesWithoutResettingMonth(): Unit {
        val fixture: ClassificationRefreshFixture = createClassificationRefreshFixture()
        selectPreviousMonthInExpenses(fixture.monthLabel)
        renameRefreshClassifications(fixture)
        assertRefreshFiltersAndEntryChoices(fixture)
    }

    private fun createDirectionScopedCategories(): DirectionScopedCategories {
        ui.enterText("Category name", "Utilities", "category-tag-list")
        composeRule.onNodeWithTag("category-direction-EXPENSE").assertIsSelected()
        ui.clickText("Add category", "category-tag-list")
        val expenseCategory: FinanceCategory = findCategory("Utilities", TransactionDirection.EXPENSE)
        selectCategoryDirection(TransactionDirection.INCOME)
        ui.showText("No Income Categories yet.", "category-tag-list")
        ui.enterText("Category name", "Utilities", "category-tag-list")
        ui.clickText("Add category", "category-tag-list")
        val incomeCategory: FinanceCategory = findCategory("Utilities", TransactionDirection.INCOME)
        assertTrue(expenseCategory.id != incomeCategory.id)
        ui.showText("Utilities", "category-tag-list")
        composeRule.onNodeWithTag("category-row-${expenseCategory.id}").assertDoesNotExist()
        return DirectionScopedCategories(expenseCategory, incomeCategory)
    }

    private fun assertDuplicateCategoryRejected(): Unit {
        selectCategoryDirection(TransactionDirection.EXPENSE)
        ui.enterText("Category name", " utilities ", "category-tag-list")
        ui.clickText("Add category", "category-tag-list")
        ui.showText("An active category with this name already exists.")
        ui.showText("Utilities", "category-tag-list")
        saveEvidenceScreenshot("classification-evidence", "classification-validation.png")
    }

    private fun selectCategoryDirection(direction: TransactionDirection): Unit {
        val directionTag: String = "category-direction-${direction.name}"
        ui.click(hasTestTag(directionTag), "category-tag-list")
        composeRule.onNodeWithTag(directionTag).assertIsSelected()
    }

    private fun renameExpenseCategory(expenseCategory: FinanceCategory): Unit {
        editCategory(expenseCategory.id)
        composeRule.onNodeWithTag("category-direction-EXPENSE").performScrollTo().assertIsNotEnabled()
        ui.enterText("Category name", "Household", "category-tag-list")
        ui.clickText("Save category", "category-tag-list")
        ui.showText("Household", "category-tag-list")
    }

    private fun renameIncomeCategory(incomeCategory: FinanceCategory): Unit {
        selectCategoryDirection(TransactionDirection.INCOME)
        editCategory(incomeCategory.id)
        composeRule.onNodeWithTag("category-direction-INCOME").performScrollTo().assertIsNotEnabled()
        ui.enterText("Category name", "Salary", "category-tag-list")
        ui.clickText("Save category", "category-tag-list")
        ui.showText("Salary", "category-tag-list")
    }

    private fun assertCategoryDirectionsPreserved(categories: DirectionScopedCategories): Unit {
        val renamedExpense: FinanceCategory = findCategory("Household", TransactionDirection.EXPENSE)
        val renamedIncome: FinanceCategory = findCategory("Salary", TransactionDirection.INCOME)
        assertEquals(categories.expense.id, renamedExpense.id)
        assertEquals(categories.income.id, renamedIncome.id)
        ui.showText("Salary", "category-tag-list")
    }

    private fun createTagManagementFixture(): TagManagementFixture {
        createFoodCategory()
        val foodCategory: FinanceCategory = findCategory("Food", TransactionDirection.EXPENSE)
        selectClassificationTab("Tags")
        ui.enterText("Tag name", "Everywhere", "category-tag-list")
        composeRule.onNodeWithTag("tag-association-independent").assertIsSelected()
        ui.clickText("Add tag", "category-tag-list")
        val independentTag: FinanceTag = findTag("Everywhere")
        ui.click(hasTestTag("tag-category-${foodCategory.id}"), "category-tag-list")
        composeRule.onNodeWithTag("tag-category-${foodCategory.id}").assertIsSelected()
        ui.enterText("Tag name", "Lunch", "category-tag-list")
        ui.clickText("Add tag", "category-tag-list")
        val associatedTag: FinanceTag = findTag("Lunch")
        assertTrue(independentTag.id != associatedTag.id)
        return TagManagementFixture(foodCategory, independentTag, associatedTag)
    }

    private fun renameTagAssociations(fixture: TagManagementFixture): TagManagementFixture {
        ui.showText("Everywhere", "category-tag-list")
        editTag(fixture.independentTag.id)
        ui.enterText("Tag name", "Any meal", "category-tag-list")
        ui.click(hasTestTag("tag-category-${fixture.category.id}"), "category-tag-list")
        ui.clickText("Save tag", "category-tag-list")
        ui.show(
            hasText("Any meal") and hasAnyAncestor(hasTestTag("tag-row-${fixture.independentTag.id}")),
            "category-tag-list",
        )
        val renamedAssociatedTag: FinanceTag = findTag("Any meal")
        assertEquals(fixture.independentTag.id, renamedAssociatedTag.id)
        assertEquals(fixture.category.id, renamedAssociatedTag.categoryId)
        ui.showText("Any meal", "category-tag-list")
        editTag(fixture.associatedTag.id)
        ui.enterText("Tag name", "Flexible lunch", "category-tag-list")
        ui.click(hasTestTag("tag-association-independent"), "category-tag-list")
        ui.clickText("Save tag", "category-tag-list")
        ui.show(
            hasText("Flexible lunch") and hasAnyAncestor(hasTestTag("tag-row-${fixture.associatedTag.id}")),
            "category-tag-list",
        )
        val renamedIndependentTag: FinanceTag = findTag("Flexible lunch")
        assertEquals(fixture.associatedTag.id, renamedIndependentTag.id)
        assertNull(renamedIndependentTag.categoryId)
        saveEvidenceScreenshot("classification-evidence", "classification-independent-and-associated-tags.png")
        return TagManagementFixture(fixture.category, renamedIndependentTag, renamedAssociatedTag)
    }

    private fun assertTagsAssignedOnTransaction(fixture: TagManagementFixture): Unit {
        ui.closeClassificationManagement()
        ui.clickText("Add expense")
        ui.enterText("Amount", "2.00", "transaction-form")
        ui.clickText("Tags", "transaction-form")
        composeRule.onNodeWithTag("transaction-tag-${fixture.associatedTag.id}").performScrollTo().assertIsNotEnabled()
        ui.clickText("Done", "transaction-tags-picker")
        ui.clickText("Food", "transaction-form")
        ui.clickText("Tags", "transaction-form")
        composeRule
            .onNodeWithTag(
                "transaction-tag-${fixture.associatedTag.id}",
            ).performScrollTo()
            .assertIsEnabled()
            .performClick()
            .assertIsOn()
        ui.clickText("Done", "transaction-tags-picker")
        ui.clickText("Tags", "transaction-form")
        composeRule
            .onNodeWithTag(
                "transaction-tag-${fixture.independentTag.id}",
            ).performScrollTo()
            .assertIsEnabled()
            .performClick()
            .assertIsOn()
        ui.clickText("Save")
        val transaction: FinanceTransaction = runBlocking { transactionRepository().loadTransactions().single() }
        assertEquals(setOf(fixture.associatedTag.id, fixture.independentTag.id), transaction.tagIds.toSet())
    }

    private fun createClassificationJourneyFixture(): ClassificationJourneyFixture {
        val previousMonth: YearMonth = YearMonth.now().minusMonths(1)
        createFoodCategory()
        val foodCategory: FinanceCategory = findCategory("Food", TransactionDirection.EXPENSE)
        val lunchTag: FinanceTag = createAssociatedTag("Lunch", foodCategory.id)
        ui.closeClassificationManagement()
        val originalTransaction: FinanceTransaction = recordClassificationJourneyExpense(previousMonth, lunchTag.id)
        val budgetRepository: RoomRecurringBudgetRepository =
            RoomRecurringBudgetRepository(
                AppDatabase.getInstance(getApplicationContext()),
            )
        val budgetName: String = "Food limit"
        saveClassificationJourneyBudget(budgetRepository, budgetName, foodCategory.id, lunchTag.id, previousMonth)
        val monthLabel: String = previousMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
        return ClassificationJourneyFixture(
            previousMonth,
            monthLabel,
            foodCategory,
            lunchTag,
            originalTransaction,
            budgetRepository,
            budgetName,
        )
    }

    private fun recordClassificationJourneyExpense(
        month: YearMonth,
        tagId: String,
    ): FinanceTransaction {
        ui.clickText("Add expense")
        ui.enterText("Amount", "12.50", "transaction-form")
        ui.clickText("Food", "transaction-form")
        ui.clickText("Tags", "transaction-form")
        composeRule.onNodeWithTag("transaction-tag-$tagId").performScrollTo().performClick()
        ui.clickText("Done", "transaction-tags-picker")
        ui.enterText("Date (YYYY-MM-DD)", month.atDay(15).toString(), "transaction-form")
        ui.clickText("Save")
        return runBlocking { transactionRepository().loadTransactions().single() }
    }

    private fun saveClassificationJourneyBudget(
        budgetRepository: RoomRecurringBudgetRepository,
        budgetName: String,
        categoryId: String,
        tagId: String,
        month: YearMonth,
    ): Unit {
        runBlocking {
            budgetRepository.save(
                RecurringBudgetDraft(
                    null,
                    budgetName,
                    20_000L,
                    setOf(accountId("Cash")),
                    setOf(categoryId),
                    setOf(tagId),
                ),
                month,
            )
        }
    }

    private fun showPreviousMonthBudget(fixture: ClassificationJourneyFixture): Unit {
        navigateTo("Overview")
        composeRule.onNodeWithTag("previous-month").performScrollTo().performClick()
        navigateTo("Budgets")
        ui.showText(fixture.budgetName)
        navigateTo("Expenses")
        ui.showText(fixture.monthLabel)
    }

    private fun renameJourneyClassifications(fixture: ClassificationJourneyFixture): Unit {
        openOrganizerFromCurrentArea()
        ui.showText("Food", "category-tag-list")
        assertCategoryRenameCanBeCancelled(fixture.category)
        editCategory(fixture.category.id)
        ui.showText("Edit Category", "category-tag-list")
        ui.enterText("Category name", "Groceries", "category-tag-list")
        composeRule
            .onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("category-editor")))
            .assert(hasText("Groceries"))
        ui.clickText("Save category", "category-editor")
        ui.showText("Groceries", "category-tag-list")
        captureClassification("categories-populated.png")
        selectClassificationTab("Tags")
        ui.showText("Lunch", "category-tag-list")
        editTag(fixture.tag.id)
        ui.showText("Edit Tag", "category-tag-list")
        composeRule
            .onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("tag-editor")))
            .assert(hasText("Lunch"))
        ui.enterText("Tag name", "Dinner", "category-tag-list")
        composeRule
            .onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("tag-editor")))
            .assert(hasText("Dinner"))
        ui.clickText("Save tag", "category-tag-list")
        ui.show(
            hasText("Dinner") and hasAnyAncestor(hasTestTag("tag-row-${fixture.tag.id}")),
            "category-tag-list",
        )
        captureClassification("tags-populated.png")
        ui.closeClassificationManagement()
        navigateTo("Expenses")
        ui.showText(fixture.monthLabel)
    }

    private fun assertCategoryRenameCanBeCancelled(category: FinanceCategory): Unit {
        editCategory(category.id)
        ui.enterText("Category name", "Discard this name", "category-tag-list")
        ui.clickText("Cancel Category edit", "category-editor")
        ui.showText("Food", "category-tag-list")
        assertEquals(category, findCategory("Food", TransactionDirection.EXPENSE))
    }

    private fun assertRenamedJourneyHistory(fixture: ClassificationJourneyFixture): Unit {
        val renamedRowTag: String = "ledger-transaction-${fixture.originalTransaction.id}"
        composeRule.onNodeWithTag(renamedRowTag).assertIsDisplayed()
        assertLedgerRowShowsText(renamedRowTag, "Cash")
        assertLedgerRowShowsText(renamedRowTag, "Groceries")
        assertLedgerRowShowsText(renamedRowTag, "Dinner")
        val renamedCategory: FinanceCategory = findCategory("Groceries", TransactionDirection.EXPENSE)
        val renamedTag: FinanceTag = findTag("Dinner")
        assertEquals(fixture.category.id, renamedCategory.id)
        assertEquals(fixture.tag.id, renamedTag.id)
        val renamedTransaction: FinanceTransaction = runBlocking { transactionRepository().loadTransactions().single() }
        assertEquals(fixture.originalTransaction.id, renamedTransaction.id)
        assertEquals(fixture.originalTransaction.amountMinor, renamedTransaction.amountMinor)
        assertEquals(fixture.originalTransaction.categoryId, renamedTransaction.categoryId)
        assertEquals(fixture.originalTransaction.tagIds, renamedTransaction.tagIds)
        val expectedActivityDay: String =
            LocalDate
                .ofEpochDay(
                    fixture.originalTransaction.date,
                ).format(DateTimeFormatter.ofPattern("EEE, MMMM d, yyyy", Locale.getDefault()))
        ui.showText(expectedActivityDay)
        composeRule.onNodeWithTag(renamedRowTag).assertIsDisplayed()
        assertLedgerRowShowsText(renamedRowTag, "Cash")
        assertLedgerRowShowsText(renamedRowTag, "Groceries")
        assertLedgerRowShowsText(renamedRowTag, "Dinner")
        openOverviewAccountHistory("Cash")
        ui.showText("Groceries", substring = true)
        ui.showText("Dinner", substring = true)
        saveEvidenceScreenshot("classification-evidence", "classification-renamed-history.png")
        ui.clickText("Back")
        navigateTo("Budgets")
        ui.showText(fixture.budgetName)
        val budget: RecurringBudgetProgress = runBlocking { fixture.budgetRepository.load(fixture.month).single() }
        composeRule.onNodeWithTag("budget-card-${budget.id}").performClick()
        ui.showText("Selected: Groceries")
        ui.showText("Selected: Dinner")
        ui.clickText("Back")
    }

    private fun assertLedgerRowShowsText(
        rowTag: String,
        text: String,
    ): Unit {
        composeRule
            .onNode(hasText(text) and hasAnyAncestor(hasTestTag(rowTag)), useUnmergedTree = true)
            .assertIsDisplayed()
    }

    private fun archiveJourneyClassifications(fixture: ClassificationJourneyFixture): Unit {
        openOrganizerFromCurrentArea()
        val renamedCategory: FinanceCategory = findCategory("Groceries", TransactionDirection.EXPENSE)
        createAssociatedTag("Side dish", renamedCategory.id)
        selectClassificationTab("Categories")
        ui.click(hasTestTag("archive-category-${renamedCategory.id}"), "category-tag-list")
        composeRule.onNodeWithTag("archive-confirmation-title").assertTextEquals("Archive Groceries?")
        composeRule.onNodeWithTag("archive-confirmation-cancel").performClick()
        composeRule.onNodeWithTag("category-row-${renamedCategory.id}").assertIsDisplayed()
        ui.click(hasTestTag("archive-category-${renamedCategory.id}"), "category-tag-list")
        composeRule.onNodeWithTag("archive-confirmation-confirm").performClick()
        ui.showText("Groceries \u00b7 Archived", "category-tag-list")
        ui.closeClassificationManagement()
        assertArchivedCategoryDoesNotOfferNewAssociatedTags(fixture)
        openOrganizerFromCurrentArea()
        selectClassificationTab("Tags")
        ui.click(hasTestTag("archive-tag-${fixture.tag.id}"), "category-tag-list")
        composeRule.onNodeWithTag("archive-confirmation-title").assertTextEquals("Archive Dinner?")
        composeRule.onNodeWithTag("archive-confirmation-cancel").performClick()
        composeRule.onNodeWithTag("tag-row-${fixture.tag.id}").assertIsDisplayed()
        ui.click(hasTestTag("archive-tag-${fixture.tag.id}"), "category-tag-list")
        composeRule.onNodeWithTag("archive-confirmation-confirm").performClick()
        ui.showText("Dinner", "category-tag-list")
        ui.showText("Groceries Category (Archived) \u00b7 Archived", "category-tag-list")
        ui.closeClassificationManagement()
        navigateTo("Budgets")
        ui.showText("All budgets")
        val archivedBudget: RecurringBudgetProgress = runBlocking { fixture.budgetRepository.load(fixture.month).single() }
        composeRule.onNodeWithTag("budget-card-${archivedBudget.id}").performClick()
        ui.showText("Selected: Groceries (Archived)")
        ui.showText("Selected: Dinner (Archived)")
        ui.clickText("Back")
        saveEvidenceScreenshot("classification-evidence", "classification-archived-budget.png")
    }

    private fun assertArchivedCategoryDoesNotOfferNewAssociatedTags(fixture: ClassificationJourneyFixture): Unit {
        navigateTo("Expenses")
        ui.showText(fixture.monthLabel)
        composeRule
            .onNodeWithTag("ledger-transaction-${fixture.originalTransaction.id}")
            .assertIsDisplayed()
            .performClick()
        ui.clickText("Edit")
        ui.clickText("Tags", "transaction-form")
        composeRule
            .onNodeWithTag("transaction-tag-${fixture.tag.id}")
            .performScrollTo()
            .assertIsOn()
            .assertIsEnabled()
        composeRule
            .onNodeWithTag("transaction-tag-${tagId("Side dish")}")
            .performScrollTo()
            .assertIsOff()
            .assertIsNotEnabled()
        ui.clickText("Done", "transaction-tags-picker")
        ui.clickText("Cancel")
        composeRule.onNodeWithContentDescription("Back").performClick()
    }

    private fun assertArchivedJourneyReferences(fixture: ClassificationJourneyFixture): Unit {
        val preservedBudget: RecurringBudgetProgress = runBlocking { fixture.budgetRepository.load(fixture.month).single() }
        assertEquals(setOf(fixture.category.id), preservedBudget.restrictions.categoryIds)
        assertEquals(setOf(fixture.tag.id), preservedBudget.restrictions.tagIds)
        assertEquals(1_250L, preservedBudget.totals.spentMinor)
        val archivedTransaction: FinanceTransaction = runBlocking { transactionRepository().loadTransactions().single() }
        assertEquals(fixture.originalTransaction.id, archivedTransaction.id)
        assertEquals(fixture.originalTransaction.amountMinor, archivedTransaction.amountMinor)
        assertEquals(fixture.originalTransaction.categoryId, archivedTransaction.categoryId)
        assertEquals(fixture.originalTransaction.tagIds, archivedTransaction.tagIds)
        openOverviewAccountHistory("Cash")
        ui.showText("Groceries (Archived)", substring = true)
        ui.showText("Dinner (Archived)", substring = true)
        ui.clickText("Back")
    }

    private fun assertArchivedClassificationsUnavailableForNewEntries(fixture: ClassificationJourneyFixture): Unit {
        navigateTo("Expenses")
        ui.clickText("Add expense")
        ui.clickText("Category", "transaction-form")
        ui.showText("None", "transaction-category-picker")
        composeRule.onNodeWithTag("transaction-category-${fixture.category.id}").assertDoesNotExist()
        ui.clickText("None", "transaction-category-picker")
        ui.clickText("Tags", "transaction-form")
        ui.showText("Done", "transaction-tags-picker")
        composeRule.onNodeWithTag("transaction-tag-${fixture.tag.id}").assertDoesNotExist()
        ui.clickText("Done", "transaction-tags-picker")
        ui.clickText("Cancel")
    }

    private fun verifyReopenedArchivedClassifications(fixture: ClassificationJourneyFixture): Unit {
        composeRule.activityRule.scenario.recreate()
        openOrganizerFromCurrentArea()
        ui.showText("Groceries \u00b7 Archived", "category-tag-list")
        selectClassificationTab("Tags")
        ui.showText("Dinner", "tag-row-${fixture.tag.id}")
        ui.showText("Groceries Category (Archived) \u00b7 Archived", "tag-row-${fixture.tag.id}")
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        val current: SemanticsMatcher = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Current section")
        composeRule.onNodeWithTag("drawer-Categories & Tags").assert(current)
        composeRule.onNodeWithTag("drawer-Expenses").assert(!current)
        composeRule.onNodeWithTag("drawer-Expenses").performClick()
        composeRule.onNodeWithTag("classification-screen").assertDoesNotExist()
    }

    private fun createClassificationRefreshFixture(): ClassificationRefreshFixture {
        createFoodCategory()
        val foodCategory: FinanceCategory = findCategory("Food", TransactionDirection.EXPENSE)
        val lunchTag: FinanceTag = createAssociatedTag("Lunch", foodCategory.id)
        ui.closeClassificationManagement()
        val monthLabel: String = YearMonth.now().minusMonths(1).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
        return ClassificationRefreshFixture(monthLabel, foodCategory, lunchTag)
    }

    private fun selectPreviousMonthInExpenses(monthLabel: String): Unit {
        navigateTo("Overview")
        composeRule.onNodeWithTag("previous-month").performScrollTo().performClick()
        navigateTo("Expenses")
        ui.showText(monthLabel)
    }

    private fun renameRefreshClassifications(fixture: ClassificationRefreshFixture): Unit {
        openOrganizerFromCurrentArea()
        ui.showText("Food", "category-tag-list")
        editCategory(fixture.category.id)
        ui.enterText("Category name", "Household", "category-tag-list")
        ui.clickText("Save category", "category-editor")
        ui.showText("Household", "category-tag-list")
        editTag(fixture.tag.id)
        val tagNameField: SemanticsNodeInteraction = composeRule.onNode(hasText("Lunch") and hasSetTextAction())
        tagNameField.performTextReplacement("Meals")
        composeRule.onNode(hasText("Meals") and hasSetTextAction()).assertIsDisplayed()
        ui.showText("Meals", "category-tag-list")
        ui.clickText("Save tag", "category-tag-list")
        val renamedTag: FinanceTag = findTag("Meals")
        assertEquals(fixture.tag.id, renamedTag.id)
        ui.show(
            hasText("Meals") and hasAnyAncestor(hasTestTag("tag-row-${fixture.tag.id}")),
            "category-tag-list",
        )
        ui.closeClassificationManagement()
        navigateTo("Expenses")
        ui.showText(fixture.monthLabel)
    }

    private fun assertRefreshFiltersAndEntryChoices(fixture: ClassificationRefreshFixture): Unit {
        navigateTo("Expenses")
        ui.clickText("Category: All Category")
        ui.clickText("Household")
        ui.showText("Category: Household")
        ui.clickText("Tag: All Tag")
        ui.clickText("Meals")
        ui.showText("Tag: Meals")
        ui.clickText("Add expense")
        ui.clickText("Category", "transaction-form")
        ui.clickText("Household", "transaction-category-picker")
        ui.clickText("Tags", "transaction-form")
        composeRule
            .onNodeWithTag("transaction-tag-${fixture.tag.id}")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
            .assertIsOn()
        ui.clickText("Done", "transaction-tags-picker")
        composeRule
            .onNode(hasText("Meals", substring = true) and hasAnyAncestor(hasTestTag("transaction-form")))
            .performScrollTo()
            .assertIsDisplayed()
        ui.clickText("Cancel")
    }

    @Test
    fun changeTransactionDirectionScopesCategoriesAndRemovesAssociatedTags() {
        ui.clickText("Add expense")
        ui.enterText("Amount", "8.25", "transaction-form")
        ui.clickText("Food", "transaction-form")
        ui.clickText("Tags", "transaction-form")
        composeRule.onNodeWithTag("transaction-tag-${tagId("Lunch")}").performScrollTo().performClick()
        composeRule.onNodeWithTag("transaction-tag-${tagId("Reimbursable")}").performScrollTo().performClick()
        composeRule.onNodeWithTag("transaction-tag-${tagId("Lunch")}").assertIsOn()
        composeRule.onNodeWithTag("transaction-tag-${tagId("Reimbursable")}").assertIsOn()
        ui.clickText("Done", "transaction-tags-picker")
        ui.clickText("Save")
        ui.clickText("Expense \u00b7 8.25 €")
        composeRule.onNodeWithTag("transaction-details").assertIsDisplayed()
        composeRule.onNodeWithTag("transaction-details-edit").performClick()
        composeRule.onNodeWithTag("transaction-direction-label").assert(hasText("Expense"))
        composeRule.onAllNodesWithTag("transaction-direction-INCOME").assertCountEquals(0)
        ui.clickText("Cancel")
        composeRule.onNodeWithTag("transaction-details").assertIsDisplayed()
        composeRule.onNodeWithTag("transaction-detail-amount").assert(hasText("8.25 €"))
        ui.showText("Reimbursable", substring = true)
        ui.showText("Food", substring = true)
        ui.showText("Lunch", substring = true)
    }

    @Test
    @Suppress("ktlint:standard:no-unit-return")
    fun createBudgetAndSeeExpenseProgressOnBudgetsAndOverview(): Unit {
        createBudgetTestCategoryAndTag()
        recordFoodExpense()
        navigateTo("Overview")
        createMonthFilterBudgetWithFoodAndLunch()
        assertFoodBudgetScopeAndCapture()
        verifyBudgetTagCanBeRemoved()
        verifyBudgetScopeAfterDrawerChange()
        verifyBudgetCanBecomeOverBudget()
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun createBudgetTestCategoryAndTag(): Unit {
        createFoodCategory()
        selectClassificationTab("Tags")
        ui.enterText("Tag name", "Lunch", "category-tag-list")
        composeRule.onNode(hasText("Lunch") and hasSetTextAction()).performImeAction()
        ui.clickText("Add tag", "category-tag-list")
        ui.closeClassificationManagement()
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun createMonthFilterBudgetWithFoodAndLunch(): Unit {
        navigateTo("Budgets")
        composeRule.onNodeWithTag("budget-add").performClick()
        ui.enterText("Budget name", "Household")
        ui.enterText("Monthly limit (EUR)", "20.00")
        ui.dismissKeyboard()
        composeRule.onNodeWithTag("budget-account-${accountId("Cash")}").performScrollTo().performClick()
        composeRule.onNodeWithTag("budget-account-${accountId("Cash")}").assertIsSelected()
        selectBudgetCategoryAndTag()
        ui.clickText("Save Budget")
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun selectBudgetCategoryAndTag(): Unit {
        composeRule
            .onNodeWithTag("budget-category-${categoryId("Food")}")
            .performScrollTo()
            .performClick()
            .assertIsSelected()
        composeRule
            .onNodeWithTag("budget-tag-${tagId("Lunch")}")
            .performScrollTo()
            .performClick()
            .assertIsSelected()
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun assertFoodBudgetScopeAndCapture(): Unit {
        ui.showText("Household")
        ui.showText("Remaining  7.50 €")
        saveEvidenceScreenshot("budget-evidence", "budget-progress.png")
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun verifyBudgetTagCanBeRemoved(): Unit {
        openBudgetEditor("Household")
        composeRule.onNodeWithTag("budget-name").assert(hasText("Household"))
        composeRule.onNodeWithTag("budget-limit").assert(hasText("20.00"))
        composeRule.onNodeWithTag("budget-category-${categoryId("Food")}").performScrollTo().assertIsSelected()
        composeRule
            .onNodeWithTag("budget-tag-${tagId("Lunch")}")
            .performScrollTo()
            .performClick()
            .assertIsNotSelected()
        swipeBudgetEditorToTheTop()
        saveEvidenceScreenshot("budget-evidence", "budget-editor.png")
        composeRule.onNodeWithText("Save changes").performScrollTo().performClick()
        verifyRemainingBudgetOnBothScreens()
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun swipeBudgetEditorToTheTop(): Unit {
        composeRule.onNodeWithTag("budget-limit").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("budget-editor-screen").performTouchInput {
            swipe(start = center.copy(y = center.y * 0.8f), end = center.copy(y = center.y * 0.2f), durationMillis = 450)
        }
        composeRule.onNodeWithTag("budget-name").assertIsDisplayed()
        composeRule.onNodeWithTag("budget-limit").assertIsDisplayed()
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun verifyBudgetScopeAfterDrawerChange(): Unit {
        composeRule.onNodeWithTag("overview-root").performTouchInput {
            swipe(start = center.copy(x = center.x * 2f - 1f), end = center.copy(x = center.x * 0.8f), durationMillis = 450)
        }
        composeRule.onNodeWithContentDescription("Cash Account selection").performClick().assertIsOff()
        composeRule.onNodeWithTag("account-drawer-close").performClick()
        ui.showText("Household")
        ui.showText("Remaining  7.50 €")
        saveEvidenceScreenshot("budget-evidence", "overview-budget-progress.png")
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun verifyBudgetCanBecomeOverBudget(): Unit {
        ui.selectOverviewAccount("Cash")
        ui.clickText("Expense \u00b7 12.50 €")
        ui.clickText("Edit")
        ui.enterText("Amount", "25.00", "transaction-form")
        ui.clickText("Save")
        composeRule.onNodeWithContentDescription("Back").performClick()
        ui.showText("Overspent  5.00 €")
        navigateTo("Budgets")
        verifyOverBudgetOnBothScreens()
    }

    @Test
    @Suppress("ktlint:standard:no-unit-return")
    fun editBudgetCategoryAndTagFiltersRecalculatesPastCurrentAndFutureMonthsOnBothScreens(): Unit {
        val currentMonth: YearMonth = YearMonth.now()
        createBudgetRestrictionDefinitions()
        saveBudgetRestrictionExpenses(currentMonth)
        assertEquals(6, runBlocking { transactionRepository().loadTransactions().size })
        createFoodBudgetWithLunchRestriction()
        editBudgetToDiningAndWeekendRestrictions()
        verifyBudgetFilterMonths()
        verifyBudgetFilterMonthsOnOverview()
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun createFoodBudgetWithLunchRestriction(): Unit {
        navigateTo("Budgets")
        composeRule.onNodeWithTag("budget-add").performClick()
        ui.enterText("Budget name", "Household")
        ui.enterText("Monthly limit (EUR)", "100.00")
        composeRule.onNodeWithTag("budget-account-${accountId("Cash")}").performScrollTo().performClick()
        composeRule.onNodeWithTag("budget-category-${categoryId("Food")}").performScrollTo().performClick()
        composeRule.onNodeWithTag("budget-tag-${tagId("Lunch")}").performScrollTo().performClick()
        ui.clickText("Save Budget")
        ui.showText("Remaining  87.50 €")
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun editBudgetToDiningAndWeekendRestrictions(): Unit {
        openBudgetEditor("Household")
        composeRule.onNodeWithTag("budget-category-${categoryId("Food")}").performScrollTo().performClick()
        composeRule.onNodeWithTag("budget-category-${categoryId("Dining")}").performScrollTo().performClick()
        composeRule.onNodeWithTag("budget-tag-${tagId("Lunch")}").performScrollTo().performClick()
        composeRule.onNodeWithTag("budget-tag-${tagId("Weekend")}").performScrollTo().performClick()
        composeRule.onNodeWithTag("budget-category-${categoryId("Dining")}").assertIsSelected()
        composeRule.onNodeWithTag("budget-tag-${tagId("Weekend")}").assertIsSelected()
        ui.clickText("Save changes")
        composeRule.waitUntil(15_000L) {
            composeRule.onAllNodesWithTag("budget-add").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun transferDoesNotContributeToBudgetActualSpending() {
        navigateTo("Budgets")
        ui.showText("10.00 €")
        ui.showText("Remaining  10.00 €")
        ui.clickText("Back to overview")
        ui.showText("Transfer \u00b7 5.00 €")
        ui.showText("Household")
        ui.showText("Remaining  10.00 €")
    }

    @Test
    fun recurringBudgetUsesSharedMonthAndResetsWithoutCarryover() {
        navigateTo("Budgets")
        composeRule
            .onNodeWithTag("budget-selected-month")
            .assertTextEquals(YearMonth.now().format(DateTimeFormatter.ofPattern("MMMM yyyy")))
        ui.showText("10.00 €")
        ui.showText("Remaining  10.00 €")
        composeRule.onNodeWithTag("budget-previous-month").performClick()
        ui.showText("10.00 €")
        ui.showText("Remaining  10.00 €")
        composeRule.onNodeWithTag("budget-next-month").performClick()
        ui.showText("10.00 €")
        ui.showText("Remaining  10.00 €")
    }

    @Test
    fun navigateFilterTransactionsAndQuickAddFromEveryMainArea() {
        navigateTo("Expenses")
        verifyLedgerMonthsAndOrdering()
        verifyLedgerAccountFiltering()
        verifyLedgerCategoryFiltering()
        verifyLedgerTagFiltering()
        navigateTo("Income")
        ui.showText("No Income activity for this month and Account selection.")
        ui.showText("0.00 € this month")
        listOf("Overview", "Expenses", "Income").forEach { area -> verifyMainLedgerActions(area) }
        verifySecondaryAreaEntry()
    }

    private fun verifyLedgerMonthsAndOrdering() {
        ui.showText("16.25 € this month")
        showTransactionRow("8.25 €")
        showTransactionRow("3.00 €")
        val newerPosition: Float =
            ledgerTransactionRow("8.25 €")
                .performScrollTo()
                .fetchSemanticsNode()
                .boundsInRoot.top
        val olderPosition: Float =
            ledgerTransactionRow("3.00 €")
                .performScrollTo()
                .fetchSemanticsNode()
                .boundsInRoot.top
        assertTrue(newerPosition < olderPosition)
        composeRule.onNodeWithTag(ledgerTransactionTag("4.00 €")).assertDoesNotExist()
        composeRule.onNodeWithTag(ledgerTransactionTag("6.00 €")).assertDoesNotExist()
        composeRule.onNodeWithTag("ledger-previous-month").performClick()
        ui.showText("4.00 € this month")
        showTransactionRow("4.00 €")
        composeRule.onNodeWithTag(ledgerTransactionTag("8.25 €")).assertDoesNotExist()
        composeRule.onNodeWithTag("ledger-previous-month").performClick()
        ui.showText("No Expenses activity for this month and Account selection.")
        composeRule.onNodeWithTag("ledger-next-month").performClick()
        composeRule.onNodeWithTag("ledger-next-month").performClick()
        ui.showText("16.25 € this month")
    }

    private fun verifyLedgerAccountFiltering() {
        toggleLedgerAccount("Savings")
        ui.showText("22.25 € this month")
        showTransactionRow("6.00 €")
        toggleLedgerAccount("Savings")
        ui.showText("16.25 € this month")
        composeRule.onNodeWithTag(ledgerTransactionTag("6.00 €")).assertDoesNotExist()
    }

    private fun verifyLedgerCategoryFiltering() {
        composeRule
            .onNodeWithTag("ledger-filter-Category")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.onNodeWithTag("ledger-filter-option-Category-Food").performClick()
        ui.showText("11.25 € this month")
        composeRule.onNodeWithTag(ledgerTransactionTag("5.00 €")).assertDoesNotExist()
        composeRule
            .onNodeWithTag("ledger-filter-Category")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.onNodeWithTag("ledger-filter-option-Category-all").performClick()
        ui.showText("16.25 € this month")
        showTransactionRow("5.00 €")
    }

    private fun verifyLedgerTagFiltering() {
        composeRule
            .onNodeWithTag("ledger-filter-Tag")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.onNodeWithTag("ledger-filter-option-Tag-Lunch").performClick()
        ui.showText("8.25 € this month")
        showTransactionRow("8.25 €")
        composeRule.onAllNodesWithText("-3.00 € \u00b7 Transfer out").assertCountEquals(0)
        composeRule
            .onNodeWithTag("ledger-filter-Tag")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.onNodeWithTag("ledger-filter-option-Tag-all").performClick()
        ui.showText("16.25 € this month")
        showTransactionRow("3.00 €")
    }

    private fun verifySecondaryAreaEntry() {
        navigateTo("Budgets")
        composeRule.onNodeWithTag("budget-add").assertIsDisplayed()
        composeRule.onAllNodesWithText("Add transaction").assertCountEquals(0)
        navigateTo("Settings")
        ui.showText("Currency: EUR")
        ui.clickText("Add transaction")
        composeRule.onNodeWithTag("transaction-direction-label").assert(hasText("Expense"))
        ui.clickText("Cancel")
        ui.clickText("Manage categories and tags")
        ui.showText("Category name", "category-tag-list")
        ui.closeClassificationManagement()
        navigateTo("Overview")
    }

    private fun verifyMainLedgerActions(area: String) {
        navigateTo(area)
        listOf("Add expense", "Add income").forEach { action ->
            ui.clickText(action)
            val direction: String = if (action == "Add expense") "Expense" else "Income"
            composeRule.onNodeWithTag("transaction-direction-label").assert(hasText(direction))
            composeRule.onAllNodesWithTag("transaction-direction-EXPENSE").assertCountEquals(0)
            ui.clickText("Cancel")
        }
        ui.clickText("Transfer money")
        ui.showText("New Transfer")
        ui.clickText("Cancel")
    }

    private fun toggleLedgerAccount(name: String) {
        composeRule.onNodeWithTag("open-account-drawer").performClick()
        composeRule.onNodeWithContentDescription("$name Account selection").performClick()
        composeRule.onNodeWithTag("account-drawer-close").performClick()
    }

    private fun navigateTo(area: String) {
        val navigationArea: String = if (area == "Income") "Incomes" else area
        val navigationTag: String = "drawer-$navigationArea"
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag(navigationTag).performClick()
        if (area == "Categories & Tags") {
            ui.showText("Category name", "category-tag-list")
            return
        }
        composeRule.waitUntil(15_000) {
            runCatching {
                composeRule
                    .onNodeWithTag(navigationTag)
                    .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Current section"))
            }.isSuccess
        }
        if (area == "Overview") {
            ui.showOverview()
            return
        }
        if (area == "Accounts") {
            ui.show(hasTestTag("accounts-view-Active"))
            return
        }
        val screenText: String =
            when (area) {
                "Expenses" -> "Add expense"
                "Income", "Incomes" -> "Add income"
                "Budgets" -> "All budgets"
                else -> "Currency: EUR"
            }
        ui.showText(screenText)
    }

    private fun showOverviewAccount(
        name: String,
        amount: String,
    ): androidx.compose.ui.test.SemanticsNodeInteraction =
        composeRule
            .onNodeWithTag("overview-account-$name")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(hasText(name) and hasText("$amount \u20ac"))

    private fun openOverviewAccountHistory(name: String): Unit {
        navigateTo("Overview")
        composeRule.onNodeWithTag("open-account-drawer").performClick()
        val accountSelection: androidx.compose.ui.test.SemanticsNodeInteraction =
            composeRule.onNodeWithContentDescription("$name Account selection")
        val isSelected: Boolean =
            runCatching {
                accountSelection.assertIsOn()
                true
            }.getOrDefault(false)
        if (!isSelected) accountSelection.performClick().assertIsOn()
        composeRule.onNodeWithTag("account-drawer-close").performClick()
        composeRule.onNodeWithTag("overview-account-$name").performScrollTo().performClick()
        ui.showText("$name history")
    }

    private fun showTransactionRow(
        text: String,
        direction: TransactionDirection = TransactionDirection.EXPENSE,
    ) {
        ui.dismissKeyboard()
        ledgerTransactionRow(text, direction).performScrollTo().assertIsDisplayed().assert(hasText(text))
    }

    private fun ledgerTransactionRow(
        amountText: String,
        direction: TransactionDirection = TransactionDirection.EXPENSE,
    ): androidx.compose.ui.test.SemanticsNodeInteraction = composeRule.onNodeWithTag(ledgerTransactionTag(amountText, direction))

    private fun ledgerTransactionTag(
        amountText: String,
        direction: TransactionDirection = TransactionDirection.EXPENSE,
    ): String {
        val amountMinor: Long =
            amountText
                .removePrefix("-")
                .removePrefix("+")
                .substringBefore(" €")
                .toBigDecimal()
                .movePointRight(2)
                .longValueExact()
        val context: Context = ApplicationProvider.getApplicationContext()
        val transaction: FinanceTransaction =
            runBlocking {
                RoomTransactionRepository(AppDatabase.getInstance(context))
                    .loadTransactions()
                    .single { candidate -> candidate.amountMinor == amountMinor && candidate.direction == direction }
            }
        return "ledger-transaction-${transaction.id}"
    }

    private fun isTransferLedgerEmpty(): Boolean {
        val context: Context = ApplicationProvider.getApplicationContext()
        return runBlocking { RoomTransferRepository(AppDatabase.getInstance(context)).loadTransfers().isEmpty() }
    }

    private fun saveTransferEvidenceScreenshot(name: String) {
        composeRule.mainClock.advanceTimeBy(1_000L)
        composeRule.waitForIdle()
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).waitForIdle()
        val context: Context = ApplicationProvider.getApplicationContext()
        val outputDirectory: File = File(context.getExternalFilesDir(null), "transfer-entry-evidence")
        check(outputDirectory.mkdirs() || outputDirectory.isDirectory)
        val screenshot: Bitmap = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            File(outputDirectory, "$name.png").outputStream().use { output: OutputStream ->
                check(screenshot.compress(Bitmap.CompressFormat.PNG, 100, output))
            }
        } finally {
            screenshot.recycle()
        }
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun saveEvidenceScreenshot(
        outputDirectoryName: String,
        name: String,
    ): Unit {
        composeRule.mainClock.advanceTimeBy(1_000L)
        composeRule.waitForIdle()
        val context: Context = ApplicationProvider.getApplicationContext()
        val outputRoot: File =
            InstrumentationRegistry
                .getArguments()
                .getString("additionalTestOutputDir")
                ?.takeIf(String::isNotBlank)
                ?.let(::File)
                ?: context.cacheDir
        val outputDirectory: File = File(outputRoot, outputDirectoryName)
        check(outputDirectory.mkdirs() || outputDirectory.isDirectory)
        val screenshot: Bitmap = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            File(outputDirectory, name).outputStream().use { output: OutputStream ->
                check(screenshot.compress(Bitmap.CompressFormat.PNG, 100, output))
            }
        } finally {
            screenshot.recycle()
        }
    }

    private fun saveDeviceEvidenceScreenshot(
        outputDirectoryName: String,
        name: String,
    ) {
        composeRule.mainClock.advanceTimeBy(1_000L)
        composeRule.waitForIdle()
        val context: Context = ApplicationProvider.getApplicationContext()
        val outputRoot: File = checkNotNull(context.getExternalFilesDir(null))
        val outputDirectory: File = File(outputRoot, "test-output/$outputDirectoryName")
        check(outputDirectory.mkdirs() || outputDirectory.isDirectory)
        val outputFile: File = File(outputDirectory, name)
        val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        device.executeShellCommand("screencap -p ${outputFile.absolutePath}")
        check(outputFile.isFile && outputFile.length() > 0L)
    }

    private fun accountId(name: String): String {
        val context: Context = ApplicationProvider.getApplicationContext()
        return runBlocking {
            FinanceTestFixtures(
                AppDatabase.getInstance(context),
            ).accounts.loadSetup().accounts.single { it.name == name }.id
        }
    }

    private fun openBudgetEditor(name: String): Unit {
        val context: Context = ApplicationProvider.getApplicationContext()
        val budget: RecurringBudgetProgress =
            runBlocking {
                RoomRecurringBudgetRepository(AppDatabase.getInstance(context))
                    .load(YearMonth.now())
                    .single { it.name == name }
            }
        composeRule.onNodeWithTag("budget-card-${budget.id}").performClick()
    }

    private fun transactionRepository(): com.toshlol.personalfinance.data.RoomTransactionRepository {
        val context: Context = ApplicationProvider.getApplicationContext()
        return FinanceTestFixtures(AppDatabase.getInstance(context)).transactions
    }

    private fun tagId(name: String): String {
        val context: Context = ApplicationProvider.getApplicationContext()
        return runBlocking {
            FinanceTestFixtures(
                AppDatabase.getInstance(context),
            ).organization.load().tags.single { it.name == name }.id
        }
    }

    private fun categoryId(name: String): String {
        val context: Context = ApplicationProvider.getApplicationContext()
        return runBlocking {
            FinanceTestFixtures(
                AppDatabase.getInstance(context),
            ).organization.load().categories.single { it.name == name }.id
        }
    }

    private fun recordFoodExpense() {
        navigateTo("Expenses")
        ui.clickText("Add expense")
        ui.enterText("Amount", "12.50", "transaction-form")
        ui.clickText("Food", "transaction-form")
        ui.showText("Food", "transaction-form").assertIsDisplayed()
        ui.clickText("Tags", "transaction-form")
        composeRule
            .onNodeWithTag("transaction-tag-${tagId("Lunch")}")
            .performScrollTo()
            .performClick()
            .assertIsOn()
        ui.clickText("Done", "transaction-tags-picker")
        ui.clickText("Save")
        assertEquals(1250L, runBlocking { transactionRepository().loadTransactions().single().amountMinor })
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun createBudgetRestrictionDefinitions(): Unit {
        createFoodCategory()
        ui.enterText("Category name", "Dining", "category-tag-list")
        ui.clickText("Add category", "category-tag-list")
        selectClassificationTab("Tags")
        ui.enterText("Tag name", "Lunch", "category-tag-list")
        ui.clickText("Add tag", "category-tag-list")
        ui.enterText("Tag name", "Weekend", "category-tag-list")
        ui.clickText("Add tag", "category-tag-list")
        ui.closeClassificationManagement()
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun saveBudgetRestrictionExpenses(currentMonth: YearMonth): Unit {
        val repository: RoomTransactionRepository = transactionRepository()
        val foodCategoryId: String = categoryId("Food")
        val diningCategoryId: String = categoryId("Dining")
        val lunchTagId: String = tagId("Lunch")
        val weekendTagId: String = tagId("Weekend")
        listOf(
            BudgetRestrictionExpense(200L, currentMonth.minusMonths(1), foodCategoryId, lunchTagId),
            BudgetRestrictionExpense(1_250L, currentMonth, foodCategoryId, lunchTagId),
            BudgetRestrictionExpense(300L, currentMonth.plusMonths(1), foodCategoryId, lunchTagId),
            BudgetRestrictionExpense(400L, currentMonth.minusMonths(1), diningCategoryId, weekendTagId),
            BudgetRestrictionExpense(500L, currentMonth, diningCategoryId, weekendTagId),
            BudgetRestrictionExpense(600L, currentMonth.plusMonths(1), diningCategoryId, weekendTagId),
        ).forEach { expense -> saveBudgetRestrictionExpense(expense, repository) }
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun saveBudgetRestrictionExpense(
        expense: BudgetRestrictionExpense,
        repository: RoomTransactionRepository,
    ): Unit {
        runBlocking {
            repository.save(
                TransactionDraft(
                    id = null,
                    accountId = accountId("Cash"),
                    amountMinor = expense.amountMinor,
                    direction = TransactionDirection.EXPENSE,
                    date = expense.month.atDay(6).toEpochDay(),
                    note = null,
                    categoryId = expense.categoryId,
                    tagIds = setOf(expense.tagId),
                ),
            )
        }
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun verifyBudgetFilterMonths(): Unit {
        navigateTo("Budgets")
        composeRule.onNodeWithTag("budget-previous-month").performScrollTo().performClick()
        ui.showText("Remaining  96.00 €")
        composeRule.onNodeWithTag("budget-next-month").performScrollTo().performClick()
        ui.showText("Remaining  95.00 €")
        composeRule.onNodeWithTag("budget-next-month").performScrollTo().performClick()
        ui.showText("Remaining  94.00 €")
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun verifyBudgetFilterMonthsOnOverview(): Unit {
        ui.clickText("Back to overview")
        ui.showText("Remaining  94.00 €")
        composeRule.onNodeWithTag("previous-month").performScrollTo().performClick()
        ui.showText("Remaining  95.00 €")
        composeRule.onNodeWithTag("previous-month").performScrollTo().performClick()
        ui.showText("Remaining  96.00 €")
        composeRule.onNodeWithTag("next-month").performScrollTo().performClick()
        ui.showText("Remaining  95.00 €")
        composeRule.onNodeWithTag("next-month").performScrollTo().performClick()
        ui.showText("Remaining  94.00 €")
    }

    private fun verifyRemainingBudgetOnBothScreens() {
        ui.showText("20.00 €")
        ui.showText("Remaining  7.50 €")
        ui.clickText("Back to overview")
        ui.showText("Budget progress")
        ui.showText("Household")
        ui.showText("Remaining  7.50 €")
    }

    private fun verifyOverBudgetOnBothScreens() {
        ui.showText("20.00 €")
        ui.showText("Overspent  5.00 €")
        ui.clickText("Back to overview")
        ui.showText("Budget progress")
        ui.showText("Household")
        ui.showText("Overspent  5.00 €")
    }

    private fun createFoodCategory() {
        openOrganizer()
        ui.enterText("Category name", "Food", "category-tag-list")
        ui.clickText("Add category", "category-tag-list")
        ui.showText("Food", "category-tag-list")
    }

    private fun createAssociatedTag(
        name: String,
        categoryId: String,
    ): FinanceTag {
        selectClassificationTab("Tags")
        selectTagDirection(findCategory(categoryId).direction)
        ui.click(hasTestTag("tag-category-$categoryId"), "category-tag-list")
        ui.enterText("Tag name", name, "category-tag-list")
        ui.clickText("Add tag", "category-tag-list")
        return findTag(name)
    }

    private fun editCategory(id: String): Unit {
        selectClassificationTab("Categories")
        ui.click(hasTestTag("edit-category-$id"), "category-tag-list")
    }

    private fun editTag(id: String): Unit {
        selectClassificationTab("Tags")
        ui.click(hasTestTag("edit-tag-$id"), "category-tag-list")
    }

    private fun openOrganizerFromCurrentArea(): Unit {
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Categories & Tags").performClick()
        ui.showText("Category name", "category-tag-list")
    }

    private fun selectClassificationTab(tab: String): Unit {
        val tabTag: String = "classification-tab-$tab"
        ui.click(hasTestTag(tabTag))
        composeRule.onNodeWithTag(tabTag).assertIsSelected()
    }

    private fun selectTagDirection(direction: TransactionDirection): Unit {
        val directionTag: String = "tag-direction-${direction.name}"
        ui.click(hasTestTag(directionTag), "category-tag-list")
        composeRule.onNodeWithTag(directionTag).assertIsSelected()
    }

    private fun prepareTransferAccounts(): Unit {
        navigateTo("Accounts")
        val savingsId: String = createSavingsAccount()
        ui.clickText("Edit Savings")
        ui.enterText("Opening balance (EUR)", "5.00")
        ui.enterText("Opening date (YYYY-MM-DD)", "2026-01-01")
        ui.clickText("Save changes")
        ui.showText("Balance \u00b7 5.00 €", "account-card-$savingsId")
        ui.clickText("Edit Cash")
        ui.enterText("Opening date (YYYY-MM-DD)", LocalDate.now().toString())
        ui.clickText("Save changes")
        ui.clickText("Edit Savings")
        ui.showText("2026-01-01")
        navigateTo("Overview")
    }

    private fun createSavingsAccount(): String {
        ui.clickText("Add Account")
        ui.enterText("Account name", "Savings")
        ui.enterText("Opening balance (EUR)", "3.00")
        ui.clickText("Create Account")
        ui.showText("Savings")
        val id: String = accountId("Savings")
        ui.showText("Balance \u00b7 3.00 €", "account-card-$id")
        return id
    }

    private fun renameAccountAndVerifyBalance(
        name: String,
        newName: String,
        balance: String,
    ): Unit {
        val id: String = accountId(name)
        navigateTo("Accounts")
        ui.clickText("Edit $name")
        ui.enterText("Account name", newName)
        ui.clickText("Save changes")
        ui.showText(newName, "account-card-$id")
        ui.showText("Balance \u00b7 $balance \u20ac", "account-card-$id")
        navigateTo("Overview")
    }

    private fun findCategory(
        name: String,
        direction: TransactionDirection,
    ): FinanceCategory =
        runBlocking {
            FinanceTestFixtures(AppDatabase.getInstance(getApplicationContext()))
                .organization
                .load()
                .categories
                .single { category: FinanceCategory -> category.name == name && category.direction == direction }
        }

    private fun findCategory(id: String): FinanceCategory =
        runBlocking {
            FinanceTestFixtures(AppDatabase.getInstance(getApplicationContext()))
                .organization
                .load()
                .categories
                .single { category: FinanceCategory -> category.id == id }
        }

    private fun findTag(name: String): FinanceTag =
        runBlocking {
            FinanceTestFixtures(AppDatabase.getInstance(getApplicationContext()))
                .organization
                .load()
                .tags
                .single { tag: FinanceTag -> tag.name == name }
        }

    private fun getApplicationContext(): Context = ApplicationProvider.getApplicationContext()

    @Suppress("ktlint:standard:no-unit-return")
    private fun assertOverviewAccountSelection(
        name: String,
        isSelected: Boolean,
    ): Unit {
        composeRule.onNodeWithTag("overview-root").performTouchInput {
            swipe(
                start = center.copy(x = center.x + center.x - ACCOUNT_SELECTION_SWIPE_EDGE_INSET_PX),
                end = center.copy(x = center.x * ACCOUNT_SELECTION_SWIPE_END_RATIO),
                durationMillis = ACCOUNT_SELECTION_SWIPE_DURATION_MILLIS,
            )
        }
        val accountSelection: SemanticsNodeInteraction = composeRule.onNodeWithContentDescription("$name Account selection")
        if (isSelected) accountSelection.assertIsOn() else accountSelection.assertIsOff()
    }

    private fun openOrganizer() {
        navigateTo("Overview")
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Categories & Tags").performClick()
        ui.showText("Category name", "category-tag-list")
    }

    private class SeedAccountRule : ExternalResource() {
        override fun before() {
            val context: Context = ApplicationProvider.getApplicationContext()
            runBlocking { FinanceTestFixtures(AppDatabase.getInstance(context)).createFirstAccount() }
        }
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun seedArchivedReserveHistory(): Unit {
        val context: Context = ApplicationProvider.getApplicationContext()
        runBlocking {
            val database: AppDatabase = AppDatabase.getInstance(context)
            val fixtures: FinanceTestFixtures = FinanceTestFixtures(database)
            val cash: Account =
                fixtures.accounts
                    .loadSetup()
                    .accounts
                    .single { account: Account -> account.name == "Cash" }
            val reserve: Account = fixtures.createAdditionalAccount("Reserve")
            val date: Long = LocalDate.now().toEpochDay()
            fixtures.transactions.save(
                TransactionDraft(
                    accountId = reserve.id,
                    amountMinor = 250L,
                    direction = TransactionDirection.INCOME,
                    date = date,
                    note = null,
                ),
            )
            RoomTransferRepository(database).save(
                TransferDraft(
                    sourceAccountId = cash.id,
                    destinationAccountId = reserve.id,
                    amountMinor = 100L,
                    date = date,
                ),
            )
        }
    }

    private inner class SeedLedgerRule : TestWatcher() {
        override fun starting(description: Description) {
            if (description.methodName == "accountManagementWrapsArchiveActionAndKeepsArchivedHistoryReadOnly") {
                seedArchivedReserveHistory()
                return
            }
            if (description.methodName == "cancelAndConfirmTransactionDeletionUpdateLedger") {
                val context: Context = ApplicationProvider.getApplicationContext()
                runBlocking {
                    val fixtures: FinanceTestFixtures = FinanceTestFixtures(AppDatabase.getInstance(context))
                    val unrelatedAccount: Account = fixtures.createAdditionalAccount("Savings")
                    fixtures.transactions.save(
                        TransactionDraft(
                            accountId = unrelatedAccount.id,
                            amountMinor = 100L,
                            direction = TransactionDirection.INCOME,
                            date = LocalDate.now().toEpochDay(),
                            note = "unrelated record",
                        ),
                    )
                }
                return
            }
            if (
                description.methodName == "editTransactionKeepsIdentityAndRecalculatesBothAccountBalances" ||
                description.methodName == "inspectDetailsThenEditWithFixedDirection" ||
                description.methodName == "operateReferenceEntryPickersAndDrafts"
            ) {
                val context: Context = ApplicationProvider.getApplicationContext()
                runBlocking {
                    val fixtures: FinanceTestFixtures = FinanceTestFixtures(AppDatabase.getInstance(context))
                    fixtures.createAdditionalAccount("Savings")
                    val category: FinanceCategory =
                        fixtures.organization
                            .saveCategory(CategoryDraft(name = "Food", direction = TransactionDirection.EXPENSE))
                            .categories
                            .single()
                    fixtures.organization.saveTag(TagDraft(name = "Lunch", categoryId = category.id))
                    if (description.methodName == "operateReferenceEntryPickersAndDrafts") {
                        fixtures.organization.saveTag(TagDraft(name = "Reimbursable"))
                    }
                }
                return
            }
            if (description.methodName == "requiresAnActiveAccountBeforeSavingTransaction") {
                val context: Context = ApplicationProvider.getApplicationContext()
                runBlocking {
                    val fixtures: FinanceTestFixtures = FinanceTestFixtures(AppDatabase.getInstance(context))
                    val onlyAccount: Account =
                        fixtures.accounts
                            .loadSetup()
                            .accounts
                            .single()
                    fixtures.accounts.archiveAccount(onlyAccount.id)
                }
                return
            }
            if (description.methodName == "transactionEntryRemainsUsableAtLargeFontScale") {
                val context: Context = ApplicationProvider.getApplicationContext()
                runBlocking {
                    FinanceTestFixtures(
                        AppDatabase.getInstance(context),
                    ).organization.saveTag(TagDraft(name = "Large text tag"))
                }
                return
            }
            if (description.methodName == "transferEntryRemainsUsableAtLargeFontScale") {
                val context: Context = ApplicationProvider.getApplicationContext()
                runBlocking { FinanceTestFixtures(AppDatabase.getInstance(context)).createAdditionalAccount("Savings") }
                return
            }
            if (description.methodName == "editTransactionPreservesAccountAndReusesLastAccountAcrossDirections") {
                val context: Context = ApplicationProvider.getApplicationContext()
                runBlocking {
                    FinanceTestFixtures(AppDatabase.getInstance(context)).createAdditionalAccount("Savings")
                }
                return
            }
            if (description.methodName == "changeTransactionDirectionScopesCategoriesAndRemovesAssociatedTags") {
                val context: Context = ApplicationProvider.getApplicationContext()
                runBlocking {
                    val fixtures: FinanceTestFixtures = FinanceTestFixtures(AppDatabase.getInstance(context))
                    val food: FinanceCategory =
                        fixtures.organization
                            .saveCategory(CategoryDraft(name = "Food", direction = TransactionDirection.EXPENSE))
                            .categories
                            .single()
                    fixtures.organization.saveCategory(CategoryDraft(name = "Salary", direction = TransactionDirection.INCOME))
                    fixtures.organization.saveTag(TagDraft(name = "Lunch", categoryId = food.id))
                    fixtures.organization.saveTag(TagDraft(name = "Reimbursable"))
                }
                return
            }
            if (description.methodName == "transferDoesNotContributeToBudgetActualSpending") {
                val context: Context = ApplicationProvider.getApplicationContext()
                runBlocking {
                    val fixtures: FinanceTestFixtures = FinanceTestFixtures(AppDatabase.getInstance(context))
                    val source: Account =
                        fixtures.accounts
                            .loadSetup()
                            .accounts
                            .single()
                    val destination: Account = fixtures.createAdditionalAccount("Savings")
                    RoomRecurringBudgetRepository(AppDatabase.getInstance(context)).save(
                        RecurringBudgetDraft(null, "Household", 1_000L, setOf(source.id)),
                        YearMonth.now(),
                    )
                    RoomTransferRepository(AppDatabase.getInstance(context)).save(
                        TransferDraft(
                            sourceAccountId = source.id,
                            destinationAccountId = destination.id,
                            amountMinor = 500L,
                            date = LocalDate.now().toEpochDay(),
                        ),
                    )
                }
                return
            }
            if (description.methodName == "recurringBudgetUsesSharedMonthAndResetsWithoutCarryover") {
                val context: Context = ApplicationProvider.getApplicationContext()
                runBlocking {
                    val fixtures: FinanceTestFixtures = FinanceTestFixtures(AppDatabase.getInstance(context))
                    val account: Account =
                        fixtures.accounts
                            .loadSetup()
                            .accounts
                            .single()
                    RoomRecurringBudgetRepository(AppDatabase.getInstance(context)).save(
                        RecurringBudgetDraft(null, "Household", 1_000L, setOf(account.id)),
                        YearMonth.now(),
                    )
                }
                return
            }
            if (description.methodName == "recordAndEditTransferThroughFullScreenEntry") {
                val context: Context = ApplicationProvider.getApplicationContext()
                runBlocking {
                    val fixtures: FinanceTestFixtures = FinanceTestFixtures(AppDatabase.getInstance(context))
                    val category: FinanceCategory =
                        fixtures.organization
                            .saveCategory(
                                CategoryDraft(name = "Food", direction = TransactionDirection.EXPENSE),
                            ).categories
                            .single()
                    fixtures.organization.saveTag(TagDraft(name = "Lunch", categoryId = category.id))
                }
                return
            }
            if (description.methodName != "navigateFilterTransactionsAndQuickAddFromEveryMainArea") return
            val context: Context = ApplicationProvider.getApplicationContext()
            runBlocking {
                val fixtures: FinanceTestFixtures = FinanceTestFixtures(AppDatabase.getInstance(context))
                val account: Account =
                    fixtures.accounts
                        .loadSetup()
                        .accounts
                        .single()
                val savingsAccount: Account = fixtures.createAdditionalAccount("Savings")
                val category: FinanceCategory =
                    fixtures.organization
                        .saveCategory(CategoryDraft(name = "Food", direction = TransactionDirection.EXPENSE))
                        .categories
                        .single()
                val tag: FinanceTag =
                    fixtures.organization
                        .saveTag(TagDraft(name = "Lunch", categoryId = category.id))
                        .tags
                        .single()
                val transportCategory: FinanceCategory =
                    fixtures.organization
                        .saveCategory(CategoryDraft(name = "Transport", direction = TransactionDirection.EXPENSE))
                        .categories
                        .single { it.name == "Transport" }
                val dinnerTag: FinanceTag =
                    fixtures.organization
                        .saveTag(TagDraft(name = "Dinner", categoryId = category.id))
                        .tags
                        .single { it.name == "Dinner" }
                fixtures.transactions.save(
                    TransactionDraft(
                        accountId = account.id,
                        amountMinor = 825,
                        direction = TransactionDirection.EXPENSE,
                        date = YearMonth.now().atEndOfMonth().toEpochDay(),
                        note = null,
                        categoryId = category.id,
                        tagIds = setOf(tag.id),
                    ),
                )
                fixtures.transactions.save(
                    TransactionDraft(
                        accountId = savingsAccount.id,
                        amountMinor = 600,
                        direction = TransactionDirection.EXPENSE,
                        date = LocalDate.now().toEpochDay(),
                        note = null,
                    ),
                )
                fixtures.transactions.save(
                    TransactionDraft(
                        accountId = account.id,
                        amountMinor = 500,
                        direction = TransactionDirection.EXPENSE,
                        date = LocalDate.now().toEpochDay(),
                        note = null,
                        categoryId = transportCategory.id,
                    ),
                )
                fixtures.transactions.save(
                    TransactionDraft(
                        accountId = account.id,
                        amountMinor = 300,
                        direction = TransactionDirection.EXPENSE,
                        date = YearMonth.now().atDay(1).toEpochDay(),
                        note = null,
                        categoryId = category.id,
                        tagIds = setOf(dinnerTag.id),
                    ),
                )
                fixtures.transactions.save(
                    TransactionDraft(
                        accountId = account.id,
                        amountMinor = 400,
                        direction = TransactionDirection.EXPENSE,
                        date = LocalDate.now().minusMonths(1).toEpochDay(),
                        note = null,
                    ),
                )
            }
        }
    }
}
