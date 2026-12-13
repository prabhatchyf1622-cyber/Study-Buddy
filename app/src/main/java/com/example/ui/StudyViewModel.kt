package com.example.ui

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.content.ContentRepository
import com.example.data.local.ProfileLoadState
import com.example.data.local.StudyRepository
import com.example.data.model.BundledChapter
import com.example.data.model.BundledQuestion
import com.example.data.model.BundledSubject
import com.example.data.model.ChapterProgressRecord
import com.example.data.model.ChapterStatus
import com.example.data.model.CustomQuestion
import com.example.data.model.EarnedBadge
import com.example.data.model.ExamEntry
import com.example.data.model.HomeworkItem
import com.example.data.model.MockAttempt
import com.example.data.model.PracticeSession
import com.example.data.model.StudentSubject
import com.example.data.model.StudyNote
import com.example.data.model.ThemePreference
import com.example.data.model.TimetableEntry
import com.example.domain.StreakSummary
import com.example.domain.StudyDate
import com.example.domain.StudyLogic
import com.example.files.LocalAttachmentStore
import com.example.notifications.ReminderScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class StudyDashboardData(
    val profileState: ProfileLoadState = ProfileLoadState.Loading,
    val subjects: List<StudentSubject> = emptyList(),
    val homework: List<HomeworkItem> = emptyList(),
    val timetable: List<TimetableEntry> = emptyList(),
    val customQuestions: List<CustomQuestion> = emptyList(),
    val practiceSessions: List<PracticeSession> = emptyList(),
    val exams: List<ExamEntry> = emptyList(),
    val mockAttempts: List<MockAttempt> = emptyList(),
    val notes: List<StudyNote> = emptyList(),
    val chapterProgress: List<ChapterProgressRecord> = emptyList(),
    val badges: List<EarnedBadge> = emptyList(),
    val streak: StreakSummary = StreakSummary(0, 0, 0, false)
)

data class FocusTimerUiState(
    val subjectId: String? = null,
    val subjectName: String = "",
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val isCompleted: Boolean = false,
    val startElapsedMs: Long = 0L,
    val accumulatedPausedMs: Long = 0L
)

class StudyViewModel(
    private val repository: StudyRepository,
    val contentRepository: ContentRepository,
    val attachmentStore: LocalAttachmentStore,
    private val reminderScheduler: ReminderScheduler
) : ViewModel() {

    private val syllabusCatalog = contentRepository.loadSyllabus()
    val contentVersion: Int get() = syllabusCatalog.contentVersion
    val questionBankVersion: Int get() = contentRepository.loadApprovedQuestionBank().contentVersion

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _focusTimer = MutableStateFlow(FocusTimerUiState())
    val focusTimer: StateFlow<FocusTimerUiState> = _focusTimer.asStateFlow()

    private var timerTickerJob: Job? = null

    private fun <T> Flow<T>.safeCatch(fallback: T): Flow<T> = this.catch { error ->
        if (error is CancellationException) throw error
        emit(fallback)
    }

    private fun userErrorMessage(error: Throwable): String =
        error.localizedMessage?.takeIf { it.isNotBlank() } ?: "Something went wrong. Please try again."

    val dashboardState: StateFlow<StudyDashboardData> = combine(
        repository.observeProfile(),
        repository.observeSubjects().safeCatch(emptyList()),
        repository.observeHomework().safeCatch(emptyList()),
        repository.observeTimetable().safeCatch(emptyList()),
        repository.observeCustomQuestions().safeCatch(emptyList()),
        repository.observePracticeSessions().safeCatch(emptyList()),
        repository.observeExams().safeCatch(emptyList()),
        repository.observeMockAttempts().safeCatch(emptyList()),
        repository.observeNotes().safeCatch(emptyList()),
        repository.observeChapterProgress().safeCatch(emptyList()),
        repository.observeBadges().safeCatch(emptyList())
    ) { arr ->
        val profileState = arr[0] as ProfileLoadState
        @Suppress("UNCHECKED_CAST")
        val subjects = arr[1] as List<StudentSubject>
        @Suppress("UNCHECKED_CAST")
        val homework = arr[2] as List<HomeworkItem>
        @Suppress("UNCHECKED_CAST")
        val timetable = arr[3] as List<TimetableEntry>
        @Suppress("UNCHECKED_CAST")
        val customQuestions = arr[4] as List<CustomQuestion>
        @Suppress("UNCHECKED_CAST")
        val sessions = arr[5] as List<PracticeSession>
        @Suppress("UNCHECKED_CAST")
        val exams = arr[6] as List<ExamEntry>
        @Suppress("UNCHECKED_CAST")
        val mockAttempts = arr[7] as List<MockAttempt>
        @Suppress("UNCHECKED_CAST")
        val notes = arr[8] as List<StudyNote>
        @Suppress("UNCHECKED_CAST")
        val chapterProgress = arr[9] as List<ChapterProgressRecord>
        @Suppress("UNCHECKED_CAST")
        val badges = arr[10] as List<EarnedBadge>

        val profile = (profileState as? ProfileLoadState.Present)?.profile
        if (profile != null) {
            val subjectNameMap = subjects.associate { it.subjectId to it.displayName }
            reminderScheduler.syncHomeworkReminders(
                items = homework,
                subjectNames = subjectNameMap,
                eveningHhMm = profile.reminderEveningTime,
                morningHhMm = profile.reminderMorningTime
            )
        }

        val streak = StudyLogic.calculateStreak(sessions)

        StudyDashboardData(
            profileState = profileState,
            subjects = subjects,
            homework = homework,
            timetable = timetable,
            customQuestions = customQuestions,
            practiceSessions = sessions,
            exams = exams,
            mockAttempts = mockAttempts,
            notes = notes,
            chapterProgress = chapterProgress,
            badges = badges,
            streak = streak
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = StudyDashboardData()
    )

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showMessage(msg: String) {
        _feedbackMessage.value = msg
    }

    fun bundledSubjectsForClass(classLevel: Int): List<BundledSubject> =
        contentRepository.getSubjectsForClass(classLevel)

    fun chaptersForSubject(subjectId: String): List<BundledChapter> =
        contentRepository.getChaptersForSubject(subjectId)

    fun completeInitialSetup(
        classLevel: Int,
        selectedBundled: List<BundledSubject>,
        customSubjectNames: List<String>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.completeInitialSetup(
                classLevel = classLevel,
                bundledSubjects = selectedBundled,
                customSubjectNames = customSubjectNames
            )
            _isBusy.value = false
            res.onFailure { _feedbackMessage.value = userErrorMessage(it) }
        }
    }

    fun addCustomSubject(displayName: String, colorKey: String) {
        val data = dashboardState.value
        val profile = (data.profileState as? ProfileLoadState.Present)?.profile ?: return
        val clean = displayName.trim()
        if (clean.isEmpty()) {
            _feedbackMessage.value = "Enter a subject name."
            return
        }
        if (data.subjects.any { it.displayName.equals(clean, ignoreCase = true) }) {
            _feedbackMessage.value = "You already have a subject named \"$clean\"."
            return
        }
        val newId = "custom_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addSubject(
                currentProfile = profile,
                subjectId = newId,
                displayName = clean,
                isCustom = true,
                colorKey = colorKey,
                sortOrder = data.subjects.size
            )
            _isBusy.value = false
            res.onSuccess { _feedbackMessage.value = "Added $clean" }
                .onFailure { _feedbackMessage.value = userErrorMessage(it) }
        }
    }

    fun markTourCompleted() {
        viewModelScope.launch {
            repository.updateProfilePreferences(tourCompleted = true)
        }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch {
            val res = repository.updateProfilePreferences(themeMode = theme.key)
            res.onFailure { _feedbackMessage.value = userErrorMessage(it) }
        }
    }

    fun updateReminderTimes(evening: String, morning: String) {
        viewModelScope.launch {
            val res = repository.updateProfilePreferences(
                reminderEveningTime = evening,
                reminderMorningTime = morning
            )
            res.onSuccess { _feedbackMessage.value = "Reminder times updated" }
                .onFailure { _feedbackMessage.value = userErrorMessage(it) }
        }
    }

    fun switchClassLevel(newClassLevel: Int) {
        val bundled = contentRepository.getSubjectsForClass(newClassLevel)
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.switchClassLevel(
                newClassLevel = newClassLevel,
                newBundledSubjects = bundled
            )
            _isBusy.value = false
            res.onSuccess { _feedbackMessage.value = "Switched to Class $newClassLevel (previous work kept)" }
                .onFailure { _feedbackMessage.value = userErrorMessage(it) }
        }
    }

    fun saveHomework(
        existingItem: HomeworkItem?,
        subjectId: String,
        title: String,
        description: String,
        dueDate: String,
        reminderEnabled: Boolean,
        chapterId: String?,
        localAttachmentIds: List<String>,
        onSaved: () -> Unit
    ) {
        val id = existingItem?.id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val isNew = existingItem == null
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveHomework(
                homeworkId = id,
                isNew = isNew,
                subjectId = subjectId,
                title = title,
                description = description,
                dueDate = dueDate,
                done = existingItem?.done ?: false,
                reminderEnabled = reminderEnabled,
                chapterId = chapterId,
                localAttachmentIds = localAttachmentIds,
                previousRevision = existingItem?.revision ?: 0L
            )
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "Homework saved"
                onSaved()
            }.onFailure {
                _feedbackMessage.value = userErrorMessage(it)
            }
        }
    }

    fun toggleHomeworkDone(item: HomeworkItem) {
        viewModelScope.launch {
            val res = repository.toggleHomeworkDone(item)
            if (res.isSuccess && !item.done) {
                reminderScheduler.cancelForHomework(item.id)
            }
            res.onFailure { _feedbackMessage.value = userErrorMessage(it) }
        }
    }

    fun deleteHomework(item: HomeworkItem) {
        viewModelScope.launch {
            val res = repository.deleteHomework(item.id)
            res.onSuccess {
                reminderScheduler.cancelForHomework(item.id)
                attachmentStore.deleteAttachments(item.localAttachmentIds)
                _feedbackMessage.value = "Homework deleted"
            }.onFailure {
                _feedbackMessage.value = userErrorMessage(it)
            }
        }
    }

    fun saveTimetableEntry(
        existing: TimetableEntry?,
        dayOfWeek: Int,
        periodIndex: Int,
        startTime: String,
        endTime: String,
        subjectId: String,
        roomOrLabel: String?,
        onSaved: () -> Unit
    ) {
        val id = existing?.id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveTimetableEntry(
                entryId = id,
                isNew = existing == null,
                dayOfWeek = dayOfWeek,
                periodIndex = periodIndex,
                startTime = startTime,
                endTime = endTime,
                subjectId = subjectId,
                roomOrLabel = roomOrLabel
            )
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "Timetable updated"
                onSaved()
            }.onFailure {
                _feedbackMessage.value = userErrorMessage(it)
            }
        }
    }

    fun deleteTimetableEntry(entryId: String) {
        viewModelScope.launch {
            repository.deleteTimetableEntry(entryId)
                .onFailure { _feedbackMessage.value = userErrorMessage(it) }
        }
    }

    fun buildDailyPracticeQuestions(subjectId: String): List<BundledQuestion> {
        val data = dashboardState.value
        val classLevel = ((data.profileState as? ProfileLoadState.Present)?.profile?.classLevel ?: 9L).toInt()
        val approved = contentRepository.getApprovedQuestionsForSubject(subjectId)
        val custom = data.customQuestions
            .filter { it.subjectId == subjectId }
            .map { StudyLogic.customToPracticeQuestion(it, classLevel) }
        val recentIds = data.practiceSessions.take(5).flatMap { it.questionIds }.toSet()
        return StudyLogic.selectDailyQuestions(
            approvedQuestions = approved,
            customQuestions = custom,
            recentlyAnsweredIds = recentIds,
            seedDate = StudyDate.today(),
            targetCount = 5
        )
    }

    fun saveCustomQuestion(
        subjectId: String,
        chapterId: String,
        questionType: String,
        prompt: String,
        options: List<Map<String, String>>,
        correctOptionId: String?,
        acceptedAnswers: List<String>,
        modelAnswer: String?,
        onSaved: () -> Unit
    ) {
        val id = UUID.randomUUID().toString()
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveCustomQuestion(
                questionId = id,
                subjectId = subjectId,
                chapterId = chapterId,
                questionType = questionType,
                prompt = prompt,
                options = options,
                correctOptionId = correctOptionId,
                acceptedAnswers = acceptedAnswers,
                modelAnswer = modelAnswer
            )
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "Custom question saved"
                onSaved()
            }.onFailure {
                _feedbackMessage.value = userErrorMessage(it)
            }
        }
    }

    fun deleteCustomQuestion(questionId: String) {
        viewModelScope.launch {
            repository.deleteCustomQuestion(questionId)
                .onFailure { _feedbackMessage.value = userErrorMessage(it) }
        }
    }

    fun savePracticeSession(
        sessionId: String,
        subjectId: String,
        questionIds: List<String>,
        answers: List<Map<String, Any>>,
        correctCount: Int,
        questionCount: Int,
        selfAssessmentScore: Int?,
        onSaved: (List<String>) -> Unit
    ) {
        val data = dashboardState.value
        val todayIso = StudyDate.today().toIsoString()
        val projectedSession = PracticeSession(
            id = sessionId,
            subjectId = subjectId,
            localPracticeDate = todayIso,
            questionIds = questionIds,
            correctCount = correctCount.toLong(),
            questionCount = questionCount.toLong()
        )
        val projectedStreak = StudyLogic.calculateStreak(data.practiceSessions + projectedSession)
        val eligibleBadges = StudyLogic.computeEligibleBadgeIds(projectedStreak)
        val existingBadgeIds = data.badges.map { it.badgeId }.toSet()
        val newlyEarned = eligibleBadges.filter { it !in existingBadgeIds }

        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.savePracticeSessionAndBadges(
                sessionId = sessionId,
                subjectId = subjectId,
                localPracticeDate = todayIso,
                questionIds = questionIds,
                answers = answers,
                correctCount = correctCount,
                questionCount = questionCount,
                selfAssessmentScore = selfAssessmentScore,
                sourceVersion = questionBankVersion,
                badgeIdsToAward = eligibleBadges,
                existingBadgeIds = existingBadgeIds
            )
            _isBusy.value = false
            res.onSuccess { onSaved(newlyEarned) }
                .onFailure { _feedbackMessage.value = userErrorMessage(it) }
        }
    }

    fun saveExam(
        existing: ExamEntry?,
        title: String,
        subjectId: String,
        examDate: String,
        chapterIds: List<String>,
        onSaved: () -> Unit
    ) {
        val id = existing?.id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveExam(
                examId = id,
                isNew = existing == null,
                title = title,
                subjectId = subjectId,
                examDate = examDate,
                chapterIds = chapterIds
            )
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "Exam saved"
                onSaved()
            }.onFailure {
                _feedbackMessage.value = userErrorMessage(it)
            }
        }
    }

    fun recordExamMarks(examId: String, score: Int, maxScore: Int) {
        viewModelScope.launch {
            val res = repository.recordExamMarks(examId, score, maxScore)
            res.onSuccess { _feedbackMessage.value = "Marks recorded" }
                .onFailure { _feedbackMessage.value = userErrorMessage(it) }
        }
    }

    fun deleteExam(examId: String) {
        viewModelScope.launch {
            repository.deleteExam(examId)
                .onFailure { _feedbackMessage.value = userErrorMessage(it) }
        }
    }

    fun saveMockAttempt(
        attemptId: String,
        subjectId: String,
        questionIds: List<String>,
        answers: List<Map<String, Any>>,
        score: Int,
        maxScore: Int,
        durationSeconds: Int,
        startedAtMillis: Long
    ) {
        viewModelScope.launch {
            repository.saveMockAttempt(
                attemptId = attemptId,
                subjectId = subjectId,
                questionIds = questionIds,
                answers = answers,
                score = score,
                maxScore = maxScore,
                durationSeconds = durationSeconds,
                questionBankVersion = questionBankVersion,
                startedAtMillis = startedAtMillis
            ).onFailure { _feedbackMessage.value = userErrorMessage(it) }
        }
    }

    fun saveNote(
        existing: StudyNote?,
        subjectId: String,
        chapterId: String?,
        title: String,
        bodyText: String,
        localAttachmentIds: List<String>,
        onSaved: () -> Unit
    ) {
        val id = existing?.id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveNote(
                noteId = id,
                isNew = existing == null,
                subjectId = subjectId,
                chapterId = chapterId,
                title = title,
                bodyText = bodyText,
                localAttachmentIds = localAttachmentIds
            )
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "Note saved"
                onSaved()
            }.onFailure {
                _feedbackMessage.value = userErrorMessage(it)
            }
        }
    }

    fun deleteNote(note: StudyNote) {
        viewModelScope.launch {
            val res = repository.deleteNote(note.id)
            res.onSuccess {
                attachmentStore.deleteAttachments(note.localAttachmentIds)
                _feedbackMessage.value = "Note deleted"
            }.onFailure {
                _feedbackMessage.value = userErrorMessage(it)
            }
        }
    }

    fun cycleChapterStatus(
        subjectId: String,
        chapterId: String,
        current: ChapterStatus,
        @Suppress("UNUSED_PARAMETER") exists: Boolean = false
    ) {
        val next = current.next()
        viewModelScope.launch {
            repository.setChapterStatus(subjectId, chapterId, next)
                .onFailure { _feedbackMessage.value = userErrorMessage(it) }
        }
    }

    // --- Monotonic Focus Timer ---
    fun openFocusTimer(subjectId: String, subjectName: String) {
        val current = _focusTimer.value
        if (!current.isRunning && current.subjectId != subjectId) {
            _focusTimer.value = FocusTimerUiState(
                subjectId = subjectId,
                subjectName = subjectName,
                totalSeconds = 25 * 60,
                remainingSeconds = 25 * 60
            )
        } else {
            _focusTimer.value = current.copy(subjectId = subjectId, subjectName = subjectName)
        }
    }

    fun setFocusDurationMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(5, 90)
        timerTickerJob?.cancel()
        _focusTimer.value = _focusTimer.value.copy(
            totalSeconds = clamped * 60,
            remainingSeconds = clamped * 60,
            isRunning = false,
            isCompleted = false,
            startElapsedMs = 0L,
            accumulatedPausedMs = 0L
        )
    }

    fun startOrResumeFocusTimer() {
        val state = _focusTimer.value
        if (state.isRunning || state.remainingSeconds <= 0) return
        val now = SystemClock.elapsedRealtime()
        _focusTimer.value = state.copy(
            isRunning = true,
            isCompleted = false,
            startElapsedMs = now
        )
        startTickerLoop()
    }

    fun pauseFocusTimer() {
        val state = _focusTimer.value
        if (!state.isRunning) return
        timerTickerJob?.cancel()
        val elapsedSinceStart = (SystemClock.elapsedRealtime() - state.startElapsedMs).coerceAtLeast(0L)
        val totalElapsed = state.accumulatedPausedMs + elapsedSinceStart
        val remaining = (state.totalSeconds - (totalElapsed / 1000L).toInt()).coerceAtLeast(0)
        _focusTimer.value = state.copy(
            isRunning = false,
            remainingSeconds = remaining,
            accumulatedPausedMs = totalElapsed
        )
    }

    fun resetFocusTimer() {
        timerTickerJob?.cancel()
        val total = _focusTimer.value.totalSeconds
        _focusTimer.value = _focusTimer.value.copy(
            remainingSeconds = total,
            isRunning = false,
            isCompleted = false,
            startElapsedMs = 0L,
            accumulatedPausedMs = 0L
        )
    }

    private fun startTickerLoop() {
        timerTickerJob?.cancel()
        timerTickerJob = viewModelScope.launch {
            while (true) {
                val st = _focusTimer.value
                if (!st.isRunning) break
                val elapsedMs = st.accumulatedPausedMs + (SystemClock.elapsedRealtime() - st.startElapsedMs).coerceAtLeast(0L)
                val remaining = (st.totalSeconds - (elapsedMs / 1000L).toInt()).coerceAtLeast(0)
                if (remaining <= 0) {
                    _focusTimer.value = st.copy(
                        remainingSeconds = 0,
                        isRunning = false,
                        isCompleted = true
                    )
                    break
                } else if (remaining != st.remainingSeconds) {
                    _focusTimer.value = st.copy(remainingSeconds = remaining)
                }
                delay(500L)
            }
        }
    }

    fun resetAllLocalData(onComplete: () -> Unit, onFailure: (String) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val items = dashboardState.value.homework
            val res = repository.deleteAllLocalData()
            _isBusy.value = false
            res.onSuccess {
                items.forEach { reminderScheduler.cancelForHomework(it.id) }
                attachmentStore.clearAllAttachments()
                onComplete()
            }.onFailure { err ->
                onFailure(userErrorMessage(err))
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerTickerJob?.cancel()
    }
}
