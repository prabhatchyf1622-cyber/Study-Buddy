package com.example

import com.example.data.model.BundledChapter
import com.example.data.model.BundledQuestion
import com.example.data.model.ChapterProgressRecord
import com.example.data.model.ChapterStatus
import com.example.data.model.ExamEntry
import com.example.data.model.HomeworkItem
import com.example.data.model.PracticeSession
import com.example.data.model.QuestionOption
import com.example.data.model.QuestionType
import com.example.data.model.TimetableEntry
import com.example.domain.StreakSummary
import com.example.domain.StudyDate
import com.example.domain.StudyLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyLogicTest {

    @Test
    fun `StudyDate parses ISO dates validates leap days and computes day differences`() {
        val leap = StudyDate.parse("2024-02-29")
        assertNotNull(leap)
        assertEquals("2024-02-29", leap?.toIsoString())

        assertNull(StudyDate.parse("2025-02-29"))
        assertNull(StudyDate.parse("15-12-2026"))

        val start = StudyDate(2026, 2, 27)
        assertEquals(StudyDate(2026, 3, 2), start.plusDays(3))
        assertEquals(3, StudyDate.daysBetween(start, StudyDate(2026, 3, 2)))
    }

    @Test
    fun `gradeShortAnswer normalizes whitespace case and NFKC while keeping units and signs distinct`() {
        val question = BundledQuestion(
            id = "q_unit",
            classLevel = 9,
            subjectId = "science_9",
            chapterId = "s9_ch8",
            type = QuestionType.SHORT,
            difficulty = "medium",
            prompt = "State SI unit of acceleration.",
            acceptedAnswers = listOf("m/s^2", "m s^-2")
        )
        assertTrue(StudyLogic.gradeShortAnswer(question, "  M/S^2  "))
        assertTrue(StudyLogic.gradeShortAnswer(question, "m   s^-2"))
        assertFalse(StudyLogic.gradeShortAnswer(question, "m/s"))
        assertFalse(StudyLogic.gradeShortAnswer(question, ""))

        val signedNumeric = BundledQuestion(
            id = "q_num",
            classLevel = 10,
            subjectId = "maths_10",
            chapterId = "m10_ch4",
            type = QuestionType.SHORT,
            difficulty = "easy",
            prompt = "Evaluate -3 + 1.5",
            acceptedAnswers = listOf("-1.5"),
            numericAnswer = -1.5,
            numericTolerance = 0.01
        )
        assertTrue(StudyLogic.gradeShortAnswer(signedNumeric, "-1.50"))
        assertFalse(StudyLogic.gradeShortAnswer(signedNumeric, "1.5"))
    }

    @Test
    fun `gradeMcq matches selected option id strictly`() {
        val mcq = BundledQuestion(
            id = "q_mcq",
            classLevel = 9,
            subjectId = "maths_9",
            chapterId = "m9_ch1",
            type = QuestionType.MCQ,
            difficulty = "easy",
            prompt = "2 + 3 = ?",
            options = listOf(QuestionOption("a", "4"), QuestionOption("b", "5")),
            correctOptionId = "b"
        )
        assertTrue(StudyLogic.gradeMcq(mcq, "b"))
        assertFalse(StudyLogic.gradeMcq(mcq, "a"))
        assertFalse(StudyLogic.gradeMcq(mcq, null))
    }

    @Test
    fun `calculateStreak handles same-day multiples yesterday grace and gaps`() {
        val today = StudyDate(2026, 12, 12)
        val sessions = listOf(
            PracticeSession(id = "s1", localPracticeDate = "2026-12-08"),
            PracticeSession(id = "s2", localPracticeDate = "2026-12-10"),
            PracticeSession(id = "s3", localPracticeDate = "2026-12-11"),
            PracticeSession(id = "s4", localPracticeDate = "2026-12-11")
        )
        // Practiced yesterday (Dec 11) and Dec 10 consecutively; gap on Dec 9 breaks streak at 2
        val summary = StudyLogic.calculateStreak(sessions, today)
        assertEquals(2, summary.currentStreak)
        assertEquals(2, summary.longestStreak)
        assertEquals(4, summary.totalSessions)
        assertFalse(summary.practicedToday)

        val resetSummary = StudyLogic.calculateStreak(
            listOf(PracticeSession(id = "old", localPracticeDate = "2026-12-09")),
            today
        )
        assertEquals(0, resetSummary.currentStreak)
        assertEquals(1, resetSummary.longestStreak)
    }

    @Test
    fun `computeEligibleBadgeIds returns idempotent thresholds`() {
        val s1 = StudyLogic.computeEligibleBadgeIds(StreakSummary(1, 1, 1, true))
        assertEquals(listOf("first_practice"), s1)

        val s7 = StudyLogic.computeEligibleBadgeIds(StreakSummary(7, 7, 10, true))
        assertEquals(listOf("first_practice", "streak_3", "streak_7", "sessions_10"), s7)
    }

    @Test
    fun `groupHomework and homeworkCompletionRate classify accurately`() {
        val today = StudyDate(2026, 12, 12)
        val items = listOf(
            HomeworkItem(id = "1", dueDate = "2026-12-10", done = false),
            HomeworkItem(id = "2", dueDate = "2026-12-12", done = false),
            HomeworkItem(id = "3", dueDate = "2026-12-15", done = false),
            HomeworkItem(id = "4", dueDate = "2026-12-11", done = true)
        )
        val grouped = StudyLogic.groupHomework(items, today)
        assertEquals(listOf("1"), grouped.overdue.map { it.id })
        assertEquals(listOf("2"), grouped.dueToday.map { it.id })
        assertEquals(listOf("3"), grouped.upcoming.map { it.id })
        assertEquals(listOf("4"), grouped.completed.map { it.id })

        assertEquals(25, StudyLogic.homeworkCompletionRate(items))
        assertNull(StudyLogic.homeworkCompletionRate(emptyList()))
    }

    @Test
    fun `buildRevisionPlan prioritizes notStarted before inProgress and handles today or past exams`() {
        val today = StudyDate(2026, 12, 12)
        val chapters = listOf(
            BundledChapter("ch1", 1, "Ch 1", ""),
            BundledChapter("ch2", 2, "Ch 2", ""),
            BundledChapter("ch3", 3, "Ch 3", "")
        )
        val progress = mapOf(
            "ch1" to ChapterProgressRecord(chapterId = "ch1", status = ChapterStatus.IN_PROGRESS.key),
            "ch2" to ChapterProgressRecord(chapterId = "ch2", status = ChapterStatus.COMPLETED.key),
            "ch3" to ChapterProgressRecord(chapterId = "ch3", status = ChapterStatus.NOT_STARTED.key)
        )
        val futureExam = ExamEntry(
            id = "e1",
            title = "Unit Test",
            subjectId = "maths_9",
            examDate = "2026-12-14",
            chapterIds = listOf("ch1", "ch2", "ch3")
        )
        val plan = StudyLogic.buildRevisionPlan(futureExam, chapters, progress, today)
        assertFalse(plan.isPastOrToday)
        assertEquals(2, plan.days.size)
        // Day 0 gets ch3 (notStarted), Day 1 gets ch1 (inProgress); ch2 (completed) excluded
        assertEquals("ch3", plan.days[0].chapters.first().chapterId)
        assertEquals("ch1", plan.days[1].chapters.first().chapterId)

        val todayExam = futureExam.copy(examDate = "2026-12-12")
        val todayPlan = StudyLogic.buildRevisionPlan(todayExam, chapters, progress, today)
        assertTrue(todayPlan.isPastOrToday)
        assertTrue(todayPlan.days.isEmpty())
        assertEquals(2, todayPlan.unscheduledRemaining.size)
    }

    @Test
    fun `hasTimetableOverlap detects overlapping slots on same day`() {
        val existing = listOf(
            TimetableEntry(id = "t1", dayOfWeek = 1, startTime = "08:30", endTime = "09:15")
        )
        assertTrue(StudyLogic.hasTimetableOverlap(existing, 1, "09:00", "09:45"))
        assertFalse(StudyLogic.hasTimetableOverlap(existing, 1, "09:15", "10:00"))
        assertFalse(StudyLogic.hasTimetableOverlap(existing, 2, "08:30", "09:15"))
        assertFalse(StudyLogic.hasTimetableOverlap(existing, 1, "08:30", "09:15", excludeId = "t1"))
    }

    @Test
    fun `selectBalancedDailyQuestions mixes questions across all active subjects`() {
        val samplePool = listOf("maths_9", "science_9", "english_9", "social_9", "hindi_9").flatMap { subId ->
            (1..3).map { idx ->
                BundledQuestion(
                    id = "${subId}_$idx",
                    classLevel = 9,
                    subjectId = subId,
                    chapterId = "${subId}_ch1",
                    type = QuestionType.MCQ,
                    difficulty = "easy",
                    prompt = "Sample $subId $idx",
                    reviewStatus = "approved"
                )
            }
        }
        val selected = StudyLogic.selectBalancedDailyQuestions(
            approvedQuestions = samplePool,
            customQuestions = emptyList(),
            subjectOrder = listOf("maths_9", "science_9", "english_9", "social_9", "hindi_9"),
            recentlyAnsweredIds = emptySet(),
            seedDate = StudyDate(2026, 12, 13),
            targetCount = 5
        )
        assertEquals(5, selected.size)
        assertEquals(5, selected.map { it.subjectId }.distinct().size)
    }
}
