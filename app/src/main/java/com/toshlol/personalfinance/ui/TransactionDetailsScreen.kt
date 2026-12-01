package com.toshlol.personalfinance.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toshlol.personalfinance.R
import com.toshlol.personalfinance.data.FinanceCategory
import com.toshlol.personalfinance.data.FinanceTag
import com.toshlol.personalfinance.data.FinanceTransaction
import com.toshlol.personalfinance.data.TransactionDirection
import com.toshlol.personalfinance.data.sumSplitAmounts
import java.time.LocalDate

data class TransactionDetailsActions(
    val back: () -> Unit,
    val edit: (FinanceTransaction) -> Unit,
    val delete: (String) -> Unit,
    val split: (FinanceTransaction) -> Unit = {},
    val unsplit: (FinanceTransaction) -> Unit = {},
    val openRelated: (FinanceTransaction) -> Unit = {},
)

@Composable
@Suppress("ktlint:standard:no-unit-return")
fun TransactionDetailsScreen(
    transaction: FinanceTransaction,
    currency: String,
    categories: List<FinanceCategory>,
    tags: List<FinanceTag>,
    actions: TransactionDetailsActions,
    relatedParts: List<FinanceTransaction> = emptyList(),
    canModify: Boolean = true,
): Unit {
    val scrollState: ScrollState = remember(transaction.id) { ScrollState(0) }
    val isExpense: Boolean = transaction.direction == TransactionDirection.EXPENSE
    val actionColor: Color = if (isExpense) ExpenseActionColor else IncomeActionColor
    val directionName: String = if (isExpense) "Expense" else "Income"
    val categoryName: String? = formatTransactionCategory(transaction, categories)
    val tagNames: String? = formatTransactionTags(transaction, tags).takeIf { it.isNotEmpty() }?.joinToString()
    val dateText: String = LocalDate.ofEpochDay(transaction.date).toString()
    Surface(color = Color(0xFFF7F7F2), modifier = Modifier.fillMaxSize().testTag("transaction-details-screen")) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = actions.back) {
                    Text(
                        "\u2039",
                        fontSize = 34.sp,
                        color = DetailGray,
                        modifier = Modifier.semantics { contentDescription = "Back" },
                    )
                }
                Text(
                    "$directionName details",
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    color = DetailGray,
                )
                if (canModify && transaction.splitGroupId != null) {
                    IconButton(onClick = { actions.delete(transaction.id) }, modifier = Modifier.testTag("transaction-details-delete")) {
                        Icon(painterResource(R.drawable.ic_transaction_delete), contentDescription = "Delete split part", tint = DetailGray)
                    }
                    IconButton(onClick = { actions.edit(transaction) }, modifier = Modifier.testTag("transaction-details-edit")) {
                        Icon(painterResource(R.drawable.ic_transaction_edit), contentDescription = "Edit split part", tint = DetailGray)
                    }
                } else if (canModify) {
                    TextButton(onClick = { actions.delete(transaction.id) }, modifier = Modifier.testTag("transaction-details-delete")) {
                        Text("Delete", color = DetailGray)
                    }
                    TextButton(onClick = { actions.edit(transaction) }, modifier = Modifier.testTag("transaction-details-edit")) {
                        Text("Edit", color = DetailGray)
                    }
                }
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .testTag("transaction-details"),
            ) {
                Spacer(Modifier.height(if (transaction.splitGroupId == null) 112.dp else 12.dp))
                Text(
                    "$currency ${formatMoney(transaction.amountMinor, currency)}",
                    color = Color(0xFF171717),
                    fontSize = 64.sp,
                    lineHeight = 72.sp,
                    modifier = Modifier.fillMaxWidth().testTag("transaction-detail-amount").semantics { heading() },
                )
                Spacer(Modifier.height(if (transaction.splitGroupId == null) 88.dp else 32.dp))
                TransactionMetadataRow("Category", "\u25C7", categoryName)
                TransactionMetadataRow("Tags", "\u25C6", tagNames)
                TransactionMetadataRow("Account", "\u25A4", transaction.accountName)
                TransactionMetadataRow("Date", "\u25A3", dateText)
                Spacer(Modifier.height(if (transaction.splitGroupId == null) 54.dp else 12.dp))
                TransactionMetadataRow("Note", "Aa", transaction.note)
                if (transaction.splitGroupId == null && canModify) {
                    TextButton(onClick = { actions.split(transaction) }, modifier = Modifier.fillMaxWidth().testTag("transaction-split")) {
                        Text("Split", color = actionColor)
                    }
                } else if (transaction.splitGroupId != null) {
                    Text(
                        "Part of split ${directionName.lowercase()} \u00B7 total $currency ${formatMoney(
                            sumSplitAmounts(relatedParts, FinanceTransaction::amountMinor),
                            currency,
                        )}",
                        Modifier
                            .fillMaxWidth()
                            .background(SplitSectionBackground)
                            .padding(vertical = 20.dp)
                            .testTag("split-combined-total"),
                        color = DetailGray,
                    )
                    relatedParts.forEach { part: FinanceTransaction ->
                        TextButton(
                            onClick = { actions.openRelated(part) },
                            modifier = Modifier.fillMaxWidth().testTag("related-part-${part.id}"),
                        ) {
                            TransactionSplitMarker()
                            Column(Modifier.weight(1f).padding(12.dp)) {
                                Text(formatTransactionCategory(part, categories) ?: "Uncategorized", color = Color(0xFF222222))
                                val relatedTags: List<String> = formatTransactionTags(part, tags)
                                if (relatedTags.isNotEmpty()) Text(relatedTags.joinToString(), color = DetailGray)
                                part.note?.let { Text(it, color = DetailGray) }
                            }
                            Text(
                                "$currency ${formatMoney(part.amountMinor, currency)}",
                                color = actionColor,
                            )
                        }
                    }
                    if (canModify) {
                        TextButton(
                            onClick = { actions.unsplit(transaction) },
                            modifier = Modifier.fillMaxWidth().background(SplitSectionBackground).testTag("transaction-unsplit"),
                        ) {
                            Text("Unsplit", color = actionColor)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionMetadataRow(
    label: String,
    icon: String,
    value: String?,
) {
    if (value.isNullOrBlank()) return
    Row(
        Modifier.fillMaxWidth().padding(vertical = 16.dp).semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Text(
            icon,
            color = IconGray,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { contentDescription = label },
        )
        Text(
            value,
            color = Color(0xFF202020),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.testTag("transaction-detail-$label"),
        )
    }
}

private val DetailGray: Color = Color(0xFF858585)
private val IconGray: Color = Color(0xFFB0B0B0)
private val ExpenseActionColor: Color = Color(0xFFB72F50)
private val IncomeActionColor: Color = Color(0xFF23824F)
private val SplitSectionBackground: Color = Color(0xFFEDEDE6)
