package com.troikoss.pensum.utils

import android.content.Context

private const val PREFS_NAME = "pensum_columns"
private const val KEY_COLUMNS = "columns"
private const val KEY_SORT_COLUMN = "sort_column"
private const val KEY_SORT_ASCENDING = "sort_ascending"

val defaultColumns: List<ColumnConfig> = SortColumn.entries.map { ColumnConfig(it) }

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

fun loadSortState(context: Context): Pair<SortColumn, Boolean> {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val colName = prefs.getString(KEY_SORT_COLUMN, null)
    val col = SortColumn.entries.firstOrNull { it.name == colName } ?: SortColumn.NAME
    val asc = if (col == SortColumn.CPU || col == SortColumn.MEMORY) {
        false
    } else {
        prefs.getBoolean(KEY_SORT_ASCENDING, true)
    }
    return col to asc
}

fun saveSortState(context: Context, column: SortColumn, ascending: Boolean) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_SORT_COLUMN, column.name)
        .putBoolean(KEY_SORT_ASCENDING, ascending)
        .apply()
}
