package com.troikoss.pensum.ui

import android.content.pm.PackageManager
import android.view.PointerIcon
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.troikoss.pensum.utils.ColumnConfig
import com.troikoss.pensum.utils.ProcessItem
import com.troikoss.pensum.utils.SortColumn
import kotlin.math.abs


// --- Action bar ---

@Composable
fun ActionBar(hasSelection: Boolean, onEndTask: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick  = onEndTask,
            enabled  = hasSelection,
            colors   = ButtonDefaults.textButtonColors(
                contentColor        = MaterialTheme.colorScheme.error,
                disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
            )
        ) {
            Icon(Icons.Default.Close, null, Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("End task")
        }
    }
}

// --- Table header ---

@Composable
fun ProcessTableHeader(
    columns: List<ColumnConfig>,
    widths: Map<SortColumn, Dp>,
    sortColumn: SortColumn, sortAscending: Boolean,
    totalCpuPct: Float, totalMemPct: Float,
    onResize: (SortColumn, Dp) -> Unit,
    onSort: (SortColumn) -> Unit
) {
    Row(Modifier.height(50.dp)) {
        columns.filter { it.visible }.forEach { column ->
            HeaderCell(
                label       = columnLabel(column.id),
                subtitle    = headerSubtitle(column.id, totalCpuPct, totalMemPct),
                modifier    = Modifier.width(widths[column.id] ?: defaultColumnWidth(column.id)),
                column      = column.id,
                sortColumn  = sortColumn,
                sortAscending = sortAscending,
                onSort      = onSort
            )
            VerticalResizeHandle(
                onResize = { delta -> onResize(column.id, delta) },
                onTap = { onSort(column.id) }
            )
        }
    }
}

private fun headerSubtitle(column: SortColumn, totalCpuPct: Float, totalMemPct: Float): String? =
    when (column) {
        SortColumn.CPU -> "%.0f%%".format(totalCpuPct)
        SortColumn.MEMORY -> "%.0f%%".format(totalMemPct)
        else -> null
    }

@Composable
fun HeaderCell(
    label: String, subtitle: String?, modifier: Modifier,
    column: SortColumn, sortColumn: SortColumn, sortAscending: Boolean, onSort: (SortColumn) -> Unit
) {
    val isActive = sortColumn == column
    val isLeftAligned = column == SortColumn.NAME || column == SortColumn.STATE
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(
                when {
                    isHovered -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                    isActive  -> MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
                    else      -> Color.Transparent
                }
            )
            .pointerHoverIcon(androidx.compose.ui.input.pointer.PointerIcon.Hand)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current
            ) { onSort(column) }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = if (isLeftAligned) Alignment.Start else Alignment.End
    ) {
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Spacer(Modifier.height(0.dp))
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (!isLeftAligned && isActive) SortArrow(sortAscending)
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (isLeftAligned && isActive) SortArrow(sortAscending)
        }
    }
}

@Composable
private fun SortArrow(ascending: Boolean) {
    Icon(
        imageVector = if (ascending) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
        contentDescription = if (ascending) "Sorted ascending" else "Sorted descending",
        modifier = Modifier.size(16.dp),
        tint = MaterialTheme.colorScheme.primary
    )
}

// --- Process row ---

@Composable
fun ProcessRow(
    process: ProcessItem,
    columns: List<ColumnConfig>,
    widths: Map<SortColumn, Dp>,
    isSelected: Boolean,
    isHovered: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    isHeader: Boolean = false,
    isSubProcess: Boolean = false,
    isExpanded: Boolean = false,
    onExpandToggle: () -> Unit = {},
) {
    Row(
        modifier = modifier
            .background(
                when {
                    isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    isHovered -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f) // Your hover effect!
                    else -> Color.Transparent
                }
            )
            .clickable(onClick = onClick)
            .height(32.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        columns.filter { it.visible }.forEach { column ->
            val width = widths[column.id] ?: defaultColumnWidth(column.id)
            when (column.id) {
                SortColumn.NAME -> ProcessNameCell(process, width, isHeader, isSubProcess, isExpanded, onExpandToggle)
                SortColumn.MEMORY -> HeatCell(process.memoryMb, 512f, "%.0f MB".format(process.memoryMb), Modifier.width(width))
                SortColumn.CPU -> HeatCell(process.cpuPercent, 100f, "%.1f%%".format(process.cpuPercent), Modifier.width(width))
                SortColumn.STATE -> ProcessStateCell(process, width)
                SortColumn.THREADS -> DataCell(process.threads.toString(), Modifier.width(width))
            }
            VerticalDivider()
        }
    }
}

@Composable
private fun ProcessNameCell(
    process: ProcessItem,
    width: Dp,
    isHeader: Boolean,
    isSubProcess: Boolean,
    isExpanded: Boolean,
    onExpandToggle: () -> Unit
) {
    val context = LocalContext.current
    val appIcon = remember(process.packageName) {
        try { context.packageManager.getApplicationIcon(process.packageName.substringBefore(":")) }
        catch (_: PackageManager.NameNotFoundException) { null }
    }

    Row(
        modifier = Modifier.width(width).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Indent sub-processes
        if (isSubProcess) Spacer(Modifier.width(24.dp))

        // 2. Show Expand/Collapse Icon
        if (isHeader) {
            Icon(
                imageVector = if (isExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp).clickable { onExpandToggle() },
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (!isSubProcess) {
            // Keep alignment for single processes
            Spacer(Modifier.width(16.dp))
        }

        if (appIcon != null) {
            AsyncImage(model = appIcon, contentDescription = null,
                modifier = Modifier.size(20.dp).clip(RoundedCornerShape(4.dp)))
        } else {
            Icon(Icons.Default.Settings, contentDescription = null,
                modifier = Modifier.size(20.dp).clip(RoundedCornerShape(4.dp)),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Text(
            text = if (isSubProcess) process.packageName.substringAfter(":") else process.name,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProcessStateCell(process: ProcessItem, width: Dp) {
    Box(modifier = Modifier.width(width).padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart) {
        Text(process.state, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun HeatCell(value: Float, max: Float, text: String, modifier: Modifier) {
    val ratio = (value / max).coerceIn(0f, 1f)

    // 1. Define base colors (using Material colors for better UI fit)
    // Applying 0.4f alpha so the text on top of the background remains readable
    val transparentYellow = Color(0xFFFFEB3B).copy(alpha = 0f) // Prevents muddy/gray transitions
    val yellow = Color(0xFFFFEB3B).copy(alpha = 0.4f)
    val orange = Color(0xFFFF9800).copy(alpha = 0.4f)
    val red = Color(0xFFF44336).copy(alpha = 0.4f)

    // 2. Multi-stop interpolation based on the ratio (0.0 to 1.0)
    val tint = when {
        ratio <= 0.33f -> {
            // 0% to 33% -> Transparent to Yellow
            val segmentRatio = ratio / 0.33f
            lerp(transparentYellow, yellow, segmentRatio)
        }
        ratio <= 0.66f -> {
            // 33% to 66% -> Yellow to Orange
            val segmentRatio = (ratio - 0.33f) / 0.33f
            lerp(yellow, orange, segmentRatio)
        }
        else -> {
            // 66% to 100% -> Orange to Red
            val segmentRatio = (ratio - 0.66f) / 0.34f
            lerp(orange, red, segmentRatio)
        }
    }

    Box(
        modifier = modifier
            .background(tint)
            .fillMaxSize(),
        contentAlignment = Alignment.CenterEnd
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun DataCell(text: String, modifier: Modifier) {
    Box(modifier.padding(horizontal = 12.dp, vertical = 2.dp),
        contentAlignment = Alignment.CenterEnd) {
        Text(text, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun VerticalResizeHandle(
    onResize: (Dp) -> Unit,
    onTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.Center
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val currentOnResize by rememberUpdatedState(onResize)
    val currentOnTap by rememberUpdatedState(onTap)

    val resizeIcon = remember(context) {
        androidx.compose.ui.input.pointer.PointerIcon(
            PointerIcon.getSystemIcon(context, PointerIcon.TYPE_HORIZONTAL_DOUBLE_ARROW)
        )
    }

    Box(
        modifier = modifier
            // 1. Tell the parent Row that this handle only takes up 1.dp of space
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val layoutWidth = 1.dp.roundToPx() // Matches standard VerticalDivider width

                layout(layoutWidth, placeable.height) {
                    // Center the touch area over the 1dp layout line
                    val xOffset = -(placeable.width - layoutWidth) / 2
                    placeable.place(xOffset, 0)
                }
            }
            // 2. Keep a comfortable grab target while forwarding non-drag taps to sort
            .width(12.dp)
            .pointerHoverIcon(resizeIcon)
            .pointerInput(Unit) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var dragging = false
                    var cancelled = false
                    var accumulatedDx = 0f
                    var accumulatedDy = 0f
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (!dragging && !cancelled && !change.isConsumed && change.changedToUp()) {
                                currentOnTap?.invoke()
                            }
                            break
                        }
                        val delta = change.positionChange()
                        if (!dragging) {
                            accumulatedDx += delta.x
                            accumulatedDy += delta.y
                            if (abs(accumulatedDx) >= touchSlop) {
                                dragging = true
                                currentOnResize(with(density) { accumulatedDx.toDp() })
                                change.consume()
                            } else if (abs(accumulatedDy) >= touchSlop) {
                                cancelled = true
                            }
                        } else if (delta.x != 0f) {
                            currentOnResize(with(density) { delta.x.toDp() })
                            change.consume()
                        }
                    }
                }
            },
        contentAlignment = contentAlignment
    ) {
        // The visible 1.dp line
        VerticalDivider(
            modifier = Modifier.width(1.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@Composable
fun CategoryHeader(
    text: String,
    count: Int,
    columns: List<ColumnConfig>,
    widths: Map<SortColumn, Dp>
) {
    Row(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surface)
            .height(32.dp), // Match the height of ProcessRow for consistency
        verticalAlignment = Alignment.CenterVertically
    ) {
        columns.filter { it.visible }.forEach { column ->
            val width = widths[column.id] ?: defaultColumnWidth(column.id)
            if (column.id == SortColumn.NAME) {
                // First Column (Name)
                Row(
                    modifier = Modifier.width(width).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "$text ($count)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1
                    )
                }
            } else {
                // Empty cell, keeps the columns aligned with ProcessRow
                Box(modifier = Modifier.width(width))
            }
            VerticalDivider()
        }
    }
}