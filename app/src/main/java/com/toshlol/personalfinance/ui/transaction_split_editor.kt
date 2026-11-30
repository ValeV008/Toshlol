@file:Suppress("ktlint:standard:filename", "ktlint:standard:no-unit-return")

package com.toshlol.personalfinance.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.toshlol.personalfinance.data.FinanceTransaction
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.data.filterCompatibleTagIds
import com.toshlol.personalfinance.ui.viewmodel.SplitPartUiState
import com.toshlol.personalfinance.ui.viewmodel.TransactionsUiState
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Currency

data class TransactionSplitActions(
    val begin: (FinanceTransaction) -> Unit = {},
    val changePart: (Int, SplitPartUiState) -> Unit = { _, _ -> },
    val addPart: () -> Unit = {},
    val removePart: (Int) -> Unit = {},
    val save: () -> Unit = {},
)

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun TransactionSplitEditor(
    state: TransactionsUiState,
    actions: TransactionSplitActions,
    form: TransactionFormActions,
): Unit {
    val original: FinanceTransaction = state.splitOriginal ?: return
    val isExpense: Boolean = original.direction == TransactionDirection.EXPENSE
    val accent: Color = if (isExpense) Color(0xFFB72F50) else Color(0xFF23824F)
    var selectedIndex: Int by rememberSaveable { mutableIntStateOf(0) }
    var picker: String? by rememberSaveable { mutableStateOf(null) }
    BackHandler {
        if (!state.isSaving) {
            if (picker != null) picker = null else form.close()
        }
    }
    Dialog(onDismissRequest = { if (!state.isSaving) form.close() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), color = Color(0xFFEDEDE6)) {
            Column(Modifier.fillMaxSize().testTag("transaction-split-form")) {
                Row(
                    Modifier.fillMaxWidth().background(Color(0xFFFAFAF5)).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = form.close,
                        enabled = !state.isSaving,
                        modifier =
                            Modifier.semantics {
                                contentDescription =
                                    "Cancel split"
                            },
                    ) {
                        Text("\u00D7", color = Color.Gray, fontSize = 32.sp)
                    }
                    Text("Split", Modifier.weight(1f), color = Color.Gray, style = MaterialTheme.typography.headlineSmall)
                    TextButton(
                        onClick = actions.save,
                        enabled = !state.isSaving,
                        modifier =
                            Modifier.testTag("split-save").semantics {
                                contentDescription =
                                    "Save split"
                            },
                    ) {
                        Text("\u2713", color = accent, fontSize = 28.sp)
                    }
                }
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).testTag("split-parts"),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    SplitSharedField("\u25A4", original.accountName)
                    SplitSharedField("\u25A3", LocalDate.ofEpochDay(original.date).format(DateTimeFormatter.ofPattern("EEE, MMMM d, uuuu")))
                    Row(
                        Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                    ) {
                        TransactionSplitMarker()
                        Text("Split into", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    }
                    state.splitParts.forEachIndexed { index: Int, part: SplitPartUiState ->
                        SplitPartCard(index, part, state, isExpense, accent, { field ->
                            selectedIndex = index
                            picker = field
                        }, { actions.removePart(index) })
                    }
                    TextButton(
                        onClick = actions.addPart,
                        enabled = !state.isSaving,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("split-add-part"),
                    ) {
                        Text("Add part", color = accent)
                    }
                    Text(
                        formatSplitRemaining(original.amountMinor, state),
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp).testTag("split-remaining"),
                        color = Color(0xFF333333),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    state.error?.let { message: String ->
                        Text(message, Modifier.padding(20.dp).testTag("split-error"), color = Color(0xFFB3261E))
                    }
                }
            }
        }
        val part: SplitPartUiState? = state.splitParts.getOrNull(selectedIndex)
        if (picker != null && part != null) {
            val pickerState: TransactionsUiState =
                state.copy(
                    direction = original.direction,
                    amount = part.amount,
                    categoryId = part.categoryId,
                    tagIds = part.tagIds,
                    note = part.note,
                )
            val partActions: TransactionFormActions =
                TransactionFormActions(
                    closePicker = { picker = null },
                    closeNote = { picker = null },
                    amountChanged = { actions.changePart(selectedIndex, part.copy(amount = it)) },
                    dateChanged = {},
                    noteChanged = { actions.changePart(selectedIndex, part.copy(note = it)) },
                    save = {},
                    categoryChanged = { categoryId ->
                        val compatibleTags: Set<String> = filterCompatibleTagIds(part.tagIds, state.tags, categoryId)
                        actions.changePart(selectedIndex, part.copy(categoryId = categoryId, tagIds = compatibleTags))
                    },
                    tagToggled = { id ->
                        actions.changePart(
                            selectedIndex,
                            part.copy(
                                tagIds =
                                    if (id in
                                        part.tagIds
                                    ) {
                                        part.tagIds - id
                                    } else {
                                        part.tagIds + id
                                    },
                            ),
                        )
                    },
                    accountChanged = {},
                )
            when (picker) {
                "Amount" ->
                    ModalBottomSheet(
                        onDismissRequest = { picker = null },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    ) {
                        Text(
                            "Part ${selectedIndex + 1} amount \u00B7 ${state.currency} ${part.amount.ifBlank { "0.00" }}",
                            Modifier.padding(20.dp),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        AmountKeypad(part.amount, state.currency, partActions.amountChanged)
                        TextButton(onClick = { picker = null }, modifier = Modifier.fillMaxWidth()) { Text("Done", color = accent) }
                    }
                "Note" -> TransactionNoteSheet(pickerState, partActions)
                else -> TransactionPickerSheet(pickerState, requireNotNull(picker), partActions)
            }
        }
    }
    if (state.isDiscardConfirmationVisible) {
        AlertDialog(
            onDismissRequest = form.cancelDiscard,
            title = { Text("Discard changes?") },
            text = { Text("Your split has not been saved.") },
            confirmButton = { TextButton(onClick = form.discard) { Text("Discard") } },
            dismissButton = { TextButton(onClick = form.cancelDiscard) { Text("Keep editing") } },
        )
    }
}

@Composable
private fun SplitSharedField(
    icon: String,
    value: String,
): Unit {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Text(icon, color = Color(0xFFAFAFAF), fontSize = 26.sp)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun SplitPartCard(
    index: Int,
    part: SplitPartUiState,
    state: TransactionsUiState,
    isExpense: Boolean,
    accent: Color,
    open: (String) -> Unit,
    remove: () -> Unit,
): Unit {
    Surface(Modifier.fillMaxWidth().padding(horizontal = 8.dp).testTag("split-part-$index"), shadowElevation = 2.dp, color = Color.White) {
        Column {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Part ${index + 1}", Modifier.weight(1f), color = Color.Gray)
                TextButton(
                    onClick = remove,
                    enabled = !state.isSaving,
                    modifier =
                        Modifier.semantics {
                            contentDescription =
                                "Remove part ${index + 1}"
                        },
                ) { Text("\u00D7", color = Color.Gray) }
            }
            SplitCardField(
                "Amount",
                if (part.amount.isBlank()) "Set amount" else "${state.currency} ${part.amount}",
                Color.White,
                accent,
                index,
                open,
            )
            SplitCardField(
                "Category",
                state.categories
                    .firstOrNull {
                        it.id == part.categoryId
                    }?.name ?: "None",
                if (isExpense) Color(0xFFE67E78) else Color(0xFF77B88C),
                Color.White,
                index,
                open,
            )
            SplitCardField(
                "Tags",
                state.tags
                    .filter {
                        it.id in part.tagIds
                    }.joinToString { it.name }
                    .ifBlank { "None" },
                if (isExpense) {
                    Color(
                        0xFFC7505B,
                    )
                } else {
                    Color(0xFF368653)
                },
                Color.White,
                index,
                open,
            )
            TextButton(
                onClick = { open("Note") },
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("split-part-$index-note"),
            ) {
                Text("Aa  ${part.note.ifBlank { "Add a note" }}", color = Color.Gray)
            }
        }
    }
}

@Composable
private fun SplitCardField(
    label: String,
    value: String,
    background: Color,
    foreground: Color,
    index: Int,
    open: (String) -> Unit,
): Unit {
    Row(
        Modifier
            .fillMaxWidth()
            .background(background)
            .clickable {
                open(label)
            }.heightIn(
                min = 52.dp,
            ).padding(
                horizontal = 18.dp,
                vertical = 10.dp,
            ).testTag(
                "split-part-$index-${label.lowercase()}",
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(if (label == "Amount") "\u25C9" else "\u25C7", color = foreground, fontSize = 22.sp)
        Text(label, Modifier.weight(1f), color = if (label == "Amount") Color(0xFF333333) else foreground)
        Text(value, Modifier.weight(1.2f), color = foreground)
    }
}

private fun formatSplitRemaining(
    originalMinor: Long,
    state: TransactionsUiState,
): String {
    val digits: Int = Currency.getInstance(state.currency).defaultFractionDigits.coerceAtLeast(0)
    val total: BigDecimal =
        state.splitParts.fold(BigDecimal.ZERO) { sum, part ->
            sum +
                (part.amount.toBigDecimalOrNull() ?: BigDecimal.ZERO)
        }
    val remaining: BigDecimal = BigDecimal.valueOf(originalMinor, digits) - total
    return "${state.currency} ${remaining.toPlainString()} remaining from total ${formatMoney(originalMinor, state.currency)}"
}

@Composable
fun TransactionSplitMarker(): Unit {
    Canvas(Modifier.size(20.dp).semantics { contentDescription = "Transaction split part" }) {
        val path: Path =
            Path().apply {
                moveTo(size.width / 2, size.height)
                cubicTo(size.width / 2, size.height / 2, size.width / 3, size.height / 8, 0f, 0f)
                moveTo(size.width / 2, size.height)
                cubicTo(size.width / 2, size.height / 2, size.width * 2 / 3, size.height / 8, size.width, 0f)
            }
        drawPath(path, Color(0xFFB0B0B0), style = Stroke(width = 1.4.dp.toPx()))
    }
}
