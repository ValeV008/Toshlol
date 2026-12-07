@file:Suppress("ktlint:standard:filename", "ktlint:standard:no-unit-return")

package com.toshlol.personalfinance

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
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

    @Test
    fun verifyCategoriesAndTagsKeepSavedNamesAndFilterByDirection(): Unit {
        mountClassificationScreen(createDirectionOrganizingState())
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasText("Tax - expense"))
        composeRule.onNodeWithText("Tax - expense").assertIsDisplayed()
        composeRule.onAllNodesWithText("Tax - expense \u00B7 expense").assertCountEquals(0)
        composeRule.onNodeWithTag("classification-tab-Tags").performClick()
        verifyExpenseTagDirection()
        selectTagDirection(TransactionDirection.INCOME)
        verifyIncomeTagDirection()
    }

    @Test
    fun renameAndArchiveIndependentTagReflectAcrossDirections(): Unit {
        mountClassificationScreen(createDirectionOrganizingState())
        composeRule.onNodeWithTag("classification-tab-Tags").performClick()
        selectTagDirection(TransactionDirection.INCOME)
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag("edit-tag-independent"))
        composeRule.onNodeWithTag("edit-tag-independent").performClick()
        composeRule.onNodeWithText("Tag name").performTextReplacement("Shared renamed")
        composeRule.onNodeWithText("Save tag").performScrollTo().performClick()
        selectTagDirection(TransactionDirection.EXPENSE)
        verifyIndependentTagVisible("Shared renamed")
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag("archive-tag-independent"))
        composeRule.onNodeWithTag("archive-tag-independent").performClick()
        composeRule.onNodeWithTag("archive-confirmation-title").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithTag("tag-row-independent").assertIsDisplayed()
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag("archive-tag-independent"))
        composeRule.onNodeWithTag("archive-tag-independent").performClick()
        composeRule.onNodeWithTag("archive-confirmation-confirm").performClick()
        verifyArchivedIndependentTagVisible("Shared renamed")
        selectTagDirection(TransactionDirection.INCOME)
        verifyArchivedIndependentTagVisible("Shared renamed")
    }

    @Test
    fun cancelAndConfirmCategoryAndTagArchive(): Unit {
        mountClassificationScreen(createDirectionOrganizingState())
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag("archive-category-food"))
        composeRule.onNodeWithTag("archive-category-food").performClick()
        composeRule.onNodeWithText("Archive Food?").assertIsDisplayed()
        composeRule.onNodeWithText("Food will remain in past records, but won't be available for new use.").assertIsDisplayed()
        composeRule.onNodeWithTag("archive-confirmation-cancel").performClick()
        composeRule.onNodeWithTag("category-row-food").assertIsDisplayed()
        composeRule.onNodeWithTag("archive-category-food").assertHasClickAction()
        composeRule.onNodeWithTag("archive-category-food").performClick()
        composeRule.onNodeWithTag("archive-confirmation-confirm").performClick()
        composeRule.onNodeWithTag("category-row-food").assertIsDisplayed()
        composeRule.onNodeWithTag("archive-category-food").assertDoesNotExist()
        composeRule.onNodeWithTag("classification-tab-Tags").performClick()
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag("archive-tag-lunch"))
        composeRule.onNodeWithTag("archive-tag-lunch").performClick()
        composeRule.onNodeWithText("Archive Lunch?").assertIsDisplayed()
        composeRule.onNodeWithTag("archive-confirmation-cancel").performClick()
        composeRule.onNodeWithTag("tag-row-lunch").assertIsDisplayed()
        composeRule.onNodeWithTag("archive-tag-lunch").assertHasClickAction()
        composeRule.onNodeWithTag("archive-tag-lunch").performClick()
        composeRule.onNodeWithTag("archive-confirmation-confirm").performClick()
        composeRule.onNodeWithTag("tag-row-lunch").assertIsDisplayed()
        composeRule.onNodeWithTag("archive-tag-lunch").assertDoesNotExist()
    }

    @Test
    fun editingTagKeepsItsCategoryWhenDirectionChanges(): Unit {
        mountClassificationScreen(createDirectionOrganizingState())
        composeRule.onNodeWithTag("classification-tab-Tags").performClick()
        selectTagDirection(TransactionDirection.INCOME)
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag("edit-tag-bonus"))
        composeRule.onNodeWithTag("edit-tag-bonus").performClick()
        assertTagCategorySelected("salary")
        selectTagDirection(TransactionDirection.EXPENSE)
        assertTagCategorySelected("salary")
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag("tag-category-food"))
        composeRule.onNodeWithTag("tag-category-food").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel Tag edit").performScrollTo().performClick()
    }

    private fun createDirectionOrganizingState(): TransactionsUiState =
        TransactionsUiState(
            categoryDirection = TransactionDirection.EXPENSE,
            categories =
                listOf(
                    FinanceCategory("food", "Food", TransactionDirection.EXPENSE, false),
                    FinanceCategory("tax", "Tax - expense", TransactionDirection.EXPENSE, false),
                    FinanceCategory("salary", "Salary", TransactionDirection.INCOME, false),
                    FinanceCategory("retired", "Retired", TransactionDirection.EXPENSE, true),
                ),
            tags =
                listOf(
                    FinanceTag("lunch", "Lunch", "food", "Food", false),
                    FinanceTag("bonus", "Bonus", "salary", "Salary", false),
                    FinanceTag("archived-food", "Old meal", "retired", "Retired", true),
                    FinanceTag("independent", "Reusable", null, null, false),
                    FinanceTag("suffix-tag", "Tax - income", null, null, false),
                ),
        )

    private fun verifyExpenseTagDirection(): Unit {
        composeRule.onNodeWithTag("tag-direction-EXPENSE").assertIsSelected()
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag("tag-row-lunch"))
        composeRule.onNodeWithTag("tag-row-lunch").assertIsDisplayed()
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag("tag-row-archived-food"))
        composeRule.onNodeWithTag("tag-row-archived-food").assertIsDisplayed()
        composeRule.onNodeWithText("Retired Category (Archived) \u00B7 Archived").assertIsDisplayed()
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag("tag-row-independent"))
        composeRule.onNodeWithTag("tag-row-independent").assertIsDisplayed()
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasText("Tax - income"))
        composeRule.onNodeWithText("Tax - income").assertIsDisplayed()
        composeRule.onAllNodesWithText("Tax - income \u00B7 expense").assertCountEquals(0)
        composeRule.onNodeWithTag("tag-row-bonus").assertDoesNotExist()
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag("tag-category-food"))
        composeRule.onNodeWithTag("tag-category-food").assertIsDisplayed()
        composeRule.onAllNodesWithText("Food Category \u00B7 expense").assertCountEquals(0)
    }

    private fun verifyIncomeTagDirection(): Unit {
        composeRule.onNodeWithTag("tag-direction-INCOME").assertIsSelected()
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag("tag-row-bonus"))
        composeRule.onNodeWithTag("tag-row-bonus").assertIsDisplayed()
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag("tag-row-independent"))
        composeRule.onNodeWithTag("tag-row-independent").assertIsDisplayed()
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasText("Tax - income"))
        composeRule.onNodeWithText("Tax - income").assertIsDisplayed()
        composeRule.onNodeWithTag("tag-row-lunch").assertDoesNotExist()
        composeRule.onNodeWithTag("tag-row-archived-food").assertDoesNotExist()
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag("tag-association-independent"))
        composeRule.onNodeWithTag("tag-association-independent").assertIsDisplayed()
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag("tag-category-salary"))
        composeRule.onNodeWithTag("tag-category-salary").assertIsDisplayed()
        composeRule.onAllNodesWithTag("tag-category-food").assertCountEquals(0)
    }

    private fun assertTagCategorySelected(categoryId: String): Unit {
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag("tag-category-$categoryId"))
        composeRule.onNodeWithTag("tag-category-$categoryId").assertIsSelected()
    }

    private fun verifyIndependentTagVisible(name: String): Unit {
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag("tag-row-independent"))
        composeRule.onNodeWithTag("tag-row-independent").assertIsDisplayed()
        composeRule.onNodeWithText(name).assertIsDisplayed()
    }

    private fun verifyArchivedIndependentTagVisible(name: String): Unit {
        verifyIndependentTagVisible(name)
        composeRule.onNodeWithText("Independent \u00B7 Archived").assertIsDisplayed()
    }

    private fun mountClassificationScreen(state: TransactionsUiState): Unit {
        composeRule.setContent {
            val currentDensity: Density = LocalDensity.current
            val screenState: MutableState<TransactionsUiState> = remember { mutableStateOf(state) }
            val actions: OrganizerActions = createInteractiveOrganizerActions(screenState)
            CompositionLocalProvider(LocalDensity provides Density(currentDensity.density, 2f)) {
                ToshlolTheme {
                    CategoryTagScreen(
                        state = screenState.value,
                        actions = actions.copy(clearError = { clearTestError(screenState) }),
                        onOpenDrawer = {},
                    )
                }
            }
        }
    }

    private fun createInteractiveOrganizerActions(screenState: MutableState<TransactionsUiState>): OrganizerActions {
        val baseActions: OrganizerActions = createNoOpOrganizerActions()
        return baseActions.copy(
            categories =
                baseActions.categories.copy(directionChanged = { direction: TransactionDirection ->
                    screenState.value = screenState.value.copy(categoryDirection = direction)
                }, archive = { categoryId: String -> archiveTestCategory(screenState, categoryId) }),
            tags =
                baseActions.tags.copy(
                    nameChanged = { name: String -> screenState.value = screenState.value.copy(tagName = name) },
                    categoryChanged = { categoryId: String? -> screenState.value = screenState.value.copy(tagCategoryId = categoryId) },
                    save = { saveTestTag(screenState) },
                    edit = { tag: FinanceTag -> editTestTag(screenState, tag) },
                    cancelEditing = { cancelTestTagEditing(screenState) },
                    archive = { tagId: String -> archiveTestTag(screenState, tagId) },
                ),
        )
    }

    private fun saveTestTag(screenState: MutableState<TransactionsUiState>): Unit {
        val currentState: TransactionsUiState = screenState.value
        val savedTag: FinanceTag =
            FinanceTag(
                id = currentState.editingTagId ?: "created-tag",
                name = currentState.tagName,
                categoryId = currentState.tagCategoryId,
                categoryName =
                    currentState.categories
                        .firstOrNull { category: FinanceCategory ->
                            category.id == currentState.tagCategoryId
                        }?.name,
                archived = false,
            )
        screenState.value =
            currentState.copy(
                tags = currentState.tags.filterNot { tag: FinanceTag -> tag.id == savedTag.id } + savedTag,
                editingTagId = null,
                tagName = "",
                tagCategoryId = null,
            )
    }

    private fun editTestTag(
        screenState: MutableState<TransactionsUiState>,
        tag: FinanceTag,
    ): Unit {
        screenState.value = screenState.value.copy(editingTagId = tag.id, tagName = tag.name, tagCategoryId = tag.categoryId)
    }

    private fun cancelTestTagEditing(screenState: MutableState<TransactionsUiState>): Unit {
        screenState.value = screenState.value.copy(editingTagId = null, tagName = "", tagCategoryId = null)
    }

    private fun archiveTestTag(
        screenState: MutableState<TransactionsUiState>,
        tagId: String,
    ): Unit {
        screenState.value =
            screenState.value.copy(
                tags = screenState.value.tags.map { tag: FinanceTag -> if (tag.id == tagId) tag.copy(archived = true) else tag },
            )
    }

    private fun archiveTestCategory(
        screenState: MutableState<TransactionsUiState>,
        categoryId: String,
    ): Unit {
        screenState.value =
            screenState.value.copy(
                categories =
                    screenState.value.categories.map { category: FinanceCategory ->
                        if (category.id == categoryId) category.copy(archived = true) else category
                    },
            )
    }

    private fun clearTestError(screenState: MutableState<TransactionsUiState>): Unit {
        screenState.value = screenState.value.copy(error = null)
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
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasText("Past medical \u00b7 Archived"))
        composeRule.onNodeWithTag("category-row-retired").assertIsDisplayed()
        composeRule.onNodeWithTag("edit-category-retired").assertHasClickAction()
        composeRule.onNodeWithTag("archive-category-retired").assertDoesNotExist()
        captureClassification("categories-archived-large-font.png")
    }

    private fun verifyLargeTagControls(): Unit {
        composeRule
            .onNodeWithTag("tag-direction-EXPENSE")
            .performScrollTo()
            .assertIsSelected()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("tag-direction-INCOME").performScrollTo().assertHasClickAction()
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasText("Independent"))
        composeRule.onNodeWithTag("tag-association-independent").assertIsSelected()
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasText("Old label"))
        composeRule.onNodeWithTag("tag-row-old-tag").assertIsDisplayed()
        composeRule.onNodeWithTag("edit-tag-old-tag").assertHasClickAction()
        composeRule.onNodeWithTag("archive-tag-old-tag").assertDoesNotExist()
        captureClassification("tags-archived-large-font.png")
    }

    private fun selectTagDirection(direction: TransactionDirection): Unit {
        val directionTag: String = "tag-direction-${direction.name}"
        composeRule.onNodeWithTag("category-tag-list").performScrollToNode(hasTestTag(directionTag))
        composeRule.onNodeWithTag(directionTag).performClick().assertIsSelected()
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
                    typeChanged = {},
                    newOpeningBalanceChanged = {},
                    newOpeningDateChanged = {},
                    create = {},
                    archive = {},
                ),
        )

    private fun captureClassification(fileName: String): Unit =
        saveTestScreenshot("ui-reference-refresh-11", fileName, composeRule.onNodeWithTag("classification-screen"))
}
