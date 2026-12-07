@file:Suppress("ktlint:standard:filename", "ktlint:standard:no-unit-return")

package com.toshlol.personalfinance

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.toshlol.personalfinance.data.Account
import com.toshlol.personalfinance.data.AppDatabase
import com.toshlol.personalfinance.data.AppPreferences
import com.toshlol.personalfinance.data.CategoryDraft
import com.toshlol.personalfinance.data.FinanceCategory
import com.toshlol.personalfinance.data.RoomTransferRepository
import com.toshlol.personalfinance.data.TagDraft
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.data.TransactionDraft
import com.toshlol.personalfinance.data.TransferDraft
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import java.io.File
import java.io.OutputStream
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class MonthlyLedgerTest {
    private val composeRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity> = createAndroidComposeRule()
    private val ui: FinanceUiDriver = FinanceUiDriver(composeRule)

    @get:Rule
    val rules: RuleChain =
        RuleChain
            .outerRule(ResetFinanceDataRule())
            .around(SeedMonthlyLedgerRule())
            .around(composeRule)
            .around(UiFailureArtifactsRule(composeRule))

    @Test
    fun switchCategorySummaryAndDrillDown(): Unit {
        seedCategorySummaryFixture()
        ui.showOverview()
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Expenses").performClick()
        composeRule.onNodeWithTag("ledger-tab-by-date").assertIsDisplayed()
        composeRule.onNodeWithTag("ledger-tab-by-category").performClick()
        val foodRow = composeRule.onNodeWithTag("ledger-category-food")
        val homeRow = composeRule.onNodeWithTag("ledger-category-home")
        val uncategorizedRow = composeRule.onNodeWithTag("ledger-category-uncategorized")
        foodRow.assertTextContains("7.00 €")
        homeRow.assertTextContains("9.00 €")
        uncategorizedRow.assertTextContains("5.00 €")
        composeRule.onAllNodesWithText("Transfer out").assertCountEquals(0)
        assert(homeRow.fetchSemanticsNode().boundsInRoot.top < foodRow.fetchSemanticsNode().boundsInRoot.top)
        assert(foodRow.fetchSemanticsNode().boundsInRoot.top < uncategorizedRow.fetchSemanticsNode().boundsInRoot.top)
        saveEvidenceScreenshot("category-summary-normal")
        foodRow.performClick()
        composeRule.onNodeWithTag("ledger-category-back").assertIsDisplayed()
        composeRule.onNodeWithTag("ledger-category-total").assertTextEquals("7.00 €")
        ui.showText("Tagged lunch")
        saveEvidenceScreenshot("category-drill-down-normal")
        composeRule.onNodeWithText("Tagged lunch").performClick()
        composeRule.onNodeWithTag("transaction-details").assertIsDisplayed()
        ui.showText("Tagged lunch", "transaction-details")
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithTag("ledger-category-back").assertIsDisplayed()
        ui.showText("Tagged lunch")
        composeRule.onNodeWithTag("ledger-category-back").performClick()
        composeRule.onNodeWithTag("ledger-filter-Tag").performClick()
        composeRule.onNodeWithTag("ledger-filter-option-Tag-Lunch").performClick()
        composeRule.onNodeWithTag("ledger-category-food").assertTextContains("4.00 €")
        composeRule.onAllNodesWithTag("ledger-category-home").assertCountEquals(0)
        composeRule.onAllNodesWithTag("ledger-category-uncategorized").assertCountEquals(0)
        composeRule.onNodeWithTag("ledger-tab-by-date").performClick()
        composeRule.onAllNodesWithText("Transfer out").assertCountEquals(0)
        composeRule.onNodeWithTag("ledger-tab-by-category").performClick()
        composeRule.onNodeWithTag("ledger-category-food").assertTextContains("4.00 €")
        composeRule.onNodeWithTag("ledger-filter-Tag").performClick()
        composeRule.onNodeWithTag("ledger-filter-option-Tag-all").performClick()
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Incomes").performClick()
        composeRule.onNodeWithTag("ledger-tab-by-date").assertIsDisplayed()
        composeRule.onNodeWithTag("ledger-tab-by-category").performClick()
        composeRule.onNodeWithTag("ledger-category-salary").assertTextContains("6.50 €")
        composeRule.onAllNodesWithText("Transfer in").assertCountEquals(0)
        composeRule.onNodeWithTag("ledger-category-salary").performClick()
        ui.showText("Salary source")
        composeRule.onNodeWithText("Salary source").performClick()
        composeRule.onNodeWithTag("transaction-details").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithTag("ledger-category-back").assertIsDisplayed()
        ui.showText("Salary source")
        val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val originalFontSetting: Float? = device.executeShellCommand("settings get system font_scale").trim().toFloatOrNull()
        val originalFontScale: Float = composeRule.activity.resources.configuration.fontScale
        try {
            device.executeShellCommand("settings put system font_scale 1.3")
            ui.awaitFontScale(1.3f) { composeRule.activity.resources.configuration.fontScale }
            composeRule.waitUntil(15_000L) {
                composeRule.onAllNodesWithTag("ledger-tab-by-date").fetchSemanticsNodes().size == 1
            }
            composeRule.onNodeWithTag("ledger-tab-by-date").performClick()
            composeRule.onNodeWithTag("ledger-tab-by-category").performClick()
            composeRule.onNodeWithTag("ledger-category-salary").assertTextContains("6.50 €")
            saveEvidenceScreenshot("category-summary-large-font")
            composeRule.onNodeWithTag("ledger-category-salary").performClick()
            composeRule.onNodeWithTag("ledger-category-back").assertIsDisplayed()
            saveEvidenceScreenshot("category-drill-down-large-font")
        } finally {
            val restoreFontSetting: String =
                if (originalFontSetting ==
                    null
                ) {
                    "settings delete system font_scale"
                } else {
                    "settings put system font_scale $originalFontSetting"
                }
            device.executeShellCommand(restoreFontSetting)
            ui.awaitFontScale(originalFontScale) { composeRule.activity.resources.configuration.fontScale }
        }
    }

    private fun seedCategorySummaryFixture(): Unit {
        val context: Context = ApplicationProvider.getApplicationContext()
        runBlocking {
            val database: AppDatabase = AppDatabase.getInstance(context)
            val fixtures: FinanceTestFixtures = FinanceTestFixtures(database)
            val accounts: List<Account> = fixtures.accounts.loadSetup().accounts
            val cash: Account = accounts.single { it.name == "Cash" }
            val savings: Account = accounts.single { it.name == "Savings" }
            val food: FinanceCategory =
                fixtures.organization
                    .load()
                    .categories
                    .single { it.name == "Food" }
            val home: FinanceCategory =
                fixtures.organization
                    .saveCategory(CategoryDraft(null, "Home", TransactionDirection.EXPENSE))
                    .categories
                    .single { it.name == "Home" }
            val salary: FinanceCategory =
                fixtures.organization
                    .saveCategory(CategoryDraft(null, "Salary", TransactionDirection.INCOME))
                    .categories
                    .single { it.name == "Salary" }
            val lunch =
                fixtures.organization
                    .saveTag(TagDraft(null, "Lunch", food.id))
                    .tags
                    .single()
            val today: Long = LocalDate.now().toEpochDay()
            fixtures.transactions.save(
                TransactionDraft(
                    accountId = cash.id,
                    amountMinor = 400L,
                    direction = TransactionDirection.EXPENSE,
                    date = today,
                    note = "Tagged lunch",
                    categoryId = food.id,
                    tagIds = setOf(lunch.id),
                ),
            )
            fixtures.transactions.save(
                TransactionDraft(
                    accountId = cash.id,
                    amountMinor = 300L,
                    direction = TransactionDirection.EXPENSE,
                    date = today,
                    note = "Other food",
                    categoryId = food.id,
                ),
            )
            fixtures.transactions.save(
                TransactionDraft(
                    accountId = cash.id,
                    amountMinor = 900L,
                    direction = TransactionDirection.EXPENSE,
                    date = today,
                    note = "Home supplies",
                    categoryId = home.id,
                ),
            )
            fixtures.transactions.save(
                TransactionDraft(
                    accountId = cash.id,
                    amountMinor = 650L,
                    direction = TransactionDirection.INCOME,
                    date = today,
                    note = "Salary source",
                    categoryId = salary.id,
                ),
            )
            fixtures.transactions.save(
                TransactionDraft(
                    accountId = cash.id,
                    amountMinor = 500L,
                    direction = TransactionDirection.EXPENSE,
                    date = today,
                    note = "No category",
                ),
            )
            RoomTransferRepository(database, { "category-summary-transfer" }, { 1L }).save(
                TransferDraft(
                    sourceAccountId = cash.id,
                    destinationAccountId = savings.id,
                    amountMinor = 600L,
                    date = today,
                ),
            )
            AppPreferences(context).saveOverviewAccountIds(setOf(cash.id, savings.id))
        }
    }

    @Test
    fun showDirectionTotalsAndPairedTransferInDayGroupedLedgers(): Unit {
        ui.showOverview()
        saveEvidenceScreenshot("overview-bottom-actions")
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.waitUntil(15_000L) {
            composeRule.onAllNodesWithTag("drawer-Accounts").fetchSemanticsNodes().size == 1
        }
        saveEvidenceScreenshot("navigation-drawer")
        composeRule.onNodeWithTag("drawer-Overview").performClick()
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Expenses").performClick()
        composeRule.waitUntil(15_000L) {
            composeRule.onAllNodesWithText("5.00 € this month").fetchSemanticsNodes().size == 1
        }
        assertSingleLedgerTitle("Expenses")
        composeRule.onNodeWithTag("ledger-account-summary").assertIsDisplayed()
        composeRule.onNodeWithTag("ledger-month-total").assertIsDisplayed()
        val totalBounds: Rect = composeRule.onNodeWithTag("ledger-month-total").fetchSemanticsNode().boundsInRoot
        val accountsBounds: Rect = composeRule.onNodeWithTag("ledger-account-summary").fetchSemanticsNode().boundsInRoot
        assert(totalBounds.left > accountsBounds.left)
        composeRule.onNodeWithTag("ledger-previous-month").performClick()
        composeRule.onNodeWithTag("ledger-month-total").assertTextContains("0.00", substring = true)
        composeRule.onNodeWithTag("ledger-next-month").performClick()
        composeRule.onNodeWithTag("ledger-month-total").assertTextContains("5.00", substring = true)
        saveEvidenceScreenshot("expenses")
        ui.showText("5.00 € this month")
        composeRule.onNodeWithTag("ledger-day-subtotal-${LocalDate.now().toEpochDay()}").assertTextEquals("5.00 €")
        ui.showText("-3.00 € · Transfer out")
        ui.showText("Food")
        ui.showText("Lunch")
        ui.showText("Cash", "ledger-day-${LocalDate.now().toEpochDay()}")
        composeRule.onNodeWithTag("ledger-filter-Category").performClick()
        composeRule.onNodeWithTag("ledger-filter-option-Category-Food").performClick()
        composeRule.onAllNodesWithText("-3.00 € · Transfer out").assertCountEquals(0)
        composeRule.onNodeWithTag("ledger-filter-Category").performClick()
        composeRule.onNodeWithTag("ledger-filter-option-Category-all").performClick()
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Incomes").performClick()
        composeRule.waitUntil(15_000L) {
            composeRule.onAllNodesWithText("7.00 € this month").fetchSemanticsNodes().size == 1
        }
        assertSingleLedgerTitle("Incomes")
        composeRule.onNodeWithTag("ledger-account-summary").assertIsDisplayed()
        composeRule.onNodeWithTag("ledger-month-total").assertIsDisplayed()
        composeRule.onAllNodesWithText("Income").assertCountEquals(0)
        saveEvidenceScreenshot("income")
        ui.showText("7.00 € this month")
        composeRule.onNodeWithTag("ledger-day-subtotal-${LocalDate.now().toEpochDay()}").assertTextEquals("7.00 €")
        ui.showText("+3.00 € · Transfer in")
        ui.showText("Salary")
        ui.showText("Savings", "ledger-day-${LocalDate.now().toEpochDay()}")
        ui.showText("Cash, Savings")
        composeRule.onNodeWithTag("open-account-drawer").performClick()
        composeRule.waitUntil(15_000L) {
            composeRule.onAllNodesWithTag("account-drawer-close").fetchSemanticsNodes().size == 1
        }
        saveEvidenceScreenshot("account-selection")
        composeRule.onNodeWithContentDescription("Savings Account selection").performClick()
        composeRule.onNodeWithTag("account-drawer-close").performClick()
        ui.showText("No Income activity for this month and Account selection.")
        saveEvidenceScreenshot("empty-income")
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Expenses").performClick()
        ui.showText("5.00 € this month")
        ui.showText("-3.00 € · Transfer out")
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Budgets").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer-Expenses").performClick()
        ui.showText("5.00 € this month")
        composeRule.onAllNodesWithText("-3.00 € · Transfer out").assertCountEquals(1)
    }

    private fun assertSingleLedgerTitle(title: String): Unit {
        composeRule
            .onNodeWithTag("current-area")
            .assertTextEquals(title)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeRule.onAllNodes(hasText(title) and !hasTestTag("drawer-$title")).assertCountEquals(1)
    }

    private fun saveEvidenceScreenshot(name: String): Unit {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        val context: Context = ApplicationProvider.getApplicationContext()
        val outputRoot: File =
            InstrumentationRegistry
                .getArguments()
                .getString("additionalTestOutputDir")
                ?.takeIf(String::isNotBlank)
                ?.let(::File)
                ?: context.cacheDir
        val outputDirectory: File = File(outputRoot, "ui-reference-refresh-06")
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

    private class SeedMonthlyLedgerRule : ExternalResource() {
        override fun before(): Unit {
            val context: Context = ApplicationProvider.getApplicationContext()
            runBlocking {
                val database: AppDatabase = AppDatabase.getInstance(context)
                val fixtures: FinanceTestFixtures = FinanceTestFixtures(database)
                val cash: Account = fixtures.createFirstAccount()
                val savings: Account = fixtures.createAdditionalAccount("Savings")
                val category: FinanceCategory =
                    fixtures.organization
                        .saveCategory(CategoryDraft(null, "Food", TransactionDirection.EXPENSE))
                        .categories
                        .single()
                fixtures.transactions.save(
                    TransactionDraft(
                        accountId = cash.id,
                        amountMinor = 500L,
                        direction = TransactionDirection.EXPENSE,
                        date = LocalDate.now().toEpochDay(),
                        note = "Lunch",
                        categoryId = category.id,
                    ),
                )
                fixtures.transactions.save(
                    TransactionDraft(
                        accountId = savings.id,
                        amountMinor = 700L,
                        direction = TransactionDirection.INCOME,
                        date = LocalDate.now().toEpochDay(),
                        note = "Salary",
                    ),
                )
                val transferRepository: RoomTransferRepository = RoomTransferRepository(database, { "transfer-ledger" }, { 1L })
                transferRepository.save(
                    TransferDraft(
                        sourceAccountId = cash.id,
                        destinationAccountId = savings.id,
                        amountMinor = 300L,
                        date = LocalDate.now().toEpochDay(),
                    ),
                )
                AppPreferences(context).saveOverviewAccountIds(setOf(cash.id, savings.id))
            }
        }
    }
}
