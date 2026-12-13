package com.example.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.data.AiChatRepository
import com.example.ai.model.AiAssistantProvider
import com.example.ai.model.AiChatMessageUi
import com.example.ai.model.AiChatSessionEntity
import com.example.ai.model.AiCompletionRequest
import com.example.ai.model.AiResponseState
import com.example.ai.model.AiStreamChunk
import com.example.ai.model.AssistantLanguage
import com.example.ai.model.AuthorizedStudentSummary
import com.example.ai.model.ConversationContextSnapshot
import com.example.ai.model.ToolExecutionRecord
import com.example.ai.security.AuthorizationException
import com.example.ai.security.StudentAuthorizationGuard
import com.example.ai.security.StudentSessionToken
import com.example.ai.security.ToolValidationException
import com.example.ai.tools.AuthorizedStudyDataGateway
import com.example.ai.tools.StudyToolRegistry
import com.example.data.content.ContentRepository
import com.example.data.local.ProfileLoadState
import com.example.data.local.StudyDatabase
import com.example.data.local.StudyRepository
import com.example.data.model.StudentSubject
import com.example.data.model.UserProfile
import com.example.domain.StudyDate
import com.example.domain.StudyLogic
import com.example.notifications.ReminderScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AiAssistantHeaderState(
    val classLevel: Int = 9,
    val subjects: List<StudentSubject> = emptyList(),
    val isAuthorized: Boolean = true,
    val isLocked: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class AiAssistantViewModel(
    private val studyRepository: StudyRepository,
    private val contentRepository: ContentRepository,
    private val chatRepository: AiChatRepository,
    private val provider: AiAssistantProvider,
    private val guard: StudentAuthorizationGuard,
    private val toolRegistry: StudyToolRegistry
) : ViewModel() {

    val isLiveCloudBackend: Boolean get() = provider.isLiveCloudBackend
    val providerBannerTitle: String get() = provider.providerName

    private val _isSessionLocked = MutableStateFlow(false)
    val isSessionLocked: StateFlow<Boolean> = _isSessionLocked.asStateFlow()

    private val _activeSessionId = MutableStateFlow<String?>(null)
    private val _optimisticSession = MutableStateFlow<AiChatSessionEntity?>(null)
    private val _preferredLanguage = MutableStateFlow(AssistantLanguage.AUTO)
    val preferredLanguage: StateFlow<AssistantLanguage> = _preferredLanguage.asStateFlow()

    private val _responseState = MutableStateFlow<AiResponseState>(AiResponseState.Idle)
    val responseState: StateFlow<AiResponseState> = _responseState.asStateFlow()

    private var activeStreamJob: Job? = null

    private data class SessionAuthContext(
        val profile: UserProfile?,
        val subjects: List<StudentSubject>,
        val token: StudentSessionToken?
    )

    private val authContextFlow = combine(
        studyRepository.observeProfile(),
        studyRepository.observeSubjects(),
        _isSessionLocked
    ) { profileState, subjects, locked ->
        val profile = (profileState as? ProfileLoadState.Present)?.profile
        val token = guard.issueAuthorizedSession(
            profile = profile,
            activeSubjectIds = subjects.map { it.subjectId }.toSet(),
            isLockedOut = locked
        )
        SessionAuthContext(profile, subjects, token)
    }

    val headerState: StateFlow<AiAssistantHeaderState> = authContextFlow
        .combine(_isSessionLocked) { ctx, locked ->
            AiAssistantHeaderState(
                classLevel = ctx.profile?.classLevel?.toInt() ?: 9,
                subjects = ctx.subjects,
                isAuthorized = ctx.token != null,
                isLocked = locked
            )
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AiAssistantHeaderState())

    val sessions: StateFlow<List<AiChatSessionEntity>> = authContextFlow
        .flatMapLatest { ctx ->
            val token = ctx.token
            if (token == null) flowOf(emptyList())
            else chatRepository.observeSessions(token, token.studentId)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeSession: StateFlow<AiChatSessionEntity?> = combine(
        sessions,
        _activeSessionId,
        _optimisticSession
    ) { list, id, optimistic ->
        val fromDb = if (id != null) list.firstOrNull { it.id == id } ?: list.firstOrNull()
        else list.firstOrNull()
        when {
            fromDb == null -> optimistic
            optimistic != null && optimistic.id == fromDb.id && optimistic.updatedAtMillis >= fromDb.updatedAtMillis -> optimistic
            else -> fromDb
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val messages: StateFlow<List<AiChatMessageUi>> = combine(
        authContextFlow,
        activeSession
    ) { ctx, sessionEntity ->
        ctx.token to sessionEntity
    }.flatMapLatest { (token, sessionEntity) ->
        if (token == null || sessionEntity == null) flowOf(emptyList())
        else chatRepository.observeMessages(token, token.studentId, sessionEntity.id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun ensureSessionInitialized(initialSubjectId: String? = null) {
        viewModelScope.launch {
            val ctx = authContextFlow.first()
            val token = ctx.token ?: return@launch
            val subjectName = initialSubjectId?.let { id ->
                ctx.subjects.firstOrNull { it.subjectId == id }?.displayName
            }
            val sessionEntity = chatRepository.getOrCreateLatestSession(
                session = token,
                studentId = token.studentId,
                classLevel = token.classLevel,
                initialSubjectId = initialSubjectId,
                initialSubjectName = subjectName
            )
            _optimisticSession.value = sessionEntity
            _activeSessionId.value = sessionEntity.id
            _preferredLanguage.value = AssistantLanguage.fromCode(sessionEntity.preferredLanguageCode)
        }
    }

    fun startNewChat(subjectId: String? = null) {
        stopStreaming()
        viewModelScope.launch {
            val ctx = authContextFlow.first()
            val token = ctx.token ?: run {
                _responseState.value = AiResponseState.Error("Unlock your student session to start a new chat.")
                return@launch
            }
            val subjectName = subjectId?.let { id ->
                ctx.subjects.firstOrNull { it.subjectId == id }?.displayName
            }
            val created = chatRepository.createSession(
                session = token,
                studentId = token.studentId,
                classLevel = token.classLevel,
                initialSubjectId = subjectId,
                initialSubjectName = subjectName,
                preferredLanguage = _preferredLanguage.value
            )
            _optimisticSession.value = created
            _activeSessionId.value = created.id
            _responseState.value = AiResponseState.Idle
        }
    }

    fun selectSession(sessionId: String) {
        stopStreaming()
        _activeSessionId.value = sessionId
        _responseState.value = AiResponseState.Idle
        viewModelScope.launch {
            val ctx = authContextFlow.first()
            val token = ctx.token ?: return@launch
            chatRepository.getSession(token, token.studentId, sessionId)?.let {
                _preferredLanguage.value = AssistantLanguage.fromCode(it.preferredLanguageCode)
            }
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            val ctx = authContextFlow.first()
            val token = ctx.token ?: return@launch
            chatRepository.deleteSession(token, token.studentId, sessionId)
            if (_activeSessionId.value == sessionId) {
                _activeSessionId.value = null
                ensureSessionInitialized()
            }
        }
    }

    fun setPreferredLanguage(language: AssistantLanguage) {
        _preferredLanguage.value = language
        viewModelScope.launch {
            val ctx = authContextFlow.first()
            val token = ctx.token ?: return@launch
            val current = activeSession.value ?: return@launch
            chatRepository.updateSession(token, current.copy(preferredLanguageCode = language.code))
        }
    }

    fun setActiveSubject(subjectId: String?) {
        viewModelScope.launch {
            val ctx = authContextFlow.first()
            val token = ctx.token ?: return@launch
            val current = activeSession.value ?: chatRepository.getOrCreateLatestSession(
                session = token,
                studentId = token.studentId,
                classLevel = token.classLevel
            )
            val subName = subjectId?.let { id ->
                ctx.subjects.firstOrNull { it.subjectId == id }?.displayName
            }
            val updated = current.copy(
                activeSubjectId = subjectId,
                activeSubjectName = subName,
                activeChapterId = null,
                activeChapterTitle = null,
                updatedAtMillis = System.currentTimeMillis()
            )
            chatRepository.updateSession(token, updated)
            _optimisticSession.value = updated
            _activeSessionId.value = current.id
        }
    }

    fun toggleSessionLock() {
        val next = !_isSessionLocked.value
        if (next) stopStreaming()
        _isSessionLocked.value = next
        _responseState.value = AiResponseState.Idle
    }

    fun dismissError() {
        if (_responseState.value is AiResponseState.Error) {
            _responseState.value = AiResponseState.Idle
        }
    }

    fun stopStreaming() {
        activeStreamJob?.cancel()
        activeStreamJob = null
        if (_responseState.value is AiResponseState.Streaming) {
            _responseState.value = AiResponseState.Idle
        }
    }

    fun sendMessage(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return
        if (_responseState.value is AiResponseState.Streaming) return

        activeStreamJob?.cancel()
        activeStreamJob = viewModelScope.launch {
            try {
                val ctx = authContextFlow.first()
                val token = ctx.token
                    ?: throw AuthorizationException("Your AI Tutor session is locked. Tap Unlock above to access your study shelf.")

                val sanitizedInput = guard.sanitizeTextInput(trimmed, maxLength = 2000, fieldName = "message")
                val sessionEntity = activeSession.value ?: chatRepository.getOrCreateLatestSession(
                    session = token,
                    studentId = token.studentId,
                    classLevel = token.classLevel
                )
                _activeSessionId.value = sessionEntity.id

                val selectedLang = _preferredLanguage.value
                chatRepository.saveUserMessage(
                    session = token,
                    studentId = token.studentId,
                    chatSessionId = sessionEntity.id,
                    content = sanitizedInput,
                    language = selectedLang
                )

                val history = chatRepository.getConversationWindow(
                    session = token,
                    studentId = token.studentId,
                    chatSessionId = sessionEntity.id,
                    maxTurns = 14
                ).dropLast(1)

                val studentSummary = buildAuthorizedStudentSummary(token, ctx.subjects)
                val contextSnapshot: ConversationContextSnapshot = sessionEntity.toContextSnapshot()
                    .copy(preferredLanguage = selectedLang)

                _responseState.value = AiResponseState.Streaming(
                    partialText = "",
                    statusLabel = "Thinking…",
                    activeTools = emptyList()
                )

                val textBuffer = StringBuilder()
                val toolRecords = mutableListOf<ToolExecutionRecord>()
                var completedChunk: AiStreamChunk.Completed? = null

                val completionRequest = AiCompletionRequest(
                    studentSummary = studentSummary,
                    sessionContext = contextSnapshot,
                    history = history,
                    userMessage = sanitizedInput,
                    preferredLanguage = selectedLang,
                    availableTools = toolRegistry.descriptors(),
                    toolInvoker = { req ->
                        toolRegistry.invokeValidated(
                            session = token,
                            targetStudentId = token.studentId,
                            toolName = req.toolName,
                            arguments = req.arguments
                        )
                    }
                )

                provider.streamReply(completionRequest).collect { chunk ->
                    when (chunk) {
                        is AiStreamChunk.Thinking -> {
                            _responseState.value = AiResponseState.Streaming(
                                partialText = textBuffer.toString(),
                                statusLabel = chunk.statusLabel,
                                activeTools = toolRecords.toList()
                            )
                        }
                        is AiStreamChunk.ToolRunning -> {
                            _responseState.value = AiResponseState.Streaming(
                                partialText = textBuffer.toString(),
                                statusLabel = chunk.label,
                                activeTools = toolRecords.toList()
                            )
                        }
                        is AiStreamChunk.ToolFinished -> {
                            toolRecords.add(chunk.record)
                            _responseState.value = AiResponseState.Streaming(
                                partialText = textBuffer.toString(),
                                statusLabel = "Preparing response…",
                                activeTools = toolRecords.toList()
                            )
                        }
                        is AiStreamChunk.TextDelta -> {
                            textBuffer.append(chunk.textChunk)
                            _responseState.value = AiResponseState.Streaming(
                                partialText = textBuffer.toString(),
                                statusLabel = "Writing…",
                                activeTools = toolRecords.toList()
                            )
                        }
                        is AiStreamChunk.Completed -> {
                            completedChunk = chunk
                        }
                    }
                }

                val finalChunk = completedChunk
                if (finalChunk != null) {
                    chatRepository.saveAssistantMessage(
                        session = token,
                        studentId = token.studentId,
                        chatSessionId = sessionEntity.id,
                        content = finalChunk.finalText,
                        language = finalChunk.language,
                        detectedIntent = finalChunk.detectedIntent,
                        verificationStatus = finalChunk.verificationStatus,
                        toolRecords = finalChunk.toolRecords.ifEmpty { toolRecords },
                        clarificationOptions = finalChunk.clarificationOptions,
                        isSamplePlaceholder = finalChunk.isSamplePlaceholder
                    )

                    val updatedSession = sessionEntity.copy(
                        classLevel = token.classLevel,
                        activeSubjectId = finalChunk.updatedSubjectId ?: sessionEntity.activeSubjectId,
                        activeSubjectName = finalChunk.updatedSubjectName ?: sessionEntity.activeSubjectName,
                        activeChapterId = finalChunk.updatedChapterId ?: sessionEntity.activeChapterId,
                        activeChapterTitle = finalChunk.updatedChapterTitle ?: sessionEntity.activeChapterTitle,
                        lastTopicSummary = finalChunk.updatedTopicSummary ?: sessionEntity.lastTopicSummary,
                        lastIntentKey = finalChunk.detectedIntent.key,
                        pendingClarificationTopic = finalChunk.pendingClarificationTopic,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                    _optimisticSession.value = updatedSession
                    chatRepository.updateSession(token, updatedSession)
                }

                _responseState.value = AiResponseState.Idle
            } catch (ce: CancellationException) {
                _responseState.value = AiResponseState.Idle
                throw ce
            } catch (authErr: AuthorizationException) {
                _responseState.value = AiResponseState.Error(
                    userMessage = authErr.message ?: "Unauthorized session.",
                    retryableMessage = null
                )
            } catch (valErr: ToolValidationException) {
                _responseState.value = AiResponseState.Error(
                    userMessage = valErr.message ?: "Please enter a valid study question.",
                    retryableMessage = null
                )
            } catch (t: Throwable) {
                _responseState.value = AiResponseState.Error(
                    userMessage = t.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Could not complete your request. Please try again.",
                    retryableMessage = trimmed
                )
            }
        }
    }

    private suspend fun buildAuthorizedStudentSummary(
        token: StudentSessionToken,
        subjects: List<StudentSubject>
    ): AuthorizedStudentSummary {
        val homework = studyRepository.observeHomework().first()
        val sessions = studyRepository.observePracticeSessions().first()
        val exams = studyRepository.observeExams().first()
        val today = StudyDate.today()
        val groups = StudyLogic.groupHomework(homework, today)
        val streak = StudyLogic.calculateStreak(sessions, today)
        val upcomingExams = exams.count {
            StudyDate.parse(it.examDate)?.let { d -> d >= today } == true
        }
        return AuthorizedStudentSummary(
            studentId = token.studentId,
            classLevel = token.classLevel,
            subjectNamesById = subjects.associate { it.subjectId to it.displayName },
            pendingHomeworkCount = groups.overdue.size + groups.dueToday.size + groups.upcoming.size,
            overdueHomeworkCount = groups.overdue.size,
            currentStreakDays = streak.currentStreak,
            upcomingExamCount = upcomingExams
        )
    }

    override fun onCleared() {
        super.onCleared()
        activeStreamJob?.cancel()
    }

    companion object {
        fun create(
            db: StudyDatabase,
            studyRepository: StudyRepository,
            contentRepository: ContentRepository,
            reminderScheduler: ReminderScheduler,
            provider: AiAssistantProvider
        ): AiAssistantViewModel {
            val guard = StudentAuthorizationGuard()
            val gateway = AuthorizedStudyDataGateway(
                repository = studyRepository,
                contentRepository = contentRepository,
                guard = guard,
                reminderScheduler = reminderScheduler
            )
            val toolRegistry = StudyToolRegistry(gateway = gateway, guard = guard)
            val chatRepository = AiChatRepository(db = db, guard = guard)
            return AiAssistantViewModel(
                studyRepository = studyRepository,
                contentRepository = contentRepository,
                chatRepository = chatRepository,
                provider = provider,
                guard = guard,
                toolRegistry = toolRegistry
            )
        }
    }
}
