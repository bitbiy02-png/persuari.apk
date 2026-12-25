package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiAssistantUiState
import com.example.ai.AiChatMessage
import com.example.ai.AiChatRole
import com.example.ai.AiCompanionRepository
import com.example.ai.AiCompanionRepository.Companion.asTrimmedString
import com.example.ai.AiCompanionRepository.Companion.jsonOf
import com.example.ai.AiConversationMemory
import com.example.ai.AiRequestPhase
import com.example.ai.AiSpeechLanguage
import com.example.ai.AiToolResult
import com.example.ai.AiTurnMetrics
import com.example.ai.AiUniverseToolBridge
import com.example.ai.AiVoiceCallbacks
import com.example.ai.AiVoiceController
import com.example.ai.AppCheckConfig
import com.example.ai.LiveCallUiState
import com.example.ai.LunariAnimationController
import com.example.ai.LunariAnimationState
import com.example.ai.LunariLiveCallCoordinator
import com.example.ai.LunariPerformanceMonitor
import com.example.ai.LunariVoicePreset
import com.example.ai.LunariVoiceSettings
import com.example.ai.LunariVoiceSettingsStore
import com.example.ai.MascotExpression
import com.example.ai.PendingAiAction
import com.example.ai.SharedPageContext
import com.example.data.collections.*
import com.example.data.content.ExploreCatalog
import com.example.data.local.*
import com.example.data.repository.LearningRepository
import com.example.data.repository.UniverseRepository
import com.example.data.storage.BackupManager
import com.example.data.storage.BackupSummary
import com.example.data.storage.InternalMediaStorage
import com.example.learning.*
import com.example.ui.components.SafeImageProcessor
import com.example.ui.navigation.Routes
import com.example.ui.theme.*
import com.example.widgets.PersuariWidgetType
import com.example.widgets.WidgetSyncManager
import com.google.firebase.ai.type.FunctionCallPart
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

data class UniverseUiState(
    val profile: UserProfileEntity = UserProfileEntity(),
    val journals: List<JournalEntryEntity> = emptyList(),
    val notes: List<WritingEntryEntity> = emptyList(),
    val articles: List<WritingEntryEntity> = emptyList(),
    val webClipNotes: List<WritingEntryEntity> = emptyList(),
    val recentlyViewedArticles: List<WritingEntryEntity> = emptyList(),
    val photos: List<MediaItemEntity> = emptyList(),
    val videos: List<MediaItemEntity> = emptyList(),
    val audioItems: List<MediaItemEntity> = emptyList(),
    val collections: List<CollectionEntity> = emptyList(),
    val collectionCrossRefs: List<CollectionItemCrossRef> = emptyList(),
    val sketches: List<SketchEntity> = emptyList(),
    val timelineEvents: List<TimelineEventEntity> = emptyList(),
    val curatedItems: List<CuratedItemEntity> = emptyList(),
    val todoTasks: List<TodoTaskEntity> = emptyList(),
    val calendarEvents: List<CalendarEventEntity> = emptyList(),
    val webBookmarks: List<WebBookmarkEntity> = emptyList(),
    val noteFolders: List<NoteFolderEntity> = emptyList(),
    val webClipFolders: List<NoteFolderEntity> = emptyList(),
    val archivedWritings: List<WritingEntryEntity> = emptyList(),
    val trashedWritings: List<WritingEntryEntity> = emptyList(),
    val personalMovies: List<PersonalMovieEntity> = emptyList(),
    val movieDiaryEntries: List<MovieDiaryEntryEntity> = emptyList(),
    val collectionMetas: List<CollectionMetaEntity> = emptyList(),
    val collectionEngineItems: List<CollectionEngineItemEntity> = emptyList(),
    val dreamWallItems: List<DreamWallEntity> = emptyList(),
    val dailyReflection: String = ExploreCatalog.dailyReflections.first(),
    val isBusy: Boolean = false
)

sealed interface UiFeedback {
    data class Success(val message: String) : UiFeedback
    data class Error(val message: String) : UiFeedback
}

class UniverseViewModel(application: Application) : AndroidViewModel(application) {

    private val database = UniverseDatabase.getInstance(application)
    private val mediaStorage = InternalMediaStorage(application)
    private val backupManager = BackupManager(application, database, mediaStorage)
    val repository = UniverseRepository(database, mediaStorage, backupManager)
    val collectionEngineRepository = PersonalCollectionEngineRepository(database, mediaStorage)

    private val isBusy = MutableStateFlow(false)
    private val _feedback = MutableSharedFlow<UiFeedback>(extraBufferCapacity = 4)
    val feedback: SharedFlow<UiFeedback> = _feedback.asSharedFlow()

    val learningRepository = LearningRepository(application, database, mediaStorage)
    private val learningAiService = LearningAiService()
    private val educationalSearchService = EducationalSearchService()
    private val _activeLearningAccountId = MutableStateFlow(learningRepository.getStoredActiveAccountId())
    private val _learningTransientState = MutableStateFlow(LearningTransientFlags())

    private val aiCompanionRepository = AiCompanionRepository()
    private val initialVoiceSettings = LunariVoiceSettingsStore.load(application)
    private val _aiUiState = MutableStateFlow(AiAssistantUiState(voiceSettings = initialVoiceSettings))
    val aiUiState: StateFlow<AiAssistantUiState> = _aiUiState.asStateFlow()
    private val _appearanceSettings = MutableStateFlow(AppearanceSettingsStore.load(application))
    val appearanceSettings: StateFlow<AppAppearanceSettings> = _appearanceSettings.asStateFlow()
    private val _themeStudioState = MutableStateFlow(ThemeStudioStore.load(application))
    val themeStudioState: StateFlow<ThemeStudioState> = _themeStudioState.asStateFlow()
    private val _lunariCustomization = MutableStateFlow(LunariCustomizationStore.load(application))
    val lunariCustomization: StateFlow<LunariCustomizationConfig> = _lunariCustomization.asStateFlow()
    private val _aiNavigationRequests = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val aiNavigationRequests: SharedFlow<String> = _aiNavigationRequests.asSharedFlow()
    private var aiChatJob: Job? = null
    private var aiPersistJob: Job? = null
    private var voiceDraftPrefix: String = ""
    private var lastSubmittedPromptKey: String = ""
    private var lastSubmittedPromptTimeMs: Long = 0L

    val lunariAnimationController = LunariAnimationController(
        scope = viewModelScope,
        inactivitySleepDelayMs = 30_000L,
        onStateChanged = { nextAnim ->
            _aiUiState.update { cur ->
                cur.copy(
                    animationState = nextAnim,
                    mascotExpression = nextAnim.toLegacyExpression()
                )
            }
        }
    )

    private val aiVoiceController = AiVoiceController(
        context = application,
        scope = viewModelScope,
        streamGeminiTts = { text, lang, vs ->
            aiCompanionRepository.streamSpeechPcm(text, lang, vs)
        },
        callbacks = object : AiVoiceCallbacks {
            override fun onListeningStateChanged(
                isListening: Boolean,
                isFallbackRecording: Boolean,
                statusText: String?
            ) {
                val curBefore = _aiUiState.value
                if (isListening && !curBefore.isListening && !curBefore.isRecordingFallbackAudio) {
                    voiceDraftPrefix = curBefore.inputDraft.trim()
                }
                _aiUiState.update { cur ->
                    cur.copy(
                        isListening = isListening,
                        isRecordingFallbackAudio = isFallbackRecording,
                        voiceStatusText = statusText,
                        micError = if (isListening) null else cur.micError
                    )
                }
                lunariAnimationController.onVoiceListeningChanged(isListening)
            }

            override fun onRmsChanged(normalizedLevel: Float) {
                if (_aiUiState.value.isListening || _aiUiState.value.isRecordingFallbackAudio) {
                    _aiUiState.update { it.copy(speechAmplitude = normalizedLevel) }
                }
            }

            override fun onPartialTranscript(text: String) {
                val combined = if (voiceDraftPrefix.isBlank()) text else "$voiceDraftPrefix $text"
                _aiUiState.update { it.copy(partialTranscript = text, inputDraft = combined) }
            }

            override fun onFinalTranscript(text: String) {
                val combined = if (voiceDraftPrefix.isBlank()) text else "$voiceDraftPrefix $text"
                voiceDraftPrefix = ""
                _aiUiState.update {
                    it.copy(
                        inputDraft = combined,
                        partialTranscript = "",
                        voiceStatusText = "Suara siap dikirim atau disunting"
                    )
                }
                lunariAnimationController.triggerState(LunariAnimationState.HAPPY, 1400L)
            }

            override fun onRecordedAudioReady(bytes: ByteArray, mimeType: String) {
                transcribeRecordedAudioWithGemini(bytes, mimeType)
            }

            override fun onMicError(message: String) {
                _aiUiState.update {
                    it.copy(
                        micError = message,
                        voiceStatusText = null,
                        speechAmplitude = 0f
                    )
                }
                lunariAnimationController.triggerState(LunariAnimationState.SURPRISED, 1500L)
            }

            override fun onTtsStateChanged(isSpeaking: Boolean, isPaused: Boolean, messageId: String?) {
                val isPreview = messageId?.startsWith(AiVoiceController.PREVIEW_MESSAGE_PREFIX) == true
                val engineLabel = if (isSpeaking) LunariPerformanceMonitor.snapshot.value.lastTtsEngineLabel else ""
                _aiUiState.update { cur ->
                    cur.copy(
                        isSpeaking = isSpeaking,
                        isTtsPaused = isPaused,
                        activeSpeakingMessageId = if (isSpeaking || isPaused) messageId else null,
                        isPreviewingVoice = isSpeaking && isPreview,
                        activeTtsEngineLabel = engineLabel
                    )
                }
                lunariAnimationController.onSpeakingStateChanged(isSpeaking)
            }

            override fun onTtsMouthPulse(amplitude: Float) {
                if (_aiUiState.value.isSpeaking) {
                    _aiUiState.update { it.copy(speechAmplitude = amplitude) }
                }
            }
        }
    )

    private val _sharedPageContext = MutableStateFlow(SharedPageContext())
    val sharedPageContext: StateFlow<SharedPageContext> = _sharedPageContext.asStateFlow()

    private val _activeScreenContext = MutableStateFlow<String?>(null)

    private val liveCallCoordinator = LunariLiveCallCoordinator(
        context = application,
        scope = viewModelScope,
        getLanguage = { _aiUiState.value.language },
        getConversationContextSnippet = {
            val s = _aiUiState.value
            AiConversationMemory.buildLiveContextInstruction(s.messages, s.conversationSummary)
        },
        getSharedPageContext = {
            if (!_aiUiState.value.isLunariViewEnabled) {
                SharedPageContext(hasUserConsent = false)
            } else {
                val explicit = _sharedPageContext.value
                if (explicit.isShareable) {
                    explicit
                } else {
                    val activeLabel = _activeScreenContext.value
                    if (!activeLabel.isNullOrBlank()) {
                        SharedPageContext(
                            sourceType = "persuari_screen",
                            title = activeLabel,
                            hasUserConsent = true
                        )
                    } else {
                        SharedPageContext(hasUserConsent = false)
                    }
                }
            }
        },
        getToolBridge = { buildAiToolBridge() },
        getVoiceSettings = { _aiUiState.value.voiceSettings },
        onBeforeStartCall = {
            aiVoiceController.cancelListening()
            aiVoiceController.stopSpeaking()
        },
        onTranscriptsFinalized = { liveTurns ->
            _aiUiState.update { cur ->
                val merged = AiConversationMemory.mergeLiveCallTranscripts(
                    existingMessages = cur.messages,
                    existingSummary = cur.conversationSummary,
                    liveTurns = liveTurns
                )
                cur.copy(
                    messages = merged.recentMessages,
                    conversationSummary = merged.rollingSummary
                )
            }
            persistAiHistoryAsync()
        }
    )
    val liveCallUiState: StateFlow<LiveCallUiState> = liveCallCoordinator.uiState

    private val dayIndex: Int
        get() = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % ExploreCatalog.dailyReflections.size

    private val productivityFlow = combine(
        repository.todoTasks,
        repository.calendarEvents,
        repository.webBookmarks
    ) { todos, events, bookmarks ->
        Triple(todos, events, bookmarks)
    }

    private val notesArchiveFlow = combine(
        repository.noteFolders,
        repository.archivedWritings,
        repository.trashedWritings,
        repository.dreamWallItems
    ) { folders, archived, trashed, dreams ->
        NotesArchiveBundle(folders, archived, trashed, dreams)
    }

    private val collectionEngineFlow = combine(
        collectionEngineRepository.movies,
        collectionEngineRepository.movieDiaryEntries,
        collectionEngineRepository.collectionMetas,
        collectionEngineRepository.collectionEngineItems
    ) { movies, diary, metas, items ->
        CollectionEngineBundle(movies, diary, metas, items)
    }

    val uiState: StateFlow<UniverseUiState> = combine(
        repository.profile,
        repository.journals,
        repository.allWritings,
        repository.recentlyViewedArticles,
        repository.allMedia,
        repository.collections,
        repository.collectionCrossRefs,
        repository.sketches,
        repository.timelineEvents,
        repository.allCuratedItems,
        productivityFlow,
        notesArchiveFlow,
        collectionEngineFlow,
        isBusy
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val profile = values[0] as UserProfileEntity
        @Suppress("UNCHECKED_CAST")
        val journals = values[1] as List<JournalEntryEntity>
        @Suppress("UNCHECKED_CAST")
        val writings = values[2] as List<WritingEntryEntity>
        @Suppress("UNCHECKED_CAST")
        val recentArticles = values[3] as List<WritingEntryEntity>
        @Suppress("UNCHECKED_CAST")
        val media = values[4] as List<MediaItemEntity>
        @Suppress("UNCHECKED_CAST")
        val collections = values[5] as List<CollectionEntity>
        @Suppress("UNCHECKED_CAST")
        val crossRefs = values[6] as List<CollectionItemCrossRef>
        @Suppress("UNCHECKED_CAST")
        val sketches = values[7] as List<SketchEntity>
        @Suppress("UNCHECKED_CAST")
        val timeline = values[8] as List<TimelineEventEntity>
        @Suppress("UNCHECKED_CAST")
        val curated = values[9] as List<CuratedItemEntity>
        @Suppress("UNCHECKED_CAST")
        val prod = values[10] as Triple<List<TodoTaskEntity>, List<CalendarEventEntity>, List<WebBookmarkEntity>>
        val notesMeta = values[11] as NotesArchiveBundle
        val engine = values[12] as CollectionEngineBundle
        val busy = values[13] as Boolean

        UniverseUiState(
            profile = profile,
            journals = journals,
            notes = writings.filter { it.type == WritingTypes.NOTE },
            articles = writings.filter { it.type == WritingTypes.ARTICLE },
            webClipNotes = writings.filter { it.type == WritingTypes.WEB_CLIP },
            recentlyViewedArticles = recentArticles,
            photos = media.filter { it.type == MediaTypes.PHOTO },
            videos = media.filter { it.type == MediaTypes.VIDEO },
            audioItems = media.filter { it.type == MediaTypes.AUDIO },
            collections = collections,
            collectionCrossRefs = crossRefs,
            sketches = sketches,
            timelineEvents = timeline,
            curatedItems = curated,
            todoTasks = prod.first,
            calendarEvents = prod.second,
            webBookmarks = prod.third,
            noteFolders = notesMeta.folders.filter { it.iconKey != WEB_EXPLORE_FOLDER_ICON },
            webClipFolders = notesMeta.folders.filter { it.iconKey == WEB_EXPLORE_FOLDER_ICON },
            archivedWritings = notesMeta.archived,
            trashedWritings = notesMeta.trashed,
            personalMovies = engine.movies,
            movieDiaryEntries = engine.diaryEntries,
            collectionMetas = engine.metas,
            collectionEngineItems = engine.items,
            dreamWallItems = notesMeta.dreamWallItems,
            dailyReflection = ExploreCatalog.dailyReflections[dayIndex],
            isBusy = busy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UniverseUiState(dailyReflection = ExploreCatalog.dailyReflections[dayIndex])
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val ownerScopedLearningDataFlow = _activeLearningAccountId.flatMapLatest { ownerId ->
        combine(
            learningRepository.observeSubjects(ownerId),
            learningRepository.observeTimetable(ownerId),
            learningRepository.observeAcademicEvents(ownerId),
            learningRepository.observeCornellNotes(ownerId),
            learningRepository.observeMaterials(ownerId),
            learningRepository.observeAssessments(ownerId)
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            OwnerLearningBundle(
                ownerId = ownerId,
                subjects = values[0] as List<SubjectEntity>,
                slots = values[1] as List<TimetableSlotEntity>,
                events = values[2] as List<AcademicEventEntity>,
                cornellNotes = values[3] as List<CornellNoteEntity>,
                materials = values[4] as List<LearningMaterialEntity>,
                assessments = values[5] as List<LearningAssessmentEntity>
            )
        }
    }

    val learningUiState: StateFlow<LearningUiState> = combine(
        learningRepository.observeAccounts(),
        ownerScopedLearningDataFlow,
        _learningTransientState
    ) { accounts, bundle, flags ->
        val activeAccount = accounts.firstOrNull { it.accountId == bundle.ownerId }
            ?: accounts.firstOrNull()
            ?: LearningAccountEntity(
                accountId = LearningRepository.DEFAULT_ACCOUNT_ID,
                displayName = "Pelajar Lunari",
                handle = "pelajar.lunari",
                academicYear = "2025/2026",
                gradeOrMajor = "Ruang Belajar Pribadi"
            )
        LearningUiState(
            accounts = accounts,
            activeAccount = activeAccount,
            subjects = bundle.subjects,
            timetableSlots = bundle.slots,
            academicEvents = bundle.events,
            cornellNotes = bundle.cornellNotes,
            materials = bundle.materials,
            assessments = bundle.assessments,
            pendingArchiveSuggestion = flags.pendingArchiveSuggestion,
            isOcrProcessing = flags.isOcrProcessing,
            isGeneratingQuiz = flags.isGeneratingQuiz,
            isGeneratingCornellAssist = flags.isGeneratingCornellAssist,
            isTutorSearching = flags.isTutorSearching,
            activeTutorResult = flags.activeTutorResult
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LearningUiState()
    )

    init {
        val uiPrefs = runCatching {
            getApplication<Application>()
                .getSharedPreferences("persuari_ui_prefs", android.content.Context.MODE_PRIVATE)
        }.getOrNull()
        val bubbleHidden = uiPrefs?.getBoolean("lunari_bubble_hidden", false) ?: false
        val lunariViewEnabled = uiPrefs?.getBoolean("lunari_view_enabled", true) ?: true
        _aiUiState.update {
            it.copy(
                isFloatingBubbleHidden = bubbleHidden,
                isLunariViewEnabled = lunariViewEnabled
            )
        }
        viewModelScope.launch {
            repository.ensureDefaultProfile()
        }
        viewModelScope.launch {
            val persisted = AiConversationMemory.loadPersisted(getApplication())
            _aiUiState.update { cur ->
                if (cur.messages.isEmpty() && !cur.isThinking) {
                    cur.copy(
                        messages = persisted.messages,
                        conversationSummary = persisted.summary,
                        language = persisted.language,
                        autoSpeakEnabled = persisted.autoSpeakEnabled
                    )
                } else cur
            }
        }
        aiVoiceController.updateVoiceSettings(initialVoiceSettings)
        liveCallCoordinator.applyVoiceSettings(initialVoiceSettings)
        lunariAnimationController.resetInactivityTimer()
    }

    override fun onCleared() {
        lunariAnimationController.release()
        liveCallCoordinator.release()
        aiVoiceController.release()
        super.onCleared()
    }

    fun emitFeedback(feedback: UiFeedback) {
        _feedback.tryEmit(feedback)
    }

    private fun refreshWidgets(vararg types: PersuariWidgetType) {
        WidgetSyncManager.refreshTypesAsync(getApplication(), *types)
    }

    // Rich Media Import for Notes / Journals / Covers / Collages
    suspend fun copyNoteImageUriResult(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        repository.copyRichImageFromUri(uri)
    }

    suspend fun copyNoteImageUri(uri: Uri): String? =
        copyNoteImageUriResult(uri).getOrNull()

    suspend fun copyCollageImageUris(uris: List<Uri>): List<String> = withContext(Dispatchers.IO) {
        uris.mapNotNull { uri -> repository.copyRichImageFromUri(uri).getOrNull() }
    }

    // Note Folders
    fun saveNoteFolder(id: Long = 0L, name: String, colorHex: String = "#5B8FA8") {
        if (name.isBlank()) {
            emitFeedback(UiFeedback.Error("Nama folder tidak boleh kosong."))
            return
        }
        viewModelScope.launch {
            repository.saveNoteFolder(id, name, colorHex)
            emitFeedback(UiFeedback.Success("Folder “${name.trim()}” tersimpan."))
        }
    }

    fun deleteNoteFolder(id: Long) {
        viewModelScope.launch {
            repository.deleteNoteFolder(id)
            emitFeedback(UiFeedback.Success("Folder dihapus."))
        }
    }

    // Web Exploration Clipping Folders & Notes (strictly separated from Original Notes)
    fun saveWebExploreFolder(
        name: String,
        colorHex: String = "#3A86C8",
        onSaved: (Long) -> Unit = {}
    ) {
        if (name.isBlank()) {
            emitFeedback(UiFeedback.Error("Nama folder penjelajahan tidak boleh kosong."))
            return
        }
        viewModelScope.launch {
            val id = repository.saveWebExploreFolder(name = name, colorHex = colorHex)
            emitFeedback(UiFeedback.Success("Folder penjelajahan “${name.trim()}” dibuat."))
            onSaved(id)
        }
    }

    fun deleteWebExploreFolder(id: Long) {
        viewModelScope.launch {
            repository.deleteNoteFolder(id)
            emitFeedback(UiFeedback.Success("Folder penjelajahan dihapus."))
        }
    }

    fun saveNewWebClipNote(
        title: String,
        selectedText: String,
        sourceTitle: String,
        sourceUrl: String,
        folderId: Long?,
        coverImageUri: Uri? = null,
        onSaved: (Long) -> Unit = {}
    ) {
        val cleanText = com.example.data.collections.WebClipTextFormatter.formatForReading(
            raw = selectedText,
            subtitle = sourceTitle
        )
        if (cleanText.isBlank()) {
            emitFeedback(UiFeedback.Error("Blok atau masukkan teks terlebih dahulu."))
            return
        }
        val cleanTitle = title.trim().ifBlank { sourceTitle.trim().ifBlank { "Catatan Penjelajahan Web" } }
        viewModelScope.launch {
            isBusy.value = true
            repository.saveWriting(
                id = 0L,
                type = WritingTypes.WEB_CLIP,
                title = cleanTitle,
                subtitle = sourceTitle.trim().ifBlank { sourceUrl.trim() },
                body = cleanText,
                category = "Penjelajahan Web",
                coverImageUri = coverImageUri,
                folderId = folderId,
                tags = sourceUrl.trim()
            ).onSuccess { savedId ->
                emitFeedback(UiFeedback.Success("Disimpan ke Arsip Catatan Penjelajahan Web."))
                onSaved(savedId)
            }.onFailure { err ->
                emitFeedback(UiFeedback.Error("Gagal menyimpan catatan web: ${err.localizedMessage}"))
            }
            isBusy.value = false
        }
    }

    fun appendToWebClipNote(
        noteId: Long,
        selectedText: String,
        sourceTitle: String,
        sourceUrl: String,
        onSaved: (Long) -> Unit = {}
    ) {
        if (selectedText.isBlank()) {
            emitFeedback(UiFeedback.Error("Teks yang diblok masih kosong."))
            return
        }
        viewModelScope.launch {
            isBusy.value = true
            repository.appendToWebClipNote(
                noteId = noteId,
                appendedText = selectedText,
                sourceTitle = sourceTitle,
                sourceUrl = sourceUrl
            ).onSuccess { savedId ->
                emitFeedback(UiFeedback.Success("Kutipan web dilanjutkan ke catatan terpilih."))
                onSaved(savedId)
            }.onFailure { err ->
                emitFeedback(UiFeedback.Error("Gagal melanjutkan catatan web: ${err.localizedMessage}"))
            }
            isBusy.value = false
        }
    }

    fun updateWebClipNote(
        note: WritingEntryEntity,
        title: String,
        body: String,
        folderId: Long?,
        coverImageUri: Uri? = null,
        removeCover: Boolean = false,
        highlightsJson: String? = null,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            isBusy.value = true
            repository.updateWebClipDetails(
                noteId = note.id,
                title = title,
                body = body,
                folderId = folderId,
                category = note.category.ifBlank { "Penjelajahan Web" },
                coverImageUri = coverImageUri,
                removeCover = removeCover,
                collagesJson = highlightsJson
            ).onSuccess {
                emitFeedback(UiFeedback.Success("Catatan Penjelajahan Web diperbarui."))
                onDone()
            }.onFailure { err ->
                emitFeedback(UiFeedback.Error("Gagal memperbarui catatan web: ${err.localizedMessage}"))
            }
            isBusy.value = false
        }
    }

    // Journal
    fun saveJournal(
        id: Long = 0,
        title: String,
        body: String,
        dateMillis: Long,
        mood: String,
        tags: String,
        isFavorite: Boolean,
        coverImagePath: String? = null,
        coverImageUri: Uri? = null,
        coverConfigJson: String? = null,
        collagesJson: String? = null,
        folderId: Long? = null,
        isPinned: Boolean? = null,
        onSaved: (Long) -> Unit = {}
    ) {
        if (title.isBlank() && body.isBlank()) {
            emitFeedback(UiFeedback.Error("Judul dan isi jurnal tidak boleh kosong."))
            return
        }
        val safeTitle = title.ifBlank { "Refleksi Tanpa Judul" }
        val safeBody = body.ifBlank { " " }
        viewModelScope.launch {
            isBusy.value = true
            runCatching {
                repository.saveJournal(
                    id = id,
                    title = safeTitle,
                    body = safeBody,
                    dateMillis = dateMillis,
                    mood = mood,
                    tags = tags,
                    isFavorite = isFavorite,
                    coverImagePath = coverImagePath,
                    coverImageUri = coverImageUri,
                    coverConfigJson = coverConfigJson,
                    collagesJson = collagesJson,
                    folderId = folderId,
                    isPinned = isPinned
                )
            }.onSuccess { savedId ->
                refreshWidgets(PersuariWidgetType.JOURNAL, PersuariWidgetType.DAILY_INSIGHT, PersuariWidgetType.LUNARI)
                emitFeedback(UiFeedback.Success("Jurnal berhasil disimpan secara permanen."))
                onSaved(savedId)
            }.onFailure { err ->
                emitFeedback(UiFeedback.Error("Gagal menyimpan jurnal: ${err.localizedMessage}"))
            }
            isBusy.value = false
        }
    }

    suspend fun autosaveJournal(
        id: Long,
        title: String,
        body: String,
        dateMillis: Long,
        mood: String,
        tags: String,
        isFavorite: Boolean,
        coverImagePath: String?,
        coverConfigJson: String?,
        collagesJson: String?,
        folderId: Long?,
        isPinned: Boolean?
    ): Long? {
        if (title.isBlank() && body.isBlank()) return null
        return runCatching {
            repository.saveJournal(
                id = id,
                title = title.ifBlank { "Draf Refleksi" },
                body = body,
                dateMillis = dateMillis,
                mood = mood,
                tags = tags,
                isFavorite = isFavorite,
                coverImagePath = coverImagePath,
                coverConfigJson = coverConfigJson,
                collagesJson = collagesJson,
                folderId = folderId,
                isPinned = isPinned
            )
        }.getOrNull()
    }

    fun toggleJournalFavorite(entry: JournalEntryEntity) {
        viewModelScope.launch {
            repository.toggleJournalFavorite(entry)
            refreshWidgets(PersuariWidgetType.JOURNAL)
        }
    }

    fun toggleJournalPin(entry: JournalEntryEntity) {
        viewModelScope.launch {
            repository.toggleJournalPin(entry)
            refreshWidgets(PersuariWidgetType.JOURNAL)
        }
    }

    fun deleteJournal(id: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteJournal(id)
            refreshWidgets(PersuariWidgetType.JOURNAL, PersuariWidgetType.DAILY_INSIGHT, PersuariWidgetType.LUNARI)
            emitFeedback(UiFeedback.Success("Jurnal telah dihapus."))
            onDeleted()
        }
    }

    // Writings (Notes & Articles)
    fun saveWriting(
        id: Long = 0,
        type: String,
        title: String,
        subtitle: String,
        body: String,
        category: String,
        coverImageUri: Uri? = null,
        isFavorite: Boolean = false,
        coverImagePathOverride: String? = null,
        coverConfigJson: String? = null,
        collagesJson: String? = null,
        folderId: Long? = null,
        tags: String? = null,
        isPinned: Boolean? = null,
        onSaved: (Long) -> Unit = {}
    ) {
        if (title.isBlank() && body.isBlank()) {
            emitFeedback(UiFeedback.Error("Judul dan isi tulisan tidak boleh kosong."))
            return
        }
        val safeTitle = title.ifBlank { "Catatan Tanpa Judul" }
        val safeBody = body.ifBlank { " " }
        viewModelScope.launch {
            isBusy.value = true
            repository.saveWriting(
                id = id,
                type = type,
                title = safeTitle,
                subtitle = subtitle,
                body = safeBody,
                category = category,
                coverImageUri = coverImageUri,
                isFavorite = isFavorite,
                coverImagePathOverride = coverImagePathOverride,
                coverConfigJson = coverConfigJson,
                collagesJson = collagesJson,
                folderId = folderId,
                tags = tags,
                isPinned = isPinned
            )
                .onSuccess { savedId ->
                    refreshWidgets(PersuariWidgetType.JOURNAL)
                    val label = if (type == WritingTypes.ARTICLE) "Artikel" else "Catatan"
                    emitFeedback(UiFeedback.Success("$label berhasil disimpan."))
                    onSaved(savedId)
                }
                .onFailure { err ->
                    emitFeedback(UiFeedback.Error("Gagal menyimpan tulisan: ${err.localizedMessage}"))
                }
            isBusy.value = false
        }
    }

    suspend fun autosaveWriting(
        id: Long,
        type: String,
        title: String,
        subtitle: String,
        body: String,
        category: String,
        isFavorite: Boolean,
        coverImagePath: String?,
        coverConfigJson: String?,
        collagesJson: String?,
        folderId: Long?,
        tags: String?,
        isPinned: Boolean?
    ): Long? {
        if (title.isBlank() && body.isBlank()) return null
        return repository.saveWriting(
            id = id,
            type = type,
            title = title.ifBlank { "Draf Catatan" },
            subtitle = subtitle,
            body = body,
            category = category,
            coverImageUri = null,
            isFavorite = isFavorite,
            coverImagePathOverride = coverImagePath,
            coverConfigJson = coverConfigJson,
            collagesJson = collagesJson,
            folderId = folderId,
            tags = tags,
            isPinned = isPinned
        ).getOrNull()
    }

    fun markArticleViewed(id: Long) {
        viewModelScope.launch { repository.markArticleViewed(id) }
    }

    fun toggleWritingFavorite(entry: WritingEntryEntity) {
        viewModelScope.launch {
            repository.toggleWritingFavorite(entry)
            refreshWidgets(PersuariWidgetType.JOURNAL)
        }
    }

    fun toggleWritingPin(entry: WritingEntryEntity) {
        viewModelScope.launch {
            repository.toggleWritingPin(entry)
            refreshWidgets(PersuariWidgetType.JOURNAL)
        }
    }

    fun toggleWritingArchive(entry: WritingEntryEntity) {
        viewModelScope.launch {
            repository.toggleWritingArchive(entry)
            emitFeedback(
                UiFeedback.Success(
                    if (entry.isArchived) "Dipulihkan dari Arsip." else "Dipindahkan ke Arsip."
                )
            )
        }
    }

    fun moveWritingToFolder(entry: WritingEntryEntity, folderId: Long?) {
        viewModelScope.launch {
            repository.moveWritingToFolder(entry, folderId)
            emitFeedback(UiFeedback.Success("Folder catatan diperbarui."))
        }
    }

    fun duplicateWriting(entry: WritingEntryEntity) {
        viewModelScope.launch {
            repository.duplicateWriting(entry)
            emitFeedback(UiFeedback.Success("Catatan berhasil diduplikasi."))
        }
    }

    fun softDeleteWriting(entry: WritingEntryEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.softDeleteWriting(entry)
            emitFeedback(UiFeedback.Success("Dipindahkan ke Baru Dihapus."))
            onDone()
        }
    }

    fun restoreWriting(entry: WritingEntryEntity) {
        viewModelScope.launch {
            repository.restoreWriting(entry)
            emitFeedback(UiFeedback.Success("Catatan dipulihkan."))
        }
    }

    fun deleteWriting(entry: WritingEntryEntity, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteWriting(entry)
            refreshWidgets(PersuariWidgetType.JOURNAL)
            emitFeedback(UiFeedback.Success("Tulisan telah dihapus permanen."))
            onDeleted()
        }
    }

    // Photos & Videos
    fun uploadMedia(
        sourceUri: Uri?,
        isVideo: Boolean,
        title: String,
        description: String,
        tags: String,
        collectionId: Long?,
        isFavorite: Boolean,
        orientation: String = PhotoOrientations.AUTO,
        onSaved: (Long) -> Unit = {}
    ) {
        if (sourceUri == null) {
            emitFeedback(UiFeedback.Error("Pilih berkas media terlebih dahulu."))
            return
        }
        if (title.isBlank()) {
            emitFeedback(UiFeedback.Error("Beri judul untuk media ini."))
            return
        }
        viewModelScope.launch {
            isBusy.value = true
            repository.uploadMedia(sourceUri, isVideo, title, description, tags, collectionId, isFavorite, orientation)
                .onSuccess { item ->
                    if (!isVideo) refreshWidgets(PersuariWidgetType.GALLERY)
                    val label = if (isVideo) "Video" else "Foto"
                    emitFeedback(UiFeedback.Success("$label tersimpan permanen di arsip pribadi."))
                    onSaved(item.id)
                }
                .onFailure { err ->
                    emitFeedback(UiFeedback.Error("Gagal menyimpan media: ${err.localizedMessage}"))
                }
            isBusy.value = false
        }
    }

    fun updateMediaMetadata(
        item: MediaItemEntity,
        title: String,
        description: String,
        tags: String,
        collectionId: Long?,
        isFavorite: Boolean,
        orientation: String = item.orientation,
        onSaved: () -> Unit = {}
    ) {
        if (title.isBlank()) {
            emitFeedback(UiFeedback.Error("Judul media tidak boleh kosong."))
            return
        }
        viewModelScope.launch {
            repository.updateMediaMetadata(item, title, description, tags, collectionId, isFavorite, orientation)
            refreshWidgets(PersuariWidgetType.GALLERY)
            emitFeedback(UiFeedback.Success("Detail media diperbarui."))
            onSaved()
        }
    }

    fun toggleMediaFavorite(item: MediaItemEntity) {
        viewModelScope.launch {
            repository.toggleMediaFavorite(item)
            refreshWidgets(PersuariWidgetType.GALLERY)
        }
    }

    fun deleteMedia(item: MediaItemEntity, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteMedia(item)
            refreshWidgets(PersuariWidgetType.GALLERY)
            emitFeedback(UiFeedback.Success("Media dihapus dari arsip dan penyimpanan internal."))
            onDeleted()
        }
    }

    // Music Archive (Arsip Musik + Custom Album Cover)
    fun uploadMusicTrack(
        audioUri: Uri?,
        coverUri: Uri?,
        title: String,
        artistOrNotes: String,
        tags: String,
        collectionId: Long?,
        isFavorite: Boolean,
        onDone: () -> Unit = {}
    ) {
        if (audioUri == null) {
            emitFeedback(UiFeedback.Error("Pilih berkas audio terlebih dahulu."))
            onDone()
            return
        }
        viewModelScope.launch {
            isBusy.value = true
            repository.uploadMusicTrack(
                audioUri = audioUri,
                coverImageUri = coverUri,
                title = title,
                artistOrNotes = artistOrNotes,
                tags = tags,
                collectionId = collectionId,
                isFavorite = isFavorite
            ).onSuccess { item ->
                emitFeedback(UiFeedback.Success("Trek “${item.title}” tersimpan di Arsip Musik."))
                onDone()
            }.onFailure { err ->
                emitFeedback(
                    UiFeedback.Error(
                        com.example.ui.components.SafeImageProcessor.describeError(err)
                    )
                )
                onDone()
            }
            isBusy.value = false
        }
    }

    fun updateMusicCover(
        item: MediaItemEntity,
        coverImageUri: Uri,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        viewModelScope.launch {
            isBusy.value = true
            val result = repository.updateMusicCover(item, coverImageUri)
            result.onSuccess { updated ->
                emitFeedback(UiFeedback.Success("Sampul album “${updated.title}” diperbarui."))
                onResult(Result.success(Unit))
            }.onFailure { err ->
                emitFeedback(
                    UiFeedback.Error(
                        com.example.ui.components.SafeImageProcessor.describeError(err)
                    )
                )
                onResult(Result.failure(err))
            }
            isBusy.value = false
        }
    }

    fun replaceMusicAudio(
        item: MediaItemEntity,
        audioUri: Uri,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        viewModelScope.launch {
            isBusy.value = true
            val result = repository.replaceMusicAudio(item, audioUri)
            result.onSuccess { updated ->
                emitFeedback(UiFeedback.Success("Berkas audio “${updated.title}” diperbarui."))
                onResult(Result.success(Unit))
            }.onFailure { err ->
                emitFeedback(
                    UiFeedback.Error(
                        "Gagal mengganti audio: ${err.localizedMessage ?: "Berkas tidak dapat dibaca."}"
                    )
                )
                onResult(Result.failure(err))
            }
            isBusy.value = false
        }
    }

    // Collections
    fun saveCollection(
        id: Long = 0,
        title: String,
        description: String,
        coverUri: Uri?,
        isFavorite: Boolean,
        onSaved: (Long) -> Unit = {}
    ) {
        if (title.isBlank()) {
            emitFeedback(UiFeedback.Error("Nama koleksi tidak boleh kosong."))
            return
        }
        viewModelScope.launch {
            isBusy.value = true
            repository.saveCollection(id, title, description, coverUri, isFavorite)
                .onSuccess { savedId ->
                    emitFeedback(UiFeedback.Success("Koleksi berhasil disimpan."))
                    onSaved(savedId)
                }
                .onFailure { err ->
                    emitFeedback(UiFeedback.Error("Gagal menyimpan koleksi: ${err.localizedMessage}"))
                }
            isBusy.value = false
        }
    }

    fun toggleCollectionFavorite(collection: CollectionEntity) {
        viewModelScope.launch { repository.toggleCollectionFavorite(collection) }
    }

    fun addItemToCollection(collectionId: Long, itemType: String, itemId: Long) {
        viewModelScope.launch {
            repository.addItemToCollection(collectionId, itemType, itemId)
            emitFeedback(UiFeedback.Success("Ditambahkan ke koleksi."))
        }
    }

    fun removeItemFromCollection(collectionId: Long, itemType: String, itemId: Long) {
        viewModelScope.launch {
            repository.removeItemFromCollection(collectionId, itemType, itemId)
            emitFeedback(UiFeedback.Success("Dikeluarkan dari koleksi."))
        }
    }

    fun deleteCollection(collection: CollectionEntity, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteCollection(collection)
            emitFeedback(UiFeedback.Success("Koleksi dihapus."))
            onDeleted()
        }
    }

    // Sketches
    fun saveSketch(title: String, note: String, bitmap: Bitmap, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            isBusy.value = true
            repository.saveSketch(title, note, bitmap)
                .onSuccess {
                    emitFeedback(UiFeedback.Success("Sketsa berhasil disimpan ke pustaka."))
                    onSaved()
                }
                .onFailure { err ->
                    emitFeedback(UiFeedback.Error("Gagal menyimpan sketsa: ${err.localizedMessage}"))
                }
            isBusy.value = false
        }
    }

    fun toggleSketchFavorite(sketch: SketchEntity) {
        viewModelScope.launch { repository.toggleSketchFavorite(sketch) }
    }

    fun deleteSketch(sketch: SketchEntity) {
        viewModelScope.launch {
            repository.deleteSketch(sketch)
            emitFeedback(UiFeedback.Success("Sketsa dihapus."))
        }
    }

    // Timeline
    fun saveTimelineEvent(
        id: Long = 0,
        title: String,
        description: String,
        eventDateMillis: Long,
        category: String,
        imageUri: Uri? = null,
        onSaved: () -> Unit = {}
    ) {
        if (title.isBlank()) {
            emitFeedback(UiFeedback.Error("Judul momen linimasa tidak boleh kosong."))
            return
        }
        viewModelScope.launch {
            isBusy.value = true
            repository.saveTimelineEvent(id, title, description, eventDateMillis, category, imageUri)
                .onSuccess {
                    emitFeedback(UiFeedback.Success("Momen tersimpan di linimasa pribadi."))
                    onSaved()
                }
                .onFailure { err ->
                    emitFeedback(UiFeedback.Error("Gagal menyimpan momen: ${err.localizedMessage}"))
                }
            isBusy.value = false
        }
    }

    fun deleteTimelineEvent(event: TimelineEventEntity) {
        viewModelScope.launch {
            repository.deleteTimelineEvent(event)
            emitFeedback(UiFeedback.Success("Momen dihapus dari linimasa."))
        }
    }

    // Curated Items (Books, Films, Music, Places, Interests, Journey, Future Letters)
    fun saveCuratedItem(
        id: Long = 0,
        kind: String,
        title: String,
        creatorOrSubtitle: String,
        notes: String,
        externalUrl: String,
        statusOrTag: String,
        unlockDateMillis: Long = 0L,
        imageUri: Uri? = null,
        isFavorite: Boolean = false,
        onSaved: () -> Unit = {}
    ) {
        if (title.isBlank()) {
            emitFeedback(UiFeedback.Error("Judul tidak boleh kosong."))
            return
        }
        viewModelScope.launch {
            isBusy.value = true
            repository.saveCuratedItem(
                id = id,
                kind = kind,
                title = title,
                creatorOrSubtitle = creatorOrSubtitle,
                notes = notes,
                externalUrl = externalUrl,
                statusOrTag = statusOrTag,
                unlockDateMillis = unlockDateMillis,
                imageUri = imageUri,
                isFavorite = isFavorite
            ).onSuccess {
                emitFeedback(UiFeedback.Success("Tersimpan ke semesta pribadimu."))
                onSaved()
            }.onFailure { err ->
                emitFeedback(UiFeedback.Error("Gagal menyimpan: ${err.localizedMessage}"))
            }
            isBusy.value = false
        }
    }

    fun importPdfBook(uri: Uri, fallbackTitle: String = "Dokumen PDF") {
        viewModelScope.launch {
            isBusy.value = true
            mediaStorage.copyPdfToInternalStorage(uri, fallbackTitle)
                .onSuccess { savedPdf ->
                    repository.saveCuratedItem(
                        id = 0L,
                        kind = CuratedKinds.BOOK,
                        title = savedPdf.displayTitle,
                        creatorOrSubtitle = "Dokumen PDF",
                        notes = "Berkas PDF tersimpan di perangkat dan siap dibaca kapan saja.",
                        externalUrl = savedPdf.filePath,
                        statusOrTag = "Dokumen PDF • Sedang Dibaca",
                        unlockDateMillis = 0L,
                        imageUri = null,
                        isFavorite = false
                    ).onSuccess {
                        emitFeedback(UiFeedback.Success("PDF “${savedPdf.displayTitle}” ditambahkan ke Pustaka."))
                    }.onFailure { err ->
                        emitFeedback(UiFeedback.Error("Gagal menyimpan PDF ke pustaka: ${err.localizedMessage}"))
                    }
                }
                .onFailure { err ->
                    emitFeedback(UiFeedback.Error("Gagal mengimpor PDF: ${err.localizedMessage}"))
                }
            isBusy.value = false
        }
    }

    fun savePlaceMemory(
        id: Long = 0L,
        title: String,
        cityOrRegion: String,
        meaningNotes: String,
        moodOrTag: String,
        visitDateMillis: Long,
        mediaDrafts: List<PlaceMediaDraft> = emptyList(),
        isFavorite: Boolean = false,
        onDone: () -> Unit = {}
    ) {
        if (title.isBlank()) {
            emitFeedback(UiFeedback.Error("Nama tempat tidak boleh kosong."))
            return
        }
        viewModelScope.launch {
            isBusy.value = true
            repository.savePlaceMemory(
                id = id,
                title = title,
                cityOrRegion = cityOrRegion,
                meaningNotes = meaningNotes,
                moodOrTag = moodOrTag,
                visitDateMillis = visitDateMillis,
                mediaDrafts = mediaDrafts,
                isFavorite = isFavorite
            ).onSuccess {
                val cityLabel = cityOrRegion.trim()
                val msg = if (cityLabel.isNotBlank()) {
                    "Kenangan di $cityLabel tersimpan."
                } else {
                    "Tempat kenangan tersimpan."
                }
                emitFeedback(UiFeedback.Success(msg))
                onDone()
            }.onFailure { err ->
                emitFeedback(UiFeedback.Error("Gagal menyimpan tempat: ${err.localizedMessage}"))
            }
            isBusy.value = false
        }
    }

    fun toggleCuratedFavorite(item: CuratedItemEntity) {
        viewModelScope.launch { repository.toggleCuratedFavorite(item) }
    }

    fun deleteCuratedItem(item: CuratedItemEntity) {
        viewModelScope.launch {
            repository.deleteCuratedItem(item)
            emitFeedback(UiFeedback.Success("Item berhasil dihapus."))
        }
    }

    // Profile
    fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        quote: String,
        interests: String,
        intellectualFocus: String,
        newAvatarUri: Uri?,
        newCoverUri: Uri?,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            isBusy.value = true
            repository.updateProfile(
                displayName, handle, bio, quote, interests, intellectualFocus, newAvatarUri, newCoverUri
            ).onSuccess {
                refreshWidgets(PersuariWidgetType.LUNARI, PersuariWidgetType.DAILY_INSIGHT)
                emitFeedback(UiFeedback.Success("Profil pribadi diperbarui."))
                onSaved()
            }.onFailure { err ->
                emitFeedback(UiFeedback.Error("Gagal memperbarui profil: ${err.localizedMessage}"))
            }
            isBusy.value = false
        }
    }

    // Todo Tasks
    fun saveTodoTask(
        id: Long = 0,
        title: String,
        notes: String,
        category: String,
        priority: String,
        dueDateMillis: Long,
        isCompleted: Boolean = false,
        onSaved: () -> Unit = {}
    ) {
        if (title.isBlank()) {
            emitFeedback(UiFeedback.Error("Nama tugas tidak boleh kosong."))
            return
        }
        viewModelScope.launch {
            repository.saveTodoTask(id, title, notes, category, priority, dueDateMillis, isCompleted)
            refreshWidgets(PersuariWidgetType.TODO, PersuariWidgetType.CALENDAR, PersuariWidgetType.DAILY_INSIGHT, PersuariWidgetType.LUNARI)
            emitFeedback(UiFeedback.Success("Tugas disimpan ke daftar produktivitas."))
            onSaved()
        }
    }

    fun toggleTodoCompleted(task: TodoTaskEntity) {
        viewModelScope.launch {
            repository.toggleTodoCompleted(task)
            refreshWidgets(PersuariWidgetType.TODO, PersuariWidgetType.CALENDAR, PersuariWidgetType.DAILY_INSIGHT, PersuariWidgetType.LUNARI)
        }
    }

    fun deleteTodoTask(id: Long) {
        viewModelScope.launch {
            repository.deleteTodoTask(id)
            refreshWidgets(PersuariWidgetType.TODO, PersuariWidgetType.CALENDAR, PersuariWidgetType.DAILY_INSIGHT, PersuariWidgetType.LUNARI)
            emitFeedback(UiFeedback.Success("Tugas dihapus."))
        }
    }

    // Calendar Events
    fun saveCalendarEvent(
        id: Long = 0,
        title: String,
        description: String,
        dateMillis: Long,
        timeLabel: String,
        category: String,
        onSaved: () -> Unit = {}
    ) {
        if (title.isBlank()) {
            emitFeedback(UiFeedback.Error("Judul jadwal tidak boleh kosong."))
            return
        }
        viewModelScope.launch {
            repository.saveCalendarEvent(id, title, description, dateMillis, timeLabel, category)
            refreshWidgets(PersuariWidgetType.CALENDAR, PersuariWidgetType.DAILY_INSIGHT, PersuariWidgetType.LUNARI)
            emitFeedback(UiFeedback.Success("Jadwal disimpan ke kalender."))
            onSaved()
        }
    }

    fun deleteCalendarEvent(id: Long) {
        viewModelScope.launch {
            repository.deleteCalendarEvent(id)
            refreshWidgets(PersuariWidgetType.CALENDAR, PersuariWidgetType.DAILY_INSIGHT, PersuariWidgetType.LUNARI)
            emitFeedback(UiFeedback.Success("Jadwal dihapus."))
        }
    }

    // Knowledge Browser Bookmarks
    fun saveBookmark(
        id: Long = 0,
        title: String,
        url: String,
        category: String,
        notes: String,
        isFavorite: Boolean = false,
        onSaved: () -> Unit = {}
    ) {
        if (url.isBlank()) {
            emitFeedback(UiFeedback.Error("URL tidak boleh kosong."))
            return
        }
        viewModelScope.launch {
            repository.saveBookmark(id, title, url, category, notes, isFavorite)
            emitFeedback(UiFeedback.Success("Halaman disimpan ke Markah Pengetahuan."))
            onSaved()
        }
    }

    fun toggleBookmarkFavorite(bookmark: WebBookmarkEntity) {
        viewModelScope.launch { repository.toggleBookmarkFavorite(bookmark) }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            repository.deleteBookmark(id)
            emitFeedback(UiFeedback.Success("Markah web dihapus."))
        }
    }

    // My Little Dream Wall
    fun saveDreamWallItem(
        id: Long = 0L,
        title: String,
        description: String,
        reason: String,
        personalNotes: String,
        paperType: String,
        targetTimeLabel: String,
        unlockDateMillis: Long = 0L,
        status: String = DreamStatuses.BELUM_TERWUJUD,
        newPhotoUri: Uri? = null,
        removeExistingPhoto: Boolean = false,
        onSaved: (Long) -> Unit = {}
    ) {
        if (title.isBlank()) {
            emitFeedback(UiFeedback.Error("Judul impian tidak boleh kosong."))
            return
        }
        viewModelScope.launch {
            val result = repository.saveDreamWallItem(
                id = id,
                title = title,
                description = description,
                reason = reason,
                personalNotes = personalNotes,
                paperType = paperType,
                targetTimeLabel = targetTimeLabel,
                unlockDateMillis = unlockDateMillis,
                status = status,
                newPhotoUri = newPhotoUri,
                removeExistingPhoto = removeExistingPhoto
            )
            result.onSuccess { savedId ->
                val message = if (id == 0L) "Impian ditempelkan ke Dream Wall." else "Impian berhasil diperbarui."
                emitFeedback(UiFeedback.Success(message))
                onSaved(savedId)
            }.onFailure { err ->
                emitFeedback(UiFeedback.Error("Gagal menyimpan impian: ${err.message ?: "terjadi kesalahan"}"))
            }
        }
    }

    fun updateDreamWallStatus(id: Long, status: String) {
        viewModelScope.launch {
            repository.updateDreamWallStatus(id, status)
            val msg = if (status == DreamStatuses.TERWUJUD) {
                "Selamat! Made It! Impianmu telah terwujud."
            } else {
                "Status impian diperbarui: ${DreamStatuses.labelOf(status)}."
            }
            emitFeedback(UiFeedback.Success(msg))
        }
    }

    fun deleteDreamWallItem(id: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteDreamWallItem(id)
            emitFeedback(UiFeedback.Success("Impian dilepas dari Dream Wall."))
            onDeleted()
        }
    }

    // Backup & Restore
    fun exportBackup(uri: Uri, onComplete: (Result<BackupSummary>) -> Unit = {}) {
        viewModelScope.launch {
            isBusy.value = true
            val result = repository.exportBackup(uri)
            result.onSuccess { summary ->
                emitFeedback(
                    UiFeedback.Success(
                        "Cadangan berhasil dibuat (${summary.journalCount} jurnal, ${summary.todoCount} tugas, ${summary.mediaCount} media)."
                    )
                )
            }.onFailure { err ->
                emitFeedback(UiFeedback.Error("Ekspor cadangan gagal: ${err.localizedMessage}"))
            }
            isBusy.value = false
            onComplete(result)
        }
    }

    fun restoreBackup(uri: Uri, onComplete: (Result<BackupSummary>) -> Unit = {}) {
        viewModelScope.launch {
            isBusy.value = true
            val result = repository.restoreBackup(uri)
            result.onSuccess { summary ->
                emitFeedback(
                    UiFeedback.Success(
                        "Pemulihan selesai (${summary.journalCount} jurnal, ${summary.todoCount} tugas, ${summary.mediaCount} media)."
                    )
                )
            }.onFailure { err ->
                emitFeedback(UiFeedback.Error("Pemulihan cadangan gagal: ${err.localizedMessage}"))
            }
            isBusy.value = false
            onComplete(result)
        }
    }

    // ==================== AI COMPANION ("LUNARI" / PARI AI) ====================

    fun openAiAssistant() {
        aiVoiceController.warmUpTts()
        _aiUiState.update {
            it.copy(
                isOpen = true,
                isFloatingMinimized = false,
                isRestModeEnabled = false
            )
        }
        lunariAnimationController.onChatOpened()
    }

    fun onFloatingMascotTapped() {
        _aiUiState.update { it.copy(isRestModeEnabled = false) }
        lunariAnimationController.onFloatingCompanionTappedHappy()
    }

    fun onHeroMascotTapped() {
        val cur = _aiUiState.value
        if (cur.animationState == LunariAnimationState.SLEEP || cur.isRestModeEnabled) {
            toggleAiRestMode()
        } else {
            lunariAnimationController.triggerState(LunariAnimationState.SPIN)
        }
    }

    fun toggleAiRestMode() {
        val next = !_aiUiState.value.isRestModeEnabled
        _aiUiState.update { it.copy(isRestModeEnabled = next) }
        lunariAnimationController.onUserRestModeToggled(next)
    }

    fun triggerLunariAnimation(state: LunariAnimationState) {
        if (state == LunariAnimationState.SLEEP) {
            _aiUiState.update { it.copy(isRestModeEnabled = true) }
        } else {
            _aiUiState.update { it.copy(isRestModeEnabled = false) }
        }
        lunariAnimationController.triggerState(state)
    }

    fun startFloatingLiveCall() = liveCallCoordinator.startOrRetryCall(preferFloatingBubble = true)
    fun startOrRetryLiveCall() = liveCallCoordinator.startOrRetryCall(preferFloatingBubble = !liveCallCoordinator.uiState.value.isScreenVisible)
    fun endLiveCall() = liveCallCoordinator.endCall()
    fun toggleLiveCallMute() = liveCallCoordinator.toggleMute()
    fun toggleLiveCallPause() = liveCallCoordinator.togglePauseCall()
    fun toggleLiveCallSpeaker() = liveCallCoordinator.toggleSpeaker()
    fun toggleLiveCallTranscript() = liveCallCoordinator.toggleTranscript()
    fun toggleLiveCallMiniPanel() = liveCallCoordinator.toggleMiniPanelExpanded()
    fun collapseLiveCallMiniPanel() = liveCallCoordinator.setMiniPanelExpanded(false)
    fun dockLiveCallToBubble() = liveCallCoordinator.dockToFloatingBubble()
    fun openLiveCallFullScreen() = liveCallCoordinator.openFullScreenView()
    fun onLiveCallBackgroundChanged(isBackground: Boolean) = liveCallCoordinator.onBackgroundChanged(isBackground)
    fun onLiveCallMicPermissionDenied() = liveCallCoordinator.onMicPermissionDenied()
    fun triggerLiveCallHappyReaction() = liveCallCoordinator.triggerHappyReaction()

    fun openVoiceSettings() {
        aiVoiceController.warmUpTts()
        _aiUiState.update { it.copy(isVoiceSettingsOpen = true) }
    }

    fun closeVoiceSettings() {
        _aiUiState.update { it.copy(isVoiceSettingsOpen = false) }
    }

    fun selectVoicePreset(preset: LunariVoicePreset) {
        updateAndPersistVoiceSettings(_aiUiState.value.voiceSettings.copy(preset = preset))
    }

    fun updateVoiceSpeed(speed: Float) {
        updateAndPersistVoiceSettings(_aiUiState.value.voiceSettings.copy(speakingSpeed = speed))
    }

    fun updateVoiceVolume(volume: Float) {
        updateAndPersistVoiceSettings(_aiUiState.value.voiceSettings.copy(volume = volume))
    }

    fun previewVoice(language: AiSpeechLanguage) {
        val settings = _aiUiState.value.voiceSettings
        _aiUiState.update { it.copy(isPreviewingVoice = true) }
        aiVoiceController.previewVoice(language, settings)
    }

    fun resetVoiceSettings() {
        val defaults = LunariVoiceSettingsStore.reset(getApplication())
        aiVoiceController.updateVoiceSettings(defaults)
        liveCallCoordinator.applyVoiceSettings(defaults)
        _aiUiState.update { it.copy(voiceSettings = defaults) }
        emitFeedback(UiFeedback.Success("Pengaturan suara Lunari dikembalikan ke default (Achernar)."))
    }

    private fun updateAndPersistVoiceSettings(next: LunariVoiceSettings) {
        val saved = LunariVoiceSettingsStore.save(getApplication(), next)
        aiVoiceController.updateVoiceSettings(saved)
        liveCallCoordinator.applyVoiceSettings(saved)
        _aiUiState.update { it.copy(voiceSettings = saved) }
    }

    fun updateThemeMode(mode: AppThemeMode) {
        updateAndPersistAppearance(_appearanceSettings.value.copy(themeMode = mode))
        val currentTheme = _themeStudioState.value.activeTheme
        if (mode == AppThemeMode.LIGHT && currentTheme.isDark) {
            applyTheme(DefaultThemes.VINTAGE_JOURNAL_ID, showFeedback = false)
        } else if (mode == AppThemeMode.DARK && !currentTheme.isDark) {
            applyTheme(DefaultThemes.AQUA_DREAM_ID, showFeedback = false)
        }
    }

    fun updateAccentStyle(accent: AppAccentStyle) {
        updateAndPersistAppearance(_appearanceSettings.value.copy(accentStyle = accent))
    }

    fun updateAtmosphereStyle(atmosphere: GlassAtmosphereStyle) {
        updateAndPersistAppearance(_appearanceSettings.value.copy(atmosphereStyle = atmosphere))
    }

    fun updateTypographyScale(scale: ReaderTypographyScale) {
        updateAndPersistAppearance(_appearanceSettings.value.copy(typographyScale = scale))
    }

    fun updatePageFlipAnimation(enabled: Boolean) {
        updateAndPersistAppearance(_appearanceSettings.value.copy(enablePageFlipAnimation = enabled))
    }

    fun resetAppearanceSettings() {
        val defaults = AppearanceSettingsStore.reset(getApplication())
        _appearanceSettings.value = defaults
        _themeStudioState.value = ThemeStudioStore.reset(getApplication())
        emitFeedback(UiFeedback.Success("Tampilan dikembalikan ke pengaturan bawaan."))
    }

    private fun updateAndPersistAppearance(next: AppAppearanceSettings) {
        _appearanceSettings.value = AppearanceSettingsStore.save(getApplication(), next)
    }

    // ---- Theme Studio Actions ----

    fun applyTheme(themeId: String, showFeedback: Boolean = true) {
        val cur = _themeStudioState.value
        val target = cur.allThemes.firstOrNull { it.id == themeId } ?: return
        val next = ThemeStudioStore.save(getApplication(), cur.copy(activeThemeId = target.id))
        _themeStudioState.value = next
        if (showFeedback) {
            emitFeedback(UiFeedback.Success("Tema “${target.name}” diterapkan."))
        }
    }

    fun setDefaultTheme(themeId: String) {
        val cur = _themeStudioState.value
        val target = cur.allThemes.firstOrNull { it.id == themeId } ?: return
        val next = ThemeStudioStore.save(
            getApplication(),
            cur.copy(defaultThemeId = target.id, activeThemeId = target.id)
        )
        _themeStudioState.value = next
        emitFeedback(UiFeedback.Success("“${target.name}” dijadikan tema default."))
    }

    fun setReduceMotion(enabled: Boolean) {
        val cur = _themeStudioState.value
        _themeStudioState.value = ThemeStudioStore.save(
            getApplication(),
            cur.copy(reduceMotion = enabled)
        )
    }

    fun saveCustomTheme(theme: UniverseThemeDefinition, activateImmediately: Boolean = true) {
        val cur = _themeStudioState.value
        val next = ThemeStudioStore.upsertCustomTheme(
            context = getApplication(),
            current = cur,
            theme = theme,
            activateImmediately = activateImmediately
        )
        _themeStudioState.value = next
        emitFeedback(UiFeedback.Success("Tema kustom “${theme.name.ifBlank { "Tema Kustom" }}” tersimpan."))
    }

    fun renameCustomTheme(themeId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        val cur = _themeStudioState.value
        _themeStudioState.value = ThemeStudioStore.renameCustomTheme(
            context = getApplication(),
            current = cur,
            themeId = themeId,
            newName = trimmed
        )
        emitFeedback(UiFeedback.Success("Nama tema diubah menjadi “$trimmed”."))
    }

    fun duplicateTheme(source: UniverseThemeDefinition) {
        val copy = ThemeStudioStore.duplicateTheme(source)
        val cur = _themeStudioState.value
        _themeStudioState.value = ThemeStudioStore.upsertCustomTheme(
            context = getApplication(),
            current = cur,
            theme = copy,
            activateImmediately = false
        )
        emitFeedback(UiFeedback.Success("Tema “${copy.name}” berhasil diduplikasi."))
    }

    fun deleteCustomTheme(themeId: String) {
        val cur = _themeStudioState.value
        val targetName = cur.customThemes.firstOrNull { it.id == themeId }?.name ?: "Tema Kustom"
        _themeStudioState.value = ThemeStudioStore.deleteCustomTheme(
            context = getApplication(),
            current = cur,
            themeId = themeId
        )
        emitFeedback(UiFeedback.Success("Tema “$targetName” dihapus."))
    }

    fun resetThemeStudio() {
        _themeStudioState.value = ThemeStudioStore.reset(getApplication())
        emitFeedback(UiFeedback.Success("Tema aktif dikembalikan ke Aqua Dream."))
    }

    suspend fun copyThemeBackgroundImageResult(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        val app = getApplication<Application>()
        val dir = File(app.filesDir, "theme_backgrounds").apply { if (!exists()) mkdirs() }
        val outFile = File(dir, "theme_bg_${UUID.randomUUID().toString().take(8)}.jpg")
        com.example.ui.components.SafeImageProcessor.downsampleAndCompressUri(
            context = app,
            sourceUri = uri,
            destinationFile = outFile,
            maxDimensionPx = 1440,
            jpegQuality = 85,
            preferRgb565 = true
        ).map { it.absolutePath }
    }

    suspend fun copyThemeBackgroundImage(uri: Uri): String? =
        copyThemeBackgroundImageResult(uri).getOrNull()

    // ---- Lunari Customization Actions ----

    fun updateLunariCustomization(config: LunariCustomizationConfig, showFeedback: Boolean = true) {
        _lunariCustomization.value = LunariCustomizationStore.save(getApplication(), config)
        refreshWidgets(PersuariWidgetType.LUNARI)
        if (showFeedback) {
            emitFeedback(UiFeedback.Success("Tampilan & dekorasi Lunari diperbarui."))
        }
    }

    fun resetLunariCustomization() {
        _lunariCustomization.value = LunariCustomizationStore.reset(getApplication())
        refreshWidgets(PersuariWidgetType.LUNARI)
        emitFeedback(UiFeedback.Success("Lunari dikembalikan ke tampilan awal."))
    }

    fun setSharedPageContextConsent(
        enabled: Boolean,
        sourceType: String,
        title: String,
        url: String,
        excerpt: String
    ) {
        if (!enabled) {
            _sharedPageContext.value = SharedPageContext(hasUserConsent = false)
            emitFeedback(UiFeedback.Success("Berbagi konteks halaman ke Lunari dimatikan."))
        } else {
            _sharedPageContext.value = SharedPageContext(
                sourceType = sourceType,
                title = title.trim(),
                url = url.trim(),
                excerpt = excerpt.trim().take(2800),
                hasUserConsent = true
            )
            emitFeedback(UiFeedback.Success("Lunari diizinkan membaca halaman ini."))
        }
    }

    fun updateActiveScreenRoute(route: String?) {
        _activeScreenContext.value = describePersuariScreenForLunari(route)
    }

    fun askLunariAboutSharedPage(question: String? = null) {
        liveCallCoordinator.askAboutSharedPage(question)
    }

    fun notifyAiMessageCopied() {
        emitFeedback(UiFeedback.Success("Teks disalin ke papan klip."))
    }

    fun minimizeAiAssistant() {
        aiVoiceController.cancelListening()
        _aiUiState.update { cur ->
            cur.copy(
                isOpen = false,
                voiceStatusText = null
            )
        }
        lunariAnimationController.resetInactivityTimer()
    }

    fun closeAiAssistant() {
        aiVoiceController.cancelListening()
        aiVoiceController.stopSpeaking()
        aiChatJob?.cancel()
        aiChatJob = null
        _aiUiState.update { cur ->
            cur.copy(
                isOpen = false,
                isThinking = false,
                requestPhase = AiRequestPhase.IDLE,
                isListening = false,
                isRecordingFallbackAudio = false,
                isSpeaking = false,
                isTtsPaused = false,
                isRestModeEnabled = false,
                speechAmplitude = 0f,
                voiceStatusText = null,
                messages = cur.messages
                    .filterNot { it.isStreaming && it.text.isBlank() }
                    .map { msg -> if (msg.isStreaming) msg.copy(isStreaming = false) else msg }
            )
        }
        lunariAnimationController.onChatOpened()
    }

    fun cancelAiGeneration() {
        if (aiChatJob == null && !_aiUiState.value.isThinking && _aiUiState.value.requestPhase == AiRequestPhase.IDLE) {
            return
        }
        aiChatJob?.cancel()
        aiChatJob = null
        _aiUiState.update { cur ->
            cur.copy(
                isThinking = false,
                requestPhase = AiRequestPhase.IDLE,
                messages = cur.messages
                    .filterNot { it.isStreaming && it.text.isBlank() }
                    .map { msg ->
                        if (msg.isStreaming) {
                            msg.copy(
                                text = msg.text.trim(),
                                isStreaming = false
                            )
                        } else msg
                    }
            )
        }
        lunariAnimationController.onAiResponseErrorOrCancelled(isCancelled = true)
        persistAiHistoryAsync()
    }

    fun toggleFloatingMascotMinimized(minimized: Boolean) {
        _aiUiState.update { it.copy(isFloatingMinimized = minimized) }
        lunariAnimationController.resetInactivityTimer()
    }

    fun setFloatingBubbleHidden(hidden: Boolean) {
        _aiUiState.update {
            it.copy(
                isFloatingBubbleHidden = hidden,
                isFloatingMinimized = if (hidden) false else it.isFloatingMinimized
            )
        }
        runCatching {
            getApplication<Application>()
                .getSharedPreferences("persuari_ui_prefs", android.content.Context.MODE_PRIVATE)
                .edit()
                .putBoolean("lunari_bubble_hidden", hidden)
                .apply()
        }
        lunariAnimationController.resetInactivityTimer()
    }

    fun toggleLunariViewEnabled() {
        val next = !_aiUiState.value.isLunariViewEnabled
        _aiUiState.update { it.copy(isLunariViewEnabled = next) }
        if (!next) {
            _sharedPageContext.value = SharedPageContext(hasUserConsent = false)
        }
        runCatching {
            getApplication<Application>()
                .getSharedPreferences("persuari_ui_prefs", android.content.Context.MODE_PRIVATE)
                .edit()
                .putBoolean("lunari_view_enabled", next)
                .apply()
        }
        emitFeedback(
            UiFeedback.Success(
                if (next) "Lunari View diaktifkan." else "Lunari View dinonaktifkan."
            )
        )
    }

    fun toggleAiPopupExpanded() {
        _aiUiState.update { it.copy(isPopupExpanded = !it.isPopupExpanded) }
    }

    fun updateAiInputDraft(value: String) {
        _aiUiState.update { it.copy(inputDraft = value, voiceStatusText = null, isRestModeEnabled = false) }
        lunariAnimationController.resetInactivityTimer()
    }

    fun toggleAiLanguage() {
        _aiUiState.update { cur ->
            val next = if (cur.language == AiSpeechLanguage.INDONESIAN) {
                AiSpeechLanguage.ENGLISH
            } else {
                AiSpeechLanguage.INDONESIAN
            }
            cur.copy(language = next)
        }
        persistAiHistoryAsync()
        lunariAnimationController.resetInactivityTimer()
    }

    fun toggleAiAutoSpeak() {
        val next = !_aiUiState.value.autoSpeakEnabled
        if (!next) {
            aiVoiceController.stopSpeaking()
        }
        _aiUiState.update { it.copy(autoSpeakEnabled = next) }
        persistAiHistoryAsync()
        lunariAnimationController.resetInactivityTimer()
    }

    fun handleAiMicClick() {
        _aiUiState.update { it.copy(micError = null, isRestModeEnabled = false) }
        aiVoiceController.startListening(_aiUiState.value.language)
        lunariAnimationController.resetInactivityTimer()
    }

    fun onAiMicPermissionDenied() {
        _aiUiState.update {
            it.copy(
                micError = "Izin mikrofon ditolak. Aktifkan izin mikrofon di Pengaturan atau gunakan ketik teks."
            )
        }
        lunariAnimationController.triggerState(LunariAnimationState.SURPRISED, 1500L)
    }

    fun dismissAiMicError() {
        _aiUiState.update { it.copy(micError = null) }
    }

    fun toggleAiTtsPlayPause(targetMessage: AiChatMessage?) {
        if (targetMessage != null && _aiUiState.value.activeSpeakingMessageId != targetMessage.id) {
            aiVoiceController.speak(targetMessage.text, targetMessage.id, _aiUiState.value.language)
        } else {
            aiVoiceController.resumeOrToggleSpeaking(
                fallbackText = targetMessage?.text,
                fallbackMessageId = targetMessage?.id,
                language = _aiUiState.value.language
            )
        }
        lunariAnimationController.resetInactivityTimer()
    }

    fun stopAiTts() {
        aiVoiceController.stopSpeaking()
        lunariAnimationController.onSpeakingStateChanged(false)
    }

    fun clearAiConversation() {
        aiChatJob?.cancel()
        aiChatJob = null
        aiVoiceController.stopSpeaking()
        lastSubmittedPromptKey = ""
        lastSubmittedPromptTimeMs = 0L
        _aiUiState.update {
            it.copy(
                messages = emptyList(),
                conversationSummary = "",
                isThinking = false,
                requestPhase = AiRequestPhase.IDLE,
                errorMessage = null,
                lastFailedPrompt = null,
                lastFailedImagePath = null,
                pendingImagePath = null,
                isPreparingImage = false,
                pendingAction = null,
                voiceStatusText = null,
                lastTurnMetrics = null,
                isRestModeEnabled = false
            )
        }
        lunariAnimationController.onChatOpened()
        val app = getApplication<Application>()
        viewModelScope.launch {
            AiConversationMemory.clearPersisted(app)
            withContext(Dispatchers.IO) {
                runCatching {
                    File(app.filesDir, "lunari_chat_images").deleteRecursively()
                }
            }
        }
    }

    fun attachAiImage(uri: Uri) {
        val app = getApplication<Application>()
        _aiUiState.update { it.copy(isPreparingImage = true, errorMessage = null) }
        viewModelScope.launch {
            val destDir = File(app.filesDir, "lunari_chat_images")
            val destFile = File(destDir, "lunari_img_${System.currentTimeMillis()}.jpg")
            val result = withContext(Dispatchers.IO) {
                SafeImageProcessor.downsampleAndCompressUri(
                    context = app,
                    sourceUri = uri,
                    destinationFile = destFile,
                    maxDimensionPx = 1280,
                    jpegQuality = 85,
                    preferRgb565 = false
                )
            }
            result.onSuccess { saved ->
                val oldPending = _aiUiState.value.pendingImagePath
                if (!oldPending.isNullOrBlank() && oldPending != saved.absolutePath) {
                    withContext(Dispatchers.IO) {
                        runCatching { File(oldPending).delete() }
                    }
                }
                _aiUiState.update {
                    it.copy(
                        pendingImagePath = saved.absolutePath,
                        isPreparingImage = false,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _aiUiState.update {
                    it.copy(
                        isPreparingImage = false,
                        errorMessage = "Gagal memuat foto: ${err.localizedMessage ?: "berkas gambar tidak dapat dibaca"}"
                    )
                }
            }
        }
    }

    fun clearPendingAiImage() {
        val pending = _aiUiState.value.pendingImagePath
        _aiUiState.update { it.copy(pendingImagePath = null, isPreparingImage = false) }
        if (!pending.isNullOrBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { File(pending).delete() }
            }
        }
    }

    fun retryLastAiPrompt() {
        val cur = _aiUiState.value
        val failedPrompt = cur.lastFailedPrompt ?: return
        val failedImage = cur.lastFailedImagePath
        lastSubmittedPromptKey = ""
        lastSubmittedPromptTimeMs = 0L
        _aiUiState.update {
            it.copy(
                errorMessage = null,
                lastFailedPrompt = null,
                lastFailedImagePath = null,
                pendingImagePath = it.pendingImagePath ?: failedImage
            )
        }
        sendAiMessage(failedPrompt)
    }

    fun sendAiMessage(rawPrompt: String) {
        val curState = _aiUiState.value
        val attachedImagePath = curState.pendingImagePath
        val trimmedInput = rawPrompt.trim()
        val prompt = trimmedInput.ifBlank {
            if (!attachedImagePath.isNullOrBlank()) {
                if (curState.language == AiSpeechLanguage.ENGLISH) {
                    "What does this photo mean? Please explain its contents clearly."
                } else {
                    "Apa maksud dari foto ini? Jelaskan isi dan maknanya dengan jelas."
                }
            } else {
                ""
            }
        }
        if ((prompt.isBlank() && attachedImagePath.isNullOrBlank()) ||
            curState.isThinking ||
            curState.requestPhase != AiRequestPhase.IDLE ||
            curState.isPreparingImage
        ) return

        // Duplicate submission prevention against rapid double-tap or identical concurrent prompts
        val nowMs = android.os.SystemClock.elapsedRealtime()
        val normalizedKey = "${prompt.lowercase()}|${attachedImagePath.orEmpty()}"
        if (normalizedKey == lastSubmittedPromptKey && nowMs - lastSubmittedPromptTimeMs < 950L) {
            return
        }
        lastSubmittedPromptKey = normalizedKey
        lastSubmittedPromptTimeMs = nowMs

        aiVoiceController.cancelListening()
        aiVoiceController.stopSpeaking()

        val preparedContext = AiConversationMemory.prepareContext(
            allMessages = curState.messages,
            existingSummary = curState.conversationSummary
        )
        val useTools = AiConversationMemory.requiresAppTools(
            prompt = prompt,
            recentMessages = preparedContext.recentMessages,
            hasPendingAction = curState.pendingAction != null
        )

        val trailingSameUser = curState.messages.lastOrNull()?.let { last ->
            last.role == AiChatRole.USER &&
                last.text.trim().equals(prompt, ignoreCase = true) &&
                last.imagePath == attachedImagePath
        } == true
        val assistantMsgId = UUID.randomUUID().toString()
        val assistantPlaceholder = AiChatMessage(
            id = assistantMsgId,
            role = AiChatRole.ASSISTANT,
            text = "",
            isStreaming = true
        )
        val appendedMessages = if (trailingSameUser) {
            listOf(assistantPlaceholder)
        } else {
            listOf(
                AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    role = AiChatRole.USER,
                    text = prompt,
                    imagePath = attachedImagePath
                ),
                assistantPlaceholder
            )
        }

        _aiUiState.update {
            it.copy(
                inputDraft = "",
                partialTranscript = "",
                voiceStatusText = null,
                errorMessage = null,
                lastFailedPrompt = null,
                lastFailedImagePath = null,
                pendingImagePath = null,
                isThinking = true,
                isRestModeEnabled = false,
                requestPhase = AiRequestPhase.SENDING,
                conversationSummary = preparedContext.rollingSummary,
                messages = it.messages + appendedMessages
            )
        }
        // User sent message -> SPIN first, then smoothly transitions to THINKING
        lunariAnimationController.onUserSentMessage()

        val activeSharedCtx = if (curState.isLunariViewEnabled) _sharedPageContext.value else null
        val activeScreenLabel = if (curState.isLunariViewEnabled) _activeScreenContext.value else null
        val promptWithContext = when {
            activeSharedCtx != null && activeSharedCtx.isShareable -> buildString {
                if (!activeScreenLabel.isNullOrBlank()) {
                    append("[Halaman Persuari aktif: ").append(activeScreenLabel).append("]\n")
                }
                append("[Konteks halaman aktif yang diizinkan pengguna: ")
                append(activeSharedCtx.title.ifBlank { activeSharedCtx.sourceType })
                if (activeSharedCtx.url.isNotBlank()) {
                    append(" (").append(activeSharedCtx.url).append(")")
                }
                if (activeSharedCtx.excerpt.isNotBlank()) {
                    append(" — ")
                    append(activeSharedCtx.excerpt.take(650))
                }
                append("]\n\n")
                append(prompt)
            }
            !activeScreenLabel.isNullOrBlank() -> "[Halaman Persuari aktif: $activeScreenLabel]\n\n$prompt"
            else -> prompt
        }

        val toolBridge = buildAiToolBridge()
        aiChatJob?.cancel()
        aiChatJob = viewModelScope.launch {
            try {
                val outcome = aiCompanionRepository.sendChatMessageStreaming(
                    preparedContext = preparedContext,
                    userPrompt = promptWithContext,
                    useTools = useTools,
                    toolBridge = toolBridge,
                    attachedImagePath = attachedImagePath,
                    onPhaseChange = { phase ->
                        _aiUiState.update { cur ->
                            if (!cur.isThinking && cur.requestPhase == AiRequestPhase.IDLE) cur
                            else cur.copy(requestPhase = phase)
                        }
                        if (phase == AiRequestPhase.THINKING) {
                            lunariAnimationController.onAiProcessingStarted()
                        }
                    },
                    onPartialText = { partial ->
                        _aiUiState.update { cur ->
                            cur.copy(
                                requestPhase = AiRequestPhase.STREAMING,
                                messages = cur.messages.map { msg ->
                                    if (msg.id == assistantMsgId) msg.copy(text = partial) else msg
                                }
                            )
                        }
                    }
                )

                LunariPerformanceMonitor.recordChatTurn(outcome.metrics)
                val finalText = outcome.text.ifBlank {
                    "Maaf, Lunari belum menerima jawaban yang jelas. Coba ulangi pertanyaanmu ya."
                }
                val badge = outcome.toolBadges.joinToString(" • ").takeIf { it.isNotBlank() }

                _aiUiState.update { cur ->
                    cur.copy(
                        isThinking = false,
                        requestPhase = AiRequestPhase.IDLE,
                        lastTurnMetrics = outcome.metrics,
                        messages = cur.messages.map { msg ->
                            if (msg.id == assistantMsgId) {
                                msg.copy(
                                    text = finalText,
                                    isStreaming = false,
                                    toolBadge = badge
                                )
                            } else msg
                        }
                    )
                }

                persistAiHistoryAsync()

                val willSpeak = _aiUiState.value.autoSpeakEnabled
                lunariAnimationController.onAiResponseFinished(
                    responseText = finalText,
                    usedTools = badge != null,
                    willSpeakImmediately = willSpeak
                )
                if (willSpeak) {
                    aiVoiceController.speak(finalText, assistantMsgId, _aiUiState.value.language)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("AiCompanionVM", "Gemini request timed out", e)
                handleAiFailure(
                    assistantMsgId = assistantMsgId,
                    failedPrompt = prompt,
                    failedImagePath = attachedImagePath,
                    message = "Permintaan ke Lunari habis waktu. Periksa koneksi internet lalu coba lagi."
                )
            } catch (e: CancellationException) {
                _aiUiState.update { cur ->
                    cur.copy(
                        isThinking = false,
                        requestPhase = AiRequestPhase.IDLE,
                        messages = cur.messages
                            .filterNot { it.id == assistantMsgId && it.text.isBlank() }
                            .map { msg -> if (msg.id == assistantMsgId) msg.copy(isStreaming = false) else msg }
                    )
                }
                lunariAnimationController.onAiResponseErrorOrCancelled(isCancelled = true)
                throw e
            } catch (e: Exception) {
                Log.e("AiCompanionVM", "Gemini request failed", e)
                handleAiFailure(
                    assistantMsgId = assistantMsgId,
                    failedPrompt = prompt,
                    failedImagePath = attachedImagePath,
                    message = formatAiErrorMessage(e)
                )
            } finally {
                aiChatJob = null
            }
        }
    }

    private fun formatAiErrorMessage(e: Exception): String {
        val raw = "${e::class.simpleName.orEmpty()}: ${e.message.orEmpty()} ${e.cause?.message.orEmpty()}".lowercase()
        return when {
            AppCheckConfig.isAppCheckAuthError(e) ->
                AppCheckConfig.buildDiagnosticGuidance()
            "unknownhost" in raw || "unable to resolve host" in raw || "connectexception" in raw || "network" in raw || "failed to connect" in raw ->
                "Tidak dapat menjangkau server AI. Periksa koneksi internet perangkat lalu coba lagi."
            "429" in raw || "quota" in raw || "resource_exhausted" in raw || "rate limit" in raw ->
                "Batas permintaan AI sementara penuh (429). Tunggu beberapa saat lalu coba lagi."
            else ->
                e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Gagal terhubung ke layanan AI. Coba lagi sebentar."
        }
    }

    private fun handleAiFailure(
        assistantMsgId: String,
        failedPrompt: String,
        failedImagePath: String? = null,
        message: String
    ) {
        _aiUiState.update { cur ->
            cur.copy(
                isThinking = false,
                requestPhase = AiRequestPhase.IDLE,
                errorMessage = message,
                lastFailedPrompt = failedPrompt,
                lastFailedImagePath = failedImagePath,
                messages = cur.messages.filterNot { it.id == assistantMsgId && it.text.isBlank() }
                    .map { msg -> if (msg.id == assistantMsgId) msg.copy(isStreaming = false) else msg }
            )
        }
        persistAiHistoryAsync()
        lunariAnimationController.onAiResponseErrorOrCancelled(isCancelled = false)
    }

    private fun persistAiHistoryAsync() {
        val snapshot = _aiUiState.value
        aiPersistJob?.cancel()
        aiPersistJob = viewModelScope.launch {
            AiConversationMemory.savePersisted(
                context = getApplication(),
                messages = snapshot.messages,
                summary = snapshot.conversationSummary,
                language = snapshot.language,
                autoSpeakEnabled = snapshot.autoSpeakEnabled
            )
        }
    }

    private fun transcribeRecordedAudioWithGemini(bytes: ByteArray, mimeType: String) {
        _aiUiState.update {
            it.copy(
                voiceStatusText = "Mengenali rekaman suara..."
            )
        }
        lunariAnimationController.triggerState(LunariAnimationState.THINKING)
        viewModelScope.launch {
            try {
                val transcript = aiCompanionRepository.transcribeAudio(
                    audioBytes = bytes,
                    mimeType = mimeType,
                    language = _aiUiState.value.language
                )
                if (transcript.isNotBlank()) {
                    _aiUiState.update { cur ->
                        val merged = if (cur.inputDraft.isBlank()) transcript else "${cur.inputDraft.trim()} $transcript"
                        cur.copy(
                            inputDraft = merged,
                            voiceStatusText = "Transkripsi siap dikirim"
                        )
                    }
                    lunariAnimationController.triggerState(LunariAnimationState.HAPPY, 1400L)
                } else {
                    _aiUiState.update {
                        it.copy(
                            voiceStatusText = null,
                            micError = "Tidak terdengar ucapan yang jelas dari rekaman."
                        )
                    }
                    lunariAnimationController.triggerState(LunariAnimationState.IDLE)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AiCompanionVM", "Audio transcription failed", e)
                _aiUiState.update {
                    it.copy(
                        voiceStatusText = null,
                        micError = "Gagal memproses rekaman suara: ${formatAiErrorMessage(e)}"
                    )
                }
                lunariAnimationController.triggerState(LunariAnimationState.SURPRISED, 1500L)
            }
        }
    }

    fun confirmPendingAiAction() {
        val action = _aiUiState.value.pendingAction ?: return
        _aiUiState.update { it.copy(pendingAction = null) }
        viewModelScope.launch {
            val confirmationText = when (action) {
                is PendingAiAction.DeleteTodo -> {
                    repository.deleteTodoTask(action.taskId)
                    "Tugas “${action.taskTitle}” sudah dihapus."
                }
                is PendingAiAction.EditTodo -> {
                    val existing = uiState.value.todoTasks.firstOrNull { it.id == action.taskId }
                    repository.saveTodoTask(
                        id = action.taskId,
                        title = action.newTitle,
                        notes = action.newNotes,
                        category = existing?.category ?: "Pribadi",
                        priority = action.newPriority,
                        dueDateMillis = existing?.dueDateMillis ?: System.currentTimeMillis(),
                        isCompleted = existing?.isCompleted ?: false
                    )
                    "Tugas “${action.newTitle}” berhasil diperbarui."
                }
                is PendingAiAction.CreateCalendarEvent -> {
                    repository.saveCalendarEvent(
                        id = 0L,
                        title = action.title,
                        description = action.description,
                        dateMillis = action.dateMillis,
                        timeLabel = action.timeLabel,
                        category = action.category
                    )
                    refreshWidgets(PersuariWidgetType.CALENDAR, PersuariWidgetType.DAILY_INSIGHT, PersuariWidgetType.LUNARI)
                    "Jadwal “${action.title}” berhasil ditambahkan ke Kalender."
                }
                is PendingAiAction.CreateWishlistItem -> {
                    val result = repository.saveDreamWallItem(
                        id = 0L,
                        title = action.title,
                        description = action.description,
                        reason = action.reason,
                        personalNotes = "",
                        paperType = "CREAM",
                        targetTimeLabel = action.targetTimeLabel,
                        unlockDateMillis = 0L,
                        status = DreamStatuses.BELUM_TERWUJUD,
                        newPhotoUri = null,
                        removeExistingPhoto = false
                    )
                    if (result.isSuccess) {
                        "Wishlist “${action.title}” disimpan ke My Little Dream Wall."
                    } else {
                        "Gagal menyimpan wishlist “${action.title}”: ${result.exceptionOrNull()?.localizedMessage ?: "error"}."
                    }
                }
            }
            val msgId = UUID.randomUUID().toString()
            _aiUiState.update { cur ->
                cur.copy(
                    messages = cur.messages + AiChatMessage(
                        id = msgId,
                        role = AiChatRole.ASSISTANT,
                        text = confirmationText,
                        toolBadge = "Aksi disetujui"
                    )
                )
            }
            persistAiHistoryAsync()
            val willSpeak = _aiUiState.value.autoSpeakEnabled
            if (willSpeak) {
                aiVoiceController.speak(confirmationText, msgId, _aiUiState.value.language)
            } else {
                lunariAnimationController.triggerState(LunariAnimationState.EXCITED, 1500L)
            }
        }
    }

    fun cancelPendingAiAction() {
        val action = _aiUiState.value.pendingAction ?: return
        _aiUiState.update { cur ->
            cur.copy(
                pendingAction = null,
                messages = cur.messages + AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    role = AiChatRole.ASSISTANT,
                    text = "Baik, “${action.summaryTitle}” dibatalkan. Data tetap aman."
                )
            )
        }
        persistAiHistoryAsync()
        lunariAnimationController.triggerState(LunariAnimationState.IDLE)
    }

    private fun buildAiToolBridge(): AiUniverseToolBridge = object : AiUniverseToolBridge {
        override suspend fun executeTool(call: FunctionCallPart): AiToolResult = withContext(Dispatchers.Default) {
            val state = uiState.value
            val args = call.args

            when (call.name) {
                "get_universe_summary" -> {
                    val pendingCount = state.todoTasks.count { !it.isCompleted }
                    val completedCount = state.todoTasks.count { it.isCompleted }
                    AiToolResult(
                        payload = jsonOf(
                            "profile_name" to state.profile.displayName,
                            "journals_count" to state.journals.size,
                            "notes_count" to state.notes.size,
                            "articles_count" to state.articles.size,
                            "photos_count" to state.photos.size,
                            "videos_count" to state.videos.size,
                            "collections_count" to state.collections.size,
                            "pending_todos_count" to pendingCount,
                            "completed_todos_count" to completedCount
                        ),
                        badgeLabel = "Data Semesta"
                    )
                }

                "list_todo_tasks" -> {
                    val filter = args["filter"].asTrimmedString().lowercase().ifBlank { "all" }
                    val filtered = when (filter) {
                        "pending" -> state.todoTasks.filter { !it.isCompleted }
                        "completed" -> state.todoTasks.filter { it.isCompleted }
                        else -> state.todoTasks
                    }
                    val formatted = filtered.take(15).map { task ->
                        val mark = if (task.isCompleted) "[Selesai]" else "[Belum]"
                        "$mark ${task.title} (${task.priority}, ${task.category})"
                    }
                    AiToolResult(
                        payload = jsonOf(
                            "total_matching" to filtered.size,
                            "tasks" to formatted
                        ),
                        badgeLabel = "Daftar Tugas"
                    )
                }

                "create_todo_task" -> {
                    val title = args["title"].asTrimmedString()
                    if (title.isBlank()) {
                        return@withContext AiToolResult(jsonOf("error" to "Judul tugas kosong"))
                    }
                    val notes = args["notes"].asTrimmedString()
                    val category = args["category"].asTrimmedString().ifBlank { "Pribadi" }
                    val priority = args["priority"].asTrimmedString().uppercase().let {
                        if (it in setOf(TodoPriorities.LOW, TodoPriorities.MEDIUM, TodoPriorities.HIGH)) it else TodoPriorities.MEDIUM
                    }
                    val id = repository.saveTodoTask(
                        id = 0L,
                        title = title,
                        notes = notes,
                        category = category,
                        priority = priority,
                        dueDateMillis = System.currentTimeMillis(),
                        isCompleted = false
                    )
                    AiToolResult(
                        payload = jsonOf(
                            "status" to "created",
                            "task_id" to id,
                            "title" to title,
                            "priority" to priority
                        ),
                        badgeLabel = "Tugas dibuat"
                    )
                }

                "complete_todo_task" -> {
                    val query = args["task_query"].asTrimmedString().lowercase()
                    val match = state.todoTasks
                        .filter { !it.isCompleted }
                        .firstOrNull { query in it.title.lowercase() }
                        ?: state.todoTasks.firstOrNull { query in it.title.lowercase() }

                    if (match == null) {
                        AiToolResult(jsonOf("status" to "not_found", "query" to query))
                    } else {
                        if (!match.isCompleted) {
                            repository.toggleTodoCompleted(match)
                        }
                        AiToolResult(
                            payload = jsonOf("status" to "completed", "title" to match.title),
                            badgeLabel = "Tugas selesai"
                        )
                    }
                }

                "request_edit_todo_task" -> {
                    val query = args["task_query"].asTrimmedString().lowercase()
                    val match = state.todoTasks.firstOrNull { query in it.title.lowercase() }
                    if (match == null) {
                        AiToolResult(jsonOf("status" to "not_found", "query" to query))
                    } else {
                        val newTitle = args["new_title"].asTrimmedString().ifBlank { match.title }
                        val newNotes = args["new_notes"].asTrimmedString().ifBlank { match.notes }
                        val newPrio = args["new_priority"].asTrimmedString().uppercase().let {
                            if (it in setOf(TodoPriorities.LOW, TodoPriorities.MEDIUM, TodoPriorities.HIGH)) it else match.priority
                        }
                        _aiUiState.update {
                            it.copy(
                                pendingAction = PendingAiAction.EditTodo(
                                    taskId = match.id,
                                    currentTitle = match.title,
                                    newTitle = newTitle,
                                    newNotes = newNotes,
                                    newPriority = newPrio
                                )
                            )
                        }
                        AiToolResult(
                            payload = jsonOf(
                                "status" to "awaiting_user_confirmation",
                                "message" to "Kartu konfirmasi pengubahan tugas ditampilkan kepada pengguna."
                            )
                        )
                    }
                }

                "request_delete_todo_task" -> {
                    val query = args["task_query"].asTrimmedString().lowercase()
                    val match = state.todoTasks.firstOrNull { query in it.title.lowercase() }
                    if (match == null) {
                        AiToolResult(jsonOf("status" to "not_found", "query" to query))
                    } else {
                        _aiUiState.update {
                            it.copy(
                                pendingAction = PendingAiAction.DeleteTodo(
                                    taskId = match.id,
                                    taskTitle = match.title
                                )
                            )
                        }
                        AiToolResult(
                            payload = jsonOf(
                                "status" to "awaiting_user_confirmation",
                                "message" to "Kartu konfirmasi penghapusan ditampilkan kepada pengguna. Beri tahu pengguna untuk mengetuk tombol Setujui."
                            )
                        )
                    }
                }

                "create_journal_entry" -> {
                    val title = args["title"].asTrimmedString().ifBlank { "Refleksi Bersama Lunari" }
                    val body = args["body"].asTrimmedString()
                    if (body.isBlank()) {
                        return@withContext AiToolResult(jsonOf("error" to "Isi jurnal tidak boleh kosong"))
                    }
                    val mood = args["mood"].asTrimmedString().ifBlank { "Tenang" }
                    val tags = args["tags"].asTrimmedString()
                    val id = repository.saveJournal(
                        id = 0L,
                        title = title,
                        body = body,
                        dateMillis = System.currentTimeMillis(),
                        mood = mood,
                        tags = tags,
                        isFavorite = false
                    )
                    AiToolResult(
                        payload = jsonOf("status" to "created", "journal_id" to id, "title" to title),
                        badgeLabel = "Jurnal disimpan"
                    )
                }

                "search_universe_content" -> {
                    val q = args["query"].asTrimmedString().lowercase()
                    val journalHits = state.journals
                        .filter { q in it.title.lowercase() || q in it.body.lowercase() || q in it.tags.lowercase() }
                        .take(5)
                        .map { "${it.title} (${it.mood})" }
                    val writingHits = (state.notes + state.articles)
                        .filter { q in it.title.lowercase() || q in it.body.lowercase() }
                        .take(5)
                        .map { "${it.title} [${it.category}]" }
                    val collectionHits = state.collections
                        .filter { q in it.title.lowercase() || q in it.description.lowercase() }
                        .take(5)
                        .map { it.title }
                    val todoHits = state.todoTasks
                        .filter { q in it.title.lowercase() || q in it.notes.lowercase() }
                        .take(5)
                        .map { it.title }

                    AiToolResult(
                        payload = jsonOf(
                            "journals" to journalHits,
                            "writings" to writingHits,
                            "collections" to collectionHits,
                            "todos" to todoHits
                        ),
                        badgeLabel = "Hasil Pencarian"
                    )
                }

                "create_collection" -> {
                    val title = args["title"].asTrimmedString()
                    if (title.isBlank()) {
                        return@withContext AiToolResult(jsonOf("error" to "Nama koleksi tidak boleh kosong"))
                    }
                    val desc = args["description"].asTrimmedString()
                    val res = repository.saveCollection(
                        id = 0L,
                        title = title,
                        description = desc,
                        coverUri = null,
                        isFavorite = false
                    )
                    if (res.isSuccess) {
                        AiToolResult(
                            payload = jsonOf("status" to "created", "collection_id" to res.getOrNull(), "title" to title),
                            badgeLabel = "Koleksi dibuat"
                        )
                    } else {
                        AiToolResult(jsonOf("error" to (res.exceptionOrNull()?.localizedMessage ?: "Gagal")))
                    }
                }

                "list_journals" -> {
                    val query = args["query"].asTrimmedString().lowercase()
                    val limit = args["limit"].asTrimmedString().toIntOrNull()?.coerceIn(1, 20) ?: 10
                    val matching = state.journals
                        .filter {
                            query.isBlank() ||
                                query in it.title.lowercase() ||
                                query in it.body.lowercase() ||
                                query in it.tags.lowercase()
                        }
                        .sortedByDescending { it.dateMillis }
                        .take(limit)
                    val formatted = matching.map { j ->
                        "${j.title} (Mood: ${j.mood.ifBlank { "-" }}) — ${j.body.take(180)}"
                    }
                    AiToolResult(
                        payload = jsonOf(
                            "total_journals" to state.journals.size,
                            "matching_count" to matching.size,
                            "journals" to formatted
                        ),
                        badgeLabel = "Jurnal Pribadi"
                    )
                }

                "list_calendar_events" -> {
                    val query = args["query"].asTrimmedString().lowercase()
                    val fmt = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale("id", "ID"))
                    val matching = state.calendarEvents
                        .filter {
                            query.isBlank() ||
                                query in it.title.lowercase() ||
                                query in it.description.lowercase() ||
                                query in it.category.lowercase()
                        }
                        .sortedBy { it.dateMillis }
                        .take(20)
                    val formatted = matching.map { ev ->
                        val dateLabel = fmt.format(java.util.Date(ev.dateMillis))
                        "$dateLabel ${ev.timeLabel.ifBlank { "" }}: ${ev.title} [${ev.category}]"
                    }
                    AiToolResult(
                        payload = jsonOf(
                            "total_events" to state.calendarEvents.size,
                            "events" to formatted
                        ),
                        badgeLabel = "Kalender Pribadi"
                    )
                }

                "create_calendar_event" -> {
                    val title = args["title"].asTrimmedString()
                    if (title.isBlank()) {
                        return@withContext AiToolResult(jsonOf("error" to "Judul jadwal tidak boleh kosong"))
                    }
                    val description = args["description"].asTrimmedString()
                    val daysFromNow = args["days_from_now"].asTrimmedString().toLongOrNull()?.coerceIn(0L, 365L) ?: 0L
                    val timeLabel = args["time_label"].asTrimmedString()
                    val category = args["category"].asTrimmedString().ifBlank { "Pribadi" }
                    val dateMillis = System.currentTimeMillis() + daysFromNow * 86_400_000L
                    _aiUiState.update {
                        it.copy(
                            pendingAction = PendingAiAction.CreateCalendarEvent(
                                title = title,
                                description = description,
                                dateMillis = dateMillis,
                                timeLabel = timeLabel,
                                category = category
                            )
                        )
                    }
                    AiToolResult(
                        payload = jsonOf(
                            "status" to "awaiting_user_confirmation",
                            "message" to "Kartu konfirmasi tambah jadwal ditampilkan. Minta pengguna mengetuk Setujui."
                        ),
                        badgeLabel = "Konfirmasi Jadwal"
                    )
                }

                "list_wishlist_items" -> {
                    val query = args["query"].asTrimmedString().lowercase()
                    val dreamHits = state.dreamWallItems
                        .filter {
                            query.isBlank() ||
                                query in it.title.lowercase() ||
                                query in it.description.lowercase() ||
                                query in it.reason.lowercase()
                        }
                        .take(15)
                        .map { item ->
                            val statusLabel = if (item.status == DreamStatuses.TERWUJUD) "[Terwujud]" else "[Impian]"
                            "$statusLabel ${item.title}${if (item.targetTimeLabel.isNotBlank()) " (Target: ${item.targetTimeLabel})" else ""}"
                        }
                    val bookWishlist = state.curatedItems
                        .filter {
                            it.kind == CuratedKinds.BOOK &&
                                it.statusOrTag.contains("Ingin Dibaca", ignoreCase = true) &&
                                (query.isBlank() || query in it.title.lowercase())
                        }
                        .take(10)
                        .map { "[Ingin Dibaca] ${it.title}" }
                    AiToolResult(
                        payload = jsonOf(
                            "dream_wall_count" to state.dreamWallItems.size,
                            "wishlist_items" to dreamHits,
                            "book_wishlist" to bookWishlist
                        ),
                        badgeLabel = "Wishlist"
                    )
                }

                "create_wishlist_item" -> {
                    val title = args["title"].asTrimmedString()
                    if (title.isBlank()) {
                        return@withContext AiToolResult(jsonOf("error" to "Judul wishlist tidak boleh kosong"))
                    }
                    val description = args["description"].asTrimmedString()
                    val reason = args["reason"].asTrimmedString()
                    val targetTimeLabel = args["target_time_label"].asTrimmedString()
                    _aiUiState.update {
                        it.copy(
                            pendingAction = PendingAiAction.CreateWishlistItem(
                                title = title,
                                description = description,
                                reason = reason,
                                targetTimeLabel = targetTimeLabel
                            )
                        )
                    }
                    AiToolResult(
                        payload = jsonOf(
                            "status" to "awaiting_user_confirmation",
                            "message" to "Kartu konfirmasi tambah wishlist ditampilkan. Minta pengguna mengetuk Setujui."
                        ),
                        badgeLabel = "Konfirmasi Wishlist"
                    )
                }

                "navigate_to_section" -> {
                    val section = args["section"].asTrimmedString().lowercase()
                    val targetRoute = when (section) {
                        "home" -> Routes.HOME
                        "library" -> Routes.LIBRARY
                        "create" -> Routes.CREATE
                        "explore" -> Routes.EXPLORE
                        "profile" -> Routes.PROFILE
                        "productivity" -> Routes.PRODUCTIVITY
                        "browser" -> Routes.browser()
                        "spatial_gallery" -> Routes.spatialGallery()
                        "dream_wall", "wishlist" -> Routes.DREAM_WALL
                        else -> null
                    }
                    if (targetRoute != null) {
                        _aiNavigationRequests.tryEmit(targetRoute)
                        AiToolResult(
                            payload = jsonOf("status" to "navigated", "route" to section),
                            badgeLabel = "Membuka $section"
                        )
                    } else {
                        AiToolResult(jsonOf("status" to "unknown_section", "section" to section))
                    }
                }

                "get_school_schedule" -> {
                    val scopeArg = args["day_scope"].asTrimmedString().lowercase().ifBlank { "today" }
                    val learning = learningUiState.value
                    val subjectMap = learning.subjects.associateBy { it.id }
                    val todayCal = Calendar.getInstance()
                    val todayIso = when (todayCal.get(Calendar.DAY_OF_WEEK)) {
                        Calendar.MONDAY -> 1
                        Calendar.TUESDAY -> 2
                        Calendar.WEDNESDAY -> 3
                        Calendar.THURSDAY -> 4
                        Calendar.FRIDAY -> 5
                        Calendar.SATURDAY -> 6
                        else -> 7
                    }
                    val targetDayIso: Int? = when (scopeArg) {
                        "today" -> todayIso
                        "tomorrow" -> ((todayIso % 7) + 1)
                        "monday", "senin" -> 1
                        "tuesday", "selasa" -> 2
                        "wednesday", "rabu" -> 3
                        "thursday", "kamis" -> 4
                        "friday", "jumat" -> 5
                        "saturday", "sabtu" -> 6
                        "sunday", "minggu" -> 7
                        else -> null
                    }
                    val slots = if (targetDayIso != null) {
                        learning.timetableSlots.filter { it.dayOfWeek == targetDayIso }.sortedBy { it.startMinutes }
                    } else {
                        learning.timetableSlots.sortedWith(compareBy({ it.dayOfWeek }, { it.startMinutes }))
                    }
                    val slotLabels = slots.map { slot ->
                        val subj = subjectMap[slot.subjectId]?.name ?: "Pelajaran"
                        val room = slot.roomOverride.ifBlank { subjectMap[slot.subjectId]?.defaultRoom.orEmpty() }
                        val dayName = isoDayLabel(slot.dayOfWeek)
                        "$dayName ${AcademicReminderScheduler.formatMinutes(slot.startMinutes)}-${AcademicReminderScheduler.formatMinutes(slot.endMinutes)}: $subj" +
                            if (room.isNotBlank()) " (Ruang $room)" else ""
                    }
                    val upcomingEvents = learning.academicEvents
                        .filter { !it.isCompleted }
                        .sortedBy { it.startMillis }
                        .take(8)
                        .map { ev ->
                            val subj = ev.subjectId?.let { subjectMap[it]?.name }.orEmpty()
                            "[${ev.eventType}] ${ev.title}" + if (subj.isNotBlank()) " ($subj)" else ""
                        }

                    AiToolResult(
                        payload = jsonOf(
                            "active_account" to learning.activeAccount.displayName,
                            "academic_year" to learning.activeAccount.academicYear,
                            "subjects_count" to learning.subjects.size,
                            "timetable_slots" to slotLabels,
                            "upcoming_academic_events" to upcomingEvents
                        ),
                        badgeLabel = "Jadwal Sekolah"
                    )
                }

                "search_personal_learning_archive" -> {
                    val query = args["query"].asTrimmedString()
                    val subjectNameFilter = args["subject_name"].asTrimmedString().lowercase()
                    val learning = learningUiState.value
                    val matchedSubjectId = if (subjectNameFilter.isNotBlank()) {
                        learning.subjects.firstOrNull { subjectNameFilter in it.name.lowercase() }?.id
                    } else null
                    val hits = learningRepository.searchPersonalRag(
                        ownerId = learning.activeAccount.accountId,
                        query = query,
                        subjectIdFilter = matchedSubjectId,
                        limit = 5
                    )
                    AiToolResult(
                        payload = jsonOf(
                            "active_account" to learning.activeAccount.displayName,
                            "source" to "[Arsip Pribadi]",
                            "hits_count" to hits.size,
                            "hits" to hits.map { hit ->
                                "[${hit.sourceType}] ${hit.title} (${hit.subjectName}): ${hit.excerpt.take(260)}"
                            }
                        ),
                        badgeLabel = "Arsip Belajar"
                    )
                }

                "search_educational_web" -> {
                    val query = args["query"].asTrimmedString()
                    val preferId = _aiUiState.value.language == AiSpeechLanguage.INDONESIAN
                    val outcome = educationalSearchService.search(query, preferIndonesian = preferId)
                    AiToolResult(
                        payload = jsonOf(
                            "source" to "[Referensi Internet]",
                            "query" to outcome.query,
                            "results_count" to outcome.results.size,
                            "error_message" to (outcome.errorMessage ?: ""),
                            "results" to outcome.results.map { res ->
                                "${res.title} (${res.sourceLabel}) - ${res.url} : ${res.snippet}"
                            }
                        ),
                        badgeLabel = "Pencarian Edukasi"
                    )
                }

                "create_study_revision_plan" -> {
                    val title = args["title"].asTrimmedString().ifBlank { "Sesi Belajar Terarah" }
                    val description = args["description"].asTrimmedString()
                    val subjectName = args["subject_name"].asTrimmedString().lowercase()
                    val hoursFromNow = args["hours_from_now"].asTrimmedString().toLongOrNull()?.coerceIn(1L, 168L) ?: 3L
                    val learning = learningUiState.value
                    val subjectId = if (subjectName.isNotBlank()) {
                        learning.subjects.firstOrNull { subjectName in it.name.lowercase() }?.id
                    } else null
                    val startMillis = System.currentTimeMillis() + hoursFromNow * 3_600_000L
                    val eventId = learningRepository.saveAcademicEvent(
                        ownerId = learning.activeAccount.accountId,
                        id = 0L,
                        subjectId = subjectId,
                        eventType = AcademicEventTypes.STUDY_SESSION,
                        title = title,
                        description = description,
                        startMillis = startMillis,
                        reminderMinutesBefore = 30,
                        reminderEnabled = true
                    )
                    syncLearningRemindersForOwner(learning.activeAccount.accountId)
                    AiToolResult(
                        payload = jsonOf(
                            "status" to "created",
                            "event_id" to eventId,
                            "title" to title,
                            "hours_from_now" to hoursFromNow
                        ),
                        badgeLabel = "Rencana Belajar"
                    )
                }

                else -> AiToolResult(jsonOf("error" to "Tool ${call.name} tidak dikenali"))
            }
        }
    }

    // ==================== SCHOOL & LEARNING ECOSYSTEM ====================

    fun switchLearningAccount(accountId: String, enteredPin: String): Boolean {
        val target = learningUiState.value.accounts.firstOrNull { it.accountId == accountId } ?: return false
        if (target.pinCode.isNotBlank() && target.pinCode != enteredPin.trim()) {
            emitFeedback(UiFeedback.Error("PIN akun ${target.displayName} tidak cocok."))
            return false
        }
        learningRepository.saveActiveAccountId(target.accountId)
        _activeLearningAccountId.value = target.accountId
        _learningTransientState.update {
            it.copy(pendingArchiveSuggestion = null, activeTutorResult = null)
        }
        syncLearningRemindersAsync()
        emitFeedback(UiFeedback.Success("Beralih ke akun belajar ${target.displayName}."))
        return true
    }

    fun createLearningAccount(
        displayName: String,
        handle: String,
        academicYear: String,
        gradeOrMajor: String,
        pinCode: String
    ) {
        if (displayName.isBlank()) {
            emitFeedback(UiFeedback.Error("Nama akun pelajar tidak boleh kosong."))
            return
        }
        viewModelScope.launch {
            val palette = listOf("#5B8FA8", "#C8704B", "#527B63", "#7F6B9B", "#C0893C")
            val chosenColor = palette[learningUiState.value.accounts.size % palette.size]
            val created = learningRepository.createOrUpdateAccount(
                accountId = null,
                displayName = displayName,
                handle = handle,
                academicYear = academicYear,
                gradeOrMajor = gradeOrMajor,
                pinCode = pinCode,
                avatarColorHex = chosenColor
            )
            learningRepository.saveActiveAccountId(created.accountId)
            _activeLearningAccountId.value = created.accountId
            _learningTransientState.update {
                it.copy(pendingArchiveSuggestion = null, activeTutorResult = null)
            }
            syncLearningRemindersForOwner(created.accountId)
            emitFeedback(UiFeedback.Success("Akun belajar ${created.displayName} dibuat dan diaktifkan."))
        }
    }

    fun deleteLearningAccount(accountId: String) {
        viewModelScope.launch {
            learningRepository.deleteAccountWithAllData(accountId)
            val fallback = learningRepository.ensureDefaultAccount(uiState.value.profile.displayName)
            learningRepository.saveActiveAccountId(fallback.accountId)
            _activeLearningAccountId.value = fallback.accountId
            _learningTransientState.update {
                it.copy(pendingArchiveSuggestion = null, activeTutorResult = null)
            }
            syncLearningRemindersForOwner(fallback.accountId)
            emitFeedback(UiFeedback.Success("Akun belajar beserta seluruh arsipnya telah dihapus."))
        }
    }

    fun saveLearningSubject(
        id: Long = 0L,
        name: String,
        code: String,
        teacherName: String,
        defaultRoom: String,
        colorHex: String
    ) {
        if (name.isBlank()) {
            emitFeedback(UiFeedback.Error("Nama mata pelajaran tidak boleh kosong."))
            return
        }
        val activeAcc = learningUiState.value.activeAccount
        viewModelScope.launch {
            learningRepository.saveSubject(
                ownerId = activeAcc.accountId,
                id = id,
                name = name,
                code = code,
                teacherName = teacherName,
                defaultRoom = defaultRoom,
                colorHex = colorHex,
                academicYear = activeAcc.academicYear
            )
            syncLearningRemindersForOwner(activeAcc.accountId)
            emitFeedback(UiFeedback.Success("Mata pelajaran \"$name\" tersimpan."))
        }
    }

    fun deleteLearningSubject(subjectId: Long) {
        val ownerId = _activeLearningAccountId.value
        viewModelScope.launch {
            learningRepository.deleteSubject(ownerId, subjectId)
            syncLearningRemindersForOwner(ownerId)
            emitFeedback(UiFeedback.Success("Mata pelajaran dihapus dari jadwal."))
        }
    }

    fun saveTimetableSlot(
        id: Long = 0L,
        subjectId: Long,
        dayOfWeek: Int,
        periodLabel: String,
        startMinutes: Int,
        endMinutes: Int,
        roomOverride: String,
        teacherOverride: String,
        reminderMinutesBefore: Int,
        reminderEnabled: Boolean
    ) {
        val ownerId = _activeLearningAccountId.value
        viewModelScope.launch {
            learningRepository.saveTimetableSlot(
                ownerId = ownerId,
                id = id,
                subjectId = subjectId,
                dayOfWeek = dayOfWeek,
                periodLabel = periodLabel,
                startMinutes = startMinutes,
                endMinutes = endMinutes,
                roomOverride = roomOverride,
                teacherOverride = teacherOverride,
                reminderMinutesBefore = reminderMinutesBefore,
                reminderEnabled = reminderEnabled
            )
            syncLearningRemindersForOwner(ownerId)
            emitFeedback(UiFeedback.Success("Sesi jadwal pelajaran berhasil disimpan."))
        }
    }

    fun moveTimetableSlot(dayOfWeek: Int, slotId: Long, moveUp: Boolean) {
        val ownerId = _activeLearningAccountId.value
        viewModelScope.launch {
            learningRepository.moveTimetableSlot(ownerId, dayOfWeek, slotId, moveUp)
        }
    }

    fun deleteTimetableSlot(slotId: Long) {
        val ownerId = _activeLearningAccountId.value
        viewModelScope.launch {
            learningRepository.deleteTimetableSlot(ownerId, slotId)
            syncLearningRemindersForOwner(ownerId)
            emitFeedback(UiFeedback.Success("Slot pelajaran dihapus."))
        }
    }

    fun saveAcademicEvent(
        id: Long = 0L,
        subjectId: Long?,
        eventType: String,
        title: String,
        description: String,
        startMillis: Long,
        reminderMinutesBefore: Int,
        reminderEnabled: Boolean
    ) {
        if (title.isBlank()) {
            emitFeedback(UiFeedback.Error("Judul agenda akademik tidak boleh kosong."))
            return
        }
        val ownerId = _activeLearningAccountId.value
        viewModelScope.launch {
            learningRepository.saveAcademicEvent(
                ownerId = ownerId,
                id = id,
                subjectId = subjectId,
                eventType = eventType,
                title = title,
                description = description,
                startMillis = startMillis,
                reminderMinutesBefore = reminderMinutesBefore,
                reminderEnabled = reminderEnabled
            )
            syncLearningRemindersForOwner(ownerId)
            emitFeedback(UiFeedback.Success("Agenda \"$title\" tersimpan dengan pengingat."))
        }
    }

    fun toggleAcademicEventCompleted(event: AcademicEventEntity) {
        val ownerId = _activeLearningAccountId.value
        viewModelScope.launch {
            learningRepository.toggleAcademicEventCompleted(ownerId, event)
            syncLearningRemindersForOwner(ownerId)
        }
    }

    fun deleteAcademicEvent(eventId: Long) {
        val ownerId = _activeLearningAccountId.value
        viewModelScope.launch {
            learningRepository.deleteAcademicEvent(ownerId, eventId)
            syncLearningRemindersForOwner(ownerId)
            emitFeedback(UiFeedback.Success("Agenda akademik dihapus."))
        }
    }

    fun sendTestAcademicNotification() {
        val activeName = learningUiState.value.activeAccount.displayName
        val sent = AcademicReminderScheduler.sendPreviewNotification(
            context = getApplication(),
            title = "Pengingat Belajar Lunari",
            body = "Halo $activeName, notifikasi jadwal kelas dan ujian siap bekerja."
        )
        if (sent) {
            emitFeedback(UiFeedback.Success("Notifikasi pengingat uji dikirim."))
        } else {
            emitFeedback(UiFeedback.Error("Izin notifikasi belum diaktifkan di perangkat."))
        }
    }

    fun saveCornellNote(
        id: Long = 0L,
        subjectId: Long?,
        academicYear: String,
        title: String,
        topic: String,
        cueText: String,
        notesText: String,
        manualSummary: String,
        aiSummary: String,
        attachmentPaths: List<String>,
        isFavorite: Boolean,
        coverImagePath: String? = null,
        coverConfigJson: String? = null,
        collagesJson: String? = null,
        cueHighlightsJson: String? = null,
        folderName: String? = null,
        isPinned: Boolean? = null,
        onSaved: (Long) -> Unit = {}
    ) {
        val ownerId = _activeLearningAccountId.value
        viewModelScope.launch {
            val savedId = learningRepository.saveCornellNote(
                ownerId = ownerId,
                id = id,
                subjectId = subjectId,
                academicYear = academicYear,
                title = title,
                topic = topic,
                cueText = cueText,
                notesText = notesText,
                manualSummary = manualSummary,
                aiSummary = aiSummary,
                attachmentPaths = attachmentPaths,
                isFavorite = isFavorite,
                coverImagePath = coverImagePath,
                coverConfigJson = coverConfigJson,
                collagesJson = collagesJson,
                cueHighlightsJson = cueHighlightsJson,
                folderName = folderName,
                isPinned = isPinned
            )
            emitFeedback(UiFeedback.Success("Catatan Cornell tersimpan permanen."))
            onSaved(savedId)
        }
    }

    suspend fun autosaveCornellNote(
        id: Long,
        subjectId: Long?,
        academicYear: String,
        title: String,
        topic: String,
        cueText: String,
        notesText: String,
        manualSummary: String,
        aiSummary: String,
        attachmentPaths: List<String>,
        isFavorite: Boolean,
        coverImagePath: String?,
        coverConfigJson: String?,
        collagesJson: String?,
        cueHighlightsJson: String?,
        folderName: String?,
        isPinned: Boolean?
    ): Long? {
        if (title.isBlank() && notesText.isBlank() && cueText.isBlank()) return null
        val ownerId = _activeLearningAccountId.value
        return runCatching {
            learningRepository.saveCornellNote(
                ownerId = ownerId,
                id = id,
                subjectId = subjectId,
                academicYear = academicYear,
                title = title,
                topic = topic,
                cueText = cueText,
                notesText = notesText,
                manualSummary = manualSummary,
                aiSummary = aiSummary,
                attachmentPaths = attachmentPaths,
                isFavorite = isFavorite,
                coverImagePath = coverImagePath,
                coverConfigJson = coverConfigJson,
                collagesJson = collagesJson,
                cueHighlightsJson = cueHighlightsJson,
                folderName = folderName,
                isPinned = isPinned
            )
        }.getOrNull()
    }

    suspend fun copyCornellAttachment(uri: Uri): String? {
        val ownerId = _activeLearningAccountId.value
        return learningRepository.copyCornellAttachment(ownerId, uri).getOrNull()
    }

    suspend fun copyCornellAttachments(uris: List<Uri>): List<String> = withContext(Dispatchers.IO) {
        val ownerId = _activeLearningAccountId.value
        uris.mapNotNull { learningRepository.copyCornellAttachment(ownerId, it).getOrNull() }
    }

    suspend fun requestCornellAiAssist(
        subjectName: String,
        title: String,
        notesText: String
    ): CornellAiDraft? {
        if (notesText.isBlank()) {
            emitFeedback(UiFeedback.Error("Isi kolom Notes terlebih dahulu sebelum meminta bantuan AI."))
            return null
        }
        _learningTransientState.update { it.copy(isGeneratingCornellAssist = true) }
        val result = learningAiService.generateCornellAssist(subjectName, title, notesText)
        _learningTransientState.update { it.copy(isGeneratingCornellAssist = false) }
        return result.onFailure { err ->
            emitFeedback(UiFeedback.Error("Gagal membuat draf Cue & Ringkasan AI: ${err.localizedMessage}"))
        }.getOrNull()
    }

    fun toggleCornellFavorite(note: CornellNoteEntity) {
        val ownerId = _activeLearningAccountId.value
        viewModelScope.launch {
            learningRepository.toggleCornellFavorite(ownerId, note)
        }
    }

    fun toggleCornellPin(note: CornellNoteEntity) {
        val ownerId = _activeLearningAccountId.value
        viewModelScope.launch {
            learningRepository.toggleCornellPin(ownerId, note)
        }
    }

    fun deleteCornellNote(noteId: Long) {
        val ownerId = _activeLearningAccountId.value
        viewModelScope.launch {
            learningRepository.deleteCornellNote(ownerId, noteId)
            emitFeedback(UiFeedback.Success("Catatan Cornell dihapus."))
        }
    }

    fun uploadImageLearningMaterial(
        uri: Uri,
        materialType: String,
        selectedSubjectId: Long?,
        folderName: String,
        academicYear: String
    ) {
        val learning = learningUiState.value
        val ownerId = learning.activeAccount.accountId
        viewModelScope.launch {
            _learningTransientState.update { it.copy(isOcrProcessing = true) }
            val saveRes = learningRepository.saveOriginalFileForMaterial(ownerId, uri, materialType)
            if (saveRes.isFailure) {
                _learningTransientState.update { it.copy(isOcrProcessing = false) }
                emitFeedback(UiFeedback.Error("Gagal menyimpan gambar asli: ${saveRes.exceptionOrNull()?.localizedMessage}"))
                return@launch
            }
            val originalPath = saveRes.getOrThrow()
            val defaultTitle = if (materialType == LearningMaterialTypes.HANDWRITTEN_NOTE) {
                "Catatan Tulisan Tangan"
            } else {
                "Foto & Pindai Materi"
            }
            val materialId = learningRepository.saveMaterial(
                ownerId = ownerId,
                subjectId = selectedSubjectId,
                folderName = folderName,
                academicYear = academicYear,
                materialType = materialType,
                originalFilePath = originalPath,
                thumbnailPath = originalPath,
                title = defaultTitle,
                topic = "",
                extractedText = "",
                aiSummary = "",
                keywords = emptyList(),
                ocrStatus = LearningOcrStatus.PROCESSING
            )
            emitFeedback(UiFeedback.Success("Foto asli disimpan utuh. Menjalankan OCR & klasifikasi AI..."))
            val bmp = learningRepository.loadBitmapForOcr(originalPath, isPdf = false)
            if (bmp == null) {
                _learningTransientState.update { it.copy(isOcrProcessing = false) }
                return@launch
            }
            val analysisRes = learningAiService.analyzeMaterialImage(
                bitmap = bmp,
                knownSubjects = learning.subjects.map { it.name },
                existingHintTitle = defaultTitle
            )
            bmp.recycle()
            analysisRes.onSuccess { analysis ->
                val resolvedTitle = analysis.suggestedTopic.ifBlank { defaultTitle }
                learningRepository.saveMaterial(
                    ownerId = ownerId,
                    id = materialId,
                    subjectId = selectedSubjectId,
                    folderName = folderName,
                    academicYear = academicYear,
                    materialType = materialType,
                    originalFilePath = originalPath,
                    thumbnailPath = originalPath,
                    title = resolvedTitle,
                    topic = analysis.suggestedTopic,
                    extractedText = analysis.extractedText,
                    aiSummary = analysis.summary,
                    keywords = analysis.keywords,
                    ocrStatus = LearningOcrStatus.DONE
                )
                val suggestedSubjectMatch = learning.subjects.firstOrNull {
                    it.name.equals(analysis.suggestedSubject, ignoreCase = true) ||
                        analysis.suggestedSubject.lowercase() in it.name.lowercase()
                }
                _learningTransientState.update {
                    it.copy(
                        isOcrProcessing = false,
                        pendingArchiveSuggestion = PendingArchiveSuggestion(
                            materialId = materialId,
                            title = resolvedTitle,
                            suggestedSubjectName = analysis.suggestedSubject.ifBlank { "Umum" },
                            suggestedSubjectId = suggestedSubjectMatch?.id,
                            suggestedFolder = analysis.suggestedFolder.ifBlank { folderName },
                            suggestedTopic = analysis.suggestedTopic
                        )
                    )
                }
            }.onFailure { err ->
                learningRepository.saveMaterial(
                    ownerId = ownerId,
                    id = materialId,
                    subjectId = selectedSubjectId,
                    folderName = folderName,
                    academicYear = academicYear,
                    materialType = materialType,
                    originalFilePath = originalPath,
                    thumbnailPath = originalPath,
                    title = defaultTitle,
                    topic = "",
                    extractedText = "",
                    aiSummary = "",
                    keywords = emptyList(),
                    ocrStatus = LearningOcrStatus.ERROR
                )
                _learningTransientState.update { it.copy(isOcrProcessing = false) }
                emitFeedback(UiFeedback.Error("Foto asli aman tersimpan, namun OCR AI gagal: ${err.localizedMessage}"))
            }
        }
    }

    fun uploadPdfLearningMaterial(
        uri: Uri,
        selectedSubjectId: Long?,
        folderName: String
    ) {
        val learning = learningUiState.value
        val ownerId = learning.activeAccount.accountId
        viewModelScope.launch {
            _learningTransientState.update { it.copy(isOcrProcessing = true) }
            val saveRes = learningRepository.saveOriginalFileForMaterial(
                ownerId = ownerId,
                sourceUri = uri,
                materialType = LearningMaterialTypes.PDF
            )
            if (saveRes.isFailure) {
                _learningTransientState.update { it.copy(isOcrProcessing = false) }
                emitFeedback(UiFeedback.Error("Gagal menyimpan PDF asli: ${saveRes.exceptionOrNull()?.localizedMessage}"))
                return@launch
            }
            val originalPath = saveRes.getOrThrow()
            val fileTitle = java.io.File(originalPath).nameWithoutExtension.ifBlank { "Dokumen PDF" }
            val materialId = learningRepository.saveMaterial(
                ownerId = ownerId,
                subjectId = selectedSubjectId,
                folderName = folderName,
                academicYear = learning.activeAccount.academicYear,
                materialType = LearningMaterialTypes.PDF,
                originalFilePath = originalPath,
                title = fileTitle,
                topic = "",
                extractedText = "",
                aiSummary = "",
                keywords = emptyList(),
                ocrStatus = LearningOcrStatus.PROCESSING
            )
            emitFeedback(UiFeedback.Success("PDF asli tersimpan. Mengekstrak halaman pertama untuk indeks belajar..."))
            val bmp = learningRepository.loadBitmapForOcr(originalPath, isPdf = true)
            if (bmp == null) {
                learningRepository.saveMaterial(
                    ownerId = ownerId,
                    id = materialId,
                    subjectId = selectedSubjectId,
                    folderName = folderName,
                    academicYear = learning.activeAccount.academicYear,
                    materialType = LearningMaterialTypes.PDF,
                    originalFilePath = originalPath,
                    title = fileTitle,
                    topic = "",
                    extractedText = "",
                    aiSummary = "",
                    keywords = emptyList(),
                    ocrStatus = LearningOcrStatus.NONE
                )
                _learningTransientState.update { it.copy(isOcrProcessing = false) }
                return@launch
            }
            val analysisRes = learningAiService.analyzeMaterialImage(
                bitmap = bmp,
                knownSubjects = learning.subjects.map { it.name },
                existingHintTitle = fileTitle
            )
            bmp.recycle()
            analysisRes.onSuccess { analysis ->
                val resolvedTitle = analysis.suggestedTopic.ifBlank { fileTitle }
                learningRepository.saveMaterial(
                    ownerId = ownerId,
                    id = materialId,
                    subjectId = selectedSubjectId,
                    folderName = folderName,
                    academicYear = learning.activeAccount.academicYear,
                    materialType = LearningMaterialTypes.PDF,
                    originalFilePath = originalPath,
                    title = resolvedTitle,
                    topic = analysis.suggestedTopic,
                    extractedText = analysis.extractedText,
                    aiSummary = analysis.summary,
                    keywords = analysis.keywords,
                    ocrStatus = LearningOcrStatus.DONE
                )
                val suggestedSubjectMatch = learning.subjects.firstOrNull {
                    it.name.equals(analysis.suggestedSubject, ignoreCase = true) ||
                        analysis.suggestedSubject.lowercase() in it.name.lowercase()
                }
                _learningTransientState.update {
                    it.copy(
                        isOcrProcessing = false,
                        pendingArchiveSuggestion = PendingArchiveSuggestion(
                            materialId = materialId,
                            title = resolvedTitle,
                            suggestedSubjectName = analysis.suggestedSubject.ifBlank { "Umum" },
                            suggestedSubjectId = suggestedSubjectMatch?.id,
                            suggestedFolder = analysis.suggestedFolder.ifBlank { folderName },
                            suggestedTopic = analysis.suggestedTopic
                        )
                    )
                }
            }.onFailure {
                learningRepository.saveMaterial(
                    ownerId = ownerId,
                    id = materialId,
                    subjectId = selectedSubjectId,
                    folderName = folderName,
                    academicYear = learning.activeAccount.academicYear,
                    materialType = LearningMaterialTypes.PDF,
                    originalFilePath = originalPath,
                    title = fileTitle,
                    topic = "",
                    extractedText = "",
                    aiSummary = "",
                    keywords = emptyList(),
                    ocrStatus = LearningOcrStatus.ERROR
                )
                _learningTransientState.update { it.copy(isOcrProcessing = false) }
            }
        }
    }

    fun saveTextLearningMaterial(
        id: Long = 0L,
        subjectId: Long?,
        folderName: String,
        academicYear: String,
        title: String,
        topic: String,
        extractedText: String,
        aiSummary: String
    ) {
        if (title.isBlank() && extractedText.isBlank()) {
            emitFeedback(UiFeedback.Error("Judul atau isi materi tidak boleh kosong."))
            return
        }
        val learning = learningUiState.value
        viewModelScope.launch {
            learningRepository.saveMaterial(
                ownerId = learning.activeAccount.accountId,
                id = id,
                subjectId = subjectId,
                folderName = folderName,
                academicYear = academicYear.ifBlank { learning.activeAccount.academicYear },
                materialType = LearningMaterialTypes.TEXT,
                originalFilePath = "",
                title = title.ifBlank { "Catatan Teks" },
                topic = topic,
                extractedText = extractedText,
                aiSummary = aiSummary,
                keywords = emptyList(),
                ocrStatus = LearningOcrStatus.NONE
            )
            emitFeedback(UiFeedback.Success("Materi belajar tersimpan di Arsip Pintar."))
        }
    }

    fun updateLearningMaterialDetails(
        material: LearningMaterialEntity,
        subjectId: Long?,
        folderName: String,
        title: String,
        topic: String,
        extractedText: String,
        aiSummary: String
    ) {
        val ownerId = _activeLearningAccountId.value
        viewModelScope.launch {
            learningRepository.saveMaterial(
                ownerId = ownerId,
                id = material.id,
                subjectId = subjectId,
                folderName = folderName,
                academicYear = material.academicYear,
                materialType = material.materialType,
                originalFilePath = material.originalFilePath,
                thumbnailPath = material.thumbnailPath,
                title = title,
                topic = topic,
                extractedText = extractedText,
                aiSummary = aiSummary,
                keywords = LearningRepository.parseJsonStringList(material.keywordsJson),
                ocrStatus = material.ocrStatus
            )
            emitFeedback(UiFeedback.Success("Pembaruan materi disimpan (berkas asli tetap utuh)."))
        }
    }

    fun runOcrOnMaterial(material: LearningMaterialEntity) {
        val learning = learningUiState.value
        val ownerId = learning.activeAccount.accountId
        viewModelScope.launch {
            _learningTransientState.update { it.copy(isOcrProcessing = true) }
            val result = if (material.originalFilePath.isNotBlank()) {
                val bmp = learningRepository.loadBitmapForOcr(
                    filePath = material.originalFilePath,
                    isPdf = material.materialType == LearningMaterialTypes.PDF
                )
                if (bmp == null) {
                    Result.failure(IllegalStateException("Berkas visual/PDF tidak dapat dirender untuk OCR."))
                } else {
                    try {
                        learningAiService.analyzeMaterialImage(
                            bitmap = bmp,
                            knownSubjects = learning.subjects.map { it.name },
                            existingHintTitle = material.title
                        )
                    } finally {
                        bmp.recycle()
                    }
                }
            } else {
                learningAiService.analyzeTextDocument(
                    rawText = material.extractedText,
                    knownSubjects = learning.subjects.map { it.name },
                    title = material.title
                )
            }

            result.onSuccess { analysis ->
                learningRepository.saveMaterial(
                    ownerId = ownerId,
                    id = material.id,
                    subjectId = material.subjectId,
                    folderName = material.folderName,
                    academicYear = material.academicYear,
                    materialType = material.materialType,
                    originalFilePath = material.originalFilePath,
                    thumbnailPath = material.thumbnailPath,
                    title = material.title,
                    topic = material.topic.ifBlank { analysis.suggestedTopic },
                    extractedText = analysis.extractedText.ifBlank { material.extractedText },
                    aiSummary = analysis.summary,
                    keywords = analysis.keywords,
                    ocrStatus = LearningOcrStatus.DONE
                )
                val matchSubj = learning.subjects.firstOrNull {
                    it.name.equals(analysis.suggestedSubject, ignoreCase = true) ||
                        analysis.suggestedSubject.lowercase() in it.name.lowercase()
                }
                _learningTransientState.update {
                    it.copy(
                        isOcrProcessing = false,
                        pendingArchiveSuggestion = PendingArchiveSuggestion(
                            materialId = material.id,
                            title = material.title,
                            suggestedSubjectName = analysis.suggestedSubject.ifBlank { "Umum" },
                            suggestedSubjectId = matchSubj?.id,
                            suggestedFolder = analysis.suggestedFolder.ifBlank { material.folderName },
                            suggestedTopic = analysis.suggestedTopic
                        )
                    )
                }
                emitFeedback(UiFeedback.Success("Ekstraksi OCR & ringkasan AI selesai."))
            }.onFailure { err ->
                _learningTransientState.update { it.copy(isOcrProcessing = false) }
                emitFeedback(UiFeedback.Error("OCR / analisis AI gagal: ${err.localizedMessage}"))
            }
        }
    }

    fun confirmArchiveSuggestion(suggestion: PendingArchiveSuggestion) {
        val learning = learningUiState.value
        val ownerId = learning.activeAccount.accountId
        val material = learning.materials.firstOrNull { it.id == suggestion.materialId }
        _learningTransientState.update { it.copy(pendingArchiveSuggestion = null) }
        if (material == null) return
        viewModelScope.launch {
            var resolvedSubjectId = suggestion.suggestedSubjectId
            if (resolvedSubjectId == null && suggestion.suggestedSubjectName.isNotBlank() &&
                !suggestion.suggestedSubjectName.equals("Umum", ignoreCase = true)
            ) {
                resolvedSubjectId = learningRepository.saveSubject(
                    ownerId = ownerId,
                    name = suggestion.suggestedSubjectName,
                    code = "",
                    teacherName = "",
                    defaultRoom = "",
                    colorHex = "#5B8FA8",
                    academicYear = learning.activeAccount.academicYear
                )
            }
            learningRepository.saveMaterial(
                ownerId = ownerId,
                id = material.id,
                subjectId = resolvedSubjectId,
                folderName = suggestion.suggestedFolder,
                academicYear = material.academicYear,
                materialType = material.materialType,
                originalFilePath = material.originalFilePath,
                thumbnailPath = material.thumbnailPath,
                title = material.title,
                topic = suggestion.suggestedTopic.ifBlank { material.topic },
                extractedText = material.extractedText,
                aiSummary = material.aiSummary,
                keywords = LearningRepository.parseJsonStringList(material.keywordsJson),
                ocrStatus = material.ocrStatus
            )
            emitFeedback(UiFeedback.Success("Materi dikelompokkan ke folder ${suggestion.suggestedFolder}."))
        }
    }

    fun dismissArchiveSuggestion() {
        _learningTransientState.update { it.copy(pendingArchiveSuggestion = null) }
    }

    fun deleteLearningMaterial(material: LearningMaterialEntity) {
        val ownerId = _activeLearningAccountId.value
        viewModelScope.launch {
            learningRepository.deleteMaterial(ownerId, material)
            emitFeedback(UiFeedback.Success("Materi & berkas arsip dihapus."))
        }
    }

    fun convertMaterialToCornell(material: LearningMaterialEntity, onCreated: (Long, Long) -> Unit) {
        val learning = learningUiState.value
        val ownerId = learning.activeAccount.accountId
        viewModelScope.launch {
            val attachments = if (material.materialType != LearningMaterialTypes.PDF &&
                material.originalFilePath.isNotBlank()
            ) listOf(material.originalFilePath) else emptyList()
            val noteId = learningRepository.saveCornellNote(
                ownerId = ownerId,
                id = 0L,
                subjectId = material.subjectId,
                academicYear = material.academicYear.ifBlank { learning.activeAccount.academicYear },
                title = material.title,
                topic = material.topic,
                cueText = LearningRepository.parseJsonStringList(material.keywordsJson).joinToString("\n• ", prefix = "• ").takeIf { it != "• " }.orEmpty(),
                notesText = material.extractedText,
                manualSummary = "",
                aiSummary = material.aiSummary,
                attachmentPaths = attachments,
                isFavorite = false
            )
            emitFeedback(UiFeedback.Success("Disalin ke Catatan Cornell."))
            onCreated(noteId, material.subjectId ?: 0L)
        }
    }

    fun generateLearningAssessment(
        subjectId: Long?,
        cognitiveLevel: String,
        topicPrompt: String
    ) {
        val learning = learningUiState.value
        val ownerId = learning.activeAccount.accountId
        val subjectName = subjectId?.let { id -> learning.subjects.firstOrNull { it.id == id }?.name }
            ?: topicPrompt.ifBlank { "Pengetahuan Umum" }
        viewModelScope.launch {
            _learningTransientState.update { it.copy(isGeneratingQuiz = true) }
            val queryText = "$subjectName $topicPrompt".trim()
            val ragHits = learningRepository.searchPersonalRag(
                ownerId = ownerId,
                query = queryText,
                subjectIdFilter = subjectId,
                limit = 4
            )
            val contextStr = ragHits.joinToString("\n\n") { "${it.title}: ${it.excerpt}" }
            learningAiService.generateAssessmentQuestions(
                subjectName = subjectName,
                cognitiveLevel = cognitiveLevel,
                sourceContext = if (topicPrompt.isNotBlank()) "$topicPrompt\n$contextStr" else contextStr,
                questionCount = 5
            ).onSuccess { questions ->
                val title = if (topicPrompt.isNotBlank()) {
                    "$subjectName: ${topicPrompt.take(40)}"
                } else {
                    "Latihan $subjectName ($cognitiveLevel)"
                }
                learningRepository.saveAssessment(
                    LearningAssessmentEntity(
                        ownerId = ownerId,
                        subjectId = subjectId,
                        title = title,
                        cognitiveLevel = cognitiveLevel,
                        questionsJson = LearningAiService.serializeQuizQuestions(questions),
                        totalQuestions = questions.size,
                        lastScore = -1
                    )
                )
                _learningTransientState.update { it.copy(isGeneratingQuiz = false) }
                emitFeedback(UiFeedback.Success("Latihan ${questions.size} soal siap dikerjakan."))
            }.onFailure { err ->
                _learningTransientState.update { it.copy(isGeneratingQuiz = false) }
                emitFeedback(UiFeedback.Error("Gagal membuat latihan soal: ${err.localizedMessage}"))
            }
        }
    }

    fun updateAssessmentScore(assessment: LearningAssessmentEntity, score: Int) {
        viewModelScope.launch {
            learningRepository.saveAssessment(assessment.copy(lastScore = score))
            emitFeedback(UiFeedback.Success("Skor asesmen tersimpan: $score/${assessment.totalQuestions}."))
        }
    }

    fun deleteLearningAssessment(id: Long) {
        val ownerId = _activeLearningAccountId.value
        viewModelScope.launch {
            learningRepository.deleteAssessment(ownerId, id)
            emitFeedback(UiFeedback.Success("Asesmen dihapus."))
        }
    }

    fun askAcademicTutor(question: String) {
        val clean = question.trim()
        if (clean.isBlank()) {
            emitFeedback(UiFeedback.Error("Tulis pertanyaan belajarmu terlebih dahulu."))
            return
        }
        val learning = learningUiState.value
        val ownerId = learning.activeAccount.accountId
        val preferId = _aiUiState.value.language == AiSpeechLanguage.INDONESIAN
        viewModelScope.launch {
            _learningTransientState.update { it.copy(isTutorSearching = true) }
            val personalHits = learningRepository.searchPersonalRag(ownerId, clean, limit = 5)
            val webOutcome = educationalSearchService.search(clean, preferIndonesian = preferId)

            val personalBlock = personalHits.joinToString("\n") {
                "- [${it.sourceType}] ${it.title} (${it.subjectName}): ${it.excerpt.take(360)}"
            }
            val webBlock = webOutcome.results.joinToString("\n") {
                "- ${it.title} [${it.sourceLabel}] (${it.url}): ${it.snippet}"
            }

            val aiRes = learningAiService.synthesizeAcademicAnswer(
                question = clean,
                personalContextBlock = personalBlock,
                webContextBlock = webBlock
            )
            val finalAnswer = aiRes.getOrElse {
                buildString {
                    appendLine("[Arsip Pribadi]")
                    if (personalHits.isEmpty()) {
                        appendLine("Belum ada catatan pribadi yang cocok dengan pertanyaanmu.")
                    } else {
                        personalHits.forEach { appendLine("• ${it.title}: ${it.excerpt.take(220)}") }
                    }
                    appendLine()
                    appendLine("[Referensi Internet]")
                    if (webOutcome.results.isEmpty()) {
                        appendLine(webOutcome.errorMessage ?: "Tidak ada hasil referensi internet.")
                    } else {
                        webOutcome.results.forEach { appendLine("• ${it.title} (${it.sourceLabel}): ${it.snippet}") }
                    }
                }
            }
            _learningTransientState.update {
                it.copy(
                    isTutorSearching = false,
                    activeTutorResult = LearningTutorResult(
                        query = clean,
                        answerText = finalAnswer,
                        personalHits = personalHits,
                        webResults = webOutcome.results,
                        webError = webOutcome.errorMessage
                    )
                )
            }
        }
    }

    private fun syncLearningRemindersAsync() {
        val ownerId = _activeLearningAccountId.value
        viewModelScope.launch {
            syncLearningRemindersForOwner(ownerId)
        }
    }

    private suspend fun syncLearningRemindersForOwner(ownerId: String) {
        val subjects = learningRepository.getSubjectsOnce(ownerId)
        val slots = learningRepository.getTimetableOnce(ownerId)
        val events = learningRepository.getAcademicEventsOnce(ownerId)
        AcademicReminderScheduler.syncReminders(getApplication(), subjects, slots, events)
    }

    private fun isoDayLabel(dayOfWeek: Int): String = when (dayOfWeek) {
        1 -> "Senin"
        2 -> "Selasa"
        3 -> "Rabu"
        4 -> "Kamis"
        5 -> "Jumat"
        6 -> "Sabtu"
        else -> "Minggu"
    }

    // Personal Collection Engine: Manual Movies & Movie Diary
    fun saveManualMovie(
        id: Long = 0L,
        title: String,
        originalTitle: String,
        originalLanguage: String,
        year: Int,
        runtimeMinutes: Int,
        genresCsv: String,
        overview: String,
        director: String,
        posterUri: Uri?,
        removeExistingPoster: Boolean = false,
        isWatched: Boolean,
        isWatchlist: Boolean,
        isFavorite: Boolean,
        rating: Float,
        review: String,
        shortQuote: String,
        watchedDateMillis: Long = 0L,
        onDone: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            collectionEngineRepository.saveManualMovie(
                id = id,
                title = title,
                originalTitle = originalTitle,
                originalLanguage = originalLanguage,
                releaseYear = year,
                runtimeMinutes = runtimeMinutes,
                genresCsv = genresCsv,
                overview = overview,
                directorOrCreator = director,
                localPosterUri = posterUri,
                removeExistingPoster = removeExistingPoster,
                isWatched = isWatched,
                isWatchlist = isWatchlist,
                isFavorite = isFavorite,
                personalRating = rating,
                personalReview = review,
                shortQuote = shortQuote,
                watchedDateMillis = watchedDateMillis
            ).onSuccess { saved ->
                emitFeedback(
                    UiFeedback.Success(
                        if (id == 0L) "“${saved.title}” tersimpan ke katalog film."
                        else "Perubahan pada “${saved.title}” disimpan."
                    )
                )
                onDone(saved.id)
            }.onFailure { err ->
                emitFeedback(UiFeedback.Error("Gagal menyimpan film: ${err.localizedMessage}"))
            }
        }
    }

    fun updatePersonalMovie(movie: PersonalMovieEntity) {
        viewModelScope.launch {
            collectionEngineRepository.updateMovie(movie)
                .onFailure { err -> emitFeedback(UiFeedback.Error("Gagal memperbarui film: ${err.localizedMessage}")) }
        }
    }

    fun deletePersonalMovie(movie: PersonalMovieEntity, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            collectionEngineRepository.deleteMovie(movie)
                .onSuccess {
                    emitFeedback(UiFeedback.Success("“${movie.title}” dihapus dari katalog film."))
                    onDeleted()
                }
                .onFailure { err -> emitFeedback(UiFeedback.Error("Gagal menghapus film: ${err.localizedMessage}")) }
        }
    }

    fun logMovieDiaryEntry(
        movieId: Long,
        watchedDateMillis: Long,
        rating: Float,
        note: String,
        isRewatch: Boolean
    ) {
        viewModelScope.launch {
            collectionEngineRepository.logMovieDiary(
                movieId = movieId,
                watchedDateMillis = watchedDateMillis,
                rating = rating,
                note = note,
                isRewatch = isRewatch
            ).onSuccess {
                emitFeedback(UiFeedback.Success("Tercatat di Movie Diary."))
            }.onFailure { err ->
                emitFeedback(UiFeedback.Error("Gagal mencatat diary: ${err.localizedMessage}"))
            }
        }
    }

    fun deleteMovieDiaryEntry(entryId: Long) {
        viewModelScope.launch {
            collectionEngineRepository.deleteDiaryEntry(entryId)
                .onSuccess { emitFeedback(UiFeedback.Success("Entri diary dihapus.")) }
        }
    }

    fun addMovieToCustomCollection(collectionId: Long, movie: PersonalMovieEntity) {
        viewModelScope.launch {
            collectionEngineRepository.addMovieToCustomCollection(collectionId, movie)
                .onSuccess { added ->
                    emitFeedback(
                        UiFeedback.Success(
                            if (added) "Film ditambahkan ke koleksi." else "Film sudah ada di koleksi tersebut."
                        )
                    )
                }
        }
    }

    fun removeCollectionEngineItem(itemId: Long) {
        viewModelScope.launch {
            collectionEngineRepository.removeEngineItem(itemId)
                .onSuccess { emitFeedback(UiFeedback.Success("Item dikeluarkan dari koleksi.")) }
        }
    }

    fun createCategorizedCollection(
        title: String,
        description: String,
        category: CollectionCategory,
        coverUri: Uri?
    ) {
        saveCollection(
            id = 0L,
            title = title,
            description = description,
            coverUri = coverUri,
            isFavorite = false
        ) { newId ->
            viewModelScope.launch {
                collectionEngineRepository.setCollectionCategory(newId, category)
            }
        }
    }

}

private data class NotesArchiveBundle(
    val folders: List<NoteFolderEntity>,
    val archived: List<WritingEntryEntity>,
    val trashed: List<WritingEntryEntity>,
    val dreamWallItems: List<DreamWallEntity>
)

private data class CollectionEngineBundle(
    val movies: List<PersonalMovieEntity>,
    val diaryEntries: List<MovieDiaryEntryEntity>,
    val metas: List<CollectionMetaEntity>,
    val items: List<CollectionEngineItemEntity>
)

private data class LearningTransientFlags(
    val pendingArchiveSuggestion: PendingArchiveSuggestion? = null,
    val isOcrProcessing: Boolean = false,
    val isGeneratingQuiz: Boolean = false,
    val isGeneratingCornellAssist: Boolean = false,
    val isTutorSearching: Boolean = false,
    val activeTutorResult: LearningTutorResult? = null
)

private data class OwnerLearningBundle(
    val ownerId: String,
    val subjects: List<SubjectEntity>,
    val slots: List<TimetableSlotEntity>,
    val events: List<AcademicEventEntity>,
    val cornellNotes: List<CornellNoteEntity>,
    val materials: List<LearningMaterialEntity>,
    val assessments: List<LearningAssessmentEntity>
)

internal fun describePersuariScreenForLunari(route: String?): String? {
    val clean = route?.substringBefore('?')?.substringBefore('/')?.trim().orEmpty()
    if (clean.isEmpty()) return null
    return when (clean) {
        Routes.HOME -> "Beranda Persuari"
        Routes.LIBRARY -> "Pustaka & Arsip"
        Routes.LIBRARY_SECTION.substringBefore('/') -> "Sub-bagian Pustaka & Arsip"
        Routes.CREATE -> "Menu Buat Konten"
        Routes.EXPLORE -> "Explore • Ruang Iman"
        Routes.EXPLORE_DETAIL.substringBefore('/') -> "Ruang Iman • Bacaan & Galeri Islam 3D"
        Routes.PROFILE -> "Profil Pengguna"
        Routes.PROFILE_EDIT -> "Edit Profil"
        Routes.PERSONALIZATION_SETTINGS -> "Pengaturan Personalisasi"
        Routes.THEME_STUDIO -> "Studio Tema"
        Routes.BACKUP_RESTORE -> "Cadangan & Pemulihan"
        Routes.JOURNAL_EDITOR.substringBefore('/') -> "Editor Jurnal & Refleksi"
        Routes.JOURNAL_DETAIL.substringBefore('/') -> "Detail Jurnal"
        Routes.WRITING_EDITOR.substringBefore('/') -> "Editor Catatan & Tulisan"
        Routes.ARTICLE_READER.substringBefore('/') -> "Pembaca Artikel"
        Routes.NOTES_DASHBOARD -> "Dashboard Catatan"
        Routes.SPATIAL_GALLERY.substringBefore('?') -> "Galeri Spasial 3D"
        Routes.PRODUCTIVITY -> "Kalender & Tugas"
        Routes.DREAM_WALL -> "Dream Wall & Wishlist"
        Routes.BOOK_DETAIL.substringBefore('/'),
        Routes.BOOK_READER.substringBefore('/'),
        Routes.PDF_READER.substringBefore('/') -> "Buku & Pembaca PDF"
        Routes.MOVIES_CATALOG,
        Routes.MOVIE_DETAIL.substringBefore('/'),
        Routes.MOVIE_EDITOR.substringBefore('/'),
        Routes.MOVIE_DIARY -> "Arsip Film & Diari Tontonan"
        Routes.COLLECTIONS_HUB,
        Routes.COLLECTION_EDITOR.substringBefore('/'),
        Routes.COLLECTION_DETAIL.substringBefore('/') -> "Koleksi Pribadi"
        Routes.WEB_CLIP_ARCHIVE,
        Routes.WEB_CLIP_DETAIL.substringBefore('/') -> "Arsip Klip Web"
        Routes.SCHOOL_HUB -> "Ruang Sekolah"
        Routes.SCHOOL_PLANNER -> "Jadwal & Planner Sekolah"
        Routes.CORNELL_LIST.substringBefore('?'),
        Routes.CORNELL_EDITOR.substringBefore('/') -> "Catatan Cornell"
        Routes.LEARNING_ARCHIVE.substringBefore('?') -> "Arsip Belajar Pribadi"
        Routes.BROWSER.substringBefore('?') -> "Browser Internal Persuari"
        Routes.LUNARI_STUDIO -> "Studio Lunari"
        Routes.LUNARI_CHESS -> "Arena Catur Lunari"
        Routes.WIDGETS_SETTINGS -> "Pengaturan Widget"
        else -> null
    }
}
