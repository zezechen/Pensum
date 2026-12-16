package com.troikoss.pensum.ui

import android.content.pm.PackageManager
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.troikoss.pensum.utils.ProcessItem
import com.troikoss.pensum.utils.SortColumn
import com.troikoss.pensum.utils.fetchProcesses
import com.troikoss.pensum.utils.loadColumns
import com.troikoss.pensum.utils.processListGestures
import com.troikoss.pensum.utils.saveColumns
import com.troikoss.pensum.utils.shellExec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskManager() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var searchQuery    by remember { mutableStateOf("") }
    var sortColumn     by remember { mutableStateOf(SortColumn.NAME) }
    var sortAscending  by remember { mutableStateOf(true) }
    var selectedPid by remember { mutableStateOf<Int?>(null) }
    val focusRequester = remember { FocusRequester() }
    var processes      by remember { mutableStateOf<List<ProcessItem>>(emptyList()) }
    var isLoading      by remember { mutableStateOf(true) }
    var shizukuReady   by remember { mutableStateOf(
        Shizuku.pingBinder() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    )}

    var columns        by remember { mutableStateOf(loadColumns(context)) }
    var showColumnMenu by remember { mutableStateOf(false) }
    val widths = remember {
        mutableStateMapOf<SortColumn, Dp>().apply {
            SortColumn.entries.forEach { put(it, defaultColumnWidth(it)) }
        }
    }

    // If the column currently used for sorting is hidden, fall back to sorting by Name
    LaunchedEffect(columns) {
        if (columns.none { it.visible && it.id == sortColumn }) {
            sortColumn = SortColumn.NAME
            sortAscending = true
        }
    }

    var mousePosition by remember { mutableStateOf<Offset?>(null) }
    val itemPositions = remember { mutableStateMapOf<Int, Rect>() }
    var containerCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val lazyListState = rememberLazyListState()
    // Re-check whenever Shizuku binder state changes
    DisposableEffect(Unit) {
        val listener = Shizuku.OnBinderReceivedListener {
            shizukuReady = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }
        Shizuku.addBinderReceivedListenerSticky(listener)
        onDispose { Shizuku.removeBinderReceivedListener(listener) }
    }

    var memPercent by remember { mutableStateOf(0f) }

    LaunchedEffect(shizukuReady) {
        if (!shizukuReady) return@LaunchedEffect
        while (true) {
            val (procs, mem) = fetchProcesses(context)
            processes  = procs
            memPercent = mem
            isLoading  = false
            delay(1000)
        }
    }

    val endSelectedTask = {
        val processToKill = processes.find { it.pid == selectedPid }
        if (processToKill != null) {
            coroutineScope.launch(Dispatchers.IO) {
                val basePackage = processToKill.packageName.substringBefore(":")
                shellExec("am force-stop $basePackage")
                shellExec("kill -9 ${processToKill.pid}")
            }
        }
        selectedPid = null // Clear selection after killing
    }

    val categorizedGroups = remember(processes, searchQuery, sortColumn, sortAscending) {
        val comparator = Comparator<ProcessItem> { a, b ->
            compareProcesses(a, b, sortColumn, sortAscending)
        }
        val byCategory = processes
            .filter { it.name.contains(searchQuery, ignoreCase = true) }
            .groupBy(::categoryOf)

        CATEGORY_ORDER.mapNotNull { category ->
            val itemsInCategory = byCategory[category] ?: return@mapNotNull null
            val groups = itemsInCategory
                .groupBy { if (it.uid >= 0) it.uid else -it.pid }
                .map { (groupKey, procs) ->
                    val sortedMembers = procs.sortedWith(comparator)
                    val main = procs.maxByOrNull { it.memoryMb } ?: procs.first()
                    val summary = if (procs.size == 1) main else main.copy(
                        cpuPercent = procs.sumOf { it.cpuPercent.toDouble() }.toFloat(),
                        memoryMb = procs.sumOf { it.memoryMb.toDouble() }.toFloat(),
                        threads = procs.sumOf { it.threads }
                    )
                    ProcessGroup(groupKey, summary, sortedMembers)
                }
                .sortedWith(compareBy(comparator) { it.summary })
            category to groups
        }
    }

    val orderedProcesses = remember(categorizedGroups) {
        categorizedGroups.flatMap { (_, groups) -> groups.map { it.summary } }
    }

    val expandedGroups = remember { mutableStateOf(setOf<Int>()) }

    val totalCpu   = processes.sumOf { it.cpuPercent.toDouble() }.toFloat().coerceAtMost(100f)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search...", style = MaterialTheme.typography.bodyMedium) },
                        leadingIcon = { Icon(Icons.Default.Search, null, Modifier.size(20.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, null, Modifier.size(20.dp))
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(end = 4.dp),
                        textStyle = MaterialTheme.typography.bodyMedium,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = Color.Transparent,
                            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    )
                },
                actions = {
                    Box {
                        IconButton(onClick = { showColumnMenu = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "Column settings")
                        }
                        ColumnSettingsMenu(
                            expanded = showColumnMenu,
                            columns = columns,
                            onDismiss = { showColumnMenu = false },
                            onToggle = { id ->
                                if (id != SortColumn.NAME) {
                                    val updated = columns.map {
                                        if (it.id == id) it.copy(visible = !it.visible) else it
                                    }
                                    columns = updated
                                    saveColumns(context, updated)
                                }
                            },
                            onMove = { from, to ->
                                val updated = columns.toMutableList().apply { add(to, removeAt(from)) }
                                columns = updated
                                saveColumns(context, updated)
                            }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            HorizontalDivider()
            when {
                !shizukuReady -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "Waiting for Shizuku permission…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                isLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator()
                            Text("Reading processes…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                else -> {
                    val scrollState = rememberScrollState()

                    val configuration = LocalConfiguration.current
                    val screenWidth = configuration.screenWidthDp.dp

                    val visibleColumns = columns.filter { it.visible }
                    val tableWidth = (
                        visibleColumns.sumOf {
                            (widths[it.id] ?: defaultColumnWidth(it.id)).value.toDouble()
                        } + visibleColumns.size
                        ).toFloat()
                    val dividerWidth = maxOf(screenWidth, tableWidth.dp)

                    Column(
                        modifier = Modifier
                            .horizontalScroll(scrollState)
                            .weight(1f)
                            .fillMaxWidth()
                            .processListGestures(
                                filtered = orderedProcesses,
                                selectedPid = selectedPid,
                                onSelectionChange = { selectedPid = it },
                                lazyListState = lazyListState,
                                coroutineScope = coroutineScope,
                                focusRequester = focusRequester,
                                onEndTask = endSelectedTask
                            )
                            // 1. Get container coordinates
                            .onGloballyPositioned { containerCoordinates = it }
                            // 2. Track global mouse position
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val firstChange = event.changes.firstOrNull() ?: continue
                                        if (firstChange.type == PointerType.Mouse) {
                                            if (event.type == PointerEventType.Move || event.type == PointerEventType.Enter) {
                                                mousePosition = firstChange.position
                                            } else if (event.type == PointerEventType.Exit) {
                                                mousePosition = null
                                            }
                                        }
                                    }
                                }
                            }
                    ) {
                        ProcessTableHeader(
                            columns       = columns,
                            widths        = widths,
                            sortColumn    = sortColumn,
                            sortAscending = sortAscending,
                            totalCpuPct   = totalCpu,
                            totalMemPct   = memPercent,
                            onResize = { col, delta ->
                                val current = widths[col] ?: defaultColumnWidth(col)
                                widths[col] = (current + delta).coerceAtLeast(columnMinWidth(col))
                            },
                            onSort = { col ->
                                if (sortColumn == col) {
                                    sortAscending = !sortAscending
                                } else {
                                    sortColumn = col
                                    sortAscending = defaultSortAscending(col)
                                }
                                coroutineScope.launch { lazyListState.scrollToItem(0) }
                            }
                        )

                        HorizontalDivider(modifier = Modifier.width(dividerWidth))

                        LazyColumn(state = lazyListState) {
                            categorizedGroups.forEach { (category, groups) ->
                                this@LazyColumn.item(key = category) {
                                    CategoryHeader(
                                        text = category,
                                        count = groups.size,
                                        columns = columns,
                                        widths = widths
                                    )
                                }

                                groups.forEach { group ->
                                    val isMultiProcess = group.members.size > 1
                                    val isExpanded = expandedGroups.value.contains(group.groupKey)
                                    val summary = group.summary

                                    this@LazyColumn.item(key = "group_${category}_${group.groupKey}") {
                                        var itemRect by remember { mutableStateOf<Rect?>(null) }
                                        val isHovered by remember(processes) {
                                            derivedStateOf {
                                                lazyListState.firstVisibleItemScrollOffset
                                                val currentRect = itemRect
                                                val mouse = mousePosition
                                                if (mouse != null && currentRect != null) currentRect.contains(mouse) else false
                                            }
                                        }

                                        ProcessRow(
                                            process = summary,
                                            isSelected = selectedPid == summary.pid,
                                            isHovered = isHovered,
                                            isHeader = isMultiProcess,
                                            isExpanded = isExpanded,
                                            onExpandToggle = {
                                                expandedGroups.value = if (isExpanded) {
                                                    expandedGroups.value - group.groupKey
                                                } else {
                                                    expandedGroups.value + group.groupKey
                                                }
                                            },
                                            modifier = Modifier.onGloballyPositioned { coords ->
                                                containerCoordinates?.let { parent ->
                                                    if (coords.isAttached && parent.isAttached) {
                                                        itemRect = parent.localBoundingBoxOf(coords)
                                                    }
                                                }
                                            },
                                            columns = columns,
                                            widths = widths,
                                            onClick = {
                                                selectedPid = if (selectedPid == summary.pid) null else summary.pid
                                                focusRequester.requestFocus()
                                            }
                                        )

                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                        )
                                    }

                                    if (isMultiProcess && isExpanded) {
                                        this@LazyColumn.items(group.members, key = { "sub_${it.pid}" }) { subProcess ->
                                            var itemRect by remember { mutableStateOf<Rect?>(null) }
                                            val isHovered by remember(processes) {
                                                derivedStateOf {
                                                    lazyListState.firstVisibleItemScrollOffset
                                                    val currentRect = itemRect
                                                    val mouse = mousePosition
                                                    if (mouse != null && currentRect != null) currentRect.contains(mouse) else false
                                                }
                                            }

                                            ProcessRow(
                                                process = subProcess,
                                                isSelected = selectedPid == subProcess.pid,
                                                isHovered = isHovered,
                                                isSubProcess = true, // New param for Indentation
                                                modifier = Modifier.onGloballyPositioned { coords ->
                                                    containerCoordinates?.let { parent ->
                                                        if (coords.isAttached && parent.isAttached) {
                                                            itemRect = parent.localBoundingBoxOf(coords)
                                                        }
                                                    }
                                                },
                                                columns = columns,
                                                widths = widths,
                                                onClick = {
                                                    selectedPid = if (selectedPid == subProcess.pid) null else subProcess.pid
                                                    focusRequester.requestFocus()
                                                }
                                            )

                                            HorizontalDivider(
                                                thickness = 0.5.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            ActionBar(
                hasSelection = selectedPid != null,
                onEndTask = endSelectedTask
            )
        }
    }
}

private val CATEGORY_ORDER = listOf("Apps", "Background processes", "Android processes")

private data class ProcessGroup(
    val groupKey: Int,
    val summary: ProcessItem,
    val members: List<ProcessItem>
)

private fun defaultSortAscending(column: SortColumn): Boolean =
    column == SortColumn.NAME || column == SortColumn.STATE

private fun categoryOf(item: ProcessItem): String = when {
    item.isRecentTask -> "Apps"
    !item.isSystem -> "Background processes"
    else -> "Android processes"
}

private fun compareProcesses(
    a: ProcessItem,
    b: ProcessItem,
    sortColumn: SortColumn,
    sortAscending: Boolean
): Int {
    val primary = when (sortColumn) {
        SortColumn.NAME    -> a.name.compareTo(b.name, ignoreCase = true)
        SortColumn.STATE   -> a.state.compareTo(b.state, ignoreCase = true)
        SortColumn.THREADS -> a.threads.compareTo(b.threads)
        SortColumn.CPU     -> a.cpuPercent.compareTo(b.cpuPercent)
        SortColumn.MEMORY  -> a.memoryMb.compareTo(b.memoryMb)
    }
    val directed = if (sortAscending) primary else -primary
    if (directed != 0) return directed
    val byName = a.name.compareTo(b.name, ignoreCase = true)
    return if (byName != 0) byName else a.pid.compareTo(b.pid)
}