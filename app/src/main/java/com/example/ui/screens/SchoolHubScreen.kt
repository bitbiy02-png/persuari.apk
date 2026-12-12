package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.*
import com.example.learning.*
import com.example.ui.UniverseUiState
import com.example.ui.components.LocalFileImage
import com.example.ui.theme.LocalUniverseColors
import com.example.ui.theme.LocalUniverseIsDark
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val schoolLocale = Locale.forLanguageTag("id-ID")

enum class SchoolHubTab(val label: String) {
    HOME("Home"),
    ASESMENT("Asesment"),
    BUKU("Buku Pelajaran"),
    SARAN("Saran"),
    DOWNLOAD("Download")
}

private data class SchoolHeroSlide(
    val badge: String,
    val chips: List<String>,
    val title: String,
    val description: String,
    val primaryLabel: String,
    val secondaryLabel: String,
    val gradient: List<Color>,
    val onPrimary: () -> Unit,
    val onSecondary: () -> Unit
)

@Composable
fun SchoolHubScreen(
    universeState: UniverseUiState,
    learningState: LearningUiState,
    onBack: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenCornellList: (Long) -> Unit,
    onOpenCornellEditor: (Long, Long) -> Unit,
    onOpenArchive: (Long) -> Unit,
    onOpenBookReader: (String) -> Unit,
    onOpenBrowser: (String) -> Unit,
    onOpenLunariChat: () -> Unit,
    onSwitchAccount: (String, String) -> Boolean,
    onCreateAccount: (String, String, String, String, String) -> Unit,
    onDeleteAccount: (String) -> Unit,
    onAddSubject: (String, String, String, String, String) -> Unit,
    onGenerateAssessment: (Long?, String, String) -> Unit,
    onUpdateAssessmentScore: (LearningAssessmentEntity, Int) -> Unit,
    onDeleteAssessment: (Long) -> Unit,
    onAskAcademicTutor: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val uColors = LocalUniverseColors.current
    val isDark = LocalUniverseIsDark.current

    // Glassmorphic palette faithful to attached reference image in dark/light variants
    val bgTop = if (isDark) Color(0xFF1C232B) else Color(0xFF7D939B)
    val bgMid = if (isDark) Color(0xFF28323D) else Color(0xFF9EB0B5)
    val bgBottom = if (isDark) Color(0xFF1A2028) else Color(0xFFC8D2D0)
    val glassCard = if (isDark) Color(0xFF3E4854).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.36f)
    val glassStrong = if (isDark) Color(0xFF4C5866).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.66f)
    val glassPill = if (isDark) Color(0xFF6A7582).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.48f)
    val glassBorder = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.52f)
    val textPrimary = if (isDark) Color(0xFFF4F7FA) else Color(0xFF17212B)
    val textSecondary = if (isDark) Color(0xFFC2CCD6) else Color(0xFF3D4B58)
    val accentCyan = if (isDark) Color(0xFF69C3F7) else uColors.primary
    val coralBadge = Color(0xFFEF7468)

    var selectedTab by remember { mutableStateOf(SchoolHubTab.HOME) }
    var searchQuery by remember { mutableStateOf("") }
    var sortByCognitive by remember { mutableStateOf(true) }
    var heroIndex by remember { mutableIntStateOf(0) }
    var heroBookmarked by remember { mutableStateOf(false) }

    var showAccountSheet by remember { mutableStateOf(false) }
    var showCreateAccountDialog by remember { mutableStateOf(false) }
    var pendingPinAccount by remember { mutableStateOf<LearningAccountEntity?>(null) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showAddSubjectDialog by remember { mutableStateOf(false) }
    var showGenerateQuizDialog by remember { mutableStateOf(false) }
    var activeQuizAssessment by remember { mutableStateOf<LearningAssessmentEntity?>(null) }
    var tutorQueryInput by remember { mutableStateOf("") }

    // Calendar & Schedule panel state
    val todayMillis = remember { normalizeDayMillis(System.currentTimeMillis()) }
    var selectedDayMillis by remember { mutableLongStateOf(todayMillis) }
    var monthOffset by remember { mutableIntStateOf(0) }

    val subjectMap = remember(learningState.subjects) {
        learningState.subjects.associateBy { it.id }
    }

    val savedPdfBooks = remember(universeState.curatedItems) {
        universeState.curatedItems.filter { it.kind == CuratedKinds.BOOK }
    }

    val activeEvents = remember(learningState.academicEvents) {
        learningState.academicEvents.filter { !it.isCompleted }.sortedBy { it.startMillis }
    }

    val upcomingExams = remember(activeEvents) {
        activeEvents.filter { it.eventType == AcademicEventTypes.EXAM }
    }

    val todayIsoDay = remember { calendarDayToIso(Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) }
    val todaySlots = remember(learningState.timetableSlots, todayIsoDay) {
        learningState.timetableSlots.filter { it.dayOfWeek == todayIsoDay }.sortedBy { it.startMinutes }
    }

    val heroSlides = remember(upcomingExams, todaySlots, subjectMap, learningState.cornellNotes.size) {
        buildList {
            val nextExam = upcomingExams.firstOrNull()
            if (nextExam != null) {
                val subj = nextExam.subjectId?.let { subjectMap[it]?.name }.orEmpty()
                add(
                    SchoolHeroSlide(
                        badge = "Ujian Mendatang",
                        chips = listOfNotNull(subj.ifBlank { null }, "Persiapan"),
                        title = nextExam.title,
                        description = nextExam.description.ifBlank {
                            "Jadwal ${formatDateDayMonth(nextExam.startMillis)}. Siapkan ringkasan Cornell & latihan soal bersama Lunari."
                        },
                        primaryLabel = "Look",
                        secondaryLabel = "Guidebook",
                        gradient = listOf(Color(0xFF4B3D60), Color(0xFF9F636E), Color(0xFF2B3446)),
                        onPrimary = onOpenPlanner,
                        onSecondary = { onOpenCornellList(nextExam.subjectId ?: 0L) }
                    )
                )
            }
            val nextClass = todaySlots.firstOrNull()
            if (nextClass != null) {
                val subjName = subjectMap[nextClass.subjectId]?.name ?: "Mata Pelajaran"
                add(
                    SchoolHeroSlide(
                        badge = "Kelas Hari Ini",
                        chips = listOf(
                            AcademicReminderScheduler.formatMinutes(nextClass.startMinutes),
                            nextClass.roomOverride.ifBlank { subjectMap[nextClass.subjectId]?.defaultRoom.orEmpty() }.ifBlank { "Jadwal" }
                        ),
                        title = subjName,
                        description = "Buka catatan Cornell atau arsip materi untuk kelas $subjName agar belajarmu terarah.",
                        primaryLabel = "Look",
                        secondaryLabel = "Guidebook",
                        gradient = listOf(Color(0xFF29435C), Color(0xFF537B96), Color(0xFF1D2936)),
                        onPrimary = { onOpenArchive(nextClass.subjectId) },
                        onSecondary = { onOpenCornellList(nextClass.subjectId) }
                    )
                )
            }
            add(
                SchoolHeroSlide(
                    badge = "Ekosistem Belajar",
                    chips = listOf("Cornell", "Smart Archive"),
                    title = if (learningState.subjects.isEmpty()) {
                        "Mulai Ruang Belajarmu"
                    } else {
                        "${learningState.subjects.size} Mapel • ${learningState.cornellNotes.size} Catatan Cornell"
                    },
                    description = "Atur jadwal mingguan, buat catatan Cornell, pindai catatan tulisan tangan dengan OCR, dan diskusi bersama Lunari.",
                    primaryLabel = "Look",
                    secondaryLabel = "Guidebook",
                    gradient = listOf(Color(0xFF3E4B63), Color(0xFF7B677B), Color(0xFF232C3A)),
                    onPrimary = onOpenPlanner,
                    onSecondary = { onOpenCornellList(0L) }
                )
            )
        }
    }
    val activeHero = heroSlides[heroIndex.mod(heroSlides.size.coerceAtLeast(1))]

    // Filtered items when searching
    val q = searchQuery.trim().lowercase()
    val filteredSubjects = remember(learningState.subjects, q) {
        if (q.isBlank()) learningState.subjects
        else learningState.subjects.filter {
            q in it.name.lowercase() || q in it.code.lowercase() || q in it.teacherName.lowercase()
        }
    }
    val filteredAssessments = remember(learningState.assessments, q, sortByCognitive) {
        val base = if (q.isBlank()) learningState.assessments
        else learningState.assessments.filter { q in it.title.lowercase() || q in it.cognitiveLevel.lowercase() }
        if (sortByCognitive) base.sortedBy { it.cognitiveLevel } else base.sortedByDescending { it.createdAt }
    }
    val filteredMaterials = remember(learningState.materials, q) {
        if (q.isBlank()) learningState.materials
        else learningState.materials.filter {
            q in it.title.lowercase() || q in it.topic.lowercase() || q in it.folderName.lowercase()
        }
    }

    // Dialogs
    if (showAccountSheet) {
        AccountSwitcherDialog(
            accounts = learningState.accounts,
            activeAccountId = learningState.activeAccount.accountId,
            onSelect = { acc ->
                showAccountSheet = false
                if (acc.accountId != learningState.activeAccount.accountId) {
                    if (acc.pinCode.isNotBlank()) {
                        pendingPinAccount = acc
                    } else {
                        onSwitchAccount(acc.accountId, "")
                    }
                }
            },
            onCreateNew = {
                showAccountSheet = false
                showCreateAccountDialog = true
            },
            onDelete = { accId ->
                onDeleteAccount(accId)
            },
            onDismiss = { showAccountSheet = false }
        )
    }

    if (pendingPinAccount != null) {
        PinVerifyDialog(
            account = pendingPinAccount!!,
            onVerify = { pin ->
                val ok = onSwitchAccount(pendingPinAccount!!.accountId, pin)
                if (ok) pendingPinAccount = null
                ok
            },
            onDismiss = { pendingPinAccount = null }
        )
    }

    if (showCreateAccountDialog) {
        CreateAccountDialog(
            onCreate = { name, year, grade, pin ->
                onCreateAccount(name, year, grade, pin, "#5B8FA8")
                showCreateAccountDialog = false
            },
            onDismiss = { showCreateAccountDialog = false }
        )
    }

    if (showAddSubjectDialog) {
        QuickSubjectDialog(
            defaultYear = learningState.activeAccount.academicYear,
            onSave = { name, code, teacher, room, color ->
                onAddSubject(name, code, teacher, room, color)
                showAddSubjectDialog = false
            },
            onDismiss = { showAddSubjectDialog = false }
        )
    }

    if (showGenerateQuizDialog) {
        GenerateQuizDialog(
            subjects = learningState.subjects,
            isGenerating = learningState.isGeneratingQuiz,
            onGenerate = { subjId, title, level ->
                onGenerateAssessment(subjId, title, level)
                showGenerateQuizDialog = false
            },
            onDismiss = { showGenerateQuizDialog = false }
        )
    }

    if (activeQuizAssessment != null) {
        QuizRunnerDialog(
            assessment = activeQuizAssessment!!,
            onFinish = { score ->
                onUpdateAssessmentScore(activeQuizAssessment!!, score)
                activeQuizAssessment = null
            },
            onDelete = {
                onDeleteAssessment(activeQuizAssessment!!.id)
                activeQuizAssessment = null
            },
            onDismiss = { activeQuizAssessment = null }
        )
    }

    if (showNotificationsDialog) {
        val enabledSlots = learningState.timetableSlots.count { it.reminderEnabled }
        val enabledEvents = activeEvents.count { it.reminderEnabled }
        AlertDialog(
            onDismissRequest = { showNotificationsDialog = false },
            containerColor = uColors.cardSurface,
            title = { Text("Pengingat Belajar (${learningState.activeAccount.displayName})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "• $enabledSlots pengingat kelas mingguan aktif\n" +
                            "• $enabledEvents pengingat tugas & ujian aktif\n" +
                            "• ${todaySlots.size} pelajaran terjadwal hari ini",
                        style = MaterialTheme.typography.bodyMedium,
                        color = uColors.inkSecondary
                    )
                    if (upcomingExams.isNotEmpty()) {
                        HorizontalDivider(color = uColors.hairlineBorder)
                        Text(
                            "Ujian Terdekat: ${upcomingExams.first().title} (${formatDateDayMonth(upcomingExams.first().startMillis)})",
                            style = MaterialTheme.typography.labelLarge,
                            color = uColors.primary
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showNotificationsDialog = false
                    onOpenPlanner()
                }) {
                    Text("Atur Pengingat")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotificationsDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgTop, bgMid, bgBottom)))
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 760.dp

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .testTag("school_hub_screen"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. TOP BAR (Matching Reference Top Row)
                item {
                    SchoolTopBar(
                        account = learningState.activeAccount,
                        selectedTab = selectedTab,
                        searchQuery = searchQuery,
                        notificationCount = todaySlots.size + activeEvents.size,
                        glassCard = glassCard,
                        glassPill = glassPill,
                        glassBorder = glassBorder,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        coralBadge = coralBadge,
                        onBack = onBack,
                        onSearchChange = { searchQuery = it },
                        onSearchSubmit = {
                            if (searchQuery.isNotBlank()) {
                                selectedTab = SchoolHubTab.SARAN
                                tutorQueryInput = searchQuery
                                onAskAcademicTutor(searchQuery)
                            }
                        },
                        onSelectTab = { selectedTab = it },
                        onOpenNotifications = { showNotificationsDialog = true },
                        onOpenAccountSwitcher = { showAccountSheet = true }
                    )
                }

                when (selectedTab) {
                    SchoolHubTab.HOME -> {
                        if (isWide) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    // Left Sidebar Column (Asesment + Download Buku Pelajaran)
                                    Column(
                                        modifier = Modifier.weight(0.32f),
                                        verticalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        AsesmentSectionCard(
                                            assessments = filteredAssessments,
                                            subjectMap = subjectMap,
                                            sortByCognitive = sortByCognitive,
                                            isGenerating = learningState.isGeneratingQuiz,
                                            glassCard = glassCard,
                                            glassStrong = glassStrong,
                                            glassBorder = glassBorder,
                                            textPrimary = textPrimary,
                                            textSecondary = textSecondary,
                                            accent = accentCyan,
                                            onToggleSort = { sortByCognitive = !sortByCognitive },
                                            onOpenGenerate = { showGenerateQuizDialog = true },
                                            onOpenAssessment = { activeQuizAssessment = it }
                                        )
                                        TextbooksDownloadCard(
                                            materials = filteredMaterials,
                                            books = savedPdfBooks,
                                            subjectMap = subjectMap,
                                            glassCard = glassCard,
                                            glassBorder = glassBorder,
                                            textPrimary = textPrimary,
                                            textSecondary = textSecondary,
                                            onOpenMaterial = { onOpenArchive(it.subjectId ?: 0L) },
                                            onOpenBook = onOpenBookReader,
                                            onOpenArchiveAll = { onOpenArchive(0L) }
                                        )
                                    }

                                    // Right Main Area (Hero + Subjects Row)
                                    Column(
                                        modifier = Modifier.weight(0.68f),
                                        verticalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        SchoolHeroBannerCard(
                                            slide = activeHero,
                                            isBookmarked = heroBookmarked,
                                            onToggleBookmark = { heroBookmarked = !heroBookmarked },
                                            onPrev = { heroIndex = (heroIndex - 1).mod(heroSlides.size.coerceAtLeast(1)) },
                                            onNext = { heroIndex = (heroIndex + 1).mod(heroSlides.size.coerceAtLeast(1)) }
                                        )
                                        SubjectsCarouselSection(
                                            subjects = filteredSubjects,
                                            cornellNotes = learningState.cornellNotes,
                                            materials = learningState.materials,
                                            glassCard = glassCard,
                                            glassBorder = glassBorder,
                                            textPrimary = textPrimary,
                                            textSecondary = textSecondary,
                                            accent = accentCyan,
                                            onAddSubject = { showAddSubjectDialog = true },
                                            onSeeAll = onOpenPlanner,
                                            onOpenSubjectCornell = { onOpenCornellList(it) },
                                            onOpenSubjectArchive = { onOpenArchive(it) }
                                        )
                                    }
                                }
                            }
                        } else {
                            // Compact Phone Layout preserving exact reference visual hierarchy
                            item {
                                SchoolHeroBannerCard(
                                    slide = activeHero,
                                    isBookmarked = heroBookmarked,
                                    onToggleBookmark = { heroBookmarked = !heroBookmarked },
                                    onPrev = { heroIndex = (heroIndex - 1).mod(heroSlides.size.coerceAtLeast(1)) },
                                    onNext = { heroIndex = (heroIndex + 1).mod(heroSlides.size.coerceAtLeast(1)) }
                                )
                            }
                            item {
                                SubjectsCarouselSection(
                                    subjects = filteredSubjects,
                                    cornellNotes = learningState.cornellNotes,
                                    materials = learningState.materials,
                                    glassCard = glassCard,
                                    glassBorder = glassBorder,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    accent = accentCyan,
                                    onAddSubject = { showAddSubjectDialog = true },
                                    onSeeAll = onOpenPlanner,
                                    onOpenSubjectCornell = { onOpenCornellList(it) },
                                    onOpenSubjectArchive = { onOpenArchive(it) }
                                )
                            }
                            item {
                                AsesmentSectionCard(
                                    assessments = filteredAssessments,
                                    subjectMap = subjectMap,
                                    sortByCognitive = sortByCognitive,
                                    isGenerating = learningState.isGeneratingQuiz,
                                    glassCard = glassCard,
                                    glassStrong = glassStrong,
                                    glassBorder = glassBorder,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    accent = accentCyan,
                                    onToggleSort = { sortByCognitive = !sortByCognitive },
                                    onOpenGenerate = { showGenerateQuizDialog = true },
                                    onOpenAssessment = { activeQuizAssessment = it }
                                )
                            }
                            item {
                                TextbooksDownloadCard(
                                    materials = filteredMaterials,
                                    books = savedPdfBooks,
                                    subjectMap = subjectMap,
                                    glassCard = glassCard,
                                    glassBorder = glassBorder,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    onOpenMaterial = { onOpenArchive(it.subjectId ?: 0L) },
                                    onOpenBook = onOpenBookReader,
                                    onOpenArchiveAll = { onOpenArchive(0L) }
                                )
                            }
                        }

                        // Bottom Jadwal Section (Calendar + Daily Tasks + Stacked Day Cards)
                        item {
                            SchoolScheduleBottomSection(
                                isWide = isWide,
                                todayMillis = todayMillis,
                                selectedDayMillis = selectedDayMillis,
                                monthOffset = monthOffset,
                                timetableSlots = learningState.timetableSlots,
                                academicEvents = learningState.academicEvents,
                                subjectMap = subjectMap,
                                glassCard = glassCard,
                                glassStrong = glassStrong,
                                glassBorder = glassBorder,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                accentCyan = accentCyan,
                                coralBadge = coralBadge,
                                onSelectDay = { selectedDayMillis = it },
                                onPrevMonth = { monthOffset -= 1 },
                                onNextMonth = { monthOffset += 1 },
                                onEditSchedule = onOpenPlanner
                            )
                        }
                    }

                    SchoolHubTab.ASESMENT -> {
                        item {
                            AsesmentSectionCard(
                                assessments = filteredAssessments,
                                subjectMap = subjectMap,
                                sortByCognitive = sortByCognitive,
                                isGenerating = learningState.isGeneratingQuiz,
                                glassCard = glassCard,
                                glassStrong = glassStrong,
                                glassBorder = glassBorder,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                accent = accentCyan,
                                onToggleSort = { sortByCognitive = !sortByCognitive },
                                onOpenGenerate = { showGenerateQuizDialog = true },
                                onOpenAssessment = { activeQuizAssessment = it },
                                showAll = true
                            )
                        }
                    }

                    SchoolHubTab.BUKU, SchoolHubTab.DOWNLOAD -> {
                        item {
                            TextbooksDownloadCard(
                                materials = filteredMaterials,
                                books = savedPdfBooks,
                                subjectMap = subjectMap,
                                glassCard = glassCard,
                                glassBorder = glassBorder,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                onOpenMaterial = { onOpenArchive(it.subjectId ?: 0L) },
                                onOpenBook = onOpenBookReader,
                                onOpenArchiveAll = { onOpenArchive(0L) },
                                showAll = true
                            )
                        }
                    }

                    SchoolHubTab.SARAN -> {
                        item {
                            LunariAcademicTutorPanel(
                                queryInput = tutorQueryInput,
                                onQueryChange = { tutorQueryInput = it },
                                tutorResult = learningState.activeTutorResult,
                                isSearching = learningState.isTutorSearching,
                                upcomingExam = upcomingExams.firstOrNull(),
                                glassCard = glassCard,
                                glassStrong = glassStrong,
                                glassBorder = glassBorder,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                accent = accentCyan,
                                onSubmitQuery = { onAskAcademicTutor(tutorQueryInput) },
                                onQuickPrompt = { prompt ->
                                    tutorQueryInput = prompt
                                    onAskAcademicTutor(prompt)
                                },
                                onOpenWebUrl = onOpenBrowser,
                                onOpenCornell = { onOpenCornellEditor(0L, 0L) },
                                onOpenFullLunariChat = onOpenLunariChat
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SchoolTopBar(
    account: LearningAccountEntity,
    selectedTab: SchoolHubTab,
    searchQuery: String,
    notificationCount: Int,
    glassCard: Color,
    glassPill: Color,
    glassBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    coralBadge: Color,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSelectTab: (SchoolHubTab) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAccountSwitcher: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier
                    .size(42.dp)
                    .clickable(onClick = onBack)
                    .testTag("school_hub_back_button"),
                shape = CircleShape,
                color = glassCard,
                border = BorderStroke(1.dp, glassBorder)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Frosted Search Pill
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp),
                shape = RoundedCornerShape(50),
                color = glassCard,
                border = BorderStroke(1.dp, glassBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Cari materi",
                        tint = textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        textStyle = TextStyle(color = textPrimary, fontSize = 13.sp),
                        cursorBrush = SolidColor(textPrimary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("school_search_input"),
                        decorationBox = { inner ->
                            if (searchQuery.isEmpty()) {
                                Text("Search Here...", color = textSecondary, fontSize = 13.sp)
                            }
                            inner()
                        }
                    )
                }
            }

            // Bell notification badge
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clickable(onClick = onOpenNotifications)
                    .testTag("school_notifications_button"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = CircleShape,
                    color = glassCard,
                    border = BorderStroke(1.dp, glassBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Notifikasi Pengingat",
                            tint = textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (notificationCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(coralBadge)
                    )
                }
            }

            // User account pill switcher (mirrors reference top-right pill)
            Surface(
                modifier = Modifier
                    .height(42.dp)
                    .clickable(onClick = onOpenAccountSwitcher)
                    .testTag("school_account_switcher_button"),
                shape = RoundedCornerShape(50),
                color = glassCard,
                border = BorderStroke(1.dp, glassBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(parseHexColor(account.avatarColorHex, Color(0xFF5B8FA8))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = account.displayName.take(1).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = account.displayName,
                        color = textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 96.dp)
                    )
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = "Ganti Akun",
                        tint = textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Top Pill Navigation Tabs (Home, Asesment, Buku Pelajaran, Saran, Download)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SchoolHubTab.entries.forEach { tab ->
                val active = tab == selectedTab
                Surface(
                    modifier = Modifier
                        .clickable { onSelectTab(tab) }
                        .testTag("school_tab_${tab.name.lowercase()}"),
                    shape = RoundedCornerShape(50),
                    color = if (active) Color.White.copy(alpha = 0.85f) else glassPill,
                    border = BorderStroke(1.dp, glassBorder)
                ) {
                    Text(
                        text = tab.label,
                        color = if (active) Color(0xFF1A222A) else textPrimary,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SchoolHeroBannerCard(
    slide: SchoolHeroSlide,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(slide.gradient))
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFF39C6B).copy(alpha = 0.92f)
                    ) {
                        Text(
                            text = slide.badge,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        slide.chips.forEach { chip ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
                            ) {
                                Text(
                                    text = chip,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = slide.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = slide.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = slide.onPrimary,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF1A232D)
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("school_hero_look_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(slide.primaryLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = slide.onSecondary,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("school_hero_guidebook_button")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.MenuBook, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(slide.secondaryLabel, fontSize = 12.sp)
                        }

                        IconButton(
                            onClick = onToggleBookmark,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.20f))
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Tandai sorotan",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            modifier = Modifier
                                .size(34.dp)
                                .clickable(onClick = onPrev),
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.20f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Sebelumnya", tint = Color.White)
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .size(34.dp)
                                .clickable(onClick = onNext),
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.20f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Berikutnya", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AsesmentSectionCard(
    assessments: List<LearningAssessmentEntity>,
    subjectMap: Map<Long, SubjectEntity>,
    sortByCognitive: Boolean,
    isGenerating: Boolean,
    glassCard: Color,
    glassStrong: Color,
    glassBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    accent: Color,
    onToggleSort: () -> Unit,
    onOpenGenerate: () -> Unit,
    onOpenAssessment: (LearningAssessmentEntity) -> Unit,
    showAll: Boolean = false
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = glassCard,
        border = BorderStroke(1.dp, glassBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Asesment",
                    style = MaterialTheme.typography.titleMedium,
                    color = textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (sortByCognitive) "Sort by Kognitif" else "Terbaru",
                        fontSize = 11.sp,
                        color = accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleSort)
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                    Surface(
                        modifier = Modifier
                            .clickable(enabled = !isGenerating, onClick = onOpenGenerate)
                            .testTag("school_generate_quiz_button"),
                        shape = RoundedCornerShape(50),
                        color = glassStrong,
                        border = BorderStroke(1.dp, glassBorder)
                    ) {
                        Text(
                            text = if (isGenerating) "Membuat..." else "+ Latihan AI",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = textPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (assessments.isEmpty()) {
                Text(
                    text = "Belum ada asesmen latihan. Tekan “+ Latihan AI” untuk membuat soal pilihan ganda dari catatan & materi belajarmu.",
                    fontSize = 12.sp,
                    color = textSecondary
                )
            } else {
                val listToShow = if (showAll) assessments else assessments.take(3)
                listToShow.forEach { item ->
                    val subjName = item.subjectId?.let { subjectMap[it]?.name } ?: "Umum"
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenAssessment(item) },
                        shape = RoundedCornerShape(16.dp),
                        color = glassStrong,
                        border = BorderStroke(1.dp, glassBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "$subjName : ${item.title}",
                                    color = textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(item.cognitiveLevel)
                                        if (item.totalQuestions > 0) append(" • ${item.totalQuestions} soal")
                                        if (item.lastScore >= 0) append(" • Skor ${item.lastScore}/${item.totalQuestions}")
                                    },
                                    color = textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Surface(
                                modifier = Modifier.size(32.dp),
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.85f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = "Mulai kuis",
                                        tint = Color(0xFF1F2A36),
                                        modifier = Modifier.size(16.dp)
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

@Composable
private fun TextbooksDownloadCard(
    materials: List<LearningMaterialEntity>,
    books: List<CuratedItemEntity>,
    subjectMap: Map<Long, SubjectEntity>,
    glassCard: Color,
    glassBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    onOpenMaterial: (LearningMaterialEntity) -> Unit,
    onOpenBook: (String) -> Unit,
    onOpenArchiveAll: () -> Unit,
    showAll: Boolean = false
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = glassCard,
        border = BorderStroke(1.dp, glassBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Download Buku Pelajaran",
                    style = MaterialTheme.typography.titleMedium,
                    color = textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Arsip →",
                    fontSize = 12.sp,
                    color = textSecondary,
                    modifier = Modifier
                        .clickable(onClick = onOpenArchiveAll)
                        .testTag("school_open_archive_link")
                )
            }

            if (materials.isEmpty() && books.isEmpty()) {
                Text(
                    text = "Belum ada PDF buku atau dokumen materi. Unggah PDF, foto catatan, atau pindaian di Smart Learning Archive.",
                    fontSize = 12.sp,
                    color = textSecondary
                )
            } else {
                val matsToShow = if (showAll) materials else materials.take(3)
                matsToShow.forEach { mat ->
                    val subj = mat.subjectId?.let { subjectMap[it]?.name } ?: mat.folderName
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenMaterial(mat) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF475C70)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (mat.originalFilePath.isNotBlank() && mat.materialType != LearningMaterialTypes.PDF) {
                                LocalFileImage(
                                    path = mat.originalFilePath,
                                    contentDescription = mat.title,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = if (mat.materialType == LearningMaterialTypes.PDF) Icons.Outlined.PictureAsPdf else Icons.Outlined.Description,
                                    contentDescription = mat.title,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mat.title,
                                color = textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$subj • ${mat.materialType}",
                                color = textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                val booksToShow = if (showAll) books else books.take(3)
                booksToShow.forEach { book ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenBook("user_${book.id}") }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF5A6F58)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (book.imagePath.isNotBlank()) {
                                LocalFileImage(
                                    path = book.imagePath,
                                    contentDescription = book.title,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.AutoMirrored.Outlined.MenuBook, book.title, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = book.title,
                                color = textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = book.creatorOrSubtitle.ifBlank { "Buku Pustaka" },
                                color = textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectsCarouselSection(
    subjects: List<SubjectEntity>,
    cornellNotes: List<CornellNoteEntity>,
    materials: List<LearningMaterialEntity>,
    glassCard: Color,
    glassBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    accent: Color,
    onAddSubject: () -> Unit,
    onSeeAll: () -> Unit,
    onOpenSubjectCornell: (Long) -> Unit,
    onOpenSubjectArchive: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Mata Pelajaran & Kelas",
                style = MaterialTheme.typography.titleMedium,
                color = textPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier
                        .clickable(onClick = onAddSubject)
                        .testTag("school_add_subject_button"),
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "+ Mapel",
                        fontSize = 12.sp,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Text(
                    text = "See all",
                    fontSize = 12.sp,
                    color = textSecondary,
                    modifier = Modifier
                        .clickable(onClick = onSeeAll)
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .testTag("school_see_all_subjects")
                )
            }
        }

        if (subjects.isEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onAddSubject),
                shape = RoundedCornerShape(18.dp),
                color = glassCard,
                border = BorderStroke(1.dp, glassBorder)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Outlined.School, null, tint = accent, modifier = Modifier.size(28.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Belum ada mata pelajaran", color = textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("Ketuk di sini untuk menambahkan mata pelajaran dan jadwal kelasmu sendiri.", color = textSecondary, fontSize = 12.sp)
                    }
                }
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(subjects, key = { it.id }) { subject ->
                    val noteCount = cornellNotes.count { it.subjectId == subject.id }
                    val matCount = materials.count { it.subjectId == subject.id }
                    val cardTint = parseHexColor(subject.colorHex, Color(0xFF4E6B84))
                    Surface(
                        modifier = Modifier
                            .width(172.dp)
                            .height(186.dp)
                            .clickable { onOpenSubjectCornell(subject.id) },
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, glassBorder)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(cardTint.copy(alpha = 0.85f), cardTint.copy(alpha = 0.45f), Color(0xFF1F2833).copy(alpha = 0.92f))
                                    )
                                )
                                .padding(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = subject.code.ifBlank { "MAPEL" },
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.FolderOpen,
                                        contentDescription = "Buka Arsip Mapel",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { onOpenSubjectArchive(subject.id) }
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = subject.name,
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            if (subject.teacherName.isNotBlank()) append("${subject.teacherName} • ")
                                            append("$noteCount Cornell • $matCount Arsip")
                                        },
                                        color = Color.White.copy(alpha = 0.82f),
                                        fontSize = 11.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = subject.defaultRoom.ifBlank { "Cornell & Arsip" },
                                        color = Color.White.copy(alpha = 0.78f),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        modifier = Modifier.size(30.dp),
                                        shape = CircleShape,
                                        color = Color.White
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Default.PlayArrow,
                                                contentDescription = "Buka mapel",
                                                tint = Color(0xFF1D2630),
                                                modifier = Modifier.size(16.dp)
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
private fun SchoolScheduleBottomSection(
    isWide: Boolean,
    todayMillis: Long,
    selectedDayMillis: Long,
    monthOffset: Int,
    timetableSlots: List<TimetableSlotEntity>,
    academicEvents: List<AcademicEventEntity>,
    subjectMap: Map<Long, SubjectEntity>,
    glassCard: Color,
    glassStrong: Color,
    glassBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    accentCyan: Color,
    coralBadge: Color,
    onSelectDay: (Long) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onEditSchedule: () -> Unit
) {
    val cal = remember(monthOffset) {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, monthOffset)
        }
    }
    val monthTitle = remember(cal.timeInMillis) {
        SimpleDateFormat("MMMM yyyy", schoolLocale).format(Date(cal.timeInMillis))
    }
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstWeekOffset = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).let { if (it < 0) it + 7 else it }
    val eventDaysSet = remember(academicEvents) {
        academicEvents.map { normalizeDayMillis(it.startMillis) }.toSet()
    }

    val selectedIsoDay = remember(selectedDayMillis) {
        val c = Calendar.getInstance().apply { timeInMillis = selectedDayMillis }
        calendarDayToIso(c.get(Calendar.DAY_OF_WEEK))
    }
    val selectedDaySlots = remember(timetableSlots, selectedIsoDay) {
        timetableSlots.filter { it.dayOfWeek == selectedIsoDay }.sortedBy { it.startMinutes }
    }
    val selectedDayEvents = remember(academicEvents, selectedDayMillis) {
        academicEvents.filter { normalizeDayMillis(it.startMillis) == selectedDayMillis }
    }
    val tomorrowMillis = todayMillis + 24L * 60 * 60 * 1000L
    val tomorrowEvents = remember(academicEvents, tomorrowMillis) {
        academicEvents.filter { normalizeDayMillis(it.startMillis) == tomorrowMillis }
    }

    val upcomingDays = remember(todayMillis) {
        (0..4).map { offset -> todayMillis + offset * 24L * 60 * 60 * 1000L }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Jadwal",
            style = MaterialTheme.typography.titleMedium,
            color = textPrimary,
            fontWeight = FontWeight.SemiBold
        )

        val calendarAndTasksCard: @Composable (Modifier) -> Unit = { mod ->
            Surface(
                modifier = mod,
                shape = RoundedCornerShape(22.dp),
                color = glassCard,
                border = BorderStroke(1.dp, glassBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = monthTitle.replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.titleMedium,
                            color = textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clickable(onClick = onPrevMonth),
                                shape = CircleShape,
                                color = glassStrong
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Bulan lalu", tint = textPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clickable(onClick = onNextMonth),
                                shape = CircleShape,
                                color = glassStrong
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Bulan depan", tint = textPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    // Weekday headers S M T W T F S
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("M", "S", "S", "R", "K", "J", "S").forEach { d ->
                            Text(
                                text = d,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                fontSize = 11.sp,
                                color = textSecondary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Grid rows
                    val totalCells = firstWeekOffset + daysInMonth
                    val rows = (totalCells + 6) / 7
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (r in 0 until rows) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                for (c in 0..6) {
                                    val dayNum = r * 7 + c - firstWeekOffset + 1
                                    if (dayNum in 1..daysInMonth) {
                                        val dayCal = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, dayNum) }
                                        val dayMillis = normalizeDayMillis(dayCal.timeInMillis)
                                        val isSelected = dayMillis == selectedDayMillis
                                        val isToday = dayMillis == todayMillis
                                        val hasEvent = dayMillis in eventDaysSet
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(34.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        isSelected -> accentCyan
                                                        isToday -> Color.White.copy(alpha = 0.25f)
                                                        else -> Color.Transparent
                                                    }
                                                )
                                                .clickable { onSelectDay(dayMillis) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isSelected) Color.White else textPrimary
                                                )
                                                if (hasEvent && !isSelected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(4.dp)
                                                            .clip(CircleShape)
                                                            .background(coralBadge)
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = glassBorder)

                    // Tasks & Lessons summary matching reference middle column
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Agenda ${formatDateDayMonth(selectedDayMillis)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary
                            )
                            if (selectedDaySlots.isEmpty() && selectedDayEvents.isEmpty()) {
                                Text(
                                    text = "Belum ada pelajaran atau tugas pada tanggal ini.",
                                    fontSize = 11.sp,
                                    color = textSecondary
                                )
                            } else {
                                selectedDaySlots.take(3).forEach { slot ->
                                    val subj = subjectMap[slot.subjectId]?.name ?: "Pelajaran"
                                    Text(
                                        text = "• ${AcademicReminderScheduler.formatMinutes(slot.startMinutes)} $subj",
                                        fontSize = 11.sp,
                                        color = textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                selectedDayEvents.take(3).forEach { ev ->
                                    Text(
                                        text = "▪ ${ev.title}",
                                        fontSize = 11.sp,
                                        color = textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (tomorrowEvents.isNotEmpty()) {
                                Text(
                                    text = "Besok: ${tomorrowEvents.first().title}",
                                    fontSize = 11.sp,
                                    color = accentCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Button(
                            onClick = onEditSchedule,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = accentCyan, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("school_edit_schedule_button")
                        ) {
                            Text("EDIT", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        val dayCardsColumn: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                upcomingDays.forEach { dayMs ->
                    val c = Calendar.getInstance().apply { timeInMillis = dayMs }
                    val iso = calendarDayToIso(c.get(Calendar.DAY_OF_WEEK))
                    val daySlotsCount = timetableSlots.count { it.dayOfWeek == iso }
                    val dayEventsCount = academicEvents.count { !it.isCompleted && normalizeDayMillis(it.startMillis) == dayMs }
                    val totalCount = daySlotsCount + dayEventsCount
                    val isSel = dayMs == selectedDayMillis
                    val dayNumStr = SimpleDateFormat("dd", schoolLocale).format(Date(dayMs))
                    val monthYearStr = SimpleDateFormat("MMMM yyyy", schoolLocale).format(Date(dayMs))
                    val weekdayStr = SimpleDateFormat("EEEE", schoolLocale).format(Date(dayMs))

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectDay(dayMs) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSel) glassStrong else glassCard,
                        border = BorderStroke(1.dp, if (isSel) accentCyan else glassBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = dayNumStr,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                                Column {
                                    Text(monthYearStr, fontSize = 11.sp, color = textSecondary)
                                    Text(weekdayStr.replaceFirstChar { it.uppercase() }, fontSize = 12.sp, color = textPrimary, fontWeight = FontWeight.Medium)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (totalCount > 0) coralBadge else Color.White.copy(alpha = 0.82f)
                            ) {
                                Text(
                                    text = totalCount.toString(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (totalCount > 0) Color.White else Color(0xFF283340),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                calendarAndTasksCard(Modifier.weight(0.62f))
                dayCardsColumn(Modifier.weight(0.38f))
            }
        } else {
            calendarAndTasksCard(Modifier.fillMaxWidth())
            dayCardsColumn(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun LunariAcademicTutorPanel(
    queryInput: String,
    onQueryChange: (String) -> Unit,
    tutorResult: LearningTutorResult?,
    isSearching: Boolean,
    upcomingExam: AcademicEventEntity?,
    glassCard: Color,
    glassStrong: Color,
    glassBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    accent: Color,
    onSubmitQuery: () -> Unit,
    onQuickPrompt: (String) -> Unit,
    onOpenWebUrl: (String) -> Unit,
    onOpenCornell: () -> Unit,
    onOpenFullLunariChat: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = glassCard,
        border = BorderStroke(1.dp, glassBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Saran & Asisten Belajar Lunari",
                        style = MaterialTheme.typography.titleMedium,
                        color = textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Menggabungkan Arsip Pribadi (RAG) & Referensi Internet Nyata",
                        fontSize = 11.sp,
                        color = textSecondary
                    )
                }
                TextButton(onClick = onOpenFullLunariChat) {
                    Text("Buka Chat Penuh", color = accent, fontSize = 12.sp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = queryInput,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Tanya materi, jadwal besok, atau konsep sulit...", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tutor_query_input"),
                    shape = RoundedCornerShape(16.dp)
                )
                Button(
                    onClick = onSubmitQuery,
                    enabled = queryInput.isNotBlank() && !isSearching,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("tutor_submit_button")
                ) {
                    if (isSearching) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Text("Cari")
                    }
                }
            }

            // Contextual Quick Suggestions
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (upcomingExam != null) {
                    AssistChip(
                        onClick = { onQuickPrompt("Buatkan rencana revisi belajar untuk ujian ${upcomingExam.title}") },
                        label = { Text("Rencana Revisi: ${upcomingExam.title}", fontSize = 11.sp) }
                    )
                }
                AssistChip(
                    onClick = { onQuickPrompt("Apa pelajaran dan agendaku besok?") },
                    label = { Text("Cek Jadwal Besok", fontSize = 11.sp) }
                )
                AssistChip(
                    onClick = onOpenCornell,
                    label = { Text("+ Catatan Cornell", fontSize = 11.sp) }
                )
            }

            if (tutorResult != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = glassStrong,
                    border = BorderStroke(1.dp, glassBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(tutorResult.answerText, color = textPrimary, fontSize = 13.sp, lineHeight = 19.sp)

                        if (tutorResult.personalHits.isNotEmpty()) {
                            HorizontalDivider(color = glassBorder)
                            Text(
                                text = "SUMBER: ARSIP PRIBADI (${tutorResult.personalHits.size})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            tutorResult.personalHits.forEach { hit ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White.copy(alpha = 0.08f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("${hit.title} (${hit.subjectName} • ${hit.sourceType})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = textPrimary)
                                        Text(hit.excerpt, fontSize = 11.sp, color = textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = glassBorder)
                        Text(
                            text = "SUMBER: REFERENSI INTERNET (${tutorResult.webResults.size})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF7CD39E)
                        )
                        if (tutorResult.webError != null) {
                            Text(tutorResult.webError, fontSize = 11.sp, color = textSecondary)
                        } else if (tutorResult.webResults.isEmpty()) {
                            Text("Tidak ada hasil referensi internet untuk kata kunci tersebut.", fontSize = 11.sp, color = textSecondary)
                        } else {
                            tutorResult.webResults.forEach { res ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenWebUrl(res.url) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White.copy(alpha = 0.08f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("${res.title} • ${res.sourceLabel}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = textPrimary)
                                        if (res.snippet.isNotBlank()) {
                                            Text(res.snippet, fontSize = 11.sp, color = textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text(res.url, fontSize = 10.sp, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
private fun AccountSwitcherDialog(
    accounts: List<LearningAccountEntity>,
    activeAccountId: String,
    onSelect: (LearningAccountEntity) -> Unit,
    onCreateNew: () -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Profil & Isolasi Data Belajar") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Setiap akun memiliki jadwal sekolah, mata pelajaran, Cornell Notes, dan arsip materi terpisah.",
                    style = MaterialTheme.typography.bodySmall
                )
                accounts.forEach { acc ->
                    val isActive = acc.accountId == activeAccountId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(acc) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(acc.displayName, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${acc.gradeOrMajor.ifBlank { "Pelajar" }} • TA ${acc.academicYear}" +
                                        if (acc.pinCode.isNotBlank()) " • Terkunci PIN" else "",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (isActive) {
                                Icon(Icons.Default.CheckCircle, "Aktif", tint = MaterialTheme.colorScheme.primary)
                            } else if (accounts.size > 1) {
                                IconButton(onClick = { onDelete(acc.accountId) }) {
                                    Icon(Icons.Outlined.Delete, "Hapus akun")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onCreateNew, modifier = Modifier.testTag("create_learning_account_button")) {
                Text("+ Akun Baru")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
private fun PinVerifyDialog(
    account: LearningAccountEntity,
    onVerify: (String) -> Boolean,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var wrongPin by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Masukkan PIN ${account.displayName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        pin = it
                        wrongPin = false
                    },
                    label = { Text("PIN Akun") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                if (wrongPin) {
                    Text("PIN tidak sesuai.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (!onVerify(pin)) wrongPin = true
            }) {
                Text("Buka")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun CreateAccountDialog(
    onCreate: (String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("2025/2026") }
    var grade by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat Akun Belajar Terpisah") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Pengguna") },
                    singleLine = true,
                    modifier = Modifier.testTag("new_account_name_input")
                )
                OutlinedTextField(
                    value = grade,
                    onValueChange = { grade = it },
                    label = { Text("Kelas / Jurusan (opsional)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = year,
                    onValueChange = { year = it },
                    label = { Text("Tahun Ajaran") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter { ch -> ch.isDigit() }.take(6) },
                    label = { Text("PIN Keamanan (opsional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onCreate(name, year, grade, pin) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_new_account_button")
            ) {
                Text("Buat Akun")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun QuickSubjectDialog(
    defaultYear: String,
    onSave: (String, String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var teacher by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("") }
    val palette = listOf("#4E7C9B", "#6D5B8E", "#5A8A72", "#9A6758", "#3F6E7A")
    var selectedColor by remember { mutableStateOf(palette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Mata Pelajaran") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Mata Pelajaran") },
                    singleLine = true,
                    modifier = Modifier.testTag("subject_name_input")
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Kode Mapel (opsional)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = teacher,
                    onValueChange = { teacher = it },
                    label = { Text("Nama Guru / Dosen (opsional)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Ruang Kelas (opsional)") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex, Color(0xFF4E7C9B)))
                                .border(if (selectedColor == hex) 2.5.dp else 0.dp, Color.White, CircleShape)
                                .clickable { selectedColor = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name, code, teacher, room, selectedColor) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_subject_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun GenerateQuizDialog(
    subjects: List<SubjectEntity>,
    isGenerating: Boolean,
    onGenerate: (Long?, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedSubjectId by remember { mutableStateOf(subjects.firstOrNull()?.id) }
    var title by remember { mutableStateOf("Latihan Evaluasi") }
    val levels = listOf("C1 • Mengingat", "C2 • Pemahaman", "C3 • Aplikasi", "C4 • Analisis")
    var selectedLevel by remember { mutableStateOf(levels[1]) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat Asesmen Latihan AI") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Latihan") },
                    singleLine = true
                )
                if (subjects.isNotEmpty()) {
                    Text("Mata Pelajaran", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        subjects.forEach { s ->
                            FilterChip(
                                selected = selectedSubjectId == s.id,
                                onClick = { selectedSubjectId = s.id },
                                label = { Text(s.name, fontSize = 11.sp) }
                            )
                        }
                    }
                }
                Text("Tingkat Kognitif", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    levels.forEach { lvl ->
                        FilterChip(
                            selected = selectedLevel == lvl,
                            onClick = { selectedLevel = lvl },
                            label = { Text(lvl, fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onGenerate(selectedSubjectId, title.ifBlank { "Latihan Materi" }, selectedLevel) },
                enabled = !isGenerating
            ) {
                Text("Buat 5 Soal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun QuizRunnerDialog(
    assessment: LearningAssessmentEntity,
    onFinish: (Int) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val questions = remember(assessment.questionsJson) {
        LearningAiService.parseQuizQuestions(assessment.questionsJson)
    }
    val answers = remember { mutableStateMapOf<Int, Int>() }
    var submitted by remember { mutableStateOf(false) }

    val score = remember(answers.toMap(), submitted) {
        questions.indices.count { idx -> answers[idx] == questions[idx].correctIndex }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${assessment.title} (${assessment.cognitiveLevel})") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (questions.isEmpty()) {
                    Text("Belum ada soal pada asesmen ini.")
                } else {
                    questions.forEachIndexed { idx, q ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${idx + 1}. ${q.question}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            q.options.forEachIndexed { optIdx, opt ->
                                val picked = answers[idx] == optIdx
                                val isRight = submitted && optIdx == q.correctIndex
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            when {
                                                isRight -> Color(0xFF2E7D32).copy(alpha = 0.2f)
                                                picked -> MaterialTheme.colorScheme.primaryContainer
                                                else -> MaterialTheme.colorScheme.surfaceVariant
                                            }
                                        )
                                        .clickable(enabled = !submitted) { answers[idx] = optIdx }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(opt, fontSize = 12.sp)
                                }
                            }
                            if (submitted && q.explanation.isNotBlank()) {
                                Text("Pembahasan: ${q.explanation}", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    if (submitted) {
                        Text(
                            "Skor Akhir: $score / ${questions.size}",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (!submitted && questions.isNotEmpty()) {
                Button(onClick = { submitted = true }) { Text("Periksa Jawaban") }
            } else {
                Button(onClick = { onFinish(score) }) { Text("Simpan Skor") }
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Tutup") }
            }
        }
    )
}

fun calendarDayToIso(calendarDayOfWeek: Int): Int = when (calendarDayOfWeek) {
    Calendar.MONDAY -> 1
    Calendar.TUESDAY -> 2
    Calendar.WEDNESDAY -> 3
    Calendar.THURSDAY -> 4
    Calendar.FRIDAY -> 5
    Calendar.SATURDAY -> 6
    else -> 7
}

fun isoDayLabel(dayOfWeek: Int): String = when (dayOfWeek) {
    1 -> "Senin"
    2 -> "Selasa"
    3 -> "Rabu"
    4 -> "Kamis"
    5 -> "Jumat"
    6 -> "Sabtu"
    else -> "Minggu"
}

fun formatDateDayMonth(millis: Long): String =
    SimpleDateFormat("dd MMM", schoolLocale).format(Date(millis))

fun parseHexColor(hex: String, fallback: Color): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(fallback)
