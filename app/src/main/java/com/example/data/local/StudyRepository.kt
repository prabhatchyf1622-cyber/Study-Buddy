package com.example.data.local

import androidx.room.withTransaction
import com.example.data.model.BundledSubject
import com.example.data.model.ChapterProgressRecord
import com.example.data.model.ChapterStatus
import com.example.data.model.CustomQuestion
import com.example.data.model.EarnedBadge
import com.example.data.model.ExamEntry
import com.example.data.model.FocusSessionRecord
import com.example.data.model.HomeworkItem
import com.example.data.model.MockAttempt
import com.example.data.model.PracticeSession
import com.example.data.model.StudentSubject
import com.example.data.model.StudyNote
import com.example.data.model.ThemePreference
import com.example.data.model.TimetableEntry
import com.example.data.model.UserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

sealed interface ProfileLoadState {
    data object Loading : ProfileLoadState
    data object Missing : ProfileLoadState
    data class Present(val profile: UserProfile) : ProfileLoadState
}

class StudyRepository(private val db: StudyDatabase) {

    private val dao = db.studyDao()
    private val aiChatDao = db.aiChatDao()

    fun observeProfile(): Flow<ProfileLoadState> =
        dao.observeProfile().map { profile ->
            if (profile == null) ProfileLoadState.Missing else ProfileLoadState.Present(profile)
        }

    fun observeSubjects(): Flow<List<StudentSubject>> = dao.observeActiveSubjects()
    fun observeHomework(): Flow<List<HomeworkItem>> = dao.observeHomework()
    fun observeTimetable(): Flow<List<TimetableEntry>> = dao.observeTimetable()
    fun observeCustomQuestions(): Flow<List<CustomQuestion>> = dao.observeCustomQuestions()
    fun observePracticeSessions(): Flow<List<PracticeSession>> = dao.observePracticeSessions()
    fun observeExams(): Flow<List<ExamEntry>> = dao.observeExams()
    fun observeMockAttempts(): Flow<List<MockAttempt>> = dao.observeMockAttempts()
    fun observeNotes(): Flow<List<StudyNote>> = dao.observeNotes()
    fun observeChapterProgress(): Flow<List<ChapterProgressRecord>> = dao.observeChapterProgress()
    fun observeBadges(): Flow<List<EarnedBadge>> = dao.observeBadges()
    fun observeFocusSessions(): Flow<List<FocusSessionRecord>> = dao.observeFocusSessions()

    suspend fun completeInitialSetup(
        classLevel: Int,
        bundledSubjects: List<BundledSubject>,
        customSubjectNames: List<String>
    ): Result<Unit> = runSafe {
        require(classLevel in listOf(9, 10)) { "Class must be 9 or 10." }
        val cleanCustom = customSubjectNames.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        require(bundledSubjects.isNotEmpty() || cleanCustom.isNotEmpty()) {
            "Select at least one subject."
        }

        val now = System.currentTimeMillis()
        val selectedIds = mutableListOf<String>()
        val subjectsToInsert = mutableListOf<StudentSubject>()

        bundledSubjects.forEachIndexed { idx, subject ->
            selectedIds.add(subject.subjectId)
            subjectsToInsert.add(
                StudentSubject(
                    subjectId = subject.subjectId,
                    displayName = subject.subjectName,
                    classLevel = classLevel.toLong(),
                    custom = false,
                    colorKey = subject.colorKey,
                    sortOrder = idx.toLong(),
                    archived = false,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
        }

        val baseIndex = bundledSubjects.size
        cleanCustom.forEachIndexed { idx, name ->
            val customId = "custom_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            selectedIds.add(customId)
            subjectsToInsert.add(
                StudentSubject(
                    subjectId = customId,
                    displayName = name.take(40),
                    classLevel = classLevel.toLong(),
                    custom = true,
                    colorKey = "teal",
                    sortOrder = (baseIndex + idx).toLong(),
                    archived = false,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
        }

        val profile = UserProfile(
            id = "main",
            classLevel = classLevel.toLong(),
            selectedSubjectIds = selectedIds,
            themeMode = ThemePreference.LIGHT.key,
            reminderEveningTime = "19:00",
            reminderMorningTime = "07:00",
            tourCompleted = false,
            createdAtMillis = now,
            updatedAtMillis = now
        )

        db.withTransaction {
            dao.upsertSubjects(subjectsToInsert)
            dao.upsertProfile(profile)
        }
    }

    suspend fun addSubject(
        currentProfile: UserProfile,
        subjectId: String,
        displayName: String,
        isCustom: Boolean,
        colorKey: String,
        sortOrder: Int
    ): Result<Unit> = runSafe {
        val cleanName = displayName.trim()
        require(cleanName.isNotEmpty() && cleanName.length <= 40) { "Enter a valid subject name." }
        val now = System.currentTimeMillis()
        val subject = StudentSubject(
            subjectId = subjectId,
            displayName = cleanName,
            classLevel = currentProfile.classLevel,
            custom = isCustom,
            colorKey = colorKey,
            sortOrder = sortOrder.toLong(),
            archived = false,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        val updatedIds = (currentProfile.selectedSubjectIds + subjectId).distinct()
        db.withTransaction {
            dao.upsertSubject(subject)
            dao.upsertProfile(
                currentProfile.copy(
                    selectedSubjectIds = updatedIds,
                    updatedAtMillis = now
                )
            )
        }
    }

    suspend fun updateProfilePreferences(
        themeMode: String? = null,
        reminderEveningTime: String? = null,
        reminderMorningTime: String? = null,
        tourCompleted: Boolean? = null
    ): Result<Unit> = runSafe {
        val current = dao.getProfileOnce() ?: error("Profile not initialized")
        val updated = current.copy(
            themeMode = themeMode ?: current.themeMode,
            reminderEveningTime = reminderEveningTime ?: current.reminderEveningTime,
            reminderMorningTime = reminderMorningTime ?: current.reminderMorningTime,
            tourCompleted = tourCompleted ?: current.tourCompleted,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertProfile(updated)
    }

    suspend fun switchClassLevel(
        newClassLevel: Int,
        newBundledSubjects: List<BundledSubject>
    ): Result<Unit> = runSafe {
        require(newClassLevel in listOf(9, 10)) { "Class must be 9 or 10." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val currentProfile = dao.getProfileOnce() ?: error("Profile not initialized")
            val allExisting = dao.getAllSubjectsOnce()
            val existingById = allExisting.associateBy { it.subjectId }
            val customSubjects = allExisting.filter { it.custom && !it.archived }

            // Archive old non-custom subjects from the other class
            allExisting.filter { !it.custom && it.classLevel != newClassLevel.toLong() }.forEach { oldSub ->
                dao.setSubjectArchived(oldSub.subjectId, archived = true, updatedAt = now)
            }

            val updatedSelectedIds = mutableListOf<String>()
            newBundledSubjects.forEachIndexed { idx, bundled ->
                updatedSelectedIds.add(bundled.subjectId)
                val existing = existingById[bundled.subjectId]
                if (existing != null) {
                    dao.upsertSubject(
                        existing.copy(
                            archived = false,
                            sortOrder = idx.toLong(),
                            updatedAtMillis = now
                        )
                    )
                } else {
                    dao.upsertSubject(
                        StudentSubject(
                            subjectId = bundled.subjectId,
                            displayName = bundled.subjectName,
                            classLevel = newClassLevel.toLong(),
                            custom = false,
                            colorKey = bundled.colorKey,
                            sortOrder = idx.toLong(),
                            archived = false,
                            createdAtMillis = now,
                            updatedAtMillis = now
                        )
                    )
                }
            }
            customSubjects.forEach { updatedSelectedIds.add(it.subjectId) }

            dao.upsertProfile(
                currentProfile.copy(
                    classLevel = newClassLevel.toLong(),
                    selectedSubjectIds = updatedSelectedIds.distinct(),
                    updatedAtMillis = now
                )
            )
        }
    }

    suspend fun saveHomework(
        homeworkId: String,
        isNew: Boolean,
        subjectId: String,
        title: String,
        description: String,
        dueDate: String,
        done: Boolean,
        reminderEnabled: Boolean,
        chapterId: String?,
        localAttachmentIds: List<String>,
        previousRevision: Long
    ): Result<Unit> = runSafe {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty() && cleanTitle.length <= 160) { "Enter a homework title." }
        val now = System.currentTimeMillis()
        val existing = if (!isNew) dao.getHomeworkById(homeworkId) else null
        val item = HomeworkItem(
            id = homeworkId,
            subjectId = subjectId,
            chapterId = chapterId,
            title = cleanTitle,
            description = description.trim(),
            dueDate = dueDate,
            done = done,
            reminderEnabled = reminderEnabled,
            localAttachmentIds = localAttachmentIds.take(5),
            revision = if (isNew) 1L else previousRevision + 1L,
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now
        )
        dao.upsertHomework(item)
    }

    suspend fun toggleHomeworkDone(item: HomeworkItem): Result<Unit> = runSafe {
        dao.upsertHomework(
            item.copy(
                done = !item.done,
                revision = item.revision + 1L,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteHomework(homeworkId: String): Result<Unit> = runSafe {
        dao.deleteHomeworkById(homeworkId)
    }

    suspend fun saveTimetableEntry(
        entryId: String,
        isNew: Boolean,
        dayOfWeek: Int,
        periodIndex: Int,
        startTime: String,
        endTime: String,
        subjectId: String,
        roomOrLabel: String?
    ): Result<Unit> = runSafe {
        val now = System.currentTimeMillis()
        val existing = if (!isNew) dao.getTimetableById(entryId) else null
        dao.upsertTimetableEntry(
            TimetableEntry(
                id = entryId,
                dayOfWeek = dayOfWeek.toLong(),
                periodIndex = periodIndex.toLong(),
                startTime = startTime,
                endTime = endTime,
                subjectId = subjectId,
                roomOrLabel = roomOrLabel?.trim()?.ifEmpty { null },
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now
            )
        )
    }

    suspend fun deleteTimetableEntry(entryId: String): Result<Unit> = runSafe {
        dao.deleteTimetableEntryById(entryId)
    }

    suspend fun saveCustomQuestion(
        questionId: String,
        subjectId: String,
        chapterId: String,
        questionType: String,
        prompt: String,
        options: List<Map<String, String>>,
        correctOptionId: String?,
        acceptedAnswers: List<String>,
        modelAnswer: String?
    ): Result<Unit> = runSafe {
        val cleanPrompt = prompt.trim()
        require(cleanPrompt.isNotEmpty()) { "Question prompt cannot be empty." }
        val now = System.currentTimeMillis()
        dao.upsertCustomQuestion(
            CustomQuestion(
                id = questionId,
                subjectId = subjectId,
                chapterId = chapterId,
                questionType = questionType,
                prompt = cleanPrompt,
                options = options,
                correctOptionId = correctOptionId,
                acceptedAnswers = acceptedAnswers,
                modelAnswer = modelAnswer?.trim()?.ifEmpty { null },
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
    }

    suspend fun deleteCustomQuestion(questionId: String): Result<Unit> = runSafe {
        dao.deleteCustomQuestionById(questionId)
    }

    suspend fun savePracticeSessionAndBadges(
        sessionId: String,
        subjectId: String,
        localPracticeDate: String,
        questionIds: List<String>,
        answers: List<Map<String, Any>>,
        correctCount: Int,
        questionCount: Int,
        selfAssessmentScore: Int?,
        sourceVersion: Int,
        badgeIdsToAward: List<String>,
        existingBadgeIds: Set<String>
    ): Result<Unit> = runSafe {
        val now = System.currentTimeMillis()
        val session = PracticeSession(
            id = sessionId,
            subjectId = subjectId,
            localPracticeDate = localPracticeDate,
            questionIds = questionIds,
            answers = answers,
            correctCount = correctCount.toLong(),
            questionCount = questionCount.toLong(),
            selfAssessmentScore = selfAssessmentScore?.toLong(),
            sourceVersion = sourceVersion.toLong(),
            completedAtMillis = now
        )
        val newBadges = badgeIdsToAward
            .filter { it !in existingBadgeIds }
            .map { EarnedBadge(badgeId = it, earnedAtMillis = now) }

        db.withTransaction {
            dao.upsertPracticeSession(session)
            if (newBadges.isNotEmpty()) {
                dao.insertBadges(newBadges)
            }
        }
    }

    suspend fun saveExam(
        examId: String,
        isNew: Boolean,
        title: String,
        subjectId: String,
        examDate: String,
        chapterIds: List<String>
    ): Result<Unit> = runSafe {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty() && cleanTitle.length <= 160) { "Enter an exam title." }
        val now = System.currentTimeMillis()
        val existing = if (!isNew) dao.getExamById(examId) else null
        dao.upsertExam(
            ExamEntry(
                id = examId,
                title = cleanTitle,
                subjectId = subjectId,
                examDate = examDate,
                chapterIds = chapterIds,
                score = existing?.score,
                maxScore = existing?.maxScore,
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now
            )
        )
    }

    suspend fun recordExamMarks(examId: String, score: Int, maxScore: Int): Result<Unit> = runSafe {
        require(maxScore > 0 && score in 0..maxScore) { "Enter valid marks." }
        val existing = dao.getExamById(examId) ?: error("Exam not found")
        dao.upsertExam(
            existing.copy(
                score = score.toLong(),
                maxScore = maxScore.toLong(),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteExam(examId: String): Result<Unit> = runSafe {
        dao.deleteExamById(examId)
    }

    suspend fun saveMockAttempt(
        attemptId: String,
        subjectId: String,
        questionIds: List<String>,
        answers: List<Map<String, Any>>,
        score: Int,
        maxScore: Int,
        durationSeconds: Int,
        questionBankVersion: Int,
        startedAtMillis: Long
    ): Result<Unit> = runSafe {
        val now = System.currentTimeMillis()
        dao.upsertMockAttempt(
            MockAttempt(
                id = attemptId,
                subjectId = subjectId,
                questionIds = questionIds,
                answers = answers,
                score = score.toLong(),
                maxScore = maxScore.toLong(),
                durationSeconds = durationSeconds.toLong(),
                questionBankVersion = questionBankVersion.toLong(),
                startedAtMillis = startedAtMillis,
                completedAtMillis = now
            )
        )
    }

    suspend fun saveNote(
        noteId: String,
        isNew: Boolean,
        subjectId: String,
        chapterId: String?,
        title: String,
        bodyText: String,
        localAttachmentIds: List<String>
    ): Result<Unit> = runSafe {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty() && cleanTitle.length <= 160) { "Enter a note title." }
        val now = System.currentTimeMillis()
        val existing = if (!isNew) dao.getNoteById(noteId) else null
        dao.upsertNote(
            StudyNote(
                id = noteId,
                subjectId = subjectId,
                chapterId = chapterId,
                title = cleanTitle,
                bodyText = bodyText,
                localAttachmentIds = localAttachmentIds.take(5),
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now
            )
        )
    }

    suspend fun deleteNote(noteId: String): Result<Unit> = runSafe {
        dao.deleteNoteById(noteId)
    }

    suspend fun setChapterStatus(
        subjectId: String,
        chapterId: String,
        status: ChapterStatus
    ): Result<Unit> = runSafe {
        val id = "${subjectId}__${chapterId}"
        dao.upsertChapterProgress(
            ChapterProgressRecord(
                id = id,
                subjectId = subjectId,
                chapterId = chapterId,
                status = status.key,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveFocusSession(session: FocusSessionRecord): Result<Unit> = runSafe {
        dao.upsertFocusSession(session)
    }

    suspend fun deleteAllLocalData(): Result<Unit> = runSafe {
        db.withTransaction {
            dao.clearHomework()
            dao.clearTimetable()
            dao.clearCustomQuestions()
            dao.clearPracticeSessions()
            dao.clearExams()
            dao.clearMockAttempts()
            dao.clearNotes()
            dao.clearChapterProgress()
            dao.clearBadges()
            dao.clearFocusSessions()
            dao.clearSubjects()
            dao.clearProfile()
            aiChatDao.clearMessagesForStudent("main")
            aiChatDao.clearSessionsForStudent("main")
        }
    }

    private suspend inline fun runSafe(block: suspend () -> Unit): Result<Unit> {
        return try {
            block()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
