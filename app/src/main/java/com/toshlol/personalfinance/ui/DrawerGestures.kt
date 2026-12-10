package com.toshlol.personalfinance.ui

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val DRAWER_EDGE_GESTURE_WIDTH: Dp = 32.dp
internal val DRAWER_EDGE_GESTURE_DISTANCE: Dp = 48.dp

internal fun Modifier.detectDrawerEdgeGestures(
    isAccountDrawerOpen: Boolean,
    onAccountDrawerChanged: (Boolean) -> Unit,
    onOpenNavigationDrawer: () -> Unit,
): Modifier =
    pointerInput(isAccountDrawerOpen) {
        var dragStartX: Float = 0f
        var dragAmount: Float = 0f
        val edgeWidth: Float = DRAWER_EDGE_GESTURE_WIDTH.toPx()
        val openDistance: Float = DRAWER_EDGE_GESTURE_DISTANCE.toPx()
        detectHorizontalDragGestures(
            onDragStart = { offset: Offset ->
                dragStartX = offset.x
                dragAmount = 0f
            },
            onHorizontalDrag = { change: PointerInputChange, amount: Float ->
                dragAmount += amount
                val isNavigationDrawerPull: Boolean = dragStartX < edgeWidth && dragAmount > 0f
                val isAccountDrawerPull: Boolean = dragStartX > size.width - edgeWidth || isAccountDrawerOpen
                if (isNavigationDrawerPull || isAccountDrawerPull) change.consume()
            },
            onDragEnd = {
                if (dragStartX < edgeWidth && dragAmount > openDistance) {
                    if (isAccountDrawerOpen) onAccountDrawerChanged(false)
                    onOpenNavigationDrawer()
                } else {
                    if (dragStartX > size.width - edgeWidth && dragAmount < -openDistance) onAccountDrawerChanged(true)
                    if (isAccountDrawerOpen && dragAmount > openDistance) onAccountDrawerChanged(false)
                }
            },
        )
    }
