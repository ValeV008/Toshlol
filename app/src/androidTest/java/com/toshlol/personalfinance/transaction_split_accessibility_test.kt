@file:Suppress("ktlint:standard:filename", "ktlint:standard:no-unit-return")

package com.toshlol.personalfinance

import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.toshlol.personalfinance.data.FinanceTransaction
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.ui.TransactionDeleteActions
import com.toshlol.personalfinance.ui.TransactionDetailsActions
import com.toshlol.personalfinance.ui.TransactionDetailsScreen
import com.toshlol.personalfinance.ui.TransactionDialogActions
import com.toshlol.personalfinance.ui.TransactionDialogs
import com.toshlol.personalfinance.ui.TransactionFormActions
import com.toshlol.personalfinance.ui.TransactionSplitActions
import com.toshlol.personalfinance.ui.TransactionSplitEditor
import com.toshlol.personalfinance.ui.theme.ToshlolTheme
import com.toshlol.personalfinance.ui.viewmodel.SplitPartUiState
import com.toshlol.personalfinance.ui.viewmodel.TransactionsUiState
import org.junit.ClassRule
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class TransactionSplitAccessibilityTest {
    private val composeRule: AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity> =
        createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(composeRule).around(UiFailureArtifactsRule(composeRule))

    companion object {
        @ClassRule
        @JvmField
        val font: TestRule = LargeSplitFontRule()
    }

    @Test
    fun showLargeFontExpenseAllocation(): Unit = assertLargeFontAllocation(TransactionDirection.EXPENSE)

    @Test
    fun showLargeFontIncomeAllocation(): Unit = assertLargeFontAllocation(TransactionDirection.INCOME)

    @Test
    fun opensCalendarForExistingDateBeyondDefaultYears(): Unit {
        awaitLargeSplitFont(composeRule)
        composeRule.setContent {
            ToshlolTheme {
                TransactionDialogs(
                    TransactionsUiState(isFormVisible = true, date = "2201-06-05", transactionPicker = "Date"),
                    TransactionDialogActions(
                        form =
                            TransactionFormActions(
                                amountChanged = {},
                                dateChanged = {},
                                noteChanged = {},
                                save = {},
                                categoryChanged = {},
                                tagToggled = {},
                                accountChanged = {},
                            ),
                        delete = TransactionDeleteActions(cancelDelete = {}, confirmDelete = {}),
                    ),
                )
            }
        }
        composeRule.onNodeWithTag("transaction-calendar").assertIsDisplayed()
        composeRule.onNodeWithText("June 2201").assertExists()
    }

    @Test
    fun showLargeFontRelatedDetailsAndNotes(): Unit {
        awaitLargeSplitFont(composeRule)
        val original: FinanceTransaction =
            FinanceTransaction(
                "first",
                "cash",
                "Cash account",
                4000,
                TransactionDirection.EXPENSE,
                20000,
                null,
                null,
                emptyList(),
                emptyList(),
                "First part with a longer Note",
                1,
                2,
                "group",
            )
        val related: FinanceTransaction = original.copy(id = "second", amountMinor = 2000, note = "Second part Note")
        composeRule.setContent {
            val density: Density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.6f)) {
                ToshlolTheme {
                    TransactionDetailsScreen(
                        original,
                        "EUR",
                        emptyList(),
                        emptyList(),
                        TransactionDetailsActions({}, {}, {}),
                        listOf(original, related),
                    )
                }
            }
        }
        composeRule.onNodeWithTag("transaction-detail-Note").performScrollTo().assertTextContains("First part with a longer Note")
        composeRule.onNodeWithTag("split-combined-total").performScrollTo().assertTextContains("EUR 60.00", substring = true)
        composeRule.onNodeWithTag("related-part-second").performScrollTo().assertIsDisplayed()
        capture("expense-related-details-large")
    }

    private fun assertLargeFontAllocation(direction: TransactionDirection): Unit {
        awaitLargeSplitFont(composeRule)
        val original: FinanceTransaction =
            FinanceTransaction(
                "original",
                "cash",
                "Cash account with a long descriptive name",
                6000,
                direction,
                20000,
                null,
                null,
                emptyList(),
                emptyList(),
                null,
                1,
                2,
            )
        val state: TransactionsUiState =
            TransactionsUiState(
                splitOriginal = original,
                splitParts =
                    listOf(
                        SplitPartUiState("40.00", note = "First part note with enough context to wrap"),
                        SplitPartUiState("20.00", note = "Second part note"),
                    ),
            )
        composeRule.setContent {
            val density: Density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.6f)) {
                ToshlolTheme {
                    TransactionSplitEditor(
                        state,
                        TransactionSplitActions(),
                        TransactionFormActions(amountChanged = {
                        }, dateChanged = {}, noteChanged = {}, save = {}, categoryChanged = {}, tagToggled = {}, accountChanged = {}),
                    )
                }
            }
        }
        composeRule.onNodeWithContentDescription("Save split").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithContentDescription("Cancel split").assertIsDisplayed()
        composeRule.onNodeWithTag("split-part-0-amount").performScrollTo().assertIsDisplayed()
        capture("${direction.name.lowercase()}-creation-large-top")
        composeRule.onNodeWithTag("split-part-1-note").performScrollTo().assertIsDisplayed()
        composeRule
            .onNodeWithTag("split-add-part")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("split-remaining").performScrollTo().assertTextContains("EUR 0.00 remaining", substring = true)
        capture("${direction.name.lowercase()}-creation-large-bottom")
        composeRule.onNodeWithTag("split-part-1-amount").performScrollTo().performClick()
        composeRule.onNodeWithTag("amount-key-1").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        capture("${direction.name.lowercase()}-keypad-large")
    }

    private fun capture(name: String): Unit {
        composeRule.waitForIdle()
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).waitForIdle()
        saveTestScreenshot(TestScreenshotEvidence("ui-reference-refresh-08", "$name.png"))
    }
}

internal class LargeSplitFontRule : TestRule {
    override fun apply(
        base: Statement,
        description: Description,
    ): Statement =
        object : Statement() {
            override fun evaluate(): Unit {
                val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
                val previous: String = device.executeShellCommand("settings get system font_scale").trim()
                val previousScale: Float = requireNotNull(parseSystemFontScale(previous))
                try {
                    device.executeShellCommand("settings put system font_scale $LARGE_SPLIT_FONT_SCALE")
                    base.evaluate()
                } finally {
                    val restoreCommand: String =
                        if (previous == "null") "settings delete system font_scale" else "settings put system font_scale $previousScale"
                    device.executeShellCommand(restoreCommand)
                    val restored: String = device.executeShellCommand("settings get system font_scale").trim()
                    check(parseSystemFontScale(restored) == previousScale) {
                        "Could not restore font scale $previous. Current setting is $restored."
                    }
                }
            }
        }
}

internal fun <Activity : ComponentActivity> awaitLargeSplitFont(
    rule: AndroidComposeTestRule<ActivityScenarioRule<Activity>, Activity>,
): Unit {
    val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    var matchingSince: Long? = null
    rule.waitUntil(timeoutMillis = 15000) {
        val stored: Float? = parseSystemFontScale(device.executeShellCommand("settings get system font_scale").trim())
        val applied: Float = rule.activity.resources.configuration.fontScale
        val matches: Boolean = stored == LARGE_SPLIT_FONT_SCALE && abs(applied - LARGE_SPLIT_FONT_SCALE) < 0.01f
        val now: Long = SystemClock.uptimeMillis()
        if (stored != LARGE_SPLIT_FONT_SCALE) device.executeShellCommand("settings put system font_scale $LARGE_SPLIT_FONT_SCALE")
        matchingSince = if (matches) matchingSince ?: now else null
        matchingSince?.let { now - it >= FONT_SETTLE_MILLIS } == true
    }
}

private fun parseSystemFontScale(setting: String): Float? = if (setting == "null") 1f else setting.toFloatOrNull()

private const val LARGE_SPLIT_FONT_SCALE: Float = 1.6f
private const val FONT_SETTLE_MILLIS: Long = 300
