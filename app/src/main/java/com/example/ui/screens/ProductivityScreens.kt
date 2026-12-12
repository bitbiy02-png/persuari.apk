package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CalendarEventEntity
import com.example.data.local.TodoPriorities
import com.example.data.local.TodoTaskEntity
import com.example.ui.UniverseUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val idLocale = Locale.forLanguageTag("id-ID")

fun normalizeDayMillis(millis: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

@Composable
fun ProductivityScreen(
    state: UniverseUiState,
    onSaveTodo: (Long, String, String, String, String, Long, Boolean) -> Unit,
    onToggleTodo: (TodoTaskEntity) -> Unit,
    onDeleteTodo: (Long) -> Unit,
    onSaveEvent: (Long, String, String, Long, String, String) -> Unit,
    onDeleteEvent: (Long) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val uColors = LocalUniverseColors.current
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary

    val todayMillis = remember { normalizeDayMillis(System.currentTimeMillis()) }
    var selectedDateMillis by remember { mutableLongStateOf(todayMillis) }
    var displayedMonthCal by remember {
        mutableStateOf(Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        })
    }

    var taskFilter by remember { mutableIntStateOf(0) } // 0 = Semua Aktif, 1 = Tanggal Ini, 2 = Selesai
    var showTodoDialog by remember { mutableStateOf(false) }
    var editingTodo by remember { mutableStateOf<TodoTaskEntity?>(null) }
    var showEventDialog by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<CalendarEventEntity?>(null) }
    var pendingDeleteTodo by remember { mutableStateOf<TodoTaskEntity?>(null) }
    var pendingDeleteEvent by remember { mutableStateOf<CalendarEventEntity?>(null) }

    val selectedDayEvents = remember(state.calendarEvents, selectedDateMillis) {
        state.calendarEvents.filter { normalizeDayMillis(it.dateMillis) == selectedDateMillis }
    }

    val filteredTodos = remember(state.todoTasks, taskFilter, selectedDateMillis) {
        when (taskFilter) {
            1 -> state.todoTasks.filter {
                it.dueDateMillis > 0L && normalizeDayMillis(it.dueDateMillis) == selectedDateMillis
            }
            2 -> state.todoTasks.filter { it.isCompleted }
            else -> state.todoTasks.filter { !it.isCompleted }
        }
    }

    val eventDaysSet = remember(state.calendarEvents) {
        state.calendarEvents.map { normalizeDayMillis(it.dateMillis) }.toSet()
    }
    val todoDaysSet = remember(state.todoTasks) {
        state.todoTasks.filter { !it.isCompleted && it.dueDateMillis > 0L }
            .map { normalizeDayMillis(it.dueDateMillis) }
            .toSet()
    }

    if (pendingDeleteTodo != null) {
        ConfirmDeleteDialog(
            title = "Hapus Tugas?",
            message = "Tugas “${pendingDeleteTodo!!.title}” akan dihapus permanen.",
            onConfirm = {
                onDeleteTodo(pendingDeleteTodo!!.id)
                pendingDeleteTodo = null
            },
            onDismiss = { pendingDeleteTodo = null }
        )
    }

    if (pendingDeleteEvent != null) {
        ConfirmDeleteDialog(
            title = "Hapus Jadwal?",
            message = "Jadwal “${pendingDeleteEvent!!.title}” akan dihapus dari kalender.",
            onConfirm = {
                onDeleteEvent(pendingDeleteEvent!!.id)
                pendingDeleteEvent = null
            },
            onDismiss = { pendingDeleteEvent = null }
        )
    }

    if (showTodoDialog) {
        TodoEditorDialog(
            existing = editingTodo,
            defaultDueMillis = selectedDateMillis,
            onSave = { id, title, notes, cat, prio, due, done ->
                onSaveTodo(id, title, notes, cat, prio, due, done)
                showTodoDialog = false
                editingTodo = null
            },
            onDismiss = {
                showTodoDialog = false
                editingTodo = null
            }
        )
    }

    if (showEventDialog) {
        CalendarEventDialog(
            existing = editingEvent,
            defaultDateMillis = selectedDateMillis,
            onSave = { id, title, desc, date, time, cat ->
                onSaveEvent(id, title, desc, date, time, cat)
                showEventDialog = false
                editingEvent = null
            },
            onDismiss = {
                showEventDialog = false
                editingEvent = null
            }
        )
    }

    UniverseBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                EditorialTopBar(
                    title = "Kalender & Tugas",
                    subtitle = "Produktivitas Pribadi",
                    onBack = onBack,
                    actions = {
                        TextButton(onClick = {
                            selectedDateMillis = todayMillis
                            displayedMonthCal = Calendar.getInstance().apply {
                                set(Calendar.DAY_OF_MONTH, 1)
                                set(Calendar.HOUR_OF_DAY, 0)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                        }) {
                            Text("Hari Ini", color = uColors.primary)
                        }
                    }
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        editingTodo = null
                        showTodoDialog = true
                    },
                    shape = CircleShape,
                    containerColor = uColors.primary,
                    contentColor = onPrimaryColor,
                    modifier = Modifier.testTag("add_todo_fab")
                ) {
                    Icon(Icons.Outlined.AddTask, contentDescription = "Tambah Tugas")
                }
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .testTag("productivity_screen"),
                contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    MonthlyCalendarCard(
                        monthCalendar = displayedMonthCal,
                        selectedDateMillis = selectedDateMillis,
                        todayMillis = todayMillis,
                        eventDays = eventDaysSet,
                        todoDays = todoDaysSet,
                        onPrevMonth = {
                            displayedMonthCal = (displayedMonthCal.clone() as Calendar).apply {
                                add(Calendar.MONTH, -1)
                            }
                        },
                        onNextMonth = {
                            displayedMonthCal = (displayedMonthCal.clone() as Calendar).apply {
                                add(Calendar.MONTH, 1)
                            }
                        },
                        onSelectDate = { selectedDateMillis = it }
                    )
                }

                // Selected Day Agenda
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "AGENDA TANGGAL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = uColors.primary
                                )
                                Text(
                                    text = formatFullDate(selectedDateMillis),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = uColors.inkPrimary
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    editingEvent = null
                                    showEventDialog = true
                                },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, uColors.primary.copy(alpha = 0.6f)),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("add_calendar_event_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Event,
                                    contentDescription = null,
                                    tint = uColors.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Tambah Jadwal", color = uColors.primary, style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        if (selectedDayEvents.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(uColors.cardCorner),
                                color = uColors.cardSurface,
                                border = BorderStroke(1.dp, uColors.hairlineBorder)
                            ) {
                                Text(
                                    text = "Belum ada jadwal tercatat pada tanggal ini.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = uColors.inkMuted,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp)
                                )
                            }
                        } else {
                            selectedDayEvents.forEach { ev ->
                                EditorialCard(
                                    onClick = {
                                        editingEvent = ev
                                        showEventDialog = true
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .height(36.dp)
                                                .background(uColors.primary, RoundedCornerShape(2.dp))
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = ev.category.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = uColors.primary
                                                )
                                                if (ev.timeLabel.isNotBlank()) {
                                                    Text(
                                                        text = "• ${ev.timeLabel}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = uColors.secondary
                                                    )
                                                }
                                            }
                                            Text(ev.title, style = MaterialTheme.typography.titleMedium, color = uColors.inkPrimary)
                                            if (ev.description.isNotBlank()) {
                                                Text(
                                                    ev.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = uColors.inkSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        IconButton(onClick = { pendingDeleteEvent = ev }) {
                                            Icon(Icons.Outlined.Delete, contentDescription = "Hapus jadwal", tint = uColors.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // To-Do List Header & Reference 1 Pills
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val activeCount = state.todoTasks.count { !it.isCompleted }
                        val doneCount = state.todoTasks.count { it.isCompleted }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Daftar Tugas",
                                style = MaterialTheme.typography.headlineMedium,
                                color = uColors.inkPrimary
                            )
                            Text(
                                text = "$activeCount aktif • $doneCount selesai",
                                style = MaterialTheme.typography.labelMedium,
                                color = uColors.primary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            UniverseTagChip(
                                label = "Tugas Aktif",
                                selected = taskFilter == 0,
                                onClick = { taskFilter = 0 }
                            )
                            UniverseTagChip(
                                label = "Tanggal Dipilih",
                                selected = taskFilter == 1,
                                onClick = { taskFilter = 1 }
                            )
                            UniverseTagChip(
                                label = "Selesai",
                                selected = taskFilter == 2,
                                onClick = { taskFilter = 2 }
                            )
                        }
                    }
                }

                if (filteredTodos.isEmpty()) {
                    item {
                        EmptyUniverseState(
                            icon = Icons.Outlined.CheckCircle,
                            title = if (taskFilter == 2) "Belum ada tugas yang diselesaikan" else "Daftar tugas masih kosong",
                            description = "Buat tugas harian atau target belajar dengan prioritas dan tenggat tanggal.",
                            actionText = "Tambah Tugas",
                            onAction = {
                                editingTodo = null
                                showTodoDialog = true
                            }
                        )
                    }
                } else {
                    items(filteredTodos, key = { it.id }) { task ->
                        TodoTaskRow(
                            task = task,
                            onToggle = { onToggleTodo(task) },
                            onEdit = {
                                editingTodo = task
                                showTodoDialog = true
                            },
                            onDelete = { pendingDeleteTodo = task },
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyCalendarCard(
    monthCalendar: Calendar,
    selectedDateMillis: Long,
    todayMillis: Long,
    eventDays: Set<Long>,
    todoDays: Set<Long>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (Long) -> Unit
) {
    val uColors = LocalUniverseColors.current
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val monthTitle = remember(monthCalendar.timeInMillis) {
        SimpleDateFormat("MMMM yyyy", idLocale).format(Date(monthCalendar.timeInMillis))
            .replaceFirstChar { it.uppercase() }
    }

    val dayCells = remember(monthCalendar.timeInMillis) {
        val cal = (monthCalendar.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val mondayOffset = if (firstDayOfWeek == Calendar.SUNDAY) 6 else firstDayOfWeek - Calendar.MONDAY
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        buildList<Long?> {
            repeat(mondayOffset) { add(null) }
            for (d in 1..daysInMonth) {
                cal.set(Calendar.DAY_OF_MONTH, d)
                add(normalizeDayMillis(cal.timeInMillis))
            }
            while (size % 7 != 0) add(null)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .testTag("monthly_calendar_card"),
        shape = RoundedCornerShape(uColors.cardCorner),
        color = uColors.cardSurface,
        border = BorderStroke(1.dp, uColors.hairlineBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPrevMonth) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Bulan sebelumnya",
                        tint = uColors.inkPrimary
                    )
                }
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = uColors.inkPrimary
                )
                IconButton(onClick = onNextMonth) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Bulan berikutnya",
                        tint = uColors.inkPrimary
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").forEach { dayName ->
                    Text(
                        text = dayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = uColors.inkMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            dayCells.chunked(7).forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    week.forEach { dayMillis ->
                        if (dayMillis == null) {
                            Spacer(modifier = Modifier.weight(1f).height(44.dp))
                        } else {
                            val dayNum = remember(dayMillis) {
                                Calendar.getInstance().apply { timeInMillis = dayMillis }.get(Calendar.DAY_OF_MONTH)
                            }
                            val isSelected = dayMillis == selectedDateMillis
                            val isToday = dayMillis == todayMillis
                            val hasEvent = dayMillis in eventDays
                            val hasTodo = dayMillis in todoDays

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            isSelected -> uColors.primary
                                            isToday -> uColors.primarySoft
                                            else -> Color.Transparent
                                        }
                                    )
                                    .then(
                                        if (isToday && !isSelected) {
                                            Modifier.border(1.dp, uColors.primary.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { onSelectDate(dayMillis) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = dayNum.toString(),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = when {
                                        isSelected -> onPrimaryColor
                                        isToday -> uColors.primaryDeep
                                        else -> uColors.inkPrimary
                                    }
                                )
                                if (hasEvent || hasTodo) {
                                    Spacer(Modifier.height(2.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        if (hasEvent) {
                                            Box(
                                                modifier = Modifier
                                                    .size(4.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) onPrimaryColor else uColors.tertiary)
                                            )
                                        }
                                        if (hasTodo) {
                                            Box(
                                                modifier = Modifier
                                                    .size(4.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) onPrimaryColor.copy(alpha = 0.8f) else uColors.secondary)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodoTaskRow(
    task: TodoTaskEntity,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    val priorityColor = when (task.priority) {
        TodoPriorities.HIGH -> uColors.error
        TodoPriorities.LOW -> uColors.success
        else -> uColors.tertiary
    }

    EditorialCard(modifier = modifier, onClick = onEdit) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggle,
                modifier = Modifier.testTag("todo_toggle_${task.id}")
            ) {
                Icon(
                    imageVector = if (task.isCompleted) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = if (task.isCompleted) "Tandai belum selesai" else "Tandai selesai",
                    tint = if (task.isCompleted) uColors.success else uColors.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = task.priority,
                        style = MaterialTheme.typography.labelSmall,
                        color = priorityColor
                    )
                    Text(
                        text = "• ${task.category}",
                        style = MaterialTheme.typography.labelSmall,
                        color = uColors.inkSecondary
                    )
                    if (task.dueDateMillis > 0L) {
                        Text(
                            text = "• ${formatShortDate(task.dueDateMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = uColors.primary
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (task.isCompleted) uColors.inkMuted else uColors.inkPrimary
                )
                if (task.notes.isNotBlank()) {
                    Text(
                        text = task.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = uColors.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Hapus tugas", tint = uColors.error)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodoEditorDialog(
    existing: TodoTaskEntity?,
    defaultDueMillis: Long,
    onSave: (Long, String, String, String, String, Long, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "Belajar") }
    var priority by remember { mutableStateOf(existing?.priority ?: TodoPriorities.MEDIUM) }
    var dueDateMillis by remember {
        mutableLongStateOf(
            when {
                existing != null -> existing.dueDateMillis
                else -> defaultDueMillis
            }
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = if (dueDateMillis > 0L) dueDateMillis else defaultDueMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(containerColor = uColors.cardSurfaceSolid),
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { dueDateMillis = normalizeDayMillis(it) }
                    showDatePicker = false
                }) { Text("Pilih", color = uColors.primary) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal", color = uColors.inkSecondary) }
            }
        ) { DatePicker(state = state, colors = universeDatePickerColors(uColors)) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = uColors.cardSurfaceSolid,
        titleContentColor = uColors.inkPrimary,
        textContentColor = uColors.inkSecondary,
        title = { Text(if (existing == null) "Tugas Baru" else "Sunting Tugas") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Tugas") },
                    placeholder = { Text("Misalnya: Selesaikan bacaan bab 3") },
                    modifier = Modifier.testTag("todo_title_input"),
                    colors = universeTextFieldColors()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori") },
                    colors = universeTextFieldColors()
                )
                Text("Prioritas", style = MaterialTheme.typography.labelSmall, color = uColors.inkSecondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(TodoPriorities.HIGH, TodoPriorities.MEDIUM, TodoPriorities.LOW).forEach { p ->
                        UniverseTagChip(label = p, selected = priority == p, onClick = { priority = p })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        border = BorderStroke(1.dp, uColors.hairlineBorder)
                    ) {
                        Text(
                            text = if (dueDateMillis > 0L) "Tenggat: ${formatShortDate(dueDateMillis)}" else "Atur Tenggat",
                            color = uColors.primary
                        )
                    }
                    if (dueDateMillis > 0L) {
                        TextButton(onClick = { dueDateMillis = 0L }) {
                            Text("Tanpa Tanggal", color = uColors.inkSecondary)
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan (opsional)") },
                    minLines = 2,
                    colors = universeTextFieldColors()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        existing?.id ?: 0L,
                        title,
                        notes,
                        category,
                        priority,
                        dueDateMillis,
                        existing?.isCompleted ?: false
                    )
                },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = uColors.primary, contentColor = onPrimaryColor),
                modifier = Modifier.testTag("save_todo_button")
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal", color = uColors.inkSecondary) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarEventDialog(
    existing: CalendarEventEntity?,
    defaultDateMillis: Long,
    onSave: (Long, String, String, Long, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var timeLabel by remember { mutableStateOf(existing?.timeLabel ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "Fokus") }
    var dateMillis by remember { mutableLongStateOf(existing?.dateMillis ?: defaultDateMillis) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(containerColor = uColors.cardSurfaceSolid),
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { dateMillis = normalizeDayMillis(it) }
                    showDatePicker = false
                }) { Text("Pilih", color = uColors.primary) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal", color = uColors.inkSecondary) }
            }
        ) { DatePicker(state = state, colors = universeDatePickerColors(uColors)) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = uColors.cardSurfaceSolid,
        titleContentColor = uColors.inkPrimary,
        textContentColor = uColors.inkSecondary,
        title = { Text(if (existing == null) "Jadwal Kalender Baru" else "Sunting Jadwal") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    border = BorderStroke(1.dp, uColors.hairlineBorder)
                ) {
                    Text("Tanggal: ${formatFullDate(dateMillis)}", color = uColors.primary)
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Agenda / Jadwal") },
                    modifier = Modifier.testTag("calendar_event_title_input"),
                    colors = universeTextFieldColors()
                )
                OutlinedTextField(
                    value = timeLabel,
                    onValueChange = { timeLabel = it },
                    label = { Text("Waktu (mis. 09:00 - 10:30)") },
                    colors = universeTextFieldColors()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori (mis. Fokus, Riset, Membaca)") },
                    colors = universeTextFieldColors()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Catatan Jadwal") },
                    minLines = 2,
                    colors = universeTextFieldColors()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(existing?.id ?: 0L, title, description, dateMillis, timeLabel, category)
                },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = uColors.primary, contentColor = onPrimaryColor),
                modifier = Modifier.testTag("save_calendar_event_button")
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal", color = uColors.inkSecondary) }
        }
    )
}
