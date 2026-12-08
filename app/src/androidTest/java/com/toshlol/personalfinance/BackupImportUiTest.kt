package com.toshlol.personalfinance

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.toshlol.personalfinance.data.AppDatabase
import com.toshlol.personalfinance.data.BackupAccount
import com.toshlol.personalfinance.data.BackupCategory
import com.toshlol.personalfinance.data.BackupRecurringBudget
import com.toshlol.personalfinance.data.BackupSettings
import com.toshlol.personalfinance.data.BackupTag
import com.toshlol.personalfinance.data.BackupTransaction
import com.toshlol.personalfinance.data.BackupTransfer
import com.toshlol.personalfinance.data.FinanceBackup
import com.toshlol.personalfinance.data.FinanceBackupCodec
import com.toshlol.personalfinance.data.RoomRecurringBudgetRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class BackupImportUiTest {
    private companion object {
        const val BACKUP_FIXTURE_NAME: String = "backup_for_tests.json"
        const val BACKUP_DOCUMENT_NAME_TIMESTAMP_MODULUS: Long = 100_000L
        const val DOCUMENT_PICKER_WAIT_TIMEOUT_MILLIS: Long = 10_000L
        const val DOCUMENT_PICKER_RESULT_WAIT_TIMEOUT_MILLIS: Long = 30_000L
        const val ROOTS_DRAWER_CLOSE_SWIPE_STEPS: Int = 20
    }

    private val composeRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity> = createAndroidComposeRule()
    private val ui: FinanceUiDriver = FinanceUiDriver(composeRule)
    private val backupDocumentName: String = "backup-${System.currentTimeMillis() % BACKUP_DOCUMENT_NAME_TIMESTAMP_MODULUS}.json"

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ResetFinanceDataRule()).around(composeRule).around(UiFailureArtifactsRule(composeRule))

    @Test
    @Suppress("ktlint:standard:no-unit-return")
    fun settingsLaunchesDocumentPickerForMergeAndCancellationReturnsToSettings(): Unit {
        createCashAccount()
        openSettingsAndCapture()
        createOverwriteBackupDocument()
        val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        cancelMergeAndVerifyLocalProfile(device)
        cancelOverwriteAndVerifyLocalProfile(device)
        completeOverwriteFromDownloads(device)
        assertRestoredOverviewAndBudgetProgress()
        openSettings()
        assertRestoredAccountHistory()
        openSettings()
        confirmResetPreservingCancellation()
    }

    @Test
    @Suppress("ktlint:standard:no-unit-return")
    fun importedBackupForTestsRendersMonthlyBudgetHistory(): Unit {
        createCashAccount()
        openSettingsAndCapture()
        val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        composeRule.onNodeWithText("Import Backup (Overwrite)").performScrollTo().performClick()
        composeRule.onNodeWithText("Overwrite local data?").assertIsDisplayed()
        composeRule.onNodeWithText("Choose Backup").performClick()
        assertDocumentPickerOpen(device, "Overwrite import did not open the document picker")
        val fixtureName: String = createBackupFixtureDocument()
        selectBackupFromDownloads(device, fixtureName)
        waitForBackupStatus("Successfully imported data")
        composeRule.onAllNodesWithText("Data management result").assertCountEquals(0)
        composeRule.activityRule.scenario.recreate()
        composeRule.waitUntil(DOCUMENT_PICKER_RESULT_WAIT_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithTag("open-navigation-drawer").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Budgets").performClick()
        selectBudgetHistoryMonth(YearMonth.of(2026, 12))
        composeRule.waitUntil(DOCUMENT_PICKER_RESULT_WAIT_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithTag("budget-history-spent-2026-01").fetchSemanticsNodes().isNotEmpty()
        }
        val januaryHeight: Float =
            composeRule
                .onNodeWithTag("budget-history-spent-2026-01")
                .fetchSemanticsNode()
                .boundsInRoot.height
        val marchHeight: Float =
            composeRule
                .onNodeWithTag("budget-history-spent-2026-03")
                .fetchSemanticsNode()
                .boundsInRoot.height
        assertTrue("Imported transactions should produce amount-scaled histogram bars", marchHeight > januaryHeight)
        composeRule.onNodeWithTag("budget-history-spent-2026-12").performScrollTo()
        saveTestScreenshot("backup-import-evidence", "imported-budget-history.png", composeRule.onNodeWithTag("budget-history-chart"))
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun createCashAccount(): Unit {
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodesWithText("Set up your first account").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Currency").performClick()
        composeRule.onNodeWithText("EUR").performClick()
        ui.enterText("Account name", "Cash")
        composeRule
            .onNodeWithText("Create account")
            .performScrollTo()
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.OnClick)
        ui.showOverview()
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun openSettingsAndCapture(): Unit {
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Settings").performClick()
        composeRule.onNodeWithTag("settings-title").assertIsDisplayed()
        composeRule.onNodeWithText("Finance profile").assertIsDisplayed()
        composeRule.waitForIdle()
        saveTestScreenshot(TestScreenshotEvidence("backup-import-evidence", "settings.png"))
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun cancelMergeAndVerifyLocalProfile(device: UiDevice): Unit {
        composeRule.onNodeWithText("Import Backup (Merge)").performScrollTo().performClick()
        assertDocumentPickerOpen(device, "Android document picker did not open")
        device.pressBack()
        waitForBackupStatus("Backup import canceled.")
        composeRule.waitForIdle()
        saveTestScreenshot(TestScreenshotEvidence("backup-import-evidence", "settings-import-canceled.png"))
        assertLocalProfile("EUR", "Cash")
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun cancelOverwriteAndVerifyLocalProfile(device: UiDevice): Unit {
        composeRule.onNodeWithText("Import Backup (Overwrite)").performScrollTo().performClick()
        composeRule.onNodeWithText("Overwrite local data?").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        assertLocalProfile("EUR", "Cash")
        composeRule.onNodeWithText("Import Backup (Overwrite)").performScrollTo().performClick()
        composeRule.onNodeWithText("Overwrite local data?").assertIsDisplayed()
        composeRule.onNodeWithText("Choose Backup").performClick()
        assertDocumentPickerOpen(device, "Overwrite confirmation did not launch document picker")
        device.pressBack()
        waitForBackupStatus("Backup import canceled.")
        assertLocalProfile("EUR", "Cash")
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun completeOverwriteFromDownloads(device: UiDevice): Unit {
        composeRule.onNodeWithText("Import Backup (Overwrite)").performScrollTo().performClick()
        composeRule.onNodeWithText("Overwrite local data?").assertIsDisplayed()
        composeRule.onNodeWithText("Choose Backup").performClick()
        assertDocumentPickerOpen(device, "Confirmed Overwrite did not open the Android document picker")
        selectBackupFromDownloads(device)
        waitForBackupStatus("Successfully imported data")
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun selectBackupFromDownloads(
        device: UiDevice,
        documentName: String = backupDocumentName,
    ): Unit {
        val rootsButton: UiObject2? = device.wait(Until.findObject(By.desc("Show roots")), DOCUMENT_PICKER_WAIT_TIMEOUT_MILLIS)
        assertTrue("Android document picker did not show storage locations", rootsButton != null)
        rootsButton!!.click()
        val downloadsLocation: UiObject2? =
            device.wait(
                Until.findObject(By.res("android:id/title").text("Downloads")),
                DOCUMENT_PICKER_WAIT_TIMEOUT_MILLIS,
            )
        assertTrue("Downloads was not available in Android Documents", downloadsLocation != null)
        downloadsLocation!!.click()
        val rootsDrawerHeader: UiObject2? = device.findObject(By.text("Open from"))
        if (rootsDrawerHeader != null) {
            val rootsDrawerBounds: android.graphics.Rect = rootsDrawerHeader.visibleBounds
            device.swipe(
                rootsDrawerBounds.right,
                rootsDrawerBounds.centerY(),
                rootsDrawerBounds.left,
                rootsDrawerBounds.centerY(),
                ROOTS_DRAWER_CLOSE_SWIPE_STEPS,
            )
        }
        assertTrue(
            "Android document picker navigation drawer did not close",
            device.wait(Until.gone(By.text("Open from")), DOCUMENT_PICKER_RESULT_WAIT_TIMEOUT_MILLIS),
        )
        assertTrue(
            "Android document picker closed while selecting Downloads",
            device.wait(Until.hasObject(By.pkg("com.android.documentsui")), DOCUMENT_PICKER_RESULT_WAIT_TIMEOUT_MILLIS),
        )
        val backupDocument: UiObject2? = device.wait(Until.findObject(By.text(documentName)), DOCUMENT_PICKER_WAIT_TIMEOUT_MILLIS)
        assertTrue("Backup file $documentName was not visible in Android Documents", backupDocument != null)
        backupDocument!!.click()
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun assertRestoredOverviewAndBudgetProgress(): Unit {
        composeRule.activityRule.scenario.recreate()
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Overview").performClick()
        ui.showOverview()
        ui.selectOverviewAccount("Imported account")
        composeRule.onAllNodesWithText("USD 65.00").assertCountEquals(2)
        composeRule.onAllNodesWithText("USD 65.00").get(0).assertIsDisplayed()
        ui.showText("Every expense")
        val context: Context = ApplicationProvider.getApplicationContext()
        val everyExpenseId: String =
            runBlocking {
                RoomRecurringBudgetRepository(AppDatabase.getInstance(context))
                    .load(YearMonth.now())
                    .single { it.name == "Every expense" }
                    .id
            }
        val everyExpenseRemaining: SemanticsNodeInteraction =
            composeRule.onNode(
                hasText("Remaining", substring = true) and
                    hasAnyAncestor(hasTestTag("budget-card-$everyExpenseId")),
                useUnmergedTree = true,
            )
        everyExpenseRemaining.performScrollTo().assertIsDisplayed()
        ui.showText("Food on weekends")
        val foodWeekendId: String =
            runBlocking {
                RoomRecurringBudgetRepository(AppDatabase.getInstance(context))
                    .load(YearMonth.now())
                    .single { it.name == "Food on weekends" }
                    .id
            }
        val foodWeekendRemaining: SemanticsNodeInteraction =
            composeRule.onNode(
                hasText("Remaining", substring = true) and
                    hasAnyAncestor(hasTestTag("budget-card-$foodWeekendId")),
                useUnmergedTree = true,
            )
        foodWeekendRemaining.performScrollTo().assertIsDisplayed()
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun openSettings(): Unit {
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Settings").performClick()
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodesWithText("Currency: USD").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithText("Account: Destination account").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun assertRestoredAccountHistory(): Unit {
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Overview").performClick()
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodesWithTag("overview-account-Imported account").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("overview-account-Imported account").performScrollTo().performClick()
        composeRule.onNodeWithText("Balance  USD 65.00").assertIsDisplayed()
        composeRule.onNodeWithText("Expense · -USD 10.00").assertIsDisplayed()
        composeRule.onNodeWithText("-USD 25.00 · Transfer out").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("25.00", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Back").performScrollTo().performClick()
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodesWithTag("open-navigation-drawer").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun confirmResetPreservingCancellation(): Unit {
        composeRule.onNodeWithText("Delete all local data").performScrollTo().performClick()
        composeRule.onNodeWithText("Delete all local data?").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        assertLocalProfile("USD", "Destination account")
        composeRule.onNodeWithText("Delete all local data").performScrollTo().performClick()
        composeRule.onNodeWithText("Delete all local data?").assertIsDisplayed()
        composeRule.onNodeWithText("Delete all data").performClick()
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodesWithText("Set up your first account").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun assertLocalProfile(
        currency: String,
        accountName: String,
    ): Unit {
        composeRule.onNodeWithText("Currency: $currency").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Account: $accountName").performScrollTo().assertIsDisplayed()
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun assertDocumentPickerOpen(
        device: UiDevice,
        failureMessage: String,
    ): Unit {
        assertTrue(
            failureMessage,
            device.wait(Until.hasObject(By.pkg("com.android.documentsui")), DOCUMENT_PICKER_WAIT_TIMEOUT_MILLIS),
        )
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun waitForBackupStatus(
        message: String,
        substring: Boolean = false,
    ): Unit {
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodesWithText(message, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    @Suppress("ktlint:standard:no-unit-return")
    fun exportDestinationLaunchesDocumentPickerAndShowsCancellationOnSettings(): Unit {
        createCashAccount()
        val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        composeRule.onNodeWithTag("open-navigation-drawer").performClick()
        composeRule.onNodeWithTag("drawer-Settings").performClick()
        composeRule.onNodeWithText("Export Backup").performScrollTo().performClick()
        assertTrue(
            "Android document picker did not open for the Export destination",
            device.wait(Until.hasObject(By.pkg("com.android.documentsui")), DOCUMENT_PICKER_WAIT_TIMEOUT_MILLIS),
        )
        device.pressBack()
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodesWithTag("backup-status").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings-title").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Backup export canceled.").assertIsDisplayed()
        composeRule.onNodeWithText("Currency: EUR").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Account: Cash").performScrollTo().assertIsDisplayed()
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun createOverwriteBackupDocument(): Unit {
        val context: Context = ApplicationProvider.getApplicationContext()
        val values: ContentValues =
            ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, backupDocumentName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Download")
            }
        val destination: Uri = requireNotNull(context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
        val backup: FinanceBackup =
            FinanceBackup(
                schemaVersion = 5,
                settings = BackupSettings("USD"),
                accounts =
                    listOf(
                        BackupAccount("imported-account", "Imported account", "BANK", 1L, 2L, 10_000L, 0L, false),
                        BackupAccount("destination-account", "Destination account", "CASH", 1L, 2L, -500L, 0L, false),
                    ),
                categories = listOf(BackupCategory("food", "Food", "EXPENSE", false, 3L, 4L)),
                tags = listOf(BackupTag("weekend", "Weekend", "food", false, 5L, 6L)),
                transactions =
                    listOf(
                        BackupTransaction(
                            "imported-expense",
                            "imported-account",
                            1_000L,
                            "EXPENSE",
                            YearMonth.now().atDay(2).toEpochDay(),
                            "food",
                            listOf("weekend"),
                            "Market",
                            7L,
                            8L,
                        ),
                        BackupTransaction(
                            "destination-expense",
                            "destination-account",
                            500L,
                            "EXPENSE",
                            YearMonth.now().atDay(3).toEpochDay(),
                            null,
                            emptyList(),
                            null,
                            9L,
                            10L,
                        ),
                    ),
                transfers =
                    listOf(
                        BackupTransfer(
                            "imported-transfer",
                            "imported-account",
                            "destination-account",
                            2_500L,
                            YearMonth.now().atDay(1).toEpochDay(),
                            1L,
                            2L,
                        ),
                    ),
                budgets = emptyList(),
                recurringBudgets =
                    listOf(
                        BackupRecurringBudget(
                            "unrestricted",
                            "Every expense",
                            2_000L,
                            listOf("imported-account", "destination-account"),
                            11L,
                            12L,
                        ),
                        BackupRecurringBudget(
                            "food-weekend",
                            "Food on weekends",
                            1_500L,
                            listOf("imported-account"),
                            13L,
                            14L,
                            categoryIds = listOf("food"),
                            tagIds = listOf("weekend"),
                        ),
                    ),
            )
        context.contentResolver.openOutputStream(destination).use { output ->
            requireNotNull(output).write(FinanceBackupCodec.encode(backup).toByteArray())
        }
    }

    private fun createBackupFixtureDocument(): String {
        val context: Context = ApplicationProvider.getApplicationContext()
        val fixtureName: String = "backup-for-tests-${System.currentTimeMillis() % BACKUP_DOCUMENT_NAME_TIMESTAMP_MODULUS}.json"
        val values: ContentValues =
            ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fixtureName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Download")
            }
        val destination: Uri = requireNotNull(context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
        val testAssets = InstrumentationRegistry.getInstrumentation().context.assets
        check(BACKUP_FIXTURE_NAME in testAssets.list("").orEmpty()) {
            "Required test fixture $BACKUP_FIXTURE_NAME is missing from the repository root."
        }
        testAssets.open(BACKUP_FIXTURE_NAME).use { input ->
            context.contentResolver.openOutputStream(destination).use { output -> input.copyTo(requireNotNull(output)) }
        }
        return fixtureName
    }

    private fun selectBudgetHistoryMonth(targetMonth: YearMonth) {
        val monthFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
        var currentMonth: YearMonth = readSelectedBudgetMonth(monthFormatter)
        while (currentMonth != targetMonth) {
            val oldMonth: YearMonth = currentMonth
            composeRule
                .onNodeWithTag(if (currentMonth > targetMonth) "budget-previous-month" else "budget-next-month")
                .performClick()
            composeRule.waitUntil(DOCUMENT_PICKER_RESULT_WAIT_TIMEOUT_MILLIS) { readSelectedBudgetMonth(monthFormatter) != oldMonth }
            currentMonth = readSelectedBudgetMonth(monthFormatter)
        }
    }

    private fun readSelectedBudgetMonth(formatter: DateTimeFormatter): YearMonth =
        YearMonth.parse(
            composeRule
                .onNodeWithTag("budget-selected-month")
                .fetchSemanticsNode()
                .config[SemanticsProperties.Text]
                .single()
                .text,
            formatter,
        )
}
