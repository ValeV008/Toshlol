@file:Suppress("ktlint:standard:filename", "ktlint:standard:no-unit-return")

package com.toshlol.personalfinance

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.toshlol.personalfinance.data.FinanceCategory
import com.toshlol.personalfinance.data.FinanceTag
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.ui.AccountEditorActions
import com.toshlol.personalfinance.ui.CategoryActions
import com.toshlol.personalfinance.ui.CategoryTagScreen
import com.toshlol.personalfinance.ui.OrganizerActions
import com.toshlol.personalfinance.ui.TagActions
import com.toshlol.personalfinance.ui.theme.ToshlolTheme
import com.toshlol.personalfinance.ui.viewmodel.TransactionsUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CategoryTagAccessibilityTest {
    private val composeRule: ComposeContentTestRule = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(composeRule).around(UiFailureArtifactsRule(composeRule))

    @Test
    fun operateClassificationManagementAtLargeFont(): Unit {
        mountClassificationScreen(createLargeFontState())
        composeRule.onNodeWithText("Categories & Tags").assertIsDisplayed()
        composeRule.onNodeWithText("Category name").assertIsDisplayed()
        composeRule.onNodeWithTag("classification-tab-Categories").assertIsSelected().assertHeightIsAtLeast(48.dp)
        captureClassification("categories-large-font.png")
        verifyLargeCategoryControls()
        composeRule.onNodeWithTag("classification-tab-Tags").performClick().assertIsSelected()
        composeRule.onNodeWithTag("category-editor").assertDoesNotExist()
        captureClassification("tags-large-font.png")
        verifyLargeTagControls()
    }

    @Test
    fun showEmptyAndErrorStatesAtLargeFont(): Unit {
        mountClassificationScreen(TransactionsUiState(error = "Enter a name."))
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasText("No Categories yet."))
        composeRule.onNodeWithText("No Categories yet.").assertIsDisplayed()
        composeRule.onNodeWithTag("classification-error").assertIsDisplayed()
        captureClassification("categories-empty-validation-large-font.png")
        composeRule.onNodeWithTag("classification-tab-Tags").performClick().assertIsSelected()
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasText("No Tags yet."))
        composeRule.onNodeWithText("No Tags yet.").assertIsDisplayed()
        captureClassification("tags-empty-large-font.png")
    }

    private fun mountClassificationScreen(state: TransactionsUiState): Unit {
        composeRule.setContent {
            val currentDensity: Density = LocalDensity.current
            var screenState: TransactionsUiState by remember { mutableStateOf(state) }
            CompositionLocalProvider(LocalDensity provides Density(currentDensity.density, 2f)) {
                ToshlolTheme {
                    CategoryTagScreen(
                        state = screenState,
                        actions = createNoOpOrganizerActions().copy(clearError = { screenState = screenState.copy(error = null) }),
                        onOpenDrawer = {},
                    )
                }
            }
        }
    }

    private fun verifyLargeCategoryControls(): Unit {
        composeRule
            .onNodeWithTag("category-direction-EXPENSE")
            .performScrollTo()
            .assertIsSelected()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("category-direction-INCOME").performScrollTo().assertHasClickAction()
        val directionLayout: MutableList<TextLayoutResult> = mutableListOf()
        composeRule
            .onNodeWithText("Expense", useUnmergedTree = true)
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { readLayout: (MutableList<TextLayoutResult>) -> Boolean ->
                readLayout(directionLayout)
            }
        assertEquals(1, directionLayout.single().lineCount)
        composeRule.onNodeWithText("Add category").performScrollTo().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Choose Category icon").assertDoesNotExist()
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasText("Past medical \u00b7 expense \u00b7 Archived"))
        composeRule.onNodeWithTag("category-row-retired").assertIsDisplayed()
        composeRule.onNodeWithTag("edit-category-retired").assertHasClickAction()
        composeRule.onNodeWithTag("archive-category-retired").assertDoesNotExist()
        captureClassification("categories-archived-large-font.png")
    }

    private fun verifyLargeTagControls(): Unit {
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasText("Independent"))
        composeRule.onNodeWithTag("tag-association-independent").assertIsSelected()
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasText("Old label"))
        composeRule.onNodeWithTag("tag-row-old-tag").assertIsDisplayed()
        composeRule.onNodeWithTag("edit-tag-old-tag").assertHasClickAction()
        composeRule.onNodeWithTag("archive-tag-old-tag").assertDoesNotExist()
        captureClassification("tags-archived-large-font.png")
    }

    private fun createLargeFontState(): TransactionsUiState =
        TransactionsUiState(
            categoryDirection = TransactionDirection.EXPENSE,
            categories =
                listOf(
                    FinanceCategory("food", "Food", TransactionDirection.EXPENSE, false),
                    FinanceCategory("retired", "Past medical", TransactionDirection.EXPENSE, true),
                    FinanceCategory("salary", "Salary", TransactionDirection.INCOME, false),
                ),
            tags =
                listOf(
                    FinanceTag("lunch", "Lunch", "food", "Food", false),
                    FinanceTag("old-tag", "Old label", null, null, true),
                ),
        )

    private fun createNoOpOrganizerActions(): OrganizerActions =
        OrganizerActions(
            open = {},
            close = {},
            categories =
                CategoryActions(
                    nameChanged = {},
                    directionChanged = {},
                    save = {},
                    edit = {},
                    archive = {},
                    cancelEditing = {},
                ),
            tags =
                TagActions(
                    nameChanged = {},
                    categoryChanged = {},
                    save = {},
                    edit = {},
                    archive = {},
                    cancelEditing = {},
                ),
            accounts =
                AccountEditorActions(
                    nameChanged = {},
                    openEditor = {},
                    beginCreate = {},
                    closeEditor = {},
                    save = {},
                    openingBalanceChanged = {},
                    openingDateChanged = {},
                    newNameChanged = {},
                    newTypeChanged = {},
                    newOpeningBalanceChanged = {},
                    newOpeningDateChanged = {},
                    create = {},
                    archive = {},
                ),
        )

    private fun captureClassification(fileName: String): Unit =
        saveTestScreenshot("ui-reference-refresh-11", fileName, composeRule.onNodeWithTag("classification-screen"))
}
