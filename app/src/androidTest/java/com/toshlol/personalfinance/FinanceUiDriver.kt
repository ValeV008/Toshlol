package com.toshlol.personalfinance

import android.view.View
import android.view.inputmethod.InputMethodManager
import android.view.inspector.WindowInspector
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import java.time.LocalDate
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

/** Waits for observable UI state, including controls created by lazy containers. */
class FinanceUiDriver(
    private val rule: ComposeTestRule,
) {
    @Suppress("ktlint:standard:no-unit-return")
    fun closeClassificationManagement(): Unit {
        click(hasTestTag("section-back"))
        rule.waitUntil(TIMEOUT_MILLIS) { rule.onAllNodesWithTag("classification-screen").fetchSemanticsNodes().isEmpty() }
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun awaitFontScale(
        expected: Float,
        readActivityFontScale: () -> Float,
    ): Unit {
        rule.waitUntil(TIMEOUT_MILLIS) {
            runCatching { kotlin.math.abs(readActivityFontScale() - expected) < 0.01f }.getOrDefault(false)
        }
    }

    fun showOverview() {
        rule.waitUntil(TIMEOUT_MILLIS) { rule.onAllNodesWithTag("overview-root").fetchSemanticsNodes().size == 1 }
        showText("CLOSING BALANCE")
    }

    fun selectOverviewAccount(name: String) {
        showOverview()
        rule.onNodeWithTag("overview-root").performTouchInput {
            swipe(start = center.copy(x = center.x * 2f - 1f), end = center.copy(x = center.x * 0.8f), durationMillis = 450)
        }
        rule
            .onNodeWithContentDescription("$name Account selection")
            .assertIsOff()
            .performClick()
            .assertIsOn()
        rule.onNodeWithTag("account-drawer-close").performClick()
    }

    fun showText(
        text: String,
        containerTag: String? = null,
        substring: Boolean = false,
    ): SemanticsNodeInteraction = show(hasText(text, substring = substring), containerTag)

    fun clickText(
        text: String,
        containerTag: String? = null,
    ) {
        val transactionFormVisible: Boolean = rule.onAllNodesWithTag("transaction-form").fetchSemanticsNodes().isNotEmpty()
        if (transactionFormVisible && containerTag == "transaction-form" && text !in setOf("Category", "Tags", "Account", "Date")) {
            clickText("Category", containerTag)
            val categoryOption: Boolean =
                rule
                    .onAllNodes(hasText(text) and hasAnyAncestor(hasTestTag("transaction-category-picker")))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            if (categoryOption) {
                clickText(text, "transaction-category-picker")
            } else {
                clickText("Tags", containerTag)
                clickText(text, "transaction-tags-picker")
                clickText("Done", "transaction-tags-picker")
            }
            return
        }
        if (transactionFormVisible && containerTag == null && text == "Save") {
            rule.onNodeWithTag("transaction-save").performClick()
            return
        }
        if (transactionFormVisible && containerTag == null && text == "Cancel") {
            rule.onNodeWithTag("transaction-cancel").performClick()
            return
        }
        val transferFormVisible: Boolean = rule.onAllNodesWithTag("transfer-form").fetchSemanticsNodes().isNotEmpty()
        if (transferFormVisible && containerTag == null && text == "Save") {
            rule.onNodeWithTag("transfer-save").performClick()
            return
        }
        if (transferFormVisible && containerTag == null && text == "Cancel") {
            rule.onNodeWithTag("transfer-cancel").performClick()
            return
        }
        click(hasText(text), containerTag)
    }

    fun click(
        matcher: SemanticsMatcher,
        containerTag: String? = null,
    ) {
        val node: SemanticsNodeInteraction = show(matcher, containerTag)
        val scopedMatcher: SemanticsMatcher = scopeToContainer(matcher, containerTag)
        rule.waitUntil(TIMEOUT_MILLIS) { rule.onAllNodes(scopedMatcher and isEnabled()).fetchSemanticsNodes().size == 1 }
        node.assertHasClickAction().performClick()
    }

    @Suppress("ktlint:standard:no-unit-return")
    fun enterText(
        label: String,
        value: String,
        containerTag: String? = null,
    ): Unit {
        if (label == "Amount" && (containerTag == "transaction-form" || containerTag == "transfer-form")) {
            enterAmount(value)
            return
        }
        if (label == "Date (YYYY-MM-DD)" && containerTag == "transfer-form") {
            enterTransferDate(value)
            return
        }
        if (label == "Note (optional)" && containerTag == "transaction-form") {
            enterTransactionNote(value)
            return
        }
        if (label == "Date (YYYY-MM-DD)" && containerTag == "transaction-form") {
            enterTransactionDate(value)
            return
        }
        enterTextInField(label, value, containerTag)
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun enterAmount(value: String): Unit {
        rule.onNodeWithTag("amount-key-C").performClick()
        value.filter(Char::isDigit).forEach { digit -> rule.onNodeWithTag("amount-key-$digit").performClick() }
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun enterTransferDate(value: String): Unit {
        rule.onNodeWithTag("transfer-date").performScrollTo().performClick()
        val targetDate: LocalDate = LocalDate.parse(value)
        rule.onNodeWithContentDescription("Switch to text input mode").performClick()
        val formattedDate: String = targetDate.format(DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.US))
        val inputDate: String = targetDate.format(DateTimeFormatter.ofPattern("MMddyyyy", Locale.US))
        val dateInput: SemanticsNodeInteraction = rule.onNode(hasText("Date") and hasAnyAncestor(hasTestTag("transfer-calendar")))
        rule.waitUntil(TIMEOUT_MILLIS) { dateInput.isDisplayed() }
        enterDateText(dateInput, inputDate, formattedDate)
        rule.onNodeWithTag("transfer-calendar-done").performClick()
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun enterTransactionNote(value: String): Unit {
        rule.onNodeWithTag("transaction-open-note").performScrollTo().performClick()
        showText("Note (optional)").performTextReplacement(value)
        dismissKeyboard()
        clickText("Done")
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun enterTransactionDate(value: String): Unit {
        rule.onNode(hasText("Date") and hasAnyAncestor(hasTestTag("transaction-form"))).performScrollTo().performClick()
        val targetDate: LocalDate = LocalDate.parse(value)
        rule.onNodeWithContentDescription("Switch to text input mode").performClick()
        val locale: Locale = Locale.getDefault()
        val localizedPattern: String =
            DateTimeFormatterBuilder
                .getLocalizedDateTimePattern(FormatStyle.SHORT, null, IsoChronology.INSTANCE, locale)
                .replace(Regex("y+"), "yyyy")
        val formattedDate: String = targetDate.format(DateTimeFormatter.ofPattern(localizedPattern, locale))
        val dateInput: SemanticsNodeInteraction = rule.onNode(hasText("Date") and hasAnyAncestor(hasTestTag("transaction-calendar")))
        rule.waitUntil(TIMEOUT_MILLIS) { dateInput.isDisplayed() }
        enterDateText(dateInput, formattedDate.filter(Char::isDigit), formattedDate)
        clickText("Done")
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun enterDateText(
        dateInput: SemanticsNodeInteraction,
        inputDate: String,
        formattedDate: String,
    ): Unit {
        dateInput.performTextReplacement("")
        dateInput.performTextInput(inputDate)
        dateInput.performImeAction()
        rule.waitUntil(TIMEOUT_MILLIS) { rule.onAllNodes(hasText(formattedDate)).fetchSemanticsNodes().isNotEmpty() }
        dateInput.assert(hasText(formattedDate))
    }

    @Suppress("ktlint:standard:no-unit-return")
    private fun enterTextInField(
        label: String,
        value: String,
        containerTag: String?,
    ): Unit {
        val editorTag: String? =
            when (label) {
                "Category name" -> "category-editor"
                "Tag name" -> "tag-editor"
                else -> null
            }
        val fieldContainer: String? =
            editorTag?.takeIf { rule.onAllNodesWithTag(it).fetchSemanticsNodes().isNotEmpty() } ?: containerTag
        val field: SemanticsNodeInteraction = showText(label, fieldContainer)
        if (editorTag != null) {
            val enabledField: SemanticsMatcher = scopeToContainer(hasText(label) and isEnabled(), fieldContainer)
            rule.waitUntil(TIMEOUT_MILLIS) { rule.onAllNodes(enabledField).fetchSemanticsNodes().size == 1 }
            field.performSemanticsAction(SemanticsActions.RequestFocus).assertIsFocused()
        }
        field.performTextReplacement(value)
        if (editorTag != null) field.assert(hasText(value))
        dismissKeyboard()
        field.assert(hasText(value))
    }

    fun show(
        matcher: SemanticsMatcher,
        containerTag: String? = null,
    ): SemanticsNodeInteraction {
        dismissKeyboard()
        if (containerTag != null) showInContainer(matcher, containerTag)
        val scopedMatcher: SemanticsMatcher = scopeToContainer(matcher, containerTag)
        rule.waitUntil(TIMEOUT_MILLIS) { rule.onAllNodes(scopedMatcher).fetchSemanticsNodes().size == 1 }
        val node: SemanticsNodeInteraction = rule.onNode(scopedMatcher)
        if (!node.isDisplayed()) {
            if (containerTag != null) {
                try {
                    rule.onNodeWithTag(containerTag).performScrollToNode(matcher)
                } catch (notScrollable: AssertionError) {
                    node.performScrollTo()
                }
            } else {
                node.performScrollTo()
            }
        }
        rule.waitUntil(TIMEOUT_MILLIS) { node.isDisplayed() }
        return node.assertIsDisplayed()
    }

    fun dismissKeyboard() {
        rule.runOnUiThread {
            WindowInspector.getGlobalWindowViews().forEach { view: View ->
                view.context.getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(view.windowToken, 0)
            }
        }
        val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        rule.waitUntil(TIMEOUT_MILLIS) {
            device.findObject(By.pkg("com.google.android.inputmethod.latin")) == null
        }
    }

    private fun showInContainer(
        matcher: SemanticsMatcher,
        containerTag: String,
    ) {
        rule.waitUntil(TIMEOUT_MILLIS) {
            try {
                val scopedMatcher: SemanticsMatcher = scopeToContainer(matcher, containerTag)
                if (rule.onAllNodes(scopedMatcher).fetchSemanticsNodes().size == 1) return@waitUntil true
                rule.onNodeWithTag(containerTag).performScrollToNode(matcher)
                true
            } catch (notYetPresent: AssertionError) {
                false
            }
        }
    }

    private fun scopeToContainer(
        matcher: SemanticsMatcher,
        containerTag: String?,
    ): SemanticsMatcher = if (containerTag == null) matcher else matcher and hasAnyAncestor(hasTestTag(containerTag))

    private companion object {
        const val TIMEOUT_MILLIS: Long = 15_000L
    }
}
