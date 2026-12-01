package com.toshlol.personalfinance.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.toshlol.personalfinance.R
import com.toshlol.personalfinance.data.Account
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.ui.viewmodel.SplitEditField
import com.toshlol.personalfinance.ui.viewmodel.TransactionsUiState
import com.toshlol.personalfinance.ui.viewmodel.TransferAccountEndpoint
import com.toshlol.personalfinance.ui.viewmodel.TransferPicker
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

data class TransactionFormActions(
    val close: () -> Unit = {},
    val discard: () -> Unit = {},
    val cancelDiscard: () -> Unit = {},
    val openPicker: (String) -> Unit = {},
    val closePicker: () -> Unit = {},
    val closeNote: () -> Unit = {},
    val amountChanged: (String) -> Unit,
    val dateChanged: (String) -> Unit,
    val noteChanged: (String) -> Unit,
    val save: () -> Unit,
    val categoryChanged: (String?) -> Unit,
    val tagToggled: (String) -> Unit,
    val accountChanged: (String) -> Unit,
)

data class TransactionDeleteActions(
    val cancelDelete: () -> Unit,
    val confirmDelete: () -> Unit,
)

data class TransactionDialogActions(
    val form: TransactionFormActions,
    val delete: TransactionDeleteActions,
)

data class TransferFormActions(
    val close: () -> Unit,
    val openPicker: (TransferPicker) -> Unit,
    val closePicker: () -> Unit,
    val save: () -> Unit,
    val amountChanged: (String) -> Unit,
    val dateChanged: (String) -> Unit,
    val sourceChanged: (String) -> Unit,
    val destinationChanged: (String) -> Unit,
    val delete: (String) -> Unit,
    val cancelDelete: () -> Unit,
    val confirmDelete: () -> Unit,
)

@Composable
@Suppress("ktlint:standard:no-unit-return")
fun TransactionDialogs(
    state: TransactionsUiState,
    actions: TransactionDialogActions,
): Unit {
    val keyboardController: SoftwareKeyboardController? = LocalSoftwareKeyboardController.current
    LaunchedEffect(state.isFormVisible) { if (!state.isFormVisible) keyboardController?.hide() }
    if (state.isFormVisible) TransactionEntryDialog(state, actions.form)
    state.pendingDelete?.let { transaction ->
        val isPart: Boolean = transaction.splitGroupId != null
        AlertDialog(
            onDismissRequest = actions.delete.cancelDelete,
            title = { Text(if (isPart) "Delete split part?" else "Delete transaction?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isPart) {
                            "Only this part will be deleted. The other parts will be kept."
                        } else {
                            "This transaction will be permanently deleted."
                        },
                    )
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = { Button(onClick = actions.delete.confirmDelete, enabled = !state.isSaving) { Text("Delete") } },
            dismissButton = { TextButton(onClick = actions.delete.cancelDelete, enabled = !state.isSaving) { Text("Cancel") } },
        )
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun TransactionEntryDialog(
    state: TransactionsUiState,
    actions: TransactionFormActions,
): Unit {
    val accent: Color = if (state.direction == TransactionDirection.EXPENSE) Color(0xFFB72F50) else Color(0xFF23824F)
    val surfaceColor: Color = Color(0xFFFFFCFA)
    val isSplitPart: Boolean = state.editingSplitPart != null
    val isUnsplit: Boolean = state.unsplitDraft != null
    val usesReferenceRows: Boolean = isSplitPart || isUnsplit
    BackHandler(
        state.isFormVisible && state.transactionPicker == null && !state.isNoteEditorVisible && !state.isDiscardConfirmationVisible,
    ) {
        actions.close()
    }
    Dialog(onDismissRequest = actions.close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), color = Color(0xFFF6F4F1)) {
            Column(Modifier.fillMaxSize().testTag("transaction-form")) {
                Row(
                    Modifier.fillMaxWidth().background(surfaceColor).padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(
                        onClick = actions.close,
                        enabled = !state.isSaving,
                        modifier = Modifier.testTag("transaction-cancel").semantics { contentDescription = "Cancel" },
                    ) { Text(if (usesReferenceRows) "×" else "‹", color = accent, fontSize = 28.sp) }
                    val directionName: String =
                        state.direction.name
                            .lowercase()
                            .replaceFirstChar(Char::uppercase)
                    Text(
                        when {
                            isUnsplit -> "Unsplit ${directionName.lowercase()}"
                            isSplitPart -> "Edit ${directionName.lowercase()} part"
                            state.editingId != null -> "Edit $directionName"
                            else -> "New $directionName"
                        },
                        modifier = Modifier.weight(1f, fill = false),
                        color = Color(0xFF33343A),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TextButton(
                        onClick = actions.save,
                        enabled = !state.isSaving,
                        modifier = Modifier.testTag("transaction-save").semantics { contentDescription = "Save" },
                    ) {
                        Text("✓", color = accent, fontSize = 25.sp)
                    }
                }
                if (usesReferenceRows && state.splitEditErrorField == null) ShowTransactionValidationError(state.error)
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = if (usesReferenceRows) 0.dp else 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (usesReferenceRows) {
                        if (LocalDensity.current.fontScale < 1.2f) Spacer(Modifier.height(84.dp))
                        val onAmountClick: (() -> Unit)? = if (isSplitPart && !state.isSaving) ({ actions.openPicker("Amount") }) else null
                        ShowReferenceEditorAmount(state, accent, onAmountClick)
                        if (state.splitEditErrorField == SplitEditField.AMOUNT) ShowTransactionValidationError(state.error)
                    } else {
                        Text(
                            if (state.direction == TransactionDirection.EXPENSE) "Expense" else "Income",
                            Modifier.fillMaxWidth().testTag("transaction-direction-label"),
                            color = accent,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(surfaceColor, RoundedCornerShape(12.dp))
                                .clickable { }
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                state.currency,
                                Modifier
                                    .padding(
                                        end = 12.dp,
                                    ).background(Color(0xFFECE9E6), RoundedCornerShape(30.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                color = Color(0xFF6F7074),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                state.amount.ifBlank { "0.00" },
                                Modifier.semantics { contentDescription = "Amount" }.testTag("transaction-amount"),
                                color = accent,
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    ShowTransactionFields(state, accent, actions.openPicker)
                    TextButton(
                        onClick = { actions.openPicker("Note") },
                        enabled = !state.isSaving,
                        modifier = Modifier.testTag("transaction-open-note").padding(horizontal = if (usesReferenceRows) 18.dp else 0.dp),
                    ) {
                        Text("Aa  ${state.note.ifBlank { "Add a note" }}", color = Color(0xFF696A6E))
                    }
                    if (!usesReferenceRows) ShowTransactionValidationError(state.error)
                }
                if (!usesReferenceRows) AmountKeypad(state.amount, state.currency, actions.amountChanged)
            }
        }
        when (val picker: String? = state.transactionPicker) {
            "Amount" ->
                ShowTransactionAmountSheet(
                    "${state.currency} ${state.amount}",
                    state.amount,
                    state.currency,
                    accent,
                    actions.amountChanged,
                    actions.closePicker,
                )
            null, "Date" -> Unit
            else -> TransactionPickerSheet(state, picker, actions)
        }
        if (state.isNoteEditorVisible) TransactionNoteSheet(state, actions)
    }
    if (state.transactionPicker == "Date") {
        TransactionCalendarDialog(state, actions)
    }
    if (state.isDiscardConfirmationVisible) {
        AlertDialog(
            onDismissRequest = actions.cancelDiscard,
            title = { Text("Discard changes?") },
            text = { Text("Your changes have not been saved.") },
            confirmButton = {
                TextButton(
                    onClick = actions.discard,
                    modifier = Modifier.testTag("transaction-discard-confirm"),
                ) { Text("Discard") }
            },
            dismissButton = {
                TextButton(
                    onClick = actions.cancelDiscard,
                    modifier = Modifier.testTag("transaction-discard-cancel"),
                ) { Text("Keep editing") }
            },
        )
    }
}

@Composable
private fun ShowReferenceEditorAmount(
    state: TransactionsUiState,
    accent: Color,
    onClick: (() -> Unit)?,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = "Amount" }
            .testTag("transaction-amount")
            .padding(horizontal = 18.dp, vertical = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            state.amount,
            modifier = Modifier.weight(1f, fill = false),
            color = Color(0xFF171717),
            fontSize = 48.sp,
        )
        Text(
            state.currency,
            Modifier.border(2.dp, Color(0xFF171717), CircleShape).padding(14.dp),
            color = accent,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun ShowTransactionAmountSheet(
    title: String,
    amount: String,
    currency: String,
    accent: Color,
    onAmountChanged: (String) -> Unit,
    onClose: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Text(title, Modifier.padding(20.dp), style = MaterialTheme.typography.titleLarge)
        AmountKeypad(amount, currency, onAmountChanged)
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Done", color = accent) }
    }
}

@Composable
private fun ShowTransactionFields(
    state: TransactionsUiState,
    accent: Color,
    openPicker: (String) -> Unit,
) {
    val isUnsplit: Boolean = state.unsplitDraft != null
    val referenceDirection: TransactionDirection? = state.direction.takeIf { state.editingSplitPart != null || isUnsplit }
    val category: String = state.categories.firstOrNull { it.id == state.categoryId }?.name ?: "None"
    val tags: String =
        state.tags
            .filter { it.id in state.tagIds }
            .joinToString { it.name }
            .ifEmpty { "None" }
    val accountId: String? = state.unsplitDraft?.expectedContext?.accountId ?: state.transactionAccountId
    val account: String = state.accounts.firstOrNull { it.id == accountId }?.name ?: "Choose an Account"
    val fields: List<Pair<TransactionField, String>> =
        listOf(
            TransactionField.Category to category,
            TransactionField.Tags to tags,
            TransactionField.Account to account,
            TransactionField.Date to state.date,
        )
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        fields.forEach { (field, value) ->
            val canOpen: Boolean = !state.isSaving && (!isUnsplit || field.canEditInUnsplit)
            val onClick: (() -> Unit)? = if (canOpen) ({ openPicker(field.name) }) else null
            TransactionFieldRow(field, value, accent, referenceDirection, onClick)
            if (referenceDirection != null && field.errorField != null && field.errorField == state.splitEditErrorField) {
                ShowTransactionValidationError(state.error)
            }
        }
        if (state.editingSplitPart != null) {
            Text(
                "Account and date changes apply to all parts of this split.",
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun ShowTransactionValidationError(message: String?) {
    if (message == null) return
    Text(
        message,
        color = Color(0xFFB3261E),
        modifier =
            Modifier.padding(horizontal = 18.dp).testTag("transaction-validation-error").semantics {
                liveRegion = LiveRegionMode.Polite
            },
    )
}

private enum class TransactionField(
    val icon: Int,
    val expenseColor: Color,
    val incomeColor: Color,
    val errorField: SplitEditField? = null,
    val canEditInUnsplit: Boolean = false,
) {
    Category(R.drawable.ic_transaction_category, Color(0xFFAA514D), Color(0xFF487B56), canEditInUnsplit = true),
    Tags(R.drawable.ic_transaction_tag, Color(0xFFA53E49), Color(0xFF36734C), canEditInUnsplit = true),
    Account(R.drawable.ic_transaction_account, Color(0xFF9C2E50), Color(0xFF246542), SplitEditField.ACCOUNT),
    Date(R.drawable.ic_transaction_date, Color(0xFF851945), Color(0xFF195538), SplitEditField.DATE),
}

@Composable
private fun TransactionFieldRow(
    field: TransactionField,
    value: String,
    accent: Color,
    referenceDirection: TransactionDirection?,
    onClick: (() -> Unit)?,
) {
    val background: Color =
        when (referenceDirection) {
            TransactionDirection.EXPENSE -> field.expenseColor
            TransactionDirection.INCOME -> field.incomeColor
            null -> Color(0xFFFFFCFA)
        }
    val usesColoredRows: Boolean = referenceDirection != null
    Row(
        Modifier
            .fillMaxWidth()
            .background(
                background,
            ).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 58.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (usesColoredRows) {
            Icon(painterResource(field.icon), contentDescription = null, modifier = Modifier.padding(end = 16.dp), tint = Color.White)
        } else {
            Text("•", color = accent, modifier = Modifier.width(28.dp), style = MaterialTheme.typography.titleLarge)
        }
        Text(
            field.name,
            Modifier.weight(1f),
            color = if (usesColoredRows) Color.White else Color(0xFF44454A),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            value,
            modifier = if (usesColoredRows) Modifier.weight(1f, fill = false) else Modifier,
            color = if (usesColoredRows) Color.White else Color(0xFF77787C),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
@OptIn(ExperimentalMaterial3Api::class)
internal fun TransactionPickerSheet(
    state: TransactionsUiState,
    picker: String,
    actions: TransactionFormActions,
): Unit {
    val accent: Color = if (state.direction == TransactionDirection.EXPENSE) Color(0xFFB72F50) else Color(0xFF23824F)
    ModalBottomSheet(onDismissRequest = actions.closePicker) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(
                    max = 560.dp,
                ).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .testTag("transaction-${picker.lowercase()}-picker"),
        ) {
            Text(picker, color = accent, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(vertical = 8.dp))
            when (picker) {
                "Category" -> {
                    TextButton(
                        onClick = {
                            actions.categoryChanged(null)
                            actions.closePicker()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("None") }
                    state.categories
                        .filter { it.direction == state.direction && (!it.archived || it.id == state.categoryId) }
                        .forEach { category ->
                            TextButton(
                                onClick = {
                                    actions.categoryChanged(category.id)
                                    actions.closePicker()
                                },
                                modifier = Modifier.fillMaxWidth().testTag("transaction-category-${category.id}"),
                            ) {
                                Text(
                                    category.name + if (category.archived) " (Archived)" else "",
                                    color =
                                        if (state.categoryId ==
                                            category.id
                                        ) {
                                            accent
                                        } else {
                                            Color(0xFF44454A)
                                        },
                                )
                            }
                        }
                }
                "Tags" -> {
                    state.tags.filter { !it.archived || it.id in state.tagIds }.forEach { tag ->
                        val categoryArchived: Boolean = state.categories.firstOrNull { it.id == tag.categoryId }?.archived == true
                        val canAssign: Boolean =
                            (tag.categoryId == null || tag.categoryId == state.categoryId) && (!categoryArchived || tag.id in state.tagIds)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(
                                    min = 48.dp,
                                ).toggleable(tag.id in state.tagIds, enabled = canAssign, role = Role.Checkbox, onValueChange = {
                                    actions.tagToggled(tag.id)
                                })
                                .testTag("transaction-tag-${tag.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(tag.id in state.tagIds, onCheckedChange = null, enabled = canAssign)
                            Text(tag.name + if (tag.archived) " (Archived)" else "", color = Color(0xFF44454A))
                        }
                    }
                    TextButton(onClick = actions.closePicker, modifier = Modifier.fillMaxWidth()) { Text("Done", color = accent) }
                }
                "Account" ->
                    state.accounts.filterNot(Account::isArchived).forEach { account ->
                        TextButton(onClick = {
                            actions.accountChanged(account.id)
                            actions.closePicker()
                        }, modifier = Modifier.fillMaxWidth().testTag("transaction-account-${account.id}")) {
                            Text(
                                (
                                    if (state.transactionAccountId ==
                                        account.id
                                    ) {
                                        "✓  "
                                    } else {
                                        ""
                                    }
                                ) + account.name,
                                color =
                                    if (state.transactionAccountId ==
                                        account.id
                                    ) {
                                        accent
                                    } else {
                                        Color(0xFF44454A)
                                    },
                            )
                        }
                    }
                "Date" -> Unit
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun TransactionCalendarDialog(
    state: TransactionsUiState,
    actions: TransactionFormActions,
) {
    val accent: Color = if (state.direction == TransactionDirection.EXPENSE) Color(0xFFB72F50) else Color(0xFF23824F)
    val selectedDate: LocalDate? =
        remember(state.date) { runCatching { LocalDate.parse(state.date) }.getOrNull()?.takeIf { it.year in CalendarDisplayYears } }
    val defaultYears: IntRange = DatePickerDefaults.YearRange
    val calendarYears: IntRange =
        selectedDate?.let { minOf(it.year, defaultYears.first)..maxOf(it.year, defaultYears.last) } ?: defaultYears
    val pickerState =
        rememberDatePickerState(
            initialSelectedDateMillis = selectedDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
            yearRange = calendarYears,
        )
    DatePickerDialog(
        onDismissRequest = actions.closePicker,
        confirmButton = {
            TextButton(
                onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        actions.dateChanged(
                            java.time.Instant
                                .ofEpochMilli(millis)
                                .atZone(java.time.ZoneOffset.UTC)
                                .toLocalDate()
                                .toString(),
                        )
                    }
                    actions.closePicker()
                },
                modifier = Modifier.testTag("transaction-calendar-done"),
            ) { Text("Done", color = accent) }
        },
        dismissButton = {
            TextButton(onClick = actions.closePicker, modifier = Modifier.testTag("transaction-calendar-cancel")) { Text("Cancel") }
        },
    ) {
        DatePicker(pickerState, modifier = Modifier.testTag("transaction-calendar"))
    }
}

private val CalendarDisplayYears: IntRange = 1..9999

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun TransactionNoteSheet(
    state: TransactionsUiState,
    actions: TransactionFormActions,
) {
    val accent: Color = if (state.direction == TransactionDirection.EXPENSE) Color(0xFFB72F50) else Color(0xFF23824F)
    ModalBottomSheet(onDismissRequest = actions.closeNote) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).testTag("transaction-note-editor")) {
            Text("Note", color = accent, style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                state.note,
                actions.noteChanged,
                label = { Text("Note (optional)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
            )
            TextButton(onClick = actions.closeNote, modifier = Modifier.align(Alignment.End)) { Text("Done", color = accent) }
        }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun CategoryChoice(
    label: String,
    isSelected: Boolean,
    onSelected: () -> Unit,
): Unit {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
            selected = isSelected,
            role = Role.RadioButton,
            onClick = onSelected,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = isSelected, onClick = null)
        Text(label, color = Color.White)
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
fun AmountKeypad(
    amount: String,
    currency: String,
    onAmountChanged: (String) -> Unit,
): Unit {
    val fractionDigits: Int =
        runCatching {
            java.util.Currency
                .getInstance(
                    currency,
                ).defaultFractionDigits
                .coerceAtLeast(0)
        }.getOrDefault(2)
    val currentMinor: Long = amount.toBigDecimalOrNull()?.movePointRight(fractionDigits)?.toLong() ?: 0L
    val keys: List<String> = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "C")
    Column(
        Modifier.fillMaxWidth().background(Color(0xFFF1EFEC)).padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        keys.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    Card(
                        Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clickable {
                                val nextMinor: Long =
                                    when (key) {
                                        "C" -> 0L
                                        "⌫" -> currentMinor / 10L
                                        else ->
                                            if (currentMinor >
                                                (Long.MAX_VALUE - key.toLong()) / 10L
                                            ) {
                                                currentMinor
                                            } else {
                                                currentMinor * 10L + key.toLong()
                                            }
                                    }
                                onAmountChanged(
                                    java.math.BigDecimal
                                        .valueOf(nextMinor, fractionDigits)
                                        .toPlainString(),
                                )
                            }.testTag("amount-key-$key"),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFCFA)),
                    ) {
                        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(key, color = Color(0xFF414348), fontSize = 20.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
fun TransactionDateField(
    value: String,
    onValueChange: (String) -> Unit,
): Unit {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text("Date (YYYY-MM-DD)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("transaction-date"),
        colors =
            OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = Color(0xFFFFD23F),
                focusedBorderColor = Color(0xFFFFD23F),
                unfocusedBorderColor = Color(0xFFCFD1D5),
                focusedLabelColor = Color(0xFFFFD23F),
                unfocusedLabelColor = Color(0xFFCFD1D5),
            ),
    )
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
fun TransferEntryDialogs(
    state: TransactionsUiState,
    actions: TransferFormActions,
): Unit {
    val keyboardController: SoftwareKeyboardController? = LocalSoftwareKeyboardController.current
    LaunchedEffect(state.isTransferFormVisible) { if (!state.isTransferFormVisible) keyboardController?.hide() }
    if (state.isTransferFormVisible) TransferEntryDialog(state, actions)
    if (state.pendingTransferDeleteId != null) {
        AlertDialog(
            onDismissRequest = actions.cancelDelete,
            title = { Text("Delete Transfer?") },
            text = { Text("This Transfer will be permanently deleted.") },
            confirmButton = {
                Button(onClick = actions.confirmDelete, modifier = Modifier.testTag("confirm-transfer-delete")) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = actions.cancelDelete, modifier = Modifier.testTag("cancel-transfer-delete")) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun TransferEntryDialog(
    state: TransactionsUiState,
    actions: TransferFormActions,
): Unit {
    BackHandler(state.isTransferFormVisible && state.transferPicker == null) { actions.close() }
    Dialog(onDismissRequest = actions.close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            color = Color(0xFFF6F4F1),
        ) {
            Column(Modifier.fillMaxSize().testTag("transfer-form")) {
                RenderTransferFormHeader(state, actions)
                RenderTransferFormContent(state, actions)
                AmountKeypad(state.amount, state.currency, actions.amountChanged)
            }
        }
        ShowTransferPickerDialog(state, actions)
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun RenderTransferFormHeader(
    state: TransactionsUiState,
    actions: TransferFormActions,
): Unit {
    val accent: Color = Color(0xFF2D66B1)
    Row(
        Modifier.fillMaxWidth().background(Color(0xFFFFFCFA)).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        TextButton(onClick = actions.close, modifier = Modifier.testTag("transfer-cancel").semantics { contentDescription = "Cancel" }) {
            Text("‹", color = accent, fontSize = 30.sp)
        }
        Text(
            if (state.editingTransferId == null) "New Transfer" else "Edit Transfer",
            Modifier.weight(1f, fill = false),
            color = Color(0xFF33343A),
            style = MaterialTheme.typography.titleMedium,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            state.editingTransferId?.let { id ->
                TextButton(onClick = { actions.delete(id) }, modifier = Modifier.testTag("transfer-delete")) {
                    Text("Delete", color = Color(0xFF62666D))
                }
            }
            TextButton(onClick = actions.save, modifier = Modifier.testTag("transfer-save").semantics { contentDescription = "Save" }) {
                Text("✓", color = accent, fontSize = 25.sp)
            }
        }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun ColumnScope.RenderTransferFormContent(
    state: TransactionsUiState,
    actions: TransferFormActions,
): Unit {
    Column(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .testTag("transfer-form-content"),
    ) {
        RenderTransferAmountHeader(state)
        RenderTransferFieldRow(
            TransferFieldRowState(
                label = "From Account",
                value = state.accounts.firstOrNull { it.id == state.transferSourceAccountId }?.name ?: "Choose Account",
                testTag = "transfer-from-account",
                onClick = { actions.openPicker(TransferPicker.FROM_ACCOUNT) },
            ),
        )
        RenderTransferFieldRow(
            TransferFieldRowState(
                label = "To Account",
                value = state.accounts.firstOrNull { it.id == state.transferDestinationAccountId }?.name ?: "Choose Account",
                testTag = "transfer-to-account",
                onClick = { actions.openPicker(TransferPicker.TO_ACCOUNT) },
            ),
        )
        RenderTransferFieldRow(TransferFieldRowState("Date", state.date, "transfer-date") { actions.openPicker(TransferPicker.DATE) })
        state.error?.let { Text(it, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp), color = Color(0xFFB3261E)) }
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun RenderTransferAmountHeader(state: TransactionsUiState): Unit {
    val accent: Color = Color(0xFF2D66B1)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 30.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            state.amount.ifBlank { "0.00" },
            Modifier
                .weight(1f)
                .semantics { contentDescription = "Amount ${state.amount.ifBlank { "0.00" }} ${state.currency}" }
                .testTag("transfer-amount"),
            color = Color(0xFF171717),
            fontSize = 48.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            state.currency,
            Modifier.border(2.dp, accent, CircleShape).padding(14.dp),
            color = accent,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun ShowTransferPickerDialog(
    state: TransactionsUiState,
    actions: TransferFormActions,
): Unit {
    when (state.transferPicker) {
        TransferPicker.FROM_ACCOUNT ->
            ShowTransferAccountPicker(
                state,
                TransferAccountEndpoint.FROM,
                TransferAccountPickerActions(actions.sourceChanged, actions.closePicker),
            )
        TransferPicker.TO_ACCOUNT ->
            ShowTransferAccountPicker(
                state,
                TransferAccountEndpoint.TO,
                TransferAccountPickerActions(actions.destinationChanged, actions.closePicker),
            )
        TransferPicker.DATE -> ShowTransferCalendarDialog(state, actions.dateChanged, actions.closePicker)
        null -> Unit
    }
}

private data class TransferFieldRowState(
    val label: String,
    val value: String,
    val testTag: String,
    val onClick: () -> Unit,
)

private data class TransferAccountPickerActions(
    val select: (String) -> Unit,
    val close: () -> Unit,
)

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun RenderTransferFieldRow(state: TransferFieldRowState): Unit {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 1.dp)
            .background(Color.White)
            .clickable(onClick = state.onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 18.dp)
            .testTag(state.testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("•", Modifier.padding(end = 16.dp), color = Color(0xFF416EA9), fontSize = 24.sp)
        Text(state.label, Modifier.weight(1f), color = Color(0xFF44454A), style = MaterialTheme.typography.bodyLarge)
        Text(state.value, color = Color(0xFF77787C), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("ktlint:standard:no-unit-return")
private fun ShowTransferAccountPicker(
    state: TransactionsUiState,
    endpoint: TransferAccountEndpoint,
    actions: TransferAccountPickerActions,
): Unit {
    val selectedAccountId: String? =
        when (endpoint) {
            TransferAccountEndpoint.FROM -> state.transferSourceAccountId
            TransferAccountEndpoint.TO -> state.transferDestinationAccountId
        }
    ModalBottomSheet(onDismissRequest = actions.close) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .testTag(endpoint.pickerTag),
        ) {
            Text("${endpoint.label} Account", color = Color(0xFF2D66B1), style = MaterialTheme.typography.titleLarge)
            state.accounts.filterNot { it.isArchived }.forEach { account ->
                TransferAccountChoice(
                    accountName = account.name,
                    accountRole = endpoint.label,
                    isSelected = selectedAccountId == account.id,
                    testTag = "${endpoint.accountTagPrefix}-${account.id}",
                    onSelected = { actions.select(account.id) },
                )
            }
            TextButton(onClick = actions.close, modifier = Modifier.fillMaxWidth().testTag("transfer-picker-done")) { Text("Done") }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("ktlint:standard:no-unit-return")
private fun ShowTransferCalendarDialog(
    state: TransactionsUiState,
    onDateChanged: (String) -> Unit,
    onClose: () -> Unit,
): Unit {
    val accent: Color = Color(0xFF2D66B1)
    val selectedDate: LocalDate? =
        remember(state.date) { runCatching { LocalDate.parse(state.date) }.getOrNull()?.takeIf { it.year in CalendarDisplayYears } }
    val defaultYears: IntRange = DatePickerDefaults.YearRange
    val calendarYears: IntRange =
        selectedDate?.let { minOf(it.year, defaultYears.first)..maxOf(it.year, defaultYears.last) } ?: defaultYears
    val pickerState: DatePickerState =
        rememberDatePickerState(
            initialSelectedDateMillis = selectedDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
            yearRange = calendarYears,
        )
    DatePickerDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton(
                onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        onDateChanged(
                            Instant
                                .ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toString(),
                        )
                    }
                    onClose()
                },
                modifier = Modifier.testTag("transfer-calendar-done"),
            ) { Text("Done", color = Color(0xFF2D66B1)) }
        },
        dismissButton = {
            TextButton(
                onClick = onClose,
                modifier = Modifier.testTag("transfer-calendar-cancel"),
            ) { Text("Cancel", color = Color(0xFF2D66B1)) }
        },
    ) {
        DatePicker(
            pickerState,
            modifier = Modifier.testTag("transfer-calendar"),
            colors =
                DatePickerDefaults.colors(
                    containerColor = Color.White,
                    selectedDayContainerColor = accent,
                    selectedDayContentColor = Color.White,
                    selectedYearContainerColor = accent,
                    selectedYearContentColor = Color.White,
                    todayDateBorderColor = accent,
                    todayContentColor = accent,
                ),
        )
    }
}

@Composable
@Suppress("ktlint:standard:no-unit-return")
private fun TransferAccountChoice(
    accountName: String,
    accountRole: String,
    isSelected: Boolean,
    testTag: String,
    onSelected: () -> Unit,
): Unit {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onSelected)
            .semantics { contentDescription = "$accountRole Account $accountName" }
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = isSelected, onClick = null)
        Text(accountName, color = Color(0xFF44454A))
    }
}
