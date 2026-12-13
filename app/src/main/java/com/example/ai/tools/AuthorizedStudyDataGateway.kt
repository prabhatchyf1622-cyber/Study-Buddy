package com.example.ai.tools

import com.example.ai.model.ToolScope
import com.example.ai.security.StudentAuthorizationGuard
import com.example.ai.security.StudentSessionToken
import com.example.ai.security.ToolValidationException
import com.example.data.content.ContentRepository
import com.example.data.local.ProfileLoadState
import com.example.data.local.StudyRepository
import com.example.data.model.BundledChapter
import com.example.data.model.BundledQuestion
import com.example.data.model.ChapterProgressRecord
import com.example.data.model.ChapterStatus
import com.example.data.model.ExamEntry
import com.example.data.model.HomeworkItem
import com.example.data.model.StudentSubject
import com.example.data.model.StudyNote
import com.example.domain.RevisionDayPlan
import com.example.domain.StudyDate
import com.example.domain.StudyLogic
import com.example.notifications.ReminderScheduler
import kotlinx.coroutines.flow.first
import java.util.UUID

data class StudentProgressSnapshot(
    val classLevel: Int,
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val practicedToday: Boolean,
    val totalPracticeSessions: Int,
    val totalHomeworkCount: Int,
    val pendingHomeworkCount: Int,
    val overdueHomeworkCount: Int,
    val dueTodayHomeworkCount: Int,
    val homeworkCompletionPercent: Int?,
    val completedChaptersCount: Int,
    val inProgressChaptersCount: Int,
    val upcomingExams: List<ExamEntry>,
    val scoredExams: List<ExamEntry>,
    val subjectNamesById: Map<String, String>
)

data class ResourceSearchHit(
    val sourceType: String, // "CBSE_SYLLABUS", "APPROVED_QUESTION", "STUDENT_NOTE"
    val subjectId: String,
    val subjectName: String,
    val chapter: BundledChapter? = null,
    val question: BundledQuestion? = null,
    val note: StudyNote? = null
)

data class ResourceSearchResult(
    val hits: List<ResourceSearchHit>,
    val verifiedChapters: List<BundledChapter>,
    val verifiedQuestions: List<BundledQuestion>
)

data class StudyPlanOutput(
    val subjectId: String,
    val subjectName: String,
    val examTitle: String?,
    val examDate: String?,
    val days: List<RevisionDayPlan>,
    val unscheduledRemaining: List<BundledChapter>,
    val note: String?
)

/**
 * Authorized, narrow gateway over StudyRepository and ContentRepository.
 * No raw SQL or unrestricted DAO access is exposed to AI tools.
 */
class AuthorizedStudyDataGateway(
    private val repository: StudyRepository,
    private val contentRepository: ContentRepository,
    private val guard: StudentAuthorizationGuard,
    private val reminderScheduler: ReminderScheduler? = null
) {

    suspend fun getProgressSnapshot(
        session: StudentSessionToken?,
        targetStudentId: String
    ): StudentProgressSnapshot {
        val verified = guard.requireAuthorized(session, targetStudentId, ToolScope.READ_PROGRESS)
        val profileState = repository.observeProfile().first()
        val profile = (profileState as? ProfileLoadState.Present)?.profile
            ?: throw ToolValidationException("Student profile is not set up yet.")

        val subjects = repository.observeSubjects().first()
        val homework = repository.observeHomework().first()
        val sessions = repository.observePracticeSessions().first()
        val exams = repository.observeExams().first()
        val chapterProgress = repository.observeChapterProgress().first()

        val today = StudyDate.today()
        val streak = StudyLogic.calculateStreak(sessions, today)
        val hwGroups = StudyLogic.groupHomework(homework, today)
        val upcoming = exams.filter {
            val d = StudyDate.parse(it.examDate)
            d != null && d >= today
        }.sortedBy { it.examDate }
        val scored = exams.filter { it.score != null && it.maxScore != null && it.maxScore > 0 }
            .sortedByDescending { it.updatedAtMillis }

        return StudentProgressSnapshot(
            classLevel = verified.classLevel.takeIf { it in 9..10 } ?: profile.classLevel.toInt(),
            currentStreakDays = streak.currentStreak,
            longestStreakDays = streak.longestStreak,
            practicedToday = streak.practicedToday,
            totalPracticeSessions = streak.totalSessions,
            totalHomeworkCount = homework.size,
            pendingHomeworkCount = hwGroups.overdue.size + hwGroups.dueToday.size + hwGroups.upcoming.size,
            overdueHomeworkCount = hwGroups.overdue.size,
            dueTodayHomeworkCount = hwGroups.dueToday.size,
            homeworkCompletionPercent = StudyLogic.homeworkCompletionRate(homework),
            completedChaptersCount = chapterProgress.count { ChapterStatus.fromKey(it.status) == ChapterStatus.COMPLETED },
            inProgressChaptersCount = chapterProgress.count { ChapterStatus.fromKey(it.status) == ChapterStatus.IN_PROGRESS },
            upcomingExams = upcoming,
            scoredExams = scored,
            subjectNamesById = subjects.associate { it.subjectId to it.displayName }
        )
    }

    suspend fun searchEducationalResources(
        session: StudentSessionToken?,
        targetStudentId: String,
        rawQuery: String,
        subjectIdFilter: String? = null
    ): ResourceSearchResult {
        val verified = guard.requireAuthorized(session, targetStudentId, ToolScope.READ_RESOURCES)
        val query = guard.sanitizeTextInput(rawQuery, maxLength = 200, fieldName = "query")
        val cleanSubjectId = subjectIdFilter?.takeIf { it.isNotBlank() }?.let {
            guard.requireValidSubjectAccess(verified, it)
        }

        val queryLower = query.lowercase()
        val rawTokens = queryLower
            .split(Regex("""[^\p{L}\p{N}]+"""))
            .map { it.trim() }
            .filter { it.length >= 2 }
        val tokens = rawTokens.filterNot { it in SEARCH_STOP_WORDS }

        val enrolledSubjects = repository.observeSubjects().first()
        val bundledSubjects = contentRepository.getSubjectsForClass(verified.classLevel)
        val candidateSubjects = if (cleanSubjectId != null) {
            bundledSubjects.filter { it.subjectId == cleanSubjectId }
        } else {
            val enrolledIds = enrolledSubjects.map { it.subjectId }.toSet()
            if (enrolledIds.isNotEmpty()) {
                bundledSubjects.filter { it.subjectId in enrolledIds }.ifEmpty { bundledSubjects }
            } else {
                bundledSubjects
            }
        }

        val chapterNumberHint = Regex("""\b(?:chapter|ch|unit|अध्याय)\s*(\d{1,2})\b""")
            .find(queryLower)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()

        data class ScoredChapter(val subjectId: String, val subjectName: String, val chapter: BundledChapter, val score: Int)
        data class ScoredHit(val hit: ResourceSearchHit, val score: Int)

        val scoredChapters = mutableListOf<ScoredChapter>()
        val scoredHits = mutableListOf<ScoredHit>()
        val scoredQuestions = mutableListOf<Pair<BundledQuestion, Int>>()

        candidateSubjects.forEach { subject ->
            val subjectNameMatch = subject.subjectName.lowercase() in queryLower
            subject.chapters.forEach { chapter ->
                val titleLower = chapter.title.lowercase()
                val summaryLower = chapter.summary.lowercase()
                var score = 0
                if (titleLower.length >= 3 && titleLower in queryLower) {
                    score += 100
                }
                tokens.forEach { tok ->
                    if (tok in titleLower) score += 20
                    else if (tok in summaryLower) score += 8
                }
                if (chapterNumberHint != null && chapter.order == chapterNumberHint) {
                    score += 35
                }
                if (score > 0 && subjectNameMatch) {
                    score += 6
                }
                if (score > 0) {
                    scoredChapters.add(ScoredChapter(subject.subjectId, subject.subjectName, chapter, score))
                    scoredHits.add(
                        ScoredHit(
                            hit = ResourceSearchHit(
                                sourceType = "CBSE_SYLLABUS",
                                subjectId = subject.subjectId,
                                subjectName = subject.subjectName,
                                chapter = chapter
                            ),
                            score = score
                        )
                    )
                }
            }
        }

        val sortedChapters = scoredChapters.sortedByDescending { it.score }
        val topMatchedChapterIds = sortedChapters.take(2).map { it.chapter.chapterId }.toSet()

        candidateSubjects.forEach { subject ->
            val approvedQuestions = contentRepository.getApprovedQuestionsForSubject(subject.subjectId)
            approvedQuestions.forEach { q ->
                val qHaystack = "${q.prompt} ${q.explanation} ${q.modelAnswer.orEmpty()}".lowercase()
                var qScore = tokens.count { it in qHaystack } * 10
                if (q.chapterId in topMatchedChapterIds) {
                    qScore += 12
                }
                if (qScore > 0) {
                    scoredQuestions.add(q to qScore)
                    scoredHits.add(
                        ScoredHit(
                            hit = ResourceSearchHit(
                                sourceType = "APPROVED_QUESTION",
                                subjectId = subject.subjectId,
                                subjectName = subject.subjectName,
                                question = q
                            ),
                            score = qScore
                        )
                    )
                }
            }
        }

        val notes = repository.observeNotes().first()
        val subjectNameMap = enrolledSubjects.associate { it.subjectId to it.displayName }
        notes.filter { cleanSubjectId == null || it.subjectId == cleanSubjectId }
            .forEach { note ->
                val haystack = "${note.title} ${note.bodyText}".lowercase()
                val nScore = tokens.count { it in haystack } * 12
                if (nScore > 0) {
                    scoredHits.add(
                        ScoredHit(
                            hit = ResourceSearchHit(
                                sourceType = "STUDENT_NOTE",
                                subjectId = note.subjectId,
                                subjectName = subjectNameMap[note.subjectId] ?: "Note",
                                note = note
                            ),
                            score = nScore
                        )
                    )
                }
            }

        return ResourceSearchResult(
            hits = scoredHits.sortedByDescending { it.score }.map { it.hit }.take(10),
            verifiedChapters = sortedChapters.map { it.chapter }.distinctBy { it.chapterId }.take(6),
            verifiedQuestions = scoredQuestions.sortedByDescending { it.second }.map { it.first }.distinctBy { it.id }.take(5)
        )
    }

    suspend fun buildStudyPlan(
        session: StudentSessionToken?,
        targetStudentId: String,
        subjectId: String,
        targetDays: Int = 5
    ): StudyPlanOutput {
        val verified = guard.requireAuthorized(session, targetStudentId, ToolScope.WRITE_STUDY_PLAN)
        val cleanSubjectId = guard.requireValidSubjectAccess(verified, subjectId)
        val boundedDays = targetDays.coerceIn(1, 30)

        val subjects = repository.observeSubjects().first()
        val subject: StudentSubject = subjects.firstOrNull { it.subjectId == cleanSubjectId }
            ?: throw ToolValidationException("Subject '$cleanSubjectId' was not found on your shelf.")

        val chapters = contentRepository.getChaptersForSubject(cleanSubjectId)
        val progressList = repository.observeChapterProgress().first()
        val progressMap: Map<String, ChapterProgressRecord> = progressList
            .filter { it.subjectId == cleanSubjectId }
            .associateBy { it.chapterId }

        val today = StudyDate.today()
        val nextExam = repository.observeExams().first()
            .filter {
                it.subjectId == cleanSubjectId &&
                    (StudyDate.parse(it.examDate)?.let { d -> d >= today } == true)
            }
            .minByOrNull { it.examDate }

        val effectiveExam = nextExam ?: ExamEntry(
            id = "study_plan_temp",
            title = "${subject.displayName} Revision",
            subjectId = cleanSubjectId,
            examDate = today.plusDays(boundedDays).toIsoString(),
            chapterIds = emptyList()
        )

        val plan = StudyLogic.buildRevisionPlan(
            exam = effectiveExam,
            allSubjectChapters = chapters,
            progressMap = progressMap,
            today = today,
            includeCompleted = false
        )

        return StudyPlanOutput(
            subjectId = cleanSubjectId,
            subjectName = subject.displayName,
            examTitle = nextExam?.title,
            examDate = nextExam?.examDate,
            days = plan.days,
            unscheduledRemaining = plan.unscheduledRemaining,
            note = plan.message
        )
    }

    suspend fun getPracticeQuizQuestions(
        session: StudentSessionToken?,
        targetStudentId: String,
        subjectId: String,
        chapterId: String? = null,
        count: Int = 3
    ): List<BundledQuestion> {
        val verified = guard.requireAuthorized(session, targetStudentId, ToolScope.WRITE_QUIZ)
        val cleanSubjectId = guard.requireValidSubjectAccess(verified, subjectId)
        val cleanChapterId = chapterId?.takeIf { it.isNotBlank() }?.let {
            guard.sanitizeTextInput(it, maxLength = 64, fieldName = "chapterId")
        }
        val boundedCount = count.coerceIn(1, 5)

        val approved = contentRepository.getApprovedQuestionsForSubject(cleanSubjectId)
        val custom = repository.observeCustomQuestions().first()
            .filter { it.subjectId == cleanSubjectId }
            .map { StudyLogic.customToPracticeQuestion(it, verified.classLevel) }

        val combined = (approved + custom).distinctBy { it.id }
        val chapterScoped = if (cleanChapterId != null) {
            combined.filter { it.chapterId == cleanChapterId }.ifEmpty { combined }
        } else {
            combined
        }

        return StudyLogic.selectDailyQuestions(
            approvedQuestions = chapterScoped.filterNot { it.isCustom },
            customQuestions = chapterScoped.filter { it.isCustom },
            recentlyAnsweredIds = emptySet(),
            seedDate = StudyDate.today(),
            targetCount = boundedCount
        )
    }

    suspend fun listPendingReminders(
        session: StudentSessionToken?,
        targetStudentId: String,
        subjectIdFilter: String? = null
    ): List<HomeworkItem> {
        val verified = guard.requireAuthorized(session, targetStudentId, ToolScope.READ_PROGRESS)
        val cleanSubjectId = subjectIdFilter?.takeIf { it.isNotBlank() }?.let {
            guard.requireValidSubjectAccess(verified, it)
        }
        return repository.observeHomework().first()
            .filter { !it.done && (cleanSubjectId == null || it.subjectId == cleanSubjectId) }
            .sortedBy { it.dueDate }
    }

    suspend fun createHomeworkReminder(
        session: StudentSessionToken?,
        targetStudentId: String,
        subjectId: String,
        title: String,
        description: String,
        dueDateIso: String
    ): HomeworkItem {
        val verified = guard.requireAuthorized(session, targetStudentId, ToolScope.WRITE_REMINDER)
        val cleanSubjectId = guard.requireValidSubjectAccess(verified, subjectId)
        val cleanTitle = guard.sanitizeTextInput(title, maxLength = 160, fieldName = "title")
        val cleanDescription = guard.sanitizeTextInput(
            description,
            maxLength = 500,
            fieldName = "description",
            allowEmpty = true
        )
        val validDate = guard.validateIsoDate(dueDateIso, "dueDate")

        val profileState = repository.observeProfile().first()
        val profile = (profileState as? ProfileLoadState.Present)?.profile
        val subjects = repository.observeSubjects().first()
        val subjectName = subjects.firstOrNull { it.subjectId == cleanSubjectId }?.displayName ?: "Study"

        val id = UUID.randomUUID().toString()
        val result = repository.saveHomework(
            homeworkId = id,
            isNew = true,
            subjectId = cleanSubjectId,
            title = cleanTitle,
            description = cleanDescription,
            dueDate = validDate,
            done = false,
            reminderEnabled = true,
            chapterId = null,
            localAttachmentIds = emptyList(),
            previousRevision = 0L
        )
        result.getOrThrow()

        val savedItem = HomeworkItem(
            id = id,
            subjectId = cleanSubjectId,
            title = cleanTitle,
            description = cleanDescription,
            dueDate = validDate,
            done = false,
            reminderEnabled = true
        )
        if (profile != null && reminderScheduler != null) {
            reminderScheduler.scheduleForHomework(
                item = savedItem,
                subjectName = subjectName,
                eveningHhMm = profile.reminderEveningTime,
                morningHhMm = profile.reminderMorningTime
            )
        }
        return savedItem
    }

    suspend fun saveStudyNoteFromAi(
        session: StudentSessionToken?,
        targetStudentId: String,
        subjectId: String?,
        chapterId: String?,
        title: String,
        bodyText: String
    ): StudyNote {
        val verified = guard.requireAuthorized(session, targetStudentId, ToolScope.READ_RESOURCES)
        val subjects = repository.observeSubjects().first()
        val resolvedSubjectId = subjectId?.takeIf { it.isNotBlank() }?.let {
            guard.requireValidSubjectAccess(verified, it)
        } ?: subjects.firstOrNull()?.subjectId
            ?: throw ToolValidationException("Add a subject on your shelf before saving notes.")

        val cleanTitle = guard.sanitizeTextInput(title, maxLength = 150, fieldName = "noteTitle")
        val cleanBody = guard.sanitizeTextInput(bodyText, maxLength = 8000, fieldName = "noteBody")
        val noteId = UUID.randomUUID().toString()
        repository.saveNote(
            noteId = noteId,
            isNew = true,
            subjectId = resolvedSubjectId,
            chapterId = chapterId?.takeIf { it.isNotBlank() },
            title = cleanTitle,
            bodyText = cleanBody,
            localAttachmentIds = emptyList()
        ).getOrThrow()

        return StudyNote(
            id = noteId,
            subjectId = resolvedSubjectId,
            chapterId = chapterId,
            title = cleanTitle,
            bodyText = cleanBody
        )
    }

    companion object {
        private val SEARCH_STOP_WORDS = setOf(
            "the", "and", "for", "with", "from", "that", "this", "into", "what", "why",
            "how", "about", "explain", "teach", "tell", "give", "example", "examples",
            "step", "steps", "please", "help", "chapter", "topic", "unit", "cbse",
            "class", "ncert", "study", "subject", "samjhao", "batao", "dikhao",
            "mein", "hai", "hain", "kya", "kaise", "aur", "simple", "detail", "more",
            "revision", "quiz", "question", "questions", "notes", "note"
        )
    }
}
