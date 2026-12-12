package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.*
import com.example.learning.AcademicReminderScheduler
import com.example.learning.LearningUiState
import com.example.ui.components.EditorialTopBar
import com.example.ui.components.ReflectAtmosphereBackdrop
import com.example.ui.theme.LocalUniverseColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val plannerLocale = Locale.forLanguageTag("id-ID")

@Composable
fun SchoolPlannerScreen(
    learningState: LearningUiState,
    onBack: () -> Unit,
    onSaveSubject: (Long, String, String, String, String, String) -> Unit,
    onDeleteSubject: (Long) -> Unit,
    onSaveTimetableSlot: (Long, Long, Int, String, Int, Int, String, String, Int, Boolean) -> Unit,
    onMoveSlot: (Int, Long, Boolean) -> Unit,
    onDeleteSlot: (Long) -> Unit,
    onSaveAcademicEvent: (Long, Long?, String, String, String, Long, Int, Boolean) -> Unit,
    onToggleEventCompleted: (AcademicEventEntity) -> Unit,
    onDeleteEvent: (Long) -> Unit,
    onOpenCornellForSubject: (Long) -> Unit,
    onSendTestNotification: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val uColors = LocalUniverseColors.current

    var plannerTab by remember { mutableIntStateOf(0) } // 0 = Harian, 1 = Jadwal Mingguan, 2 = Kalender & Mapel
    var selectedDayOfWeek by remember {
        mutableIntStateOf(calendarDayToIso(Calendar.getInstance().get(Calendar.DAY_OF_WEEK)))
    }
    var showSlotDialog by remember { mutableStateOf(false) }
    var editingSlot by remember { mutableStateOf<TimetableSlotEntity?>(null) }
    var showEventDialog by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<AcademicEventEntity?>(null) }
    var showSubjectDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<SubjectEntity?>(null) }

    var hasNotifPermission by remember {
        mutableStateOf(AcademicReminderScheduler.hasNotificationPermission(context))
    }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    val subjectMap = remember(learningState.subjects) {
        learningState.subjects.associateBy { it.id }
    }
    val todayIso = remember { calendarDayToIso(Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) }
    val todaySlots = remember(learningState.timetableSlots, todayIso) {
        learningState.timetableSlots.filter { it.dayOfWeek == todayIso }.sortedWith(compareBy({ it.sortOrder }, { it.startMinutes }))
    }
    val selectedDaySlots = remember(learningState.timetableSlots, selectedDayOfWeek) {
        learningState.timetableSlots.filter { it.dayOfWeek == selectedDayOfWeek }.sortedWith(compareBy({ it.sortOrder }, { it.startMinutes }))
    }
    val pendingEvents = remember(learningState.academicEvents) {
        learningState.academicEvents.filter { !it.isCompleted }
    }
    val completedEvents = remember(learningState.academicEvents) {
        learningState.academicEvents.filter { it.isCompleted }
    }

    if (showSubjectDialog) {
        SubjectEditorDialog(
            existing = editingSubject,
            onSave = { id, name, code, teacher, room, color ->
                onSaveSubject(id, name, code, teacher, room, color)
                showSubjectDialog = false
                editingSubject = null
            },
            onDismiss = {
                showSubjectDialog = false
                editingSubject = null
            }
        )
    }

    if (showSlotDialog) {
        TimetableSlotDialog(
            existing = editingSlot,
            defaultDay = selectedDayOfWeek,
            subjects = learningState.subjects,
            onSave = { id, subjId, day, period, startMin, endMin, room, teacher, remMin, remOn ->
                onSaveTimetableSlot(id, subjId, day, period, startMin, endMin, room, teacher, remMin, remOn)
                showSlotDialog = false
                editingSlot = null
            },
            onDismiss = {
                showSlotDialog = false
                editingSlot = null
            }
        )
    }

    if (showEventDialog) {
        AcademicEventEditorDialog(
            existing = editingEvent,
            subjects = learningState.subjects,
            onSave = { id, subjId, type, title, desc, startMs, remMin, remOn ->
                onSaveAcademicEvent(id, subjId, type, title, desc, startMs, remMin, remOn)
                showEventDialog = false
                editingEvent = null
            },
            onDismiss = {
                showEventDialog = false
                editingEvent = null
            }
        )
    }

    ReflectAtmosphereBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                EditorialTopBar(
                    title = "School Planner",
                    subtitle = "${learningState.activeAccount.displayName} • TA ${learningState.activeAccount.academicYear}",
                    onBack = onBack,
                    actions = {
                        IconButton(
                            onClick = {
                                if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onSendTestNotification()
                                }
                            },
                            modifier = Modifier.testTag("planner_test_notification_button")
                        ) {
                            Icon(
                                imageVector = if (hasNotifPermission) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                                contentDescription = "Uji Notifikasi Pengingat",
                                tint = uColors.primary
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .testTag("school_planner_screen")
            ) {
                // Mode Selector Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Harian", "Mingguan", "Kalender & Mapel").forEachIndexed { idx, label ->
                        FilterChip(
                            selected = plannerTab == idx,
                            onClick = { plannerTab = idx },
                            label = { Text(label, fontSize = 12.sp) },
                            colors = plannerFilterChipColors(uColors),
                            modifier = Modifier.testTag("planner_tab_$idx")
                        )
                    }
                }

                when (plannerTab) {
                    0 -> {
                        // DAILY PLANNER
                        val nowCal = Calendar.getInstance()
                        val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
                        val nextSlot = todaySlots.firstOrNull { it.endMinutes > nowMinutes }

                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (nextSlot != null) {
                                val subj = subjectMap[nextSlot.subjectId]
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = uColors.primarySoft,
                                        border = BorderStroke(1.dp, uColors.primary.copy(alpha = 0.4f))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Kelas Berikutnya (${isoDayLabel(todayIso)})", fontSize = 11.sp, color = uColors.primaryDeep, fontWeight = FontWeight.Bold)
                                                Text(subj?.name ?: "Pelajaran", style = MaterialTheme.typography.titleMedium, color = uColors.inkPrimary, fontWeight = FontWeight.Bold)
                                                Text(
                                                    "${AcademicReminderScheduler.formatMinutes(nextSlot.startMinutes)} – ${AcademicReminderScheduler.formatMinutes(nextSlot.endMinutes)} • ${nextSlot.roomOverride.ifBlank { subj?.defaultRoom.orEmpty() }}",
                                                    fontSize = 12.sp,
                                                    color = uColors.inkSecondary
                                                )
                                            }
                                            TextButton(onClick = { onOpenCornellForSubject(nextSlot.subjectId) }) {
                                                Text("Catatan")
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Pelajaran Hari Ini (${isoDayLabel(todayIso)})", style = MaterialTheme.typography.titleSmall, color = uColors.inkPrimary)
                                    TextButton(onClick = {
                                        plannerTab = 1
                                        selectedDayOfWeek = todayIso
                                    }) {
                                        Text("Ubah Jadwal")
                                    }
                                }
                            }

                            if (todaySlots.isEmpty()) {
                                item {
                                    EmptyPlannerBox(
                                        title = "Tidak ada kelas terjadwal hari ini",
                                        subtitle = "Tambahkan mata pelajaran dan atur jam pelajaran di tab Mingguan.",
                                        actionLabel = "Atur Jadwal",
                                        onAction = { plannerTab = 1 }
                                    )
                                }
                            } else {
                                itemsIndexed(todaySlots, key = { _, it -> it.id }) { _, slot ->
                                    val subj = subjectMap[slot.subjectId]
                                    TimetableSlotRowCard(
                                        slot = slot,
                                        subject = subj,
                                        showReorder = false,
                                        onClickCornell = { onOpenCornellForSubject(slot.subjectId) },
                                        onToggleReminder = {
                                            onSaveTimetableSlot(
                                                slot.id, slot.subjectId, slot.dayOfWeek, slot.periodLabel,
                                                slot.startMinutes, slot.endMinutes, slot.roomOverride,
                                                slot.teacherOverride, slot.reminderMinutesBefore, !slot.reminderEnabled
                                            )
                                        },
                                        onEdit = { editingSlot = slot; showSlotDialog = true },
                                        onMoveUp = {},
                                        onMoveDown = {},
                                        onDelete = { onDeleteSlot(slot.id) }
                                    )
                                }
                            }

                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Tugas & Agenda (${pendingEvents.size} aktif)", style = MaterialTheme.typography.titleSmall, color = uColors.inkPrimary)
                                    TextButton(
                                        onClick = { editingEvent = null; showEventDialog = true },
                                        modifier = Modifier.testTag("planner_add_event_button")
                                    ) {
                                        Text("+ Agenda/Ujian")
                                    }
                                }
                            }

                            itemsIndexed(pendingEvents + completedEvents, key = { _, e -> e.id }) { _, ev ->
                                val subjName = ev.subjectId?.let { subjectMap[it]?.name }.orEmpty()
                                AcademicEventRowCard(
                                    event = ev,
                                    subjectName = subjName,
                                    onToggleComplete = { onToggleEventCompleted(ev) },
                                    onToggleReminder = {
                                        onSaveAcademicEvent(
                                            ev.id, ev.subjectId, ev.eventType, ev.title, ev.description,
                                            ev.startMillis, ev.reminderMinutesBefore, !ev.reminderEnabled
                                        )
                                    },
                                    onEdit = { editingEvent = ev; showEventDialog = true },
                                    onDelete = { onDeleteEvent(ev.id) }
                                )
                            }
                        }
                    }

                    1 -> {
                        // WEEKLY TIMETABLE (Senin–Minggu)
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                (1..7).forEach { day ->
                                    FilterChip(
                                        selected = selectedDayOfWeek == day,
                                        onClick = { selectedDayOfWeek = day },
                                        label = { Text(isoDayLabel(day), fontSize = 12.sp) },
                                        colors = plannerFilterChipColors(uColors),
                                        modifier = Modifier.testTag("planner_day_$day")
                                    )
                                }
                            }

                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Jadwal ${isoDayLabel(selectedDayOfWeek)}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = uColors.inkPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (learningState.subjects.isEmpty()) {
                                                OutlinedButton(onClick = { editingSubject = null; showSubjectDialog = true }) {
                                                    Text("+ Mapel Dulu")
                                                }
                                            }
                                            Button(
                                                onClick = {
                                                    if (learningState.subjects.isEmpty()) {
                                                        editingSubject = null
                                                        showSubjectDialog = true
                                                    } else {
                                                        editingSlot = null
                                                        showSlotDialog = true
                                                    }
                                                },
                                                modifier = Modifier.testTag("planner_add_slot_button")
                                            ) {
                                                Text("+ Pelajaran")
                                            }
                                        }
                                    }
                                }

                                if (selectedDaySlots.isEmpty()) {
                                    item {
                                        EmptyPlannerBox(
                                            title = "Jadwal ${isoDayLabel(selectedDayOfWeek)} masih kosong",
                                            subtitle = if (learningState.subjects.isEmpty()) {
                                                "Tambahkan mata pelajaran terlebih dahulu lalu susun periode kelasnya."
                                            } else {
                                                "Tekan “+ Pelajaran” untuk menambah jam pelajaran di hari ${isoDayLabel(selectedDayOfWeek)}."
                                            },
                                            actionLabel = if (learningState.subjects.isEmpty()) "+ Tambah Mapel" else "+ Tambah Pelajaran",
                                            onAction = {
                                                if (learningState.subjects.isEmpty()) {
                                                    editingSubject = null
                                                    showSubjectDialog = true
                                                } else {
                                                    editingSlot = null
                                                    showSlotDialog = true
                                                }
                                            }
                                        )
                                    }
                                } else {
                                    itemsIndexed(selectedDaySlots, key = { _, s -> s.id }) { index, slot ->
                                        TimetableSlotRowCard(
                                            slot = slot,
                                            subject = subjectMap[slot.subjectId],
                                            showReorder = true,
                                            onClickCornell = { onOpenCornellForSubject(slot.subjectId) },
                                            onToggleReminder = {
                                                onSaveTimetableSlot(
                                                    slot.id, slot.subjectId, slot.dayOfWeek, slot.periodLabel,
                                                    slot.startMinutes, slot.endMinutes, slot.roomOverride,
                                                    slot.teacherOverride, slot.reminderMinutesBefore, !slot.reminderEnabled
                                                )
                                            },
                                            onEdit = { editingSlot = slot; showSlotDialog = true },
                                            onMoveUp = { if (index > 0) onMoveSlot(selectedDayOfWeek, slot.id, true) },
                                            onMoveDown = { if (index < selectedDaySlots.lastIndex) onMoveSlot(selectedDayOfWeek, slot.id, false) },
                                            onDelete = { onDeleteSlot(slot.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        // ACADEMIC CALENDAR & SUBJECTS MANAGEMENT
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Daftar Mata Pelajaran (${learningState.subjects.size})", style = MaterialTheme.typography.titleMedium, color = uColors.inkPrimary)
                                    Button(
                                        onClick = { editingSubject = null; showSubjectDialog = true },
                                        modifier = Modifier.testTag("planner_add_subject_button")
                                    ) {
                                        Text("+ Mapel")
                                    }
                                }
                            }

                            itemsIndexed(learningState.subjects, key = { _, s -> s.id }) { _, subj ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = uColors.cardSurface,
                                    border = BorderStroke(1.dp, uColors.hairlineBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(parseHexColor(subj.colorHex, uColors.primary))
                                            )
                                            Column {
                                                Text(
                                                    text = if (subj.code.isNotBlank()) "${subj.name} (${subj.code})" else subj.name,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = uColors.inkPrimary
                                                )
                                                Text(
                                                    text = listOfNotNull(
                                                        subj.teacherName.takeIf { it.isNotBlank() },
                                                        subj.defaultRoom.takeIf { it.isNotBlank() }
                                                    ).joinToString(" • ").ifBlank { "Ketuk untuk menyunting" },
                                                    fontSize = 12.sp,
                                                    color = uColors.inkSecondary
                                                )
                                            }
                                        }
                                        Row {
                                            IconButton(onClick = { editingSubject = subj; showSubjectDialog = true }) {
                                                Icon(Icons.Outlined.Edit, "Edit mapel", tint = uColors.inkSecondary)
                                            }
                                            IconButton(onClick = { onDeleteSubject(subj.id) }) {
                                                Icon(Icons.Outlined.Delete, "Hapus mapel", tint = uColors.error)
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = uColors.hairlineBorder)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Kalender Akademik & Sesi Belajar", style = MaterialTheme.typography.titleMedium, color = uColors.inkPrimary)
                                    OutlinedButton(onClick = { editingEvent = null; showEventDialog = true }) {
                                        Text("+ Agenda")
                                    }
                                }
                            }

                            itemsIndexed(learningState.academicEvents, key = { _, e -> e.id }) { _, ev ->
                                AcademicEventRowCard(
                                    event = ev,
                                    subjectName = ev.subjectId?.let { subjectMap[it]?.name }.orEmpty(),
                                    onToggleComplete = { onToggleEventCompleted(ev) },
                                    onToggleReminder = {
                                        onSaveAcademicEvent(
                                            ev.id, ev.subjectId, ev.eventType, ev.title, ev.description,
                                            ev.startMillis, ev.reminderMinutesBefore, !ev.reminderEnabled
                                        )
                                    },
                                    onEdit = { editingEvent = ev; showEventDialog = true },
                                    onDelete = { onDeleteEvent(ev.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimetableSlotRowCard(
    slot: TimetableSlotEntity,
    subject: SubjectEntity?,
    showReorder: Boolean,
    onClickCornell: () -> Unit,
    onToggleReminder: () -> Unit,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    val accent = parseHexColor(subject?.colorHex.orEmpty(), uColors.primary)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = uColors.cardSurface,
        border = BorderStroke(1.dp, uColors.hairlineBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(accent)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = subject?.name ?: "Pelajaran",
                    fontWeight = FontWeight.SemiBold,
                    color = uColors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append("${AcademicReminderScheduler.formatMinutes(slot.startMinutes)} – ${AcademicReminderScheduler.formatMinutes(slot.endMinutes)}")
                        if (slot.periodLabel.isNotBlank()) append(" • ${slot.periodLabel}")
                    },
                    fontSize = 12.sp,
                    color = accent,
                    fontWeight = FontWeight.Medium
                )
                val meta = listOfNotNull(
                    slot.teacherOverride.ifBlank { subject?.teacherName.orEmpty() }.takeIf { it.isNotBlank() },
                    slot.roomOverride.ifBlank { subject?.defaultRoom.orEmpty() }.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(meta, fontSize = 11.sp, color = uColors.inkSecondary)
                }
            }

            IconButton(onClick = onClickCornell) {
                Icon(Icons.Outlined.NoteAlt, "Buka catatan Cornell", tint = uColors.primary)
            }
            IconButton(onClick = onToggleReminder) {
                Icon(
                    imageVector = if (slot.reminderEnabled) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                    contentDescription = "Toggle pengingat",
                    tint = if (slot.reminderEnabled) uColors.primary else uColors.inkMuted
                )
            }
            if (showReorder) {
                Column {
                    Icon(Icons.Outlined.KeyboardArrowUp, "Naik", modifier = Modifier.size(20.dp).clickable(onClick = onMoveUp), tint = uColors.inkSecondary)
                    Icon(Icons.Outlined.KeyboardArrowDown, "Turun", modifier = Modifier.size(20.dp).clickable(onClick = onMoveDown), tint = uColors.inkSecondary)
                }
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Outlined.Edit, "Edit", tint = uColors.inkSecondary)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, "Hapus", tint = uColors.error)
            }
        }
    }
}

@Composable
private fun AcademicEventRowCard(
    event: AcademicEventEntity,
    subjectName: String,
    onToggleComplete: () -> Unit,
    onToggleReminder: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    val typeBadge = when (event.eventType) {
        AcademicEventTypes.EXAM -> "UJIAN"
        AcademicEventTypes.ASSIGNMENT -> "TUGAS"
        AcademicEventTypes.STUDY_SESSION -> "SESI BELAJAR"
        else -> "KEGIATAN"
    }
    val dateLabel = remember(event.startMillis) {
        SimpleDateFormat("EEE, dd MMM • HH:mm", plannerLocale).format(Date(event.startMillis))
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = uColors.cardSurface,
        border = BorderStroke(1.dp, uColors.hairlineBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleComplete) {
                Icon(
                    imageVector = if (event.isCompleted) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = "Tandai selesai",
                    tint = if (event.isCompleted) uColors.success else uColors.inkMuted
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(6.dp), color = uColors.primarySoft) {
                        Text(typeBadge, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = uColors.primaryDeep, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                    if (subjectName.isNotBlank()) {
                        Text(subjectName, fontSize = 11.sp, color = uColors.inkSecondary)
                    }
                }
                Text(
                    text = event.title,
                    fontWeight = FontWeight.SemiBold,
                    color = uColors.inkPrimary,
                    textDecoration = if (event.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                )
                Text(dateLabel, fontSize = 11.sp, color = uColors.inkMuted)
            }
            IconButton(onClick = onToggleReminder) {
                Icon(
                    imageVector = if (event.reminderEnabled) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                    contentDescription = "Pengingat",
                    tint = if (event.reminderEnabled) uColors.primary else uColors.inkMuted
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Outlined.Edit, "Sunting", tint = uColors.inkSecondary)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, "Hapus", tint = uColors.error)
            }
        }
    }
}

@Composable
private fun EmptyPlannerBox(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = uColors.cardSurface,
        border = BorderStroke(1.dp, uColors.hairlineBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, fontWeight = FontWeight.SemiBold, color = uColors.inkPrimary)
            Text(subtitle, fontSize = 12.sp, color = uColors.inkSecondary)
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
private fun SubjectEditorDialog(
    existing: SubjectEntity?,
    onSave: (Long, String, String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var code by remember { mutableStateOf(existing?.code.orEmpty()) }
    var teacher by remember { mutableStateOf(existing?.teacherName.orEmpty()) }
    var room by remember { mutableStateOf(existing?.defaultRoom.orEmpty()) }
    val palette = listOf("#4E7C9B", "#6D5B8E", "#5A8A72", "#9A6758", "#3F6E7A")
    var colorHex by remember { mutableStateOf(existing?.colorHex ?: palette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = uColors.cardSurfaceSolid,
        titleContentColor = uColors.inkPrimary,
        textContentColor = uColors.inkSecondary,
        title = { Text(if (existing == null) "Tambah Mata Pelajaran" else "Sunting Mata Pelajaran") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Mata Pelajaran") }, singleLine = true, colors = universeTextFieldColors(), modifier = Modifier.testTag("planner_subject_name_input"))
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Kode (opsional)") }, singleLine = true, colors = universeTextFieldColors())
                OutlinedTextField(value = teacher, onValueChange = { teacher = it }, label = { Text("Guru / Dosen") }, singleLine = true, colors = universeTextFieldColors())
                OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Ruang Kelas") }, singleLine = true, colors = universeTextFieldColors())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex, uColors.primary))
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(existing?.id ?: 0L, name, code, teacher, room, colorHex) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = uColors.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier.testTag("planner_subject_save_button")
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = uColors.inkSecondary) } }
    )
}

@Composable
private fun TimetableSlotDialog(
    existing: TimetableSlotEntity?,
    defaultDay: Int,
    subjects: List<SubjectEntity>,
    onSave: (Long, Long, Int, String, Int, Int, String, String, Int, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    var subjectId by remember { mutableLongStateOf(existing?.subjectId ?: (subjects.firstOrNull()?.id ?: 0L)) }
    var dayOfWeek by remember { mutableIntStateOf(existing?.dayOfWeek ?: defaultDay) }
    var periodLabel by remember { mutableStateOf(existing?.periodLabel ?: "Jam 1–2") }
    var startHour by remember { mutableStateOf(((existing?.startMinutes ?: 450) / 60).toString().padStart(2, '0')) }
    var startMin by remember { mutableStateOf(((existing?.startMinutes ?: 450) % 60).toString().padStart(2, '0')) }
    var endHour by remember { mutableStateOf(((existing?.endMinutes ?: 540) / 60).toString().padStart(2, '0')) }
    var endMin by remember { mutableStateOf(((existing?.endMinutes ?: 540) % 60).toString().padStart(2, '0')) }
    var room by remember { mutableStateOf(existing?.roomOverride.orEmpty()) }
    var teacher by remember { mutableStateOf(existing?.teacherOverride.orEmpty()) }
    var reminderMinutes by remember { mutableIntStateOf(existing?.reminderMinutesBefore ?: 15) }
    var reminderEnabled by remember { mutableStateOf(existing?.reminderEnabled ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = uColors.cardSurfaceSolid,
        titleContentColor = uColors.inkPrimary,
        textContentColor = uColors.inkSecondary,
        title = { Text(if (existing == null) "Tambah Jam Pelajaran" else "Sunting Jam Pelajaran") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pilih Mata Pelajaran", style = MaterialTheme.typography.labelMedium, color = uColors.inkSecondary)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    subjects.forEach { s ->
                        FilterChip(selected = subjectId == s.id, onClick = { subjectId = s.id }, label = { Text(s.name, fontSize = 11.sp) }, colors = plannerFilterChipColors(uColors))
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..7).forEach { d ->
                        FilterChip(selected = dayOfWeek == d, onClick = { dayOfWeek = d }, label = { Text(isoDayLabel(d).take(3), fontSize = 11.sp) }, colors = plannerFilterChipColors(uColors))
                    }
                }
                OutlinedTextField(value = periodLabel, onValueChange = { periodLabel = it }, label = { Text("Label Periode (mis. Jam 1-2)") }, singleLine = true, colors = universeTextFieldColors())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = startHour, onValueChange = { startHour = it.filter(Char::isDigit).take(2) }, label = { Text("Mulai Jam") }, modifier = Modifier.weight(1f), singleLine = true, colors = universeTextFieldColors())
                    OutlinedTextField(value = startMin, onValueChange = { startMin = it.filter(Char::isDigit).take(2) }, label = { Text("Menit") }, modifier = Modifier.weight(1f), singleLine = true, colors = universeTextFieldColors())
                    OutlinedTextField(value = endHour, onValueChange = { endHour = it.filter(Char::isDigit).take(2) }, label = { Text("Selesai Jam") }, modifier = Modifier.weight(1f), singleLine = true, colors = universeTextFieldColors())
                    OutlinedTextField(value = endMin, onValueChange = { endMin = it.filter(Char::isDigit).take(2) }, label = { Text("Menit") }, modifier = Modifier.weight(1f), singleLine = true, colors = universeTextFieldColors())
                }
                OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Ruang (opsional)") }, singleLine = true, colors = universeTextFieldColors())
                OutlinedTextField(value = teacher, onValueChange = { teacher = it }, label = { Text("Pengajar (opsional)") }, singleLine = true, colors = universeTextFieldColors())
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Pengingat ${reminderMinutes}m sebelum kelas", fontSize = 12.sp, color = uColors.inkPrimary)
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sTotal = ((startHour.toIntOrNull() ?: 7).coerceIn(0, 23)) * 60 + ((startMin.toIntOrNull() ?: 0).coerceIn(0, 59))
                    val eTotalRaw = ((endHour.toIntOrNull() ?: 8).coerceIn(0, 23)) * 60 + ((endMin.toIntOrNull() ?: 30).coerceIn(0, 59))
                    val eTotal = maxOf(sTotal + 15, eTotalRaw)
                    if (subjectId > 0L) {
                        onSave(existing?.id ?: 0L, subjectId, dayOfWeek, periodLabel, sTotal, eTotal, room, teacher, reminderMinutes, reminderEnabled)
                    }
                },
                enabled = subjectId > 0L,
                colors = ButtonDefaults.buttonColors(containerColor = uColors.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier.testTag("planner_slot_save_button")
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = uColors.inkSecondary) } }
    )
}

@Composable
private fun AcademicEventEditorDialog(
    existing: AcademicEventEntity?,
    subjects: List<SubjectEntity>,
    onSave: (Long, Long?, String, String, String, Long, Int, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var desc by remember { mutableStateOf(existing?.description.orEmpty()) }
    var selectedType by remember { mutableStateOf(existing?.eventType ?: AcademicEventTypes.ASSIGNMENT) }
    var selectedSubjectId by remember { mutableStateOf(existing?.subjectId) }
    var daysFromToday by remember { mutableStateOf("1") }
    var reminderEnabled by remember { mutableStateOf(existing?.reminderEnabled ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = uColors.cardSurfaceSolid,
        titleContentColor = uColors.inkPrimary,
        textContentColor = uColors.inkSecondary,
        title = { Text(if (existing == null) "Tambah Agenda Akademik" else "Sunting Agenda") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        AcademicEventTypes.ASSIGNMENT to "Tugas",
                        AcademicEventTypes.EXAM to "Ujian",
                        AcademicEventTypes.STUDY_SESSION to "Belajar",
                        AcademicEventTypes.SCHOOL_ACTIVITY to "Kegiatan"
                    ).forEach { (typeKey, lbl) ->
                        FilterChip(selected = selectedType == typeKey, onClick = { selectedType = typeKey }, label = { Text(lbl, fontSize = 11.sp) }, colors = plannerFilterChipColors(uColors))
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul Agenda / Ujian / PR") }, singleLine = true, colors = universeTextFieldColors(), modifier = Modifier.testTag("planner_event_title_input"))
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Catatan") }, colors = universeTextFieldColors())
                if (existing == null) {
                    OutlinedTextField(value = daysFromToday, onValueChange = { daysFromToday = it.filter(Char::isDigit).take(3) }, label = { Text("Berapa hari lagi dari hari ini (0 = hari ini)") }, singleLine = true, colors = universeTextFieldColors())
                }
                if (subjects.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = selectedSubjectId == null, onClick = { selectedSubjectId = null }, label = { Text("Umum", fontSize = 11.sp) }, colors = plannerFilterChipColors(uColors))
                        subjects.forEach { s ->
                            FilterChip(selected = selectedSubjectId == s.id, onClick = { selectedSubjectId = s.id }, label = { Text(s.name, fontSize = 11.sp) }, colors = plannerFilterChipColors(uColors))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Aktifkan pengingat", fontSize = 12.sp, color = uColors.inkPrimary)
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val targetMillis = existing?.startMillis ?: run {
                        val days = daysFromToday.toIntOrNull() ?: 1
                        Calendar.getInstance().apply {
                            add(Calendar.DAY_OF_YEAR, days)
                            set(Calendar.HOUR_OF_DAY, 8)
                            set(Calendar.MINUTE, 0)
                        }.timeInMillis
                    }
                    if (title.isNotBlank()) {
                        onSave(existing?.id ?: 0L, selectedSubjectId, selectedType, title, desc, targetMillis, 60, reminderEnabled)
                    }
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = uColors.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier.testTag("planner_event_save_button")
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = uColors.inkSecondary) } }
    )
}

@Composable
private fun plannerFilterChipColors(uColors: com.example.ui.theme.UniverseColorTokens): SelectableChipColors {
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    return FilterChipDefaults.filterChipColors(
        containerColor = uColors.sandSurface,
        labelColor = uColors.inkSecondary,
        selectedContainerColor = uColors.primary,
        selectedLabelColor = onPrimary,
        selectedLeadingIconColor = onPrimary
    )
}
