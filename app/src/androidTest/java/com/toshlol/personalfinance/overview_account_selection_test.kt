@file:Suppress("ktlint:standard:filename", "ktlint:standard:no-unit-return")

package com.toshlol.personalfinance

import android.app.Instrumentation
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.toshlol.personalfinance.data.Account
import com.toshlol.personalfinance.data.AppDatabase
import com.toshlol.personalfinance.data.AppPreferences
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.data.TransactionDraft
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@RunWith(AndroidJUnit4::class)
class OverviewAccountSelectionTest {
    private val composeRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity> = createAndroidComposeRule()
    private val ui: FinanceUiDriver = FinanceUiDriver(composeRule)

    @get:Rule
    val rules: RuleChain =
        RuleChain
            .outerRule(ResetFinanceDataRule())
            .around(SeedOverviewDataRule())
            .around(composeRule)
            .around(UiFailureArtifactsRule(composeRule))

    @Test
    fun selectAccountAndRetainMonthAcrossOverviewAndBudgetNavigation(): Unit {
        selectCashFromInitiallyEmptyDrawer()
        verifySelectedMonthAcrossBudgetNavigation()
    }

    private fun selectCashFromInitiallyEmptyDrawer(): Unit {
        ui.showText("EUR 0.00")
        ui.showText("No activity for this month and Account selection.")
        saveScreenshot("overview.png")
        val displayWidth: Float = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).displayWidth.toFloat()
        composeRule.onNodeWithTag("overview-root").performTouchInput {
            swipe(start = center.copy(x = displayWidth - 2f), end = center.copy(x = displayWidth * 0.45f), durationMillis = 450)
        }
        composeRule.onNodeWithContentDescription("Cash Account selection").assertIsOff().assertIsDisplayed()
        ui.showText("Closing balance · EUR 1002.00")
        saveScreenshot("overview-account-drawer.png")
        composeRule.onNodeWithContentDescription("Cash Account selection").performClick().assertIsOn()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.onAllNodesWithText("EUR 1002.00", substring = true).assertCountEquals(2)
        ui.showText("Income · EUR 2.00")
        saveScreenshot("overview-selected-account.png")
    }

    private fun verifySelectedMonthAcrossBudgetNavigation(): Unit {
        composeRule.waitUntil(15_000L) {
            composeRule.onAllNodesWithTag("previous-month").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("previous-month").performClick()
        val selectedMonth: YearMonth = YearMonth.now().minusMonths(1)
        ui.showText(
            selectedMonth.format(
                java.time.format.DateTimeFormatter
                    .ofPattern("MMMM yyyy"),
            ),
        )
        composeRule.onAllNodesWithText("EUR 0.00").assertCountEquals(2)
        ui.showText("No activity for this month and Account selection.")
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Budgets").performClick()
        ui.showText("Monthly expense limits")
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Overview").performClick()
        ui.showText(
            selectedMonth.format(
                java.time.format.DateTimeFormatter
                    .ofPattern("MMMM yyyy"),
            ),
        )
        composeRule.onAllNodesWithText("EUR 0.00").assertCountEquals(2)
    }

    @Test
    fun persistSelectedAndExplicitlyEmptyAccountIdsInDataStore(): Unit {
        val context: Context = ApplicationProvider.getApplicationContext()
        val initialPreferences: AppPreferences = AppPreferences(context)
        val accountId: String = accountId(context, "Cash")
        runBlocking {
            initialPreferences.saveOverviewAccountIds(setOf(accountId))
            assertEquals(setOf(accountId), AppPreferences(context).loadOverviewAccountIds())
            initialPreferences.saveOverviewAccountIds(emptySet())
            assertEquals(emptySet<String>(), AppPreferences(context).loadOverviewAccountIds())
        }
    }

    @Test
    fun persistEmptyPartialAndBulkAccountSelection(): Unit {
        ui.showOverview()
        composeRule.onNodeWithTag("open-account-drawer").performClick()
        composeRule.onNodeWithContentDescription("All accounts selection").assertIsOff()
        composeRule.onNodeWithContentDescription("Cash Account selection").performClick().assertIsOn()
        composeRule.onNodeWithContentDescription("All accounts selection").assertIsOff()
        composeRule.onNodeWithContentDescription("Savings Account selection").performClick().assertIsOn()
        composeRule.onNodeWithContentDescription("All accounts selection").assertIsOn()
        composeRule.onNodeWithContentDescription("All accounts selection").performClick().assertIsOff()
        composeRule.onNodeWithContentDescription("Cash Account selection").assertIsOff()
        composeRule.onNodeWithContentDescription("Savings Account selection").assertIsOff()
        composeRule.onNodeWithTag("account-drawer-close").performClick()
        ui.showText("EUR 0.00")
        val context: Context = ApplicationProvider.getApplicationContext()
        runBlocking {
            assertEquals(emptySet<String>(), AppPreferences(context).loadOverviewAccountIds())
        }
    }

    @Test
    fun shareMonthAndActiveAccountScopeAcrossDestinations(): Unit {
        ui.showOverview()
        composeRule.onNodeWithTag("open-account-drawer").performClick()
        composeRule.onNodeWithContentDescription("Cash Account selection").performClick().assertIsOn()
        composeRule.onNodeWithTag("account-drawer-next-month").performClick()
        val nextMonth: YearMonth = YearMonth.now().plusMonths(1)
        val formattedNextMonth: String =
            nextMonth.format(
                DateTimeFormatter.ofPattern("MMMM yyyy"),
            )
        composeRule.onAllNodesWithText(formattedNextMonth).assertCountEquals(2)
        composeRule.onNodeWithTag("account-drawer-close").performClick()
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Expenses").performClick()
        composeRule.onNodeWithTag("open-account-drawer").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Open account selection").assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription("Cash Account selection").assertIsOn()
        composeRule.onNodeWithTag("account-drawer-close").performClick()
        composeRule.onNodeWithText("Cash").assertIsDisplayed()
        composeRule.onNodeWithText("EUR 0.00 this month").assertIsDisplayed()
        composeRule.onNodeWithText("No Expenses activity for this month and Account selection.").assertIsDisplayed()
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Incomes").performClick()
        composeRule.onNodeWithTag("open-account-drawer").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Open account selection").performClick()
        composeRule.onAllNodesWithText(formattedNextMonth).assertCountEquals(2)
        composeRule.onNodeWithTag("account-drawer-close").performClick()
        composeRule.onNodeWithText("Cash").assertIsDisplayed()
        composeRule.onNodeWithText("EUR 0.00 this month").assertIsDisplayed()
        composeRule.onNodeWithText("No Income activity for this month and Account selection.").assertIsDisplayed()
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Budgets").performClick()
        composeRule.onNodeWithContentDescription("Open account selection").performClick()
        composeRule.onNodeWithContentDescription("Cash Account selection").assertIsOn()
        composeRule.onNodeWithTag("account-drawer-close").performClick()
    }

    @Test
    fun archiveSelectedAccountAndKeepHistoricalData(): Unit {
        ui.showOverview()
        val context: Context = ApplicationProvider.getApplicationContext()
        val cashAccountId: String = accountId(context, "Cash")
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Budgets").performClick()
        composeRule.onNodeWithTag("budget-add").performClick()
        composeRule.onNodeWithTag("budget-name").performScrollTo().performTextReplacement("Travel")
        composeRule.onNodeWithTag("budget-limit").performScrollTo().performTextReplacement("150.00")
        ui.dismissKeyboard()
        composeRule.onNodeWithTag("budget-account-$cashAccountId").performScrollTo().performClick()
        ui.clickText("Save Budget")
        ui.showText("Travel")
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Overview").performClick()
        composeRule.onNodeWithTag("open-account-drawer").performClick()
        composeRule.onNodeWithContentDescription("Cash Account selection").performClick().assertIsOn()
        composeRule.onNodeWithTag("account-drawer-close").performClick()
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Accounts").performClick()
        composeRule.onNodeWithTag("accounts-view-Active").assertIsDisplayed()
        saveScreenshot("accounts-active-normal.png")
        ui.clickText("Add Account")
        saveScreenshot("account-editor-normal.png")
        ui.clickText("Back to Accounts")
        ui.clickText("Archive Cash")
        composeRule.waitUntil(10_000L) {
            composeRule.onAllNodesWithTag("accounts-view-Archived").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitUntil(10_000L) {
            runBlocking { AppPreferences(context).loadOverviewAccountIds().isEmpty() }
        }
        composeRule.onNodeWithTag("accounts-view-Archived").performClick()
        saveScreenshot("accounts-archived-normal.png")
        composeRule.onNodeWithText("Cash").assertIsDisplayed()
        composeRule.onNodeWithText("View Cash history").performClick()
        saveScreenshot("account-history-normal.png")
        composeRule.onNodeWithText("Read-only history").assertIsDisplayed()
        composeRule.onNodeWithText("Income · +EUR 2.00").assertIsDisplayed()
        composeRule.onNodeWithText("Back").performClick()
        composeRule.onNodeWithText("Back to overview").performClick()
        composeRule.onNodeWithTag("open-account-drawer").performClick()
        composeRule.onAllNodesWithContentDescription("Cash Account selection").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Savings Account selection").assertIsOff()
        composeRule.onNodeWithTag("account-drawer-close").performClick()
        ui.showText("EUR 0.00")
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Budgets").performClick()
        composeRule.onNodeWithText("Travel").assertIsDisplayed()
        composeRule.onNodeWithText("Accounts: Cash (Archived)").assertIsDisplayed()
        composeRule.onNodeWithText("Spent  EUR 0.00").assertIsDisplayed()
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Overview").performClick()
        captureLargeFontAccountEvidence()
    }

    @Test
    fun preserveBudgetModelAndSeparateEditor(): Unit {
        ui.showOverview()
        val context: Context = ApplicationProvider.getApplicationContext()
        val cashAccountId: String = accountId(context, "Cash")
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Budgets").performClick()
        composeRule.onAllNodesWithTag("budget-editor").assertCountEquals(0)
        composeRule.onNodeWithTag("budget-previous-month").assertIsDisplayed()
        composeRule
            .onNodeWithTag("budget-next-month")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
        val rootWidth: Float =
            composeRule
                .onRoot()
                .fetchSemanticsNode()
                .boundsInRoot.width
        val nextMonthRight: Float =
            composeRule
                .onNodeWithTag("budget-next-month")
                .fetchSemanticsNode()
                .boundsInRoot.right
        assertTrue("The Next month control should fit within the screen", nextMonthRight <= rootWidth)
        composeRule.onNodeWithTag("budget-add").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("budget-editor").assertIsDisplayed()
        saveScreenshot("budget-creation-normal.png")
        composeRule.onNodeWithTag("budget-name").performTextReplacement("Household")
        composeRule.onNodeWithTag("budget-limit").performTextReplacement("1.00")
        composeRule.onNodeWithTag("budget-account-$cashAccountId").performScrollTo().performClick()
        ui.dismissKeyboard()
        composeRule.onNodeWithTag("budget-save").performScrollTo().performClick()
        composeRule.waitUntil(10_000L) {
            composeRule.onAllNodesWithText("Household").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("budget-editor").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithText("Accounts: Cash").assertIsDisplayed()
        composeRule.onNodeWithText("Spent  EUR 0.00").assertIsDisplayed()
        composeRule.onNodeWithText("Limit  EUR 1.00").assertIsDisplayed()
        composeRule.onNodeWithText("Remaining  EUR 1.00").assertIsDisplayed()
        val savedBudget: com.toshlol.personalfinance.data.RecurringBudgetProgress =
            runBlocking {
                com.toshlol.personalfinance.data
                    .RoomRecurringBudgetRepository(AppDatabase.getInstance(context))
                    .load(YearMonth.now())
                    .single()
            }
        assertEquals(setOf(cashAccountId), savedBudget.accountIds)
        composeRule
            .onNodeWithTag("budget-progress-${savedBudget.id}")
            .assertRangeInfoEquals(ProgressBarRangeInfo(0f, 0f..1f))
        composeRule.onNodeWithTag("budget-card-${savedBudget.id}").performClick()
        composeRule.onNodeWithTag("budget-editor").assertIsDisplayed()
        composeRule.onNodeWithTag("budget-name").assertTextContains("Household")
        composeRule.onNodeWithTag("budget-limit").assertTextContains("1.00")
        composeRule.onNodeWithTag("budget-account-$cashAccountId").assertIsSelected()
        saveScreenshot("budget-editing-normal.png")
        composeRule.onNodeWithTag("budget-name").performTextReplacement("Household updated")
        composeRule.onNodeWithTag("budget-limit").performTextReplacement("2.00")
        ui.dismissKeyboard()
        composeRule.onNodeWithTag("budget-save").performScrollTo().performClick()
        composeRule.waitUntil(10_000L) {
            composeRule.onAllNodesWithText("Household updated").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("budget-editor").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithText("Accounts: Cash").assertIsDisplayed()
        composeRule.onNodeWithText("Limit  EUR 2.00").assertIsDisplayed()
        val updatedBudget: com.toshlol.personalfinance.data.RecurringBudgetProgress =
            runBlocking {
                com.toshlol.personalfinance.data
                    .RoomRecurringBudgetRepository(AppDatabase.getInstance(context))
                    .load(YearMonth.now())
                    .single()
            }
        assertEquals(savedBudget.id, updatedBudget.id)
        assertEquals(setOf(cashAccountId), updatedBudget.accountIds)
        assertEquals(200L, updatedBudget.totals.limitMinor)
        saveScreenshot("budget-list-normal.png")
    }

    @Test
    fun operateBudgetDrawerWithoutChangingBudgetScope(): Unit {
        ui.showOverview()
        val context: Context = ApplicationProvider.getApplicationContext()
        val cashAccountId: String = accountId(context, "Cash")
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Budgets").performClick()
        composeRule.onNodeWithTag("budget-add").performClick()
        composeRule.onNodeWithTag("budget-name").performTextReplacement("Travel")
        composeRule.onNodeWithTag("budget-limit").performTextReplacement("100.00")
        composeRule.onNodeWithTag("budget-account-$cashAccountId").performScrollTo().performClick()
        ui.dismissKeyboard()
        composeRule.onNodeWithTag("budget-save").performScrollTo().performClick()
        composeRule.waitUntil(10_000L) {
            composeRule.onAllNodesWithText("Travel").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("budget-editor").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithText("Accounts: Cash").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Open account selection").performClick()
        saveScreenshot("budget-account-drawer.png")
        composeRule.onNodeWithContentDescription("Cash Account selection").performClick().assertIsOn()
        composeRule.onNodeWithTag("account-drawer-close").performClick()
        composeRule.onNodeWithText("Accounts: Cash").assertIsDisplayed()
        composeRule.onNodeWithText("Travel").assertIsDisplayed()
        composeRule.onNodeWithText("Spent  EUR 0.00").assertIsDisplayed()
        composeRule.onNodeWithText("Remaining  EUR 100.00").assertIsDisplayed()
        val savedBudget: com.toshlol.personalfinance.data.RecurringBudgetProgress =
            runBlocking {
                com.toshlol.personalfinance.data
                    .RoomRecurringBudgetRepository(AppDatabase.getInstance(context))
                    .load(YearMonth.now())
                    .single()
            }
        composeRule
            .onNodeWithTag("budget-progress-${savedBudget.id}")
            .assertRangeInfoEquals(ProgressBarRangeInfo(0f, 0f..1f))
        composeRule.onAllNodesWithTag("open-account-drawer").assertCountEquals(0)
        composeRule.onNodeWithTag("budget-add").assertIsDisplayed()
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Overview").performClick()
        composeRule.onNodeWithTag("open-account-drawer").performClick()
        saveScreenshot("account-drawer-normal.png")
    }

    private fun saveScreenshot(fileName: String): Unit {
        val instrumentation: Instrumentation = InstrumentationRegistry.getInstrumentation()
        val testOutputDirectory: String? = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
        val context: Context = ApplicationProvider.getApplicationContext()
        val outputDirectory: File = File(testOutputDirectory ?: context.getExternalFilesDir(null).toString(), "overview-evidence")
        check(outputDirectory.mkdirs() || outputDirectory.isDirectory)
        val screenshot: Bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            File(outputDirectory, fileName).outputStream().use { output: java.io.OutputStream ->
                check(screenshot.compress(Bitmap.CompressFormat.PNG, 100, output))
            }
        } finally {
            screenshot.recycle()
        }
    }

    private fun captureLargeFontAccountEvidence(): Unit {
        val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val originalFontScale: String = device.executeShellCommand("settings get system font_scale").trim().ifBlank { "1.0" }
        try {
            device.executeShellCommand("settings put system font_scale 1.3")
            composeRule.activityRule.scenario.recreate()
            composeRule.waitUntil(15_000L) {
                composeRule.onAllNodesWithTag("open-navigation-drawer").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("open-navigation-drawer").performClick()
            composeRule.onNodeWithTag("drawer-Overview").performClick()
            composeRule.waitUntil(15_000L) {
                composeRule.onAllNodesWithTag("open-account-drawer").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("open-account-drawer").performClick()
            composeRule.waitUntil(10_000L) {
                composeRule.onAllNodesWithTag("account-drawer-close").fetchSemanticsNodes().isNotEmpty()
            }
            saveScreenshot("account-drawer-large-font.png")
            composeRule.onNodeWithTag("account-drawer-close").performClick()
            composeRule.onNodeWithTag("open-navigation-drawer").performClick()
            composeRule.onNodeWithTag("drawer-Accounts").performClick()
            saveScreenshot("accounts-active-large-font.png")
            ui.clickText("Add Account")
            saveScreenshot("account-editor-large-font.png")
            ui.clickText("Back to Accounts")
            composeRule.onNodeWithTag("accounts-view-Archived").performClick()
            saveScreenshot("accounts-archived-large-font.png")
            ui.clickText("View Cash history")
            saveScreenshot("account-history-large-font.png")
        } finally {
            device.executeShellCommand("settings put system font_scale $originalFontScale")
            composeRule.activityRule.scenario.recreate()
        }
    }

    private fun accountId(
        context: Context,
        name: String,
    ): String =
        runBlocking {
            FinanceTestFixtures(AppDatabase.getInstance(context))
                .accounts
                .loadSetup()
                .accounts
                .single { it.name == name }
                .id
        }

    private class SeedOverviewDataRule : ExternalResource() {
        override fun before(): Unit {
            val context: Context = ApplicationProvider.getApplicationContext()
            runBlocking {
                val fixtures: FinanceTestFixtures = FinanceTestFixtures(AppDatabase.getInstance(context))
                val account: Account = fixtures.createFirstAccount()
                fixtures.createAdditionalAccount("Savings")
                val currentMonth: YearMonth = YearMonth.now()
                fixtures.accounts.saveAccount(account.id, account.name, 100_000L, currentMonth.atDay(1).toEpochDay())
                fixtures.transactions.save(
                    TransactionDraft(
                        accountId = account.id,
                        amountMinor = 200L,
                        direction = TransactionDirection.INCOME,
                        date = LocalDate.now().toEpochDay(),
                        note = null,
                    ),
                )
                AppPreferences(context).saveOverviewAccountIds(emptySet())
            }
        }
    }
}
