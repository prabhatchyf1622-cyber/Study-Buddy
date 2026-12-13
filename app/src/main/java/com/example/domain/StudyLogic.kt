package com.example.domain

import com.example.data.model.BundledChapter
import com.example.data.model.BundledQuestion
import com.example.data.model.ChapterProgressRecord
import com.example.data.model.ChapterStatus
import com.example.data.model.CustomQuestion
import com.example.data.model.ExamEntry
import com.example.data.model.HomeworkItem
import com.example.data.model.PracticeSession
import com.example.data.model.QuestionOption
import com.example.data.model.QuestionType
import com.example.data.model.TimetableEntry
import java.text.Normalizer
import kotlin.math.abs

data class StreakSummary(
    val currentStreak: Int,
    val longestStreak: Int,
    val totalSessions: Int,
    val practicedToday: Boolean
)

data class BadgeDefinition(
    val id: String,
    val title: String,
    val description: String
)

object StudyBadges {
    val ALL = listOf(
        BadgeDefinition("first_practice", "First Step", "Completed your first daily practice session."),
        BadgeDefinition("streak_3", "3-Day Rhythm", "Practiced 3 days in a row."),
        BadgeDefinition("streak_7", "Steady Week", "Completed a 7-day practice streak."),
        BadgeDefinition("sessions_10", "Dedicated Learner", "Completed 10 practice sessions.")
    )
}

data class HomeworkGroups(
    val overdue: List<HomeworkItem>,
    val dueToday: List<HomeworkItem>,
    val upcoming: List<HomeworkItem>,
    val completed: List<HomeworkItem>
)

data class RevisionDayPlan(
    val date: StudyDate,
    val chapters: List<BundledChapter>
)

data class RevisionPlanResult(
    val isPastOrToday: Boolean,
    val message: String?,
    val days: List<RevisionDayPlan>,
    val unscheduledRemaining: List<BundledChapter>
)

object StudyLogic {

    fun customToPracticeQuestion(custom: CustomQuestion, classLevel: Int): BundledQuestion {
        val options = custom.options.mapNotNull { opt ->
            val id = opt["id"] ?: return@mapNotNull null
            val text = opt["text"] ?: return@mapNotNull null
            QuestionOption(id = id, text = text)
        }
        return BundledQuestion(
            id = "custom_${custom.id}",
            classLevel = classLevel,
            subjectId = custom.subjectId,
            chapterId = custom.chapterId,
            type = QuestionType.fromRaw(custom.questionType),
            difficulty = "custom",
            prompt = custom.prompt,
            options = options,
            correctOptionId = custom.correctOptionId,
            acceptedAnswers = custom.acceptedAnswers,
            modelAnswer = custom.modelAnswer,
            explanation = "Personal question you added.",
            reviewStatus = "approved",
            isCustom = true
        )
    }

    fun selectDailyQuestions(
        approvedQuestions: List<BundledQuestion>,
        customQuestions: List<BundledQuestion>,
        recentlyAnsweredIds: Set<String>,
        seedDate: StudyDate,
        targetCount: Int = 5
    ): List<BundledQuestion> {
        val pool = (approvedQuestions.filter { it.reviewStatus == "approved" } + customQuestions)
            .distinctBy { it.id }
        if (pool.isEmpty()) return emptyList()

        val unseen = pool.filterNot { it.id in recentlyAnsweredIds }
        val seen = pool.filter { it.id in recentlyAnsweredIds }
        val offset = abs(seedDate.toEpochDay().toInt())

        val orderedUnseen = if (unseen.isNotEmpty()) {
            val shift = offset % unseen.size
            unseen.drop(shift) + unseen.take(shift)
        } else emptyList()

        val orderedSeen = if (seen.isNotEmpty()) {
            val shift = offset % seen.size
            seen.drop(shift) + seen.take(shift)
        } else emptyList()

        return (orderedUnseen + orderedSeen).take(targetCount)
    }

    fun selectBalancedDailyQuestions(
        approvedQuestions: List<BundledQuestion>,
        customQuestions: List<BundledQuestion>,
        subjectOrder: List<String>,
        recentlyAnsweredIds: Set<String>,
        seedDate: StudyDate,
        targetCount: Int = 5
    ): List<BundledQuestion> {
        val pool = (approvedQuestions.filter { it.reviewStatus == "approved" } + customQuestions)
            .distinctBy { it.id }
        if (pool.isEmpty() || targetCount <= 0) return emptyList()

        val offset = abs(seedDate.toEpochDay().toInt())
        val grouped = pool.groupBy { it.subjectId }
        val orderedSubjectIds = buildList {
            subjectOrder.forEach { if (it in grouped) add(it) }
            grouped.keys.filter { it !in subjectOrder }.sorted().forEach { add(it) }
        }

        val queues = orderedSubjectIds.mapNotNull { subId ->
            val items = grouped[subId].orEmpty()
            if (items.isEmpty()) return@mapNotNull null
            val unseen = items.filterNot { it.id in recentlyAnsweredIds }
            val seen = items.filter { it.id in recentlyAnsweredIds }
            val rotatedUnseen = if (unseen.isNotEmpty()) {
                val shift = offset % unseen.size
                unseen.drop(shift) + unseen.take(shift)
            } else emptyList()
            val rotatedSeen = if (seen.isNotEmpty()) {
                val shift = offset % seen.size
                seen.drop(shift) + seen.take(shift)
            } else emptyList()
            ArrayDeque(rotatedUnseen + rotatedSeen)
        }
        if (queues.isEmpty()) return emptyList()

        val startBucket = offset % queues.size
        val rotatedQueues = queues.drop(startBucket) + queues.take(startBucket)

        val picked = mutableListOf<BundledQuestion>()
        while (picked.size < targetCount) {
            var progressed = false
            for (queue in rotatedQueues) {
                if (picked.size >= targetCount) break
                val next = queue.removeFirstOrNull()
                if (next != null) {
                    picked.add(next)
                    progressed = true
                }
            }
            if (!progressed) break
        }
        return picked
    }

    fun gradeMcq(question: BundledQuestion, selectedOptionId: String?): Boolean {
        if (selectedOptionId.isNullOrBlank() || question.correctOptionId.isNullOrBlank()) return false
        return selectedOptionId == question.correctOptionId
    }

    fun gradeShortAnswer(question: BundledQuestion, rawAnswer: String): Boolean {
        val normalizedInput = normalizeShortAnswer(rawAnswer)
        if (normalizedInput.isEmpty()) return false

        if (question.acceptedAnswers.any { normalizeShortAnswer(it) == normalizedInput }) {
            return true
        }

        val expectedNum = question.numericAnswer
        val tolerance = question.numericTolerance
        if (expectedNum != null && tolerance != null) {
            val parsed = normalizedInput.toDoubleOrNull()
            if (parsed != null && abs(parsed - expectedNum) <= tolerance) {
                return true
            }
        }
        return false
    }

    fun normalizeShortAnswer(raw: String): String {
        val nfkc = Normalizer.normalize(raw, Normalizer.Form.NFKC)
        return nfkc.trim().replace(Regex("\\s+"), " ").lowercase()
    }

    fun calculateStreak(
        sessions: List<PracticeSession>,
        today: StudyDate = StudyDate.today()
    ): StreakSummary {
        val dates = sessions.mapNotNull { session ->
            StudyDate.parse(session.localPracticeDate)
        }.distinct().sorted()

        if (dates.isEmpty()) {
            return StreakSummary(
                currentStreak = 0,
                longestStreak = 0,
                totalSessions = sessions.size,
                practicedToday = false
            )
        }

        val dateSet = dates.toHashSet()
        val practicedToday = today in dateSet
        val anchorDate = when {
            practicedToday -> today
            today.minusDays(1) in dateSet -> today.minusDays(1)
            else -> null
        }

        var currentStreak = 0
        anchorDate?.let { start ->
            var cursor = start
            while (cursor in dateSet) {
                currentStreak++
                cursor = cursor.minusDays(1)
            }
        }

        var longest = 1
        var run = 1
        for (i in 1 until dates.size) {
            if (StudyDate.daysBetween(dates[i - 1], dates[i]) == 1) {
                run++
                if (run > longest) longest = run
            } else {
                run = 1
            }
        }

        return StreakSummary(
            currentStreak = currentStreak,
            longestStreak = longest,
            totalSessions = sessions.size,
            practicedToday = practicedToday
        )
    }

    fun computeEligibleBadgeIds(streak: StreakSummary): List<String> {
        if (streak.totalSessions <= 0) return emptyList()
        return buildList {
            if (streak.totalSessions >= 1) add("first_practice")
            if (streak.longestStreak >= 3) add("streak_3")
            if (streak.longestStreak >= 7) add("streak_7")
            if (streak.totalSessions >= 10) add("sessions_10")
        }
    }

    fun groupHomework(
        items: List<HomeworkItem>,
        today: StudyDate = StudyDate.today()
    ): HomeworkGroups {
        val overdue = mutableListOf<HomeworkItem>()
        val dueToday = mutableListOf<HomeworkItem>()
        val upcoming = mutableListOf<HomeworkItem>()
        val completed = mutableListOf<HomeworkItem>()

        for (item in items.sortedBy { it.dueDate }) {
            if (item.done) {
                completed.add(item)
                continue
            }
            val due = StudyDate.parse(item.dueDate)
            when {
                due == null -> upcoming.add(item)
                due < today -> overdue.add(item)
                due == today -> dueToday.add(item)
                else -> upcoming.add(item)
            }
        }
        return HomeworkGroups(overdue, dueToday, upcoming, completed)
    }

    fun homeworkCompletionRate(items: List<HomeworkItem>): Int? {
        if (items.isEmpty()) return null
        val doneCount = items.count { it.done }
        return ((doneCount * 100.0) / items.size).toInt()
    }

    fun buildRevisionPlan(
        exam: ExamEntry,
        allSubjectChapters: List<BundledChapter>,
        progressMap: Map<String, ChapterProgressRecord>,
        today: StudyDate = StudyDate.today(),
        includeCompleted: Boolean = false
    ): RevisionPlanResult {
        val examDate = StudyDate.parse(exam.examDate)
            ?: return RevisionPlanResult(
                isPastOrToday = true,
                message = "Exam date is invalid.",
                days = emptyList(),
                unscheduledRemaining = emptyList()
            )

        val targetChapters = if (exam.chapterIds.isEmpty()) {
            allSubjectChapters
        } else {
            val idSet = exam.chapterIds.toSet()
            allSubjectChapters.filter { it.chapterId in idSet }
        }

        val prioritized = targetChapters
            .filter { ch ->
                val status = ChapterStatus.fromKey(progressMap[ch.chapterId]?.status)
                includeCompleted || status != ChapterStatus.COMPLETED
            }
            .sortedWith(
                compareBy<BundledChapter> { ch ->
                    when (ChapterStatus.fromKey(progressMap[ch.chapterId]?.status)) {
                        ChapterStatus.NOT_STARTED -> 0
                        ChapterStatus.IN_PROGRESS -> 1
                        ChapterStatus.COMPLETED -> 2
                    }
                }.thenBy { it.order }
            )

        if (prioritized.isEmpty()) {
            return RevisionPlanResult(
                isPastOrToday = false,
                message = "All covered chapters are marked completed. Great readiness!",
                days = emptyList(),
                unscheduledRemaining = emptyList()
            )
        }

        val daysAvailable = StudyDate.daysBetween(today, examDate)
        if (daysAvailable <= 0) {
            return RevisionPlanResult(
                isPastOrToday = true,
                message = if (daysAvailable == 0) {
                    "This exam is today. Review your remaining chapters below."
                } else {
                    "This exam date has already passed. Remaining chapters are listed below."
                },
                days = emptyList(),
                unscheduledRemaining = prioritized
            )
        }

        val dayBuckets = List(daysAvailable) { mutableListOf<BundledChapter>() }
        prioritized.forEachIndexed { index, chapter ->
            dayBuckets[index % daysAvailable].add(chapter)
        }

        val planDays = dayBuckets.mapIndexedNotNull { idx, list ->
            if (list.isEmpty()) null
            else RevisionDayPlan(date = today.plusDays(idx), chapters = list)
        }

        return RevisionPlanResult(
            isPastOrToday = false,
            message = null,
            days = planDays,
            unscheduledRemaining = emptyList()
        )
    }

    fun hasTimetableOverlap(
        existing: List<TimetableEntry>,
        dayOfWeek: Int,
        startTime: String,
        endTime: String,
        excludeId: String? = null
    ): Boolean {
        val newStart = parseHhMmToMinutes(startTime) ?: return false
        val newEnd = parseHhMmToMinutes(endTime) ?: return false
        if (newStart >= newEnd) return true
        return existing.any { entry ->
            if (entry.id == excludeId || entry.dayOfWeek.toInt() != dayOfWeek) return@any false
            val eStart = parseHhMmToMinutes(entry.startTime) ?: return@any false
            val eEnd = parseHhMmToMinutes(entry.endTime) ?: return@any false
            newStart < eEnd && newEnd > eStart
        }
    }

    fun parseHhMmToMinutes(hhMm: String): Int? {
        val parts = hhMm.split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }
}
