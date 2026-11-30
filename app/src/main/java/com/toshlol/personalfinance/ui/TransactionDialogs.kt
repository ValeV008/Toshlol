package com.toshlol.personalfinance.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.toshlol.personalfinance.data.Account
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.ui.viewmodel.TransactionsUiState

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
    state.pendingDeleteId?.let {
        AlertDialog(
            onDismissRequest = actions.delete.cancelDelete,
            title = { Text("Delete transaction?") },
            text = { Text("This transaction will be permanently deleted.") },
            confirmButton = { Button(onClick = actions.delete.confirmDelete) { Text("Delete") } },
            dismissButton = { TextButton(onClick = actions.delete.cancelDelete) { Text("Cancel") } },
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
                        modifier = Modifier.testTag("transaction-cancel"),
                    ) { Text("‹", color = accent, fontSize = 28.sp) }
                    Text(
                        if (state.editingId ==
                            null
                        ) {
                            "New ${state.direction.name.lowercase().replaceFirstChar(Char::uppercase)}"
                        } else {
                            "Edit ${state.direction.name.lowercase().replaceFirstChar(Char::uppercase)}"
                        },
                        color = Color(0xFF33343A),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TextButton(onClick = actions.save, enabled = !state.isSaving, modifier = Modifier.testTag("transaction-save")) {
                        Text("✓", color = accent, fontSize = 25.sp)
                    }
                }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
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
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        TransactionFieldRow(
                            "Category",
                            state.categories
                                .firstOrNull {
                                    it.id == state.categoryId
                                }?.name ?: "None",
                            accent,
                        ) { actions.openPicker("Category") }
                        TransactionFieldRow(
                            "Tags",
                            if (state.tagIds.isEmpty()) {
                                "None"
                            } else {
                                state.tags
                                    .filter {
                                        it.id in state.tagIds
                                    }.joinToString { it.name }
                            },
                            accent,
                        ) { actions.openPicker("Tags") }
                        TransactionFieldRow(
                            "Account",
                            state.accounts.firstOrNull { it.id == state.transactionAccountId }?.name ?: "Choose an Account",
                            accent,
                        ) { actions.openPicker("Account") }
                        TransactionFieldRow("Date", state.date, accent) { actions.openPicker("Date") }
                    }
                    TextButton(onClick = { actions.openPicker("Note") }, modifier = Modifier.testTag("transaction-open-note")) {
                        Text("Aa  ${state.note.ifBlank { "Add a note" }}", color = Color(0xFF696A6E))
                    }
                    state.error?.let { Text(it, color = Color(0xFFB3261E), modifier = Modifier.testTag("transaction-validation-error")) }
                }
                AmountKeypad(state.amount, state.currency, actions.amountChanged)
            }
        }
        if (state.transactionPicker != null && state.transactionPicker != "Date") {
            TransactionPickerSheet(state, state.transactionPicker, actions)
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
private fun TransactionFieldRow(
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(
                Color(0xFFFFFCFA),
            ).clickable(onClick = onClick)
            .heightIn(min = 58.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("•", color = accent, modifier = Modifier.width(28.dp), style = MaterialTheme.typography.titleLarge)
        Text(label, Modifier.weight(1f), color = Color(0xFF44454A), style = MaterialTheme.typography.bodyLarge)
        Text(value, color = Color(0xFF77787C), style = MaterialTheme.typography.bodyMedium)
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
    val initialMillis: Long =
        remember(state.date) {
            java.time.LocalDate
                .parse(state.date)
                .atStartOfDay(java.time.ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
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
    val charcoal: Color = Color(0xFF292B2F)
    Dialog(onDismissRequest = actions.close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            color = charcoal,
        ) {
            Column(Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                        .testTag("transfer-form"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (state.editingTransferId == null) "New Transfer" else "Edit Transfer",
                            Modifier.weight(1f),
                            color = Color.White,
                        )
                        state.editingTransferId?.let { id ->
                            TextButton(onClick = { actions.delete(id) }, modifier = Modifier.testTag("transfer-delete")) {
                                Text("Delete", color = Color.White)
                            }
                        }
                    }
                    Text("Amount", color = Color.White, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${state.currency} ${state.amount.ifBlank { "0.00" }}",
                        Modifier.fillMaxWidth().semantics { contentDescription = "Amount" }.testTag("transfer-amount"),
                        color = Color.White,
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    TransactionDateField(state.date, actions.dateChanged)
                    Text("Source Account", color = Color.White, style = MaterialTheme.typography.titleSmall)
                    state.accounts.filterNot { it.isArchived }.forEach { account ->
                        TransferAccountChoice(
                            accountName = account.name,
                            accountRole = "Source",
                            isSelected = state.transferSourceAccountId == account.id,
                            testTag = "transfer-source-${account.id}",
                            onSelected = { actions.sourceChanged(account.id) },
                        )
                    }
                    Text("Destination Account", color = Color.White, style = MaterialTheme.typography.titleSmall)
                    state.accounts.filterNot { it.isArchived }.forEach { account ->
                        TransferAccountChoice(
                            accountName = account.name,
                            accountRole = "Destination",
                            isSelected = state.transferDestinationAccountId == account.id,
                            testTag = "transfer-destination-${account.id}",
                            onSelected = { actions.destinationChanged(account.id) },
                        )
                    }
                    state.error?.let { Text(it, color = Color(0xFFFF8A80)) }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(onClick = actions.close, modifier = Modifier.weight(1f).testTag("transfer-cancel")) {
                        Text("Cancel")
                    }
                    Button(onClick = actions.save, modifier = Modifier.weight(1f).testTag("transfer-save")) {
                        Text("Save")
                    }
                }
                AmountKeypad(state.amount, state.currency, actions.amountChanged)
            }
        }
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
        Text(accountName, color = Color.White)
    }
}
