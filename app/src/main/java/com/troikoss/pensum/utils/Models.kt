package com.troikoss.pensum.utils

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class ProcessItem(
    val name: String,
    val packageName: String,
    val pid: Int,
    val state: String,
    val threads: Int,
    val cpuPercent: Float,
    val memoryMb: Float,
    val isRecentTask: Boolean,
    val isSystem: Boolean,
    val uid: Int
)

enum class SortColumn(val label: String, val defaultWidth: Dp, val minWidth: Dp) {
    NAME("Name", 220.dp, 60.dp),
    MEMORY("Memory", 100.dp, 60.dp),
    CPU("CPU", 80.dp, 50.dp),
    STATE("State", 90.dp, 60.dp),
    THREADS("Threads", 80.dp, 40.dp)
}

/** Order of this list is the column order shown in the table. */
data class ColumnConfig(val id: SortColumn, val visible: Boolean = true)
