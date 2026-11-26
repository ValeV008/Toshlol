package com.toshlol.personalfinance.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.toshlol.personalfinance.data.TransactionDirection

private val ExpenseActionColor: Color = Color(0xFFBE625F)
private val IncomeActionColor: Color = Color(0xFF559C7A)
private val TransferActionColor: Color = Color(0xFF7A858C)

@Composable
@Suppress("ktlint:standard:no-unit-return")
internal fun ReferenceQuickActions(
    create: (TransactionDirection) -> Unit,
    createTransfer: () -> Unit,
    isStacked: Boolean,
): Unit {
    val modifier = Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 10.dp, vertical = 8.dp)
    if (isStacked) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ReferenceActionButton("Add expense", ExpenseActionColor, { create(TransactionDirection.EXPENSE) }, Modifier.fillMaxWidth())
            ReferenceActionButton("Add income", IncomeActionColor, { create(TransactionDirection.INCOME) }, Modifier.fillMaxWidth())
            ReferenceActionButton("Transfer money", TransferActionColor, createTransfer, Modifier.fillMaxWidth())
        }
        return
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ReferenceActionButton("Add expense", ExpenseActionColor, { create(TransactionDirection.EXPENSE) }, Modifier.weight(1f))
        ReferenceActionButton("Add income", IncomeActionColor, { create(TransactionDirection.INCOME) }, Modifier.weight(1f))
        ReferenceActionButton("Transfer money", TransferActionColor, createTransfer, Modifier.weight(1f))
    }
}

@Composable
private fun ReferenceActionButton(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
    ) { Text(label) }
}
