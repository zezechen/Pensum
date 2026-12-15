package com.troikoss.pensum.utils

import android.content.Context

private const val PREFS_NAME = "pensum_columns"
private const val KEY_COLUMNS = "columns"

val defaultColumns: List<ColumnConfig> = listOf(
    ColumnConfig(SortColumn.NAME),
    ColumnConfig(SortColumn.MEMORY),
    ColumnConfig(SortColumn.CPU),
    ColumnConfig(SortColumn.STATE),
    ColumnConfig(SortColumn.THREADS)
)

fun loadColumns(context: Context): List<ColumnConfig> {
    val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_COLUMNS, null) ?: return defaultColumns

    val saved = raw.split(",").mapNotNull { entry ->
        val parts = entry.split(":")
        val id = SortColumn.entries.firstOrNull { it.name == parts.getOrNull(0) } ?: return@mapNotNull null
        ColumnConfig(id, visible = parts.getOrNull(1) != "0")
    }
    if (saved.isEmpty()) return defaultColumns

    // Append columns added by future versions that are missing from the saved state
    val missing = defaultColumns.filter { def -> saved.none { it.id == def.id } }
    return saved + missing
}

fun saveColumns(context: Context, columns: List<ColumnConfig>) {
    val raw = columns.joinToString(",") { "${it.id.name}:${if (it.visible) 1 else 0}" }
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit().putString(KEY_COLUMNS, raw).apply()
}
