@file:Suppress("ktlint:standard:filename", "ktlint:standard:no-unit-return")

package com.toshlol.personalfinance

import android.content.Context
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.toshlol.personalfinance.data.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.regex.Pattern

@RunWith(AndroidJUnit4::class)
class IntegratedAndroid10Test {
    private companion object {
        const val DOCUMENT_PICKER_WAIT_TIMEOUT_MILLIS: Long = 30_000L
        const val FONT_SCALE_CONFIGURATION_TIMEOUT_MILLIS: Long = 15_000L
    }

    private val composeRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity> = createAndroidComposeRule()
    private val ui: FinanceUiDriver = FinanceUiDriver(composeRule)

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ResetFinanceDataRule()).around(composeRule).around(UiFailureArtifactsRule(composeRule))

    @Test
    fun operateRedesignedAppOnAndroid10(): Unit {
        createAccountsThroughSetupAndManagement()
        createCategoryAndTag()
        recordAndEditIncome()
        recordAndEditExpense()
        recordAndEditTransfer()
        reviewTransferListsAndHistories()
        createFilteredBudget()
        editLimitAndCreateOverlappingBudget()
        verifyMonthAndAccountSelection()
        verifyRestartAndLargeFont()
        verifySystemBackNavigation()
    }

    private fun createAccountsThroughSetupAndManagement(): Unit {
        ui.showText("Set up your first account")
        composeRule.onNodeWithContentDescription("Currency").performClick()
        composeRule.onNodeWithText("EUR").performClick()
        ui.enterText("Account name", "Cash")
        composeRule.onNodeWithText("Create account").performScrollTo().performClick()
        ui.showOverview()
        ui.showText("No activity for this month and Account selection.")
        capture("overview-empty-selection.png")
        ui.selectOverviewAccount("Cash")
        navigateTo("Accounts")
        ui.clickText("Add Account")
        ui.enterText("Account name", "Reserve")
        ui.clickText("Create Account")
        ui.showText("Reserve")
        navigateTo("Overview")
        ui.selectOverviewAccount("Reserve")
    }

    private fun createCategoryAndTag(): Unit {
        navigateTo("Categories & Tags")
        ui.enterText("Category name", "Food", "category-tag-list")
        ui.clickText("Add category", "category-tag-list")
        ui.showText("Food", "category-tag-list")
        composeRule.onNodeWithTag("classification-tab-Tags").performClick()
        ui.enterText("Tag name", "Weekend", "category-tag-list")
        ui.clickText("Add tag", "category-tag-list")
        capture("categories-tags-integrated.png")
        ui.closeClassificationManagement()
        ui.showOverview()
    }

    private fun recordAndEditIncome(): Unit {
        ui.clickText("Add income")
        ui.enterText("Amount", "30.00", "transaction-form")
        ui.enterText("Note (optional)", "Wages", "transaction-form")
        ui.clickText("Save")
        ui.showText("Income · 30.00 €")
        ui.clickText("Income · 30.00 €")
        ui.clickText("Edit")
        ui.enterText("Note (optional)", "Wages edited", "transaction-form")
        ui.clickText("Save")
        composeRule.onNodeWithContentDescription("Back").performClick()
        navigateTo("Incomes")
        ui.showText("Wages edited", substring = true)
        ui.showText("30.00 € this month")
    }

    private fun recordAndEditExpense(): Unit {
        navigateTo("Expenses")
        ui.clickText("Add expense")
        ui.enterText("Amount", "12.00", "transaction-form")
        ui.enterText("Note (optional)", "Market", "transaction-form")
        ui.clickText("Food", "transaction-form")
        ui.clickText("Weekend", "transaction-form")
        ui.clickText("Save")
        navigateTo("Overview")
        ui.showText("Expense · 12.00 €")
        ui.clickText("Expense · 12.00 €")
        ui.clickText("Edit")
        ui.showText("Cash", "transaction-form")
        ui.enterText("Note (optional)", "Market edited", "transaction-form")
        ui.clickText("Save")
        composeRule.onNodeWithContentDescription("Back").performClick()
        navigateTo("Expenses")
        ui.showText("Market edited", substring = true)
        ui.showText("12.00 € this month")
        capture("expenses-integrated.png")
    }

    private fun recordAndEditTransfer(): Unit {
        ui.clickText("Transfer money")
        ui.enterText("Amount", "5.00", "transfer-form")
        ui.clickText("Save")
        ui.showText("Choose two different Accounts.", "transfer-form")
        capture("transfer-validation.png")
        selectTransferAccounts()
        ui.clickText("Save")
        navigateTo("Overview")
        ui.showText("Transfer · 5.00 €")
        ui.clickText("Transfer · 5.00 €")
        ui.enterText("Amount", "6.00", "transfer-form")
        ui.clickText("Save")
    }

    private fun reviewTransferListsAndHistories(): Unit {
        navigateTo("Expenses")
        ui.showText("-6.00 € · Transfer out")
        ui.showText("12.00 € this month")
        capture("transfer-expenses-paired.png")
        navigateTo("Incomes")
        ui.showText("+6.00 € · Transfer in")
        ui.showText("30.00 € this month")
        capture("transfer-income-paired.png")
        navigateTo("Overview")
        composeRule.onNodeWithTag("overview-account-Cash").performScrollTo().performClick()
        ui.showText("Balance  12.00 €")
        ui.showText("-6.00 € · Transfer out")
        capture("transfer-cash-history.png")
        ui.clickText("Back")
        composeRule.onNodeWithTag("overview-account-Reserve").performScrollTo().performClick()
        ui.showText("Balance  6.00 €")
        ui.showText("+6.00 € · Transfer in")
        capture("transfer-reserve-history.png")
        ui.clickText("Back")
    }

    private fun selectTransferAccounts(): Unit {
        composeRule.onNodeWithTag("transfer-from-account").performClick()
        composeRule
            .onNodeWithContentDescription("From Account Cash")
            .performScrollTo()
            .performClick()
        ui.showText("Cash", "transfer-form")
        composeRule.onNodeWithTag("transfer-to-account").performClick()
        composeRule
            .onNodeWithContentDescription("To Account Reserve")
            .performScrollTo()
            .performClick()
        ui.showText("Reserve", "transfer-form")
    }

    private fun createFilteredBudget(): Unit {
        navigateTo("Budgets")
        composeRule.onNodeWithTag("budget-add").performClick()
        ui.enterText("Budget name", "Food limit")
        ui.enterText("Monthly limit (EUR)", "10.00")
        composeRule
            .onNodeWithTag("budget-account-${accountId("Cash")}")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsNotSelected()
            .performClick()
            .assertIsSelected()
        ui.clickText("Food", "budget-editor-screen")
        ui.clickText("Save Budget")
        ui.showText("Overspent  2.00 \u20AC")
        capture("budget-over-limit-integrated.png")
    }

    private fun editLimitAndCreateOverlappingBudget(): Unit {
        ui.clickText("Food limit")
        ui.enterText("Monthly limit (EUR)", "20.00")
        ui.clickText("Save changes")
        ui.showText("Remaining  8.00 €")
        composeRule.onNodeWithTag("budget-add").performClick()
        ui.enterText("Budget name", "Weekend spending")
        ui.enterText("Monthly limit (EUR)", "15.00")
        ui.clickText("Cash", "budget-editor-screen")
        ui.clickText("Weekend", "budget-editor-screen")
        ui.clickText("Save Budget")
        composeRule.onNodeWithText("Weekend spending").performScrollTo().assertIsDisplayed()
        assertBothBudgetCardsShowSpending("12.00")
    }

    private fun verifyMonthAndAccountSelection(): Unit {
        navigateTo("Overview")
        ui.showText("Food limit")
        assertBothBudgetCardsShowSpending("12.00")
        composeRule.onNodeWithTag("previous-month").performClick()
        val previousMonth: String = YearMonth.now().minusMonths(1).format(DateTimeFormatter.ofPattern("MMMM yyyy"))
        composeRule.onNodeWithTag("overview-selected-month").assertTextEquals(previousMonth)
        assertBothBudgetCardsShowSpending("0.00")
        composeRule.onNodeWithTag("next-month").performClick()
        assertBothBudgetCardsShowSpending("12.00")
        navigateTo("Expenses")
        composeRule.onNodeWithTag("open-account-drawer").assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription("Cash Account selection").performClick().assertIsOff()
        composeRule.onNodeWithContentDescription("Reserve Account selection").performClick().assertIsOff()
        capture("drawer-empty-selection-integrated.png")
        composeRule.onNodeWithTag("account-drawer-close").performClick()
        navigateTo("Overview")
        ui.showText("No activity for this month and Account selection.")
        composeRule.onNodeWithTag("overview-closing-balance").assertTextEquals("0.00 \u20AC")
        composeRule.onAllNodesWithText("0.00 \u20AC").assertCountEquals(4)
        assertBothBudgetCardsShowSpending("12.00")
        capture("overview-empty-selection-with-budget.png")
        navigateTo("Expenses")
        ui.showText("0.00 \u20AC this month")
        ui.showText("No Expenses activity for this month and Account selection.")
        navigateTo("Incomes")
        ui.showText("0.00 \u20AC this month")
        ui.showText("No Income activity for this month and Account selection.")
        navigateTo("Overview")
    }

    private fun verifyRestartAndLargeFont(): Unit {
        val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val originalFontScale: Float =
            device
                .executeShellCommand("settings get system font_scale")
                .trim()
                .toFloatOrNull()
                ?: 1.0f
        try {
            device.executeShellCommand("settings put system font_scale 1.3")
            waitForFontScale(1.3f)
            composeRule.waitForIdle()
            composeRule.activityRule.scenario.recreate()
            composeRule.activityRule.scenario.onActivity { activity: MainActivity ->
                assertTrue("System larger-font setting did not apply", activity.resources.configuration.fontScale >= 1.2f)
            }
            assertRestartedLargeFontState()
            completeAndCancelPickerFlows(device)
        } finally {
            device.executeShellCommand("settings put system font_scale $originalFontScale")
            waitForFontScale(originalFontScale)
            composeRule.waitForIdle()
        }
    }

    private fun waitForFontScale(expectedFontScale: Float): Unit {
        composeRule.waitUntil(FONT_SCALE_CONFIGURATION_TIMEOUT_MILLIS) {
            val actualFontScale: Float = composeRule.activity.resources.configuration.fontScale
            actualFontScale >= expectedFontScale - 0.01f && actualFontScale <= expectedFontScale + 0.01f
        }
    }

    private fun assertRestartedLargeFontState(): Unit {
        ui.showOverview()
        composeRule.onNodeWithTag("overview-closing-balance").assertTextEquals("0.00 \u20AC")
        composeRule.onAllNodesWithText("0.00 \u20AC").assertCountEquals(4)
        ui.showText("No activity for this month and Account selection.")
        assertBothBudgetCardsShowSpending("12.00")
        composeRule.onNodeWithText("Transfer money").performScrollTo().assertIsDisplayed()
        capture("overview-restarted-large-font.png")
        navigateTo("Expenses")
        ui.showText("No Expenses activity for this month and Account selection.")
        composeRule.onNodeWithText("Transfer money").assertIsDisplayed()
        capture("expenses-restarted-large-font.png")
        navigateTo("Overview")
    }

    private fun completeAndCancelPickerFlows(device: UiDevice): Unit {
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Settings").performClick()
        composeRule.onNodeWithText("Export Backup").performScrollTo().performClick()
        assertTrue(device.wait(Until.hasObject(By.pkg("com.android.documentsui")), DOCUMENT_PICKER_WAIT_TIMEOUT_MILLIS))
        saveExportInDownloads(device)
        ui.showText("Backup exported successfully.")
        capture("settings-export-completed.png")
        ui.clickText("Export Backup")
        val canceledExportSaveButton: androidx.test.uiautomator.UiObject2? =
            device.wait(Until.findObject(By.text(Pattern.compile("(?i)^save$"))), DOCUMENT_PICKER_WAIT_TIMEOUT_MILLIS)
        assertTrue("Android document picker did not show Save after export was canceled", canceledExportSaveButton != null)
        cancelDocumentPicker(device)
        ui.showText("Backup export canceled.")
        capture("settings-export-canceled.png")
        ui.clickText("Import Backup (Merge)")
        assertTrue(device.wait(Until.hasObject(By.pkg("com.android.documentsui")), DOCUMENT_PICKER_WAIT_TIMEOUT_MILLIS))
        cancelDocumentPicker(device)
        ui.showText("Backup import canceled.")
        verifyResetConfirmation()
    }

    private fun verifySystemBackNavigation(): Unit {
        val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        verifyOverviewHistoryBack(device)
        verifyMainDestinationBack(device)
        verifyLedgerDetailBack(device)
        verifyDrawerBack(device)
        verifyPickerBack(device)
        verifyAccountEditorBack(device)
        verifyArchivedHistoryBack(device)
    }

    private fun verifyOverviewHistoryBack(device: UiDevice): Unit {
        navigateTo("Overview")
        ui.selectOverviewAccount("Cash")
        composeRule.onNodeWithTag("overview-account-Cash").performScrollTo().performClick()
        ui.showText("Cash history")
        device.pressBack()
        composeRule.onNodeWithTag("overview-root").assertIsDisplayed()
    }

    private fun verifyMainDestinationBack(device: UiDevice): Unit {
        listOf("Expenses", "Incomes", "Budgets", "Categories & Tags", "Accounts", "Settings").forEach { destination: String ->
            navigateTo(destination)
            device.pressBack()
            composeRule.onNodeWithTag("overview-root").assertIsDisplayed()
        }
        navigateTo("Expenses")
        navigateTo("Categories & Tags")
        device.pressBack()
        composeRule.onNodeWithTag("overview-root").assertIsDisplayed()
    }

    private fun verifyDrawerBack(device: UiDevice): Unit {
        composeRule.onNodeWithTag("open-account-drawer").performClick()
        composeRule.onNodeWithTag("account-drawer-close").assertIsDisplayed()
        device.pressBack()
        composeRule.onNodeWithTag("open-account-drawer").assertIsDisplayed()
        composeRule.onAllNodesWithTag("account-drawer-close").assertCountEquals(0)
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("navigation-drawer-close").assertIsDisplayed()
        device.pressBack()
        composeRule.onNodeWithTag("open-navigation-drawer").assertIsDisplayed()
        composeRule.onNodeWithTag("navigation-drawer-close").assertIsNotDisplayed()
    }

    private fun verifyLedgerDetailBack(device: UiDevice): Unit {
        navigateTo("Expenses")
        composeRule.onNodeWithTag("ledger-tab-by-category").performClick()
        composeRule.onNodeWithTag("ledger-category-food").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("ledger-category-back").assertIsDisplayed()
        device.pressBack()
        composeRule.onNodeWithTag("ledger-category-food").assertIsDisplayed()
        device.pressBack()
        composeRule.onNodeWithTag("overview-root").assertIsDisplayed()
    }

    private fun verifyPickerBack(device: UiDevice): Unit {
        ui.clickText("Add expense")
        ui.clickText("Category")
        composeRule.onNodeWithTag("transaction-category-picker").assertIsDisplayed()
        device.pressBack()
        composeRule.onNodeWithTag("transaction-form").assertIsDisplayed()
        device.pressBack()
        composeRule.onNodeWithTag("overview-root").assertIsDisplayed()
    }

    private fun verifyAccountEditorBack(device: UiDevice): Unit {
        navigateTo("Accounts")
        ui.clickText("Add Account")
        ui.showText("New Account")
        device.pressBack()
        ui.showText("Add Account")
        composeRule.onAllNodesWithText("View Reserve history").assertCountEquals(0)
        composeRule.onNodeWithTag("accounts-view-Active").assert(hasStateDescription("Selected"))
        composeRule.onNodeWithTag("account-card-${accountId("Reserve")}").performScrollTo().assertIsDisplayed()
    }

    private fun verifyArchivedHistoryBack(device: UiDevice): Unit {
        navigateTo("Accounts")
        ui.clickText("Archive Reserve")
        composeRule.onNodeWithTag("archive-confirmation-confirm").performClick()
        composeRule.onNodeWithTag("accounts-view-Archived").performClick()
        composeRule.waitUntil(15_000L) {
            composeRule.onAllNodesWithText("View Reserve history").fetchSemanticsNodes().isNotEmpty()
        }
        ui.clickText("View Reserve history")
        ui.showText("Read-only history")
        device.pressBack()
        composeRule.onNodeWithTag("accounts-view-Archived").assert(hasStateDescription("Selected"))
        ui.showText("View Reserve history")
        device.pressBack()
        composeRule.onNodeWithTag("overview-root").assertIsDisplayed()
        device.pressBack()
        composeRule.waitForIdle()
        assertTrue("Android Back from Overview did not background Toshlol", device.currentPackageName != "com.toshlol.finance")
    }

    private fun cancelDocumentPicker(device: UiDevice): Unit {
        device.pressBack()
        assertTrue(
            "Android document picker did not close after cancellation",
            device.wait(Until.gone(By.pkg("com.android.documentsui")), DOCUMENT_PICKER_WAIT_TIMEOUT_MILLIS),
        )
        composeRule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        composeRule.waitForIdle()
    }

    private fun saveExportInDownloads(device: UiDevice): Unit {
        val rootsButton: androidx.test.uiautomator.UiObject2? =
            device.wait(Until.findObject(By.desc("Show roots")), DOCUMENT_PICKER_WAIT_TIMEOUT_MILLIS)
        assertTrue("Android document picker did not show storage locations", rootsButton != null)
        rootsButton!!.click()
        val downloadsLocation: androidx.test.uiautomator.UiObject2? =
            device.wait(Until.findObject(By.res("android:id/title").text("Downloads")), DOCUMENT_PICKER_WAIT_TIMEOUT_MILLIS)
        assertTrue("Downloads was not available in Android Documents", downloadsLocation != null)
        downloadsLocation!!.click()
        val saveButton: androidx.test.uiautomator.UiObject2? =
            device.wait(
                Until.findObject(By.pkg("com.android.documentsui").text(Pattern.compile("(?i)^save$"))),
                DOCUMENT_PICKER_WAIT_TIMEOUT_MILLIS,
            )
        assertTrue("Android document picker did not show Save", saveButton != null)
        val backupNameField: androidx.test.uiautomator.UiObject2? =
            device.wait(Until.findObject(By.clazz("android.widget.EditText")), DOCUMENT_PICKER_WAIT_TIMEOUT_MILLIS)
        assertTrue("Android document picker did not show a backup filename field", backupNameField != null)
        backupNameField!!.setText("Ticket07-export-${System.currentTimeMillis()}.json")
        saveButton!!.click()
    }

    private fun verifyResetConfirmation(): Unit {
        ui.clickText("Delete all local data")
        ui.showText("Delete all local data?")
        ui.clickText("Cancel")
        ui.showText("Currency: EUR")
    }

    private fun navigateTo(destination: String): Unit {
        if (composeRule.onAllNodesWithTag("overview-root").fetchSemanticsNodes().isNotEmpty()) {
            repeat(3) {
                composeRule.onNodeWithTag("overview-root").performTouchInput {
                    swipe(start = center.copy(y = center.y * 0.2f), end = center.copy(y = center.y * 0.85f), durationMillis = 450)
                }
            }
        }
        composeRule.onNodeWithTag("open-navigation-drawer").assertIsDisplayed().performClick()
        val destinationNode = composeRule.onNodeWithTag("drawer-$destination")
        val viewportWidth =
            composeRule.activity.resources.displayMetrics.widthPixels
                .toFloat()
        composeRule.waitUntil(10_000L) {
            val destinationBounds = destinationNode.fetchSemanticsNode().boundsInRoot
            destinationBounds.left >= 0f && destinationBounds.right <= viewportWidth
        }
        destinationNode.assertIsDisplayed().performClick()
        if (destination == "Overview") {
            composeRule.onNodeWithTag("overview-root").assertIsDisplayed()
        } else if (destination == "Categories & Tags") {
            composeRule.onNodeWithTag("category-tag-list").assertIsDisplayed()
        } else {
            val expectedArea: String = if (destination == "Incomes") "Incomes" else destination
            composeRule.onNodeWithTag("current-area").assertTextEquals(expectedArea)
        }
    }

    private fun accountId(name: String): String {
        val context: Context = ApplicationProvider.getApplicationContext()
        return runBlocking {
            FinanceTestFixtures(AppDatabase.getInstance(context))
                .accounts
                .loadSetup()
                .accounts
                .single { it.name == name }
                .id
        }
    }

    private fun assertBothBudgetCardsShowSpending(amount: String): Unit {
        val expectedStatuses: List<String> =
            if (amount == "12.00") {
                listOf("Remaining  8.00 \u20AC", "Remaining  3.00 \u20AC")
            } else {
                listOf("Remaining  20.00 \u20AC", "Remaining  15.00 \u20AC")
            }
        expectedStatuses.forEach { status: String ->
            composeRule.waitUntil(15_000L) { composeRule.onAllNodesWithText(status).fetchSemanticsNodes().size == 1 }
            composeRule.onAllNodesWithText(status).assertCountEquals(1)
        }
    }

    private fun capture(fileName: String): Unit = saveTestScreenshot(TestScreenshotEvidence("integrated-android-10", fileName))
}
