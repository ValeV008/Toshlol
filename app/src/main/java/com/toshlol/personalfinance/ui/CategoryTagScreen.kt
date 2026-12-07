@file:Suppress("ktlint:standard:no-unit-return")

package com.toshlol.personalfinance.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.toshlol.personalfinance.data.FinanceCategory
import com.toshlol.personalfinance.data.FinanceTag
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.ui.viewmodel.TransactionsUiState

private val classificationPage: Color = Color(0xFFF7F7F2)
private val classificationLabelSeparator: String = "\u00B7"
private val classificationPadding: Dp = 16.dp
private val classificationSpacing: Dp = 8.dp
private val classificationMinimumTouchHeight: Dp = 48.dp
private val classificationDirectionOptionWidth: Dp = 132.dp

private enum class ClassificationTab(
    val label: String,
    val emptyMessage: String,
) {
    CATEGORIES("Categories", "No Categories yet."),
    TAGS("Tags", "No Tags yet."),
}

private enum class ClassificationArchiveType {
    CATEGORY,
    TAG,
}

@Composable
fun CategoryTagScreen(
    state: TransactionsUiState,
    actions: OrganizerActions,
    onOpenDrawer: () -> Unit,
): Unit {
    var tab: ClassificationTab by rememberSaveable { mutableStateOf(ClassificationTab.CATEGORIES) }
    var pendingArchive: PendingClassificationArchive? by remember { mutableStateOf(null) }
    BackHandler { actions.close() }
    Column(Modifier.fillMaxSize().background(classificationPage).testTag("classification-screen")) {
        ShowPersonalFinanceTopNavigation("Categories & Tags", onOpenDrawer, onBack = actions.close, enabled = !state.isSaving)
        RenderClassificationTabs(tab, enabled = !state.isSaving) { selected: ClassificationTab ->
            if (selected != tab) {
                actions.clearError()
                tab = selected
            }
        }
        key(tab) {
            RenderClassificationList(
                state,
                actions.copy(
                    categories =
                        actions.categories.copy(archive = { id: String ->
                            pendingArchive =
                                PendingClassificationArchive(ClassificationArchiveType.CATEGORY, id)
                        }),
                    tags =
                        actions.tags.copy(archive = { id: String ->
                            pendingArchive = PendingClassificationArchive(ClassificationArchiveType.TAG, id)
                        }),
                ),
                tab,
                Modifier.weight(1f),
            )
        }
        state.error?.let { error: String ->
            Text(
                error,
                Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(classificationPadding)
                    .testTag("classification-error")
                    .semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
    pendingArchive?.let { pending: PendingClassificationArchive ->
        val itemName: String? =
            when (pending.type) {
                ClassificationArchiveType.CATEGORY -> state.categories.firstOrNull { it.id == pending.id && !it.archived }?.name
                ClassificationArchiveType.TAG -> state.tags.firstOrNull { it.id == pending.id && !it.archived }?.name
            }
        if (itemName == null) {
            pendingArchive = null
        } else {
            ConfirmArchiveDialog(
                itemName = itemName,
                onDismiss = { pendingArchive = null },
                onConfirm = {
                    pendingArchive = null
                    when (pending.type) {
                        ClassificationArchiveType.CATEGORY -> actions.categories.archive(pending.id)
                        ClassificationArchiveType.TAG -> actions.tags.archive(pending.id)
                    }
                },
            )
        }
    }
}

private data class PendingClassificationArchive(
    val type: ClassificationArchiveType,
    val id: String,
)

@Composable
private fun RenderClassificationTabs(
    tab: ClassificationTab,
    enabled: Boolean,
    onSelect: (ClassificationTab) -> Unit,
): Unit {
    TabRow(selectedTabIndex = tab.ordinal, containerColor = NavigationBlue, contentColor = Color.White) {
        ClassificationTab.entries.forEach { entry: ClassificationTab ->
            Tab(
                selected = entry == tab,
                onClick = { onSelect(entry) },
                enabled = enabled,
                text = { Text(entry.label) },
                selectedContentColor = Color.White,
                unselectedContentColor = Color.White,
                modifier = Modifier.heightIn(min = classificationMinimumTouchHeight).testTag("classification-tab-${entry.label}"),
            )
        }
    }
}

@Composable
private fun RenderClassificationList(
    state: TransactionsUiState,
    actions: OrganizerActions,
    tab: ClassificationTab,
    modifier: Modifier,
): Unit {
    val listState: LazyListState = rememberLazyListState()
    val editedId: String? = if (tab == ClassificationTab.CATEGORIES) state.editingCategoryId else state.editingTagId
    LaunchedEffect(editedId) { if (editedId != null) listState.scrollToItem(0) }
    LazyColumn(
        modifier.fillMaxWidth().testTag("category-tag-list"),
        state = listState,
        contentPadding = PaddingValues(vertical = classificationSpacing),
        verticalArrangement = Arrangement.spacedBy(classificationSpacing),
    ) {
        when (tab) {
            ClassificationTab.CATEGORIES -> {
                val visibleCategories: List<FinanceCategory> =
                    state.categories.filter { category: FinanceCategory -> category.direction == state.categoryDirection }
                item { renderCategoryEditorCard(state, actions.categories) }
                if (visibleCategories.isEmpty()) item { RenderEmptyClassification(getEmptyCategoryMessage(state)) }
                items(visibleCategories, key = FinanceCategory::id) { category: FinanceCategory ->
                    renderCategoryRow(category, actions.categories, isEnabled = !state.isSaving)
                }
            }
            ClassificationTab.TAGS -> {
                val visibleTags: List<FinanceTag> =
                    state.tags.filter { tag: FinanceTag ->
                        tag.categoryId == null ||
                            state.categories.any { category: FinanceCategory ->
                                category.id == tag.categoryId && category.direction == state.categoryDirection
                            }
                    }
                item {
                    RenderDirectionControl(
                        selectedDirection = state.categoryDirection,
                        isEnabled = !state.isSaving,
                        testTagPrefix = "tag-direction",
                        onSelect = actions.categories.directionChanged,
                    )
                }
                item { renderTagEditorCard(state, actions.tags) }
                if (visibleTags.isEmpty()) item { RenderEmptyClassification(getEmptyTagMessage(state)) }
                items(visibleTags, key = FinanceTag::id) { tag: FinanceTag ->
                    renderTagRow(tag, state.categories, actions.tags, isEnabled = !state.isSaving)
                }
            }
        }
    }
}

private fun getEmptyCategoryMessage(state: TransactionsUiState): String =
    if (state.categories.isEmpty()) {
        ClassificationTab.CATEGORIES.emptyMessage
    } else {
        "No ${getDirectionLabel(state.categoryDirection)} Categories yet."
    }

private fun getEmptyTagMessage(state: TransactionsUiState): String =
    if (state.tags.isEmpty()) {
        ClassificationTab.TAGS.emptyMessage
    } else {
        "No ${getDirectionLabel(state.categoryDirection)} Tags yet."
    }

private fun getDirectionLabel(direction: TransactionDirection): String = direction.name.lowercase().replaceFirstChar(Char::uppercase)

@Composable
private fun RenderEmptyClassification(message: String): Unit {
    Text(
        message,
        modifier = Modifier.fillMaxWidth().background(Color.White).padding(classificationPadding),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun renderCategoryEditorCard(
    state: TransactionsUiState,
    actions: CategoryActions,
): Unit {
    val keyboardController: SoftwareKeyboardController? = LocalSoftwareKeyboardController.current
    val isEditing: Boolean = state.editingCategoryId != null
    Card(
        Modifier.fillMaxWidth().testTag("category-editor"),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RectangleShape,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(classificationPadding),
            verticalArrangement = Arrangement.spacedBy(classificationSpacing),
        ) {
            Text(
                if (isEditing) "Edit Category" else "New Category",
                style = MaterialTheme.typography.titleLarge,
                modifier =
                    Modifier
                        .semantics {
                            heading()
                        },
            )
            OutlinedTextField(
                value = state.categoryName,
                onValueChange = actions.nameChanged,
                label = { Text("Category name") },
                singleLine = true,
                enabled = !state.isSaving,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
                colors = getClassificationInputColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            RenderDirectionControl(
                selectedDirection = state.categoryDirection,
                isEnabled = !isEditing && !state.isSaving,
                testTagPrefix = "category-direction",
                onSelect = actions.directionChanged,
            )
            RenderClassificationEditorActions(
                saveLabel = if (isEditing) "Save category" else "Add category",
                cancelLabel = if (isEditing) "Cancel Category edit" else null,
                isEnabled = !state.isSaving,
                save = actions.save,
                cancel = actions.cancelEditing,
            )
        }
    }
}

@Composable
private fun renderCategoryRow(
    category: FinanceCategory,
    actions: CategoryActions,
    isEnabled: Boolean,
): Unit {
    Card(
        Modifier.fillMaxWidth().testTag("category-row-${category.id}").semantics {
            stateDescription = if (category.archived) "Archived" else "Active"
        },
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RectangleShape,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = classificationPadding, vertical = classificationSpacing),
        ) {
            Text(
                "${category.name}${if (category.archived) " $classificationLabelSeparator Archived" else ""}",
                style = MaterialTheme.typography.titleMedium,
            )
            RenderClassificationRowActions(
                recordTag = "category-${category.id}",
                isEnabled = isEnabled,
                edit = { actions.edit(category) },
                archive = if (category.archived) null else ({ actions.archive(category.id) }),
            )
        }
    }
}

@Composable
private fun renderTagEditorCard(
    state: TransactionsUiState,
    actions: TagActions,
): Unit {
    val keyboardController: SoftwareKeyboardController? = LocalSoftwareKeyboardController.current
    val isEditing: Boolean = state.editingTagId != null
    val availableCategories: List<FinanceCategory> =
        state.categories.filter { category: FinanceCategory ->
            (category.direction == state.categoryDirection && !category.archived) ||
                (isEditing && category.id == state.tagCategoryId)
        }
    Card(
        Modifier.fillMaxWidth().testTag("tag-editor"),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RectangleShape,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(classificationPadding),
            verticalArrangement = Arrangement.spacedBy(classificationSpacing),
        ) {
            Text(
                if (isEditing) "Edit Tag" else "New Tag",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            OutlinedTextField(
                value = state.tagName,
                onValueChange = actions.nameChanged,
                label = { Text("Tag name") },
                singleLine = true,
                enabled = !state.isSaving,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
                colors = getClassificationInputColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Category association", style = MaterialTheme.typography.titleMedium)
            renderClassificationRadioChoice(
                label = "Independent",
                isSelected = state.tagCategoryId == null,
                onSelected = { actions.categoryChanged(null) },
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth().testTag("tag-association-independent"),
            )
            availableCategories.forEach { category: FinanceCategory ->
                renderClassificationRadioChoice(
                    label = describeCategoryAssociation(category),
                    isSelected = state.tagCategoryId == category.id,
                    onSelected = { actions.categoryChanged(category.id) },
                    enabled = !state.isSaving,
                    modifier = Modifier.fillMaxWidth().testTag("tag-category-${category.id}"),
                )
            }
            RenderClassificationEditorActions(
                saveLabel = if (isEditing) "Save tag" else "Add tag",
                cancelLabel = if (isEditing) "Cancel Tag edit" else null,
                isEnabled = !state.isSaving,
                save = actions.save,
                cancel = actions.cancelEditing,
            )
        }
    }
}

@Composable
private fun renderTagRow(
    tag: FinanceTag,
    categories: List<FinanceCategory>,
    actions: TagActions,
    isEnabled: Boolean,
): Unit {
    val category: FinanceCategory? = categories.firstOrNull { candidate: FinanceCategory -> candidate.id == tag.categoryId }
    val association: String =
        category?.let(::describeCategoryAssociation)
            ?: if (tag.categoryId == null) "Independent" else "${tag.categoryName ?: "Unknown"} Category"
    Card(
        Modifier.fillMaxWidth().testTag("tag-row-${tag.id}").semantics {
            stateDescription = if (tag.archived) "Archived" else "Active"
        },
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RectangleShape,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = classificationPadding, vertical = classificationSpacing),
        ) {
            Text(tag.name, style = MaterialTheme.typography.titleMedium)
            Text(
                "$association${if (tag.archived) " $classificationLabelSeparator Archived" else ""}",
                style = MaterialTheme.typography.bodyMedium,
            )
            RenderClassificationRowActions(
                recordTag = "tag-${tag.id}",
                isEnabled = isEnabled,
                edit = { actions.edit(tag) },
                archive = if (tag.archived) null else ({ actions.archive(tag.id) }),
            )
        }
    }
}

@Composable
private fun RenderClassificationEditorActions(
    saveLabel: String,
    cancelLabel: String?,
    isEnabled: Boolean,
    save: () -> Unit,
    cancel: () -> Unit,
): Unit {
    val keyboard: SoftwareKeyboardController? = LocalSoftwareKeyboardController.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(classificationSpacing)) {
        Button(
            onClick = {
                keyboard?.hide()
                save()
            },
            enabled = isEnabled,
            colors = ButtonDefaults.buttonColors(containerColor = NavigationBlue, contentColor = Color.White),
            modifier = Modifier.weight(1f).heightIn(min = classificationMinimumTouchHeight),
        ) { Text(saveLabel) }
        if (cancelLabel != null) {
            OutlinedButton(
                onClick = {
                    keyboard?.hide()
                    cancel()
                },
                enabled = isEnabled,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NavigationBlue),
                modifier = Modifier.weight(1f).heightIn(min = classificationMinimumTouchHeight),
            ) { Text(cancelLabel) }
        }
    }
}

@Composable
private fun RenderClassificationRowActions(
    recordTag: String,
    isEnabled: Boolean,
    edit: () -> Unit,
    archive: (() -> Unit)?,
): Unit {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(
            onClick = edit,
            enabled = isEnabled,
            colors = ButtonDefaults.textButtonColors(contentColor = NavigationBlue),
            modifier = Modifier.heightIn(min = classificationMinimumTouchHeight).testTag("edit-$recordTag"),
        ) { Text(if (archive == null) "Rename archived" else "Rename") }
        if (archive != null) {
            TextButton(
                onClick = archive,
                enabled = isEnabled,
                colors = ButtonDefaults.textButtonColors(contentColor = NavigationBlue),
                modifier = Modifier.heightIn(min = classificationMinimumTouchHeight).testTag("archive-$recordTag"),
            ) { Text("Archive") }
        }
    }
}

@Composable
private fun getClassificationInputColors(): TextFieldColors =
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = NavigationBlue,
        focusedLabelColor = NavigationBlue,
        cursorColor = NavigationBlue,
    )

private fun describeCategoryAssociation(category: FinanceCategory): String {
    val archiveLabel: String = if (category.archived) " (Archived)" else ""
    return "${category.name} Category$archiveLabel"
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun RenderDirectionControl(
    selectedDirection: TransactionDirection,
    isEnabled: Boolean,
    testTagPrefix: String,
    onSelect: (TransactionDirection) -> Unit,
): Unit {
    Column(Modifier.fillMaxWidth().padding(horizontal = classificationPadding, vertical = classificationSpacing)) {
        Text("Direction", style = MaterialTheme.typography.titleMedium)
        FlowRow(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(classificationSpacing),
        ) {
            TransactionDirection.entries.forEach { direction: TransactionDirection ->
                renderClassificationRadioChoice(
                    label = getDirectionLabel(direction),
                    isSelected = selectedDirection == direction,
                    onSelected = { onSelect(direction) },
                    enabled = isEnabled,
                    modifier =
                        Modifier
                            .widthIn(min = classificationDirectionOptionWidth)
                            .testTag("$testTagPrefix-${direction.name}"),
                )
            }
        }
    }
}

@Composable
private fun renderClassificationRadioChoice(
    label: String,
    isSelected: Boolean,
    onSelected: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
): Unit {
    Row(
        modifier
            .heightIn(min = classificationMinimumTouchHeight)
            .selectable(selected = isSelected, enabled = enabled, role = Role.RadioButton, onClick = onSelected)
            .padding(horizontal = classificationSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = isSelected,
            onClick = null,
            enabled = enabled,
            colors = RadioButtonDefaults.colors(selectedColor = NavigationBlue),
        )
        Text(label, modifier = Modifier.padding(start = classificationSpacing))
    }
}
