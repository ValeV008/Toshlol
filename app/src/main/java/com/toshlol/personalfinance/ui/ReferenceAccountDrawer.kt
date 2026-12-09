package com.toshlol.personalfinance.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.toshlol.personalfinance.data.Account
import com.toshlol.personalfinance.data.AppPreferences
import com.toshlol.personalfinance.ui.viewmodel.TransactionsUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ACCOUNT_ROW_VERTICAL_PADDING: Dp = 6.dp
private val ACCOUNT_ROW_SPACING: Dp = 10.dp
private val ACCOUNT_DROP_GAP: Dp = 6.dp
private val ACCOUNT_DRAG_BACKGROUND: Color = Color(0xFFEAF3FB)
private val ACCOUNT_DRAG_INDICATOR_COLOR: Color = Color(0xFF2878B8)
private val ACCOUNT_DRAG_ELEVATION: Dp = 10.dp
private const val ACCOUNT_DRAG_SCALE: Float = 1.025f
private val ACCOUNT_DRAG_EDGE_SCROLL_THRESHOLD: Dp = 56.dp
private val ACCOUNT_DRAG_AUTO_SCROLL_SPEED: Dp = 12.dp
private val ACCOUNT_DROP_INDICATOR_STROKE: Dp = 3.dp
private val ACCOUNT_ROW_SHAPE: RoundedCornerShape = RoundedCornerShape(10.dp)

private enum class AutoScrollDirection(
    val multiplier: Float,
) {
    UP(-1f),
    NONE(0f),
    DOWN(1f),
}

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
    val context: Context = LocalContext.current.applicationContext
    val preferences: AppPreferences = remember(context) { AppPreferences(context) }
    val coroutineScope: CoroutineScope = rememberCoroutineScope()
    val scrollState: ScrollState = rememberScrollState()
    val accountOrder: SnapshotStateList<String> = remember { mutableStateListOf<String>() }
    var hasLoadedAccountOrder: Boolean by remember { mutableStateOf(false) }
    val accountRowBounds: SnapshotStateMap<String, Rect> = remember { mutableStateMapOf<String, Rect>() }
    val accountNameBounds: SnapshotStateMap<String, Rect> = remember { mutableStateMapOf<String, Rect>() }
    val hapticFeedback: HapticFeedback = LocalHapticFeedback.current
    var draggedAccountId: String? by remember { mutableStateOf(null) }
    var drawerViewportBounds: Rect? by remember { mutableStateOf(null) }
    val persistAccountOrder: () -> Unit = {
        coroutineScope.launch { preferences.saveAccountDisplayOrder(accountOrder.toList()) }
    }
    LaunchedEffect(state.accounts.map { it.id to it.isArchived }) {
        val savedOrder: List<String> = if (hasLoadedAccountOrder) accountOrder.toList() else preferences.loadAccountDisplayOrder()
        val updatedOrder: List<String> = (savedOrder + state.accounts.map(Account::id)).distinct()
        accountOrder.clear()
        accountOrder.addAll(updatedOrder)
        if (updatedOrder != savedOrder) preferences.saveAccountDisplayOrder(updatedOrder)
        hasLoadedAccountOrder = true
    }
    val orderedAccounts: List<Account> = accountOrder.mapNotNull { id -> activeAccounts.firstOrNull { it.id == id } }

    fun moveAccountToPointer(
        accountId: String,
        pointerY: Float,
    ): Unit {
        val remainingAccountIds: List<String> = accountOrder.filterNot { id: String -> id == accountId }
        val targetIndex: Int =
            remainingAccountIds
                .indexOfFirst { id: String -> accountRowBounds[id]?.center?.y?.let { centerY: Float -> pointerY < centerY } == true }
                .let { index: Int -> if (index < 0) remainingAccountIds.size else index }
        val currentIndex: Int = accountOrder.indexOf(accountId)
        if (currentIndex >= 0 && currentIndex != targetIndex) {
            accountOrder.removeAt(currentIndex)
            accountOrder.add(targetIndex, accountId)
        }
    }
    val areAllAccountsSelected: Boolean = activeAccounts.isNotEmpty() && activeAccounts.all { it.id in state.selectedOverviewAccountIds }
    val selectedMonth: YearMonth = parseSelectedMonth(state.selectedMonth)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.CenterEnd) {
        Column(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.86f)
                .shadow(12.dp)
                .background(Color.White)
                .onGloballyPositioned { coordinates: LayoutCoordinates -> drawerViewportBounds = coordinates.boundsInRoot() }
                .verticalScroll(scrollState)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(ACCOUNT_ROW_SPACING),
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
            orderedAccounts.forEach { account ->
                key(account.id) {
                    var rowCoordinates: LayoutCoordinates? by remember(account.id) { mutableStateOf(null) }
                    val currentRowCoordinates: State<LayoutCoordinates?> = rememberUpdatedState(rowCoordinates)
                    val isDraggingAccount: Boolean = draggedAccountId == account.id
                    val rowBackgroundColor: Color by animateColorAsState(
                        if (isDraggingAccount) ACCOUNT_DRAG_BACKGROUND else Color.Transparent,
                        label = "account-drag-background",
                    )
                    val rowElevation: Dp by
                        animateDpAsState(
                            if (isDraggingAccount) ACCOUNT_DRAG_ELEVATION else 0.dp,
                            label = "account-drag-elevation",
                        )
                    val rowScale: Float by
                        animateFloatAsState(
                            if (isDraggingAccount) ACCOUNT_DRAG_SCALE else 1f,
                            label = "account-drag-scale",
                        )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = ACCOUNT_ROW_VERTICAL_PADDING + if (isDraggingAccount) ACCOUNT_DROP_GAP else 0.dp)
                            .onGloballyPositioned { coordinates: LayoutCoordinates ->
                                rowCoordinates = coordinates
                                accountRowBounds[account.id] = coordinates.boundsInRoot()
                            }.graphicsLayer {
                                scaleX = rowScale
                                scaleY = rowScale
                            }.shadow(rowElevation, ACCOUNT_ROW_SHAPE)
                            .background(rowBackgroundColor, ACCOUNT_ROW_SHAPE)
                            .drawBehind {
                                if (isDraggingAccount) {
                                    drawLine(
                                        color = ACCOUNT_DRAG_INDICATOR_COLOR,
                                        start = Offset(0f, 0f),
                                        end = Offset(size.width, 0f),
                                        strokeWidth = ACCOUNT_DROP_INDICATOR_STROKE.toPx(),
                                    )
                                }
                            }.testTag("account-drawer-row-${account.id}")
                            .pointerInput(account.id) {
                                var draggedPointerY: Float? = null
                                var dragStartOrder: List<String> = emptyList()
                                var isPointerWithinAccountNameTarget: Boolean = false
                                var autoScrollDirection: AutoScrollDirection = AutoScrollDirection.NONE
                                var autoScrollJob: Job? = null
                                val edgeScrollThreshold: Float = ACCOUNT_DRAG_EDGE_SCROLL_THRESHOLD.toPx()
                                val autoScrollSpeed: Float = ACCOUNT_DRAG_AUTO_SCROLL_SPEED.toPx()
                                val updateAutoScroll: (AutoScrollDirection) -> Unit = { direction: AutoScrollDirection ->
                                    if (direction != autoScrollDirection) {
                                        autoScrollJob?.cancel()
                                        autoScrollDirection = direction
                                        if (direction != AutoScrollDirection.NONE) {
                                            autoScrollJob =
                                                coroutineScope.launch {
                                                    while (isActive) {
                                                        scrollState.scrollBy(autoScrollDirection.multiplier * autoScrollSpeed)
                                                        withFrameNanos { }
                                                        draggedPointerY?.let { pointerY: Float ->
                                                            moveAccountToPointer(account.id, pointerY)
                                                        }
                                                    }
                                                }
                                        }
                                    }
                                }
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { offset: Offset ->
                                        val startPosition: Offset? = currentRowCoordinates.value?.localToRoot(offset)
                                        isPointerWithinAccountNameTarget =
                                            startPosition?.let { accountNameBounds[account.id]?.contains(it) } == true
                                        if (!isPointerWithinAccountNameTarget) return@detectDragGesturesAfterLongPress
                                        dragStartOrder = accountOrder.toList()
                                        draggedAccountId = account.id
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDragEnd = {
                                        if (!isPointerWithinAccountNameTarget) return@detectDragGesturesAfterLongPress
                                        updateAutoScroll(AutoScrollDirection.NONE)
                                        draggedAccountId = null
                                        persistAccountOrder()
                                    },
                                    onDragCancel = {
                                        if (!isPointerWithinAccountNameTarget) return@detectDragGesturesAfterLongPress
                                        updateAutoScroll(AutoScrollDirection.NONE)
                                        accountOrder.clear()
                                        accountOrder.addAll(dragStartOrder)
                                        draggedAccountId = null
                                    },
                                ) { change: PointerInputChange, amount: Offset ->
                                    if (kotlin.math.abs(amount.y) >= kotlin.math.abs(amount.x)) {
                                        change.consume()
                                        if (!isPointerWithinAccountNameTarget) return@detectDragGesturesAfterLongPress
                                        val pointerY: Float? = currentRowCoordinates.value?.localToRoot(change.position)?.y
                                        draggedPointerY = pointerY
                                        pointerY?.let { y: Float -> moveAccountToPointer(account.id, y) }
                                        val viewportBounds: Rect? = drawerViewportBounds
                                        val scrollDirection: AutoScrollDirection =
                                            when {
                                                pointerY == null || viewportBounds == null -> AutoScrollDirection.NONE
                                                pointerY < viewportBounds.top + edgeScrollThreshold -> AutoScrollDirection.UP
                                                pointerY > viewportBounds.bottom - edgeScrollThreshold -> AutoScrollDirection.DOWN
                                                else -> AutoScrollDirection.NONE
                                            }
                                        updateAutoScroll(scrollDirection)
                                    }
                                }
                            },
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                account.name,
                                style = MaterialTheme.typography.titleMedium,
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .heightIn(min = 56.dp)
                                        .onGloballyPositioned { coordinates: LayoutCoordinates ->
                                            accountNameBounds[account.id] = coordinates.boundsInRoot()
                                        }.testTag("account-drawer-name-${account.id}"),
                            )
                            val closingBalance: Long = state.monthlyOverview.closingBalancesMinor[account.id] ?: 0L
                            Text(
                                formatDisplayAmount(closingBalance, state.currency),
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f).padding(end = 12.dp),
                            )
                            Switch(
                                checked = account.id in state.selectedOverviewAccountIds,
                                onCheckedChange = { actions.accountToggled(account.id) },
                                modifier =
                                    Modifier.padding(start = 8.dp).heightIn(min = 48.dp).semantics {
                                        contentDescription = "${account.name} Account selection"
                                        stateDescription =
                                            if (account.id in state.selectedOverviewAccountIds) "Selected" else "Not selected"
                                    },
                            )
                        }
                        if (isDraggingAccount) {
                            Text(
                                "Drop here",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                modifier =
                                    Modifier
                                        .align(Alignment.TopCenter)
                                        .offset(y = (-12).dp)
                                        .background(ACCOUNT_DRAG_INDICATOR_COLOR, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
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
