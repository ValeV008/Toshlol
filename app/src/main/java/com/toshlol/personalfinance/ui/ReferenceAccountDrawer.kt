package com.toshlol.personalfinance.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.toshlol.personalfinance.data.Account
import com.toshlol.personalfinance.ui.viewmodel.TransactionsUiState
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ReferenceAccountDrawerActions(
    val close: () -> Unit,
    val monthChanged: (String) -> Unit,
    val accountToggled: (String) -> Unit,
    val allAccountsToggled: () -> Unit,
)

@Composable
@Suppress("ktlint:standard:no-unit-return")
fun ReferenceAccountDrawer(
    state: TransactionsUiState,
    actions: ReferenceAccountDrawerActions,
): Unit {
    BackHandler { actions.close() }
    val activeAccounts: List<Account> = state.accounts.filterNot(Account::isArchived)
    val areAllAccountsSelected: Boolean = activeAccounts.isNotEmpty() && activeAccounts.all { it.id in state.selectedOverviewAccountIds }
    val selectedMonth: YearMonth = parseSelectedMonth(state.selectedMonth)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.CenterEnd) {
        Column(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.86f)
                .shadow(12.dp)
                .background(Color.White)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Accounts", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                TextButton(
                    onClick = actions.close,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("account-drawer-close"),
                ) { Text("Close") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { actions.monthChanged(selectedMonth.minusMonths(1).toString()) },
                    modifier =
                        Modifier.heightIn(min = 48.dp).testTag("account-drawer-previous-month").semantics {
                            contentDescription =
                                "Previous month"
                        },
                ) { Text("‹") }
                Text(
                    selectedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(
                    onClick = { actions.monthChanged(selectedMonth.plusMonths(1).toString()) },
                    modifier =
                        Modifier.heightIn(min = 48.dp).testTag("account-drawer-next-month").semantics {
                            contentDescription =
                                "Next month"
                        },
                ) { Text("›") }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("All accounts", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Switch(
                    checked = areAllAccountsSelected,
                    onCheckedChange = { actions.allAccountsToggled() },
                    modifier =
                        Modifier.heightIn(min = 48.dp).testTag("all-accounts-switch").semantics {
                            contentDescription = "All accounts selection"
                            stateDescription = if (areAllAccountsSelected) "Selected" else "Not selected"
                        },
                )
            }
            if (activeAccounts.isEmpty()) {
                Text("No active Accounts", style = MaterialTheme.typography.bodyMedium)
            }
            activeAccounts.forEach { account ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(account.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    val closingBalance: Long = state.monthlyOverview.closingBalancesMinor[account.id] ?: 0L
                    Text(
                        formatDisplayAmount(closingBalance, state.currency),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = account.id in state.selectedOverviewAccountIds,
                        onCheckedChange = { actions.accountToggled(account.id) },
                        modifier =
                            Modifier.heightIn(min = 48.dp).semantics {
                                contentDescription = "${account.name} Account selection"
                                stateDescription = if (account.id in state.selectedOverviewAccountIds) "Selected" else "Not selected"
                            },
                    )
                }
            }
        }
    }
}

fun Modifier.referenceAccountDrawerGesture(
    isDrawerOpen: Boolean,
    onDrawerChanged: (Boolean) -> Unit,
): Modifier =
    pointerInput(isDrawerOpen) {
        var dragStartX: Float = 0f
        var dragAmount: Float = 0f
        val edgeWidth: Float = 32.dp.toPx()
        val openDistance: Float = 48.dp.toPx()
        detectHorizontalDragGestures(
            onDragStart = { offset ->
                dragStartX = offset.x
                dragAmount = 0f
            },
            onHorizontalDrag = { change, amount ->
                dragAmount += amount
                change.consume()
            },
            onDragEnd = {
                if (dragStartX > size.width - edgeWidth && dragAmount < -openDistance) onDrawerChanged(true)
                if (isDrawerOpen && dragAmount > openDistance) onDrawerChanged(false)
            },
        )
    }
