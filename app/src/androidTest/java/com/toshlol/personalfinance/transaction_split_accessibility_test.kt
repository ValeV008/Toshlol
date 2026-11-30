@file:Suppress("ktlint:standard:filename", "ktlint:standard:no-unit-return")

package com.toshlol.personalfinance

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.toshlol.personalfinance.data.FinanceTransaction
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.ui.TransactionDetailsActions
import com.toshlol.personalfinance.ui.TransactionDetailsScreen
import com.toshlol.personalfinance.ui.TransactionFormActions
import com.toshlol.personalfinance.ui.TransactionSplitActions
import com.toshlol.personalfinance.ui.TransactionSplitEditor
import com.toshlol.personalfinance.ui.theme.ToshlolTheme
import com.toshlol.personalfinance.ui.viewmodel.SplitPartUiState
import com.toshlol.personalfinance.ui.viewmodel.TransactionsUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement

@RunWith(AndroidJUnit4::class)
class TransactionSplitAccessibilityTest {
    private val composeRule: ComposeContentTestRule = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(LargeSplitFontRule()).around(composeRule).around(UiFailureArtifactsRule(composeRule))

    @Test
    fun showLargeFontExpenseAllocation(): Unit = assertLargeFontAllocation(TransactionDirection.EXPENSE)

    @Test
    fun showLargeFontIncomeAllocation(): Unit = assertLargeFontAllocation(TransactionDirection.INCOME)

    @Test
    fun showLargeFontRelatedDetailsAndNotes(): Unit {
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
        assertTrue("Large font configuration must reach the Activity", composeRule.density.fontScale >= 1.5f)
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

private class LargeSplitFontRule : TestRule {
    override fun apply(
        base: Statement,
        description: Description,
    ): Statement =
        object : Statement() {
            override fun evaluate(): Unit {
                val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
                val previous: String =
                    device
                        .executeShellCommand("settings get system font_scale")
                        .trim()
                        .toFloatOrNull()
                        ?.toString() ?: "1.0"
                try {
                    device.executeShellCommand("settings put system font_scale 1.6")
                    awaitFontScale(1.6f)
                    base.evaluate()
                } finally {
                    device.executeShellCommand("settings put system font_scale $previous")
                    awaitFontScale(previous.toFloat())
                }
            }
        }

    private fun awaitFontScale(expected: Float): Unit {
        val context: Context = ApplicationProvider.getApplicationContext()
        val deadline: Long = SystemClock.uptimeMillis() + FONT_TIMEOUT_MILLIS
        while (kotlin.math.abs(context.resources.configuration.fontScale - expected) > FONT_TOLERANCE) {
            check(SystemClock.uptimeMillis() < deadline) { "System font scale did not settle." }
            SystemClock.sleep(FONT_POLL_MILLIS)
        }
    }

    companion object {
        private const val FONT_TIMEOUT_MILLIS: Long = 10000
        private const val FONT_POLL_MILLIS: Long = 50
        private const val FONT_TOLERANCE: Float = 0.01f
    }
}
