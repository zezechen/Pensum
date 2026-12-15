package com.troikoss.pensum.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.troikoss.pensum.utils.ColumnConfig
import com.troikoss.pensum.utils.SortColumn
import kotlin.math.roundToInt

private val COLUMN_ROW_HEIGHT = 48.dp

fun columnLabel(column: SortColumn): String = when (column) {
    SortColumn.NAME -> "Name"
    SortColumn.STATE -> "State"
    SortColumn.THREADS -> "Threads"
    SortColumn.CPU -> "CPU"
    SortColumn.MEMORY -> "Memory"
}

fun defaultColumnWidth(column: SortColumn): Dp = when (column) {
    SortColumn.NAME -> 220.dp
    SortColumn.MEMORY -> 100.dp
    SortColumn.CPU -> 80.dp
    SortColumn.STATE -> 90.dp
    SortColumn.THREADS -> 80.dp
}

fun columnMinWidth(column: SortColumn): Dp = when (column) {
    SortColumn.NAME -> 60.dp
    SortColumn.MEMORY -> 60.dp
    SortColumn.CPU -> 50.dp
    SortColumn.STATE -> 60.dp
    SortColumn.THREADS -> 40.dp
}

/**
 * Column settings popup: drag the handle on the left to reorder,
 * flip the switch on the right to show/hide. Name cannot be hidden.
 */
@Composable
fun ColumnSettingsMenu(
    expanded: Boolean,
    columns: List<ColumnConfig>,
    onDismiss: () -> Unit,
    onToggle: (SortColumn) -> Unit,
    onMove: (Int, Int) -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.width(250.dp)
    ) {
        Text(
            text = "Columns",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)
        )

        var draggingId by remember { mutableStateOf<SortColumn?>(null) }
        var dragOffset by remember { mutableFloatStateOf(0f) }
        val rowHeightPx = with(LocalDensity.current) { COLUMN_ROW_HEIGHT.toPx() }
        val latestColumns by rememberUpdatedState(columns)
        val latestOnMove by rememberUpdatedState(onMove)

        columns.forEach { column ->
            key(column.id) {
                val isDragging = draggingId == column.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(COLUMN_ROW_HEIGHT)
                        .graphicsLayer { translationY = if (isDragging) dragOffset else 0f }
                        .background(
                            if (isDragging) MaterialTheme.colorScheme.surfaceVariant
                            else Color.Transparent
                        )
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val handleTint = MaterialTheme.colorScheme.onSurfaceVariant
                    Canvas(
                        modifier = Modifier
                            .size(24.dp)
                            .pointerInput(column.id) {
                                detectDragGestures(
                                    onDragStart = {
                                        draggingId = column.id
                                        dragOffset = 0f
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragOffset += amount.y
                                    },
                                    onDragEnd = {
                                        val list = latestColumns
                                        val from = list.indexOfFirst { it.id == column.id }
                                        if (from >= 0) {
                                            val to = (from + (dragOffset / rowHeightPx).roundToInt())
                                                .coerceIn(0, list.lastIndex)
                                            if (to != from) latestOnMove(from, to)
                                        }
                                        draggingId = null
                                        dragOffset = 0f
                                    },
                                    onDragCancel = {
                                        draggingId = null
                                        dragOffset = 0f
                                    }
                                )
                            }
                    ) {
                        // 6-dot drag handle, drawn manually to avoid pulling in material-icons-extended
                        val dotRadius = size.minDimension * 0.085f
                        listOf(size.width * 0.34f, size.width * 0.66f).forEach { x ->
                            listOf(size.height * 0.26f, size.height * 0.5f, size.height * 0.74f).forEach { y ->
                                drawCircle(color = handleTint, radius = dotRadius, center = Offset(x, y))
                            }
                        }
                    }

                    Text(
                        text = columnLabel(column.id),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )

                    Switch(
                        checked = column.visible,
                        onCheckedChange = { onToggle(column.id) },
                        enabled = column.id != SortColumn.NAME
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
    }
}
