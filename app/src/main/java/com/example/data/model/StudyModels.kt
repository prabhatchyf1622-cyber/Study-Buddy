package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ThemePreference(val key: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromKey(key: String?): ThemePreference =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class ChapterStatus(val key: String, val label: String) {
    NOT_STARTED("not_started", "Not started"),
    IN_PROGRESS("in_progress", "In progress"),
    COMPLETED("completed", "Completed");

    fun next(): ChapterStatus = when (this) {
        NOT_STARTED -> IN_PROGRESS
        IN_PROGRESS -> COMPLETED
        COMPLETED -> NOT_STARTED
    }

    companion object {
        fun fromKey(key: String?): ChapterStatus =
            entries.firstOrNull { it.key == key } ?: NOT_STARTED
    }
}

@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey
    val id: String = "main",
    val classLevel: Long = 9L,
    val selectedSubjectIds: List<String> = emptyList(),
    val themeMode: String = ThemePreference.LIGHT.key,
    val reminderEveningTime: String = "19:00",
    val reminderMorningTime: String = "07:00",
    val tourCompleted: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "subjects")
data class StudentSubject(
    @PrimaryKey
    val subjectId: String = "",
    val displayName: String = "",
    val classLevel: Long = 9L,
    val custom: Boolean = false,
    val colorKey: String = "cobalt",
    val sortOrder: Long = 0L,
    val archived: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "homework")
data class HomeworkItem(
    @PrimaryKey
    val id: String = "",
    val subjectId: String = "",
    val chapterId: String? = null,
    val title: String = "",
    val description: String = "",
    val dueDate: String = "",
    val done: Boolean = false,
    val reminderEnabled: Boolean = true,
    val localAttachmentIds: List<String> = emptyList(),
    val revision: Long = 1L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "timetable_entries")
data class TimetableEntry(
    @PrimaryKey
    val id: String = "",
    val dayOfWeek: Long = 1L,
    val periodIndex: Long = 1L,
    val startTime: String = "08:30",
    val endTime: String = "09:15",
    val subjectId: String = "",
    val roomOrLabel: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_questions")
data class CustomQuestion(
    @PrimaryKey
    val id: String = "",
    val subjectId: String = "",
    val chapterId: String = "",
    val questionType: String = "MCQ",
    val prompt: String = "",
    val options: List<Map<String, String>> = emptyList(),
    val correctOptionId: String? = null,
    val acceptedAnswers: List<String> = emptyList(),
    val modelAnswer: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "practice_sessions")
data class PracticeSession(
    @PrimaryKey
    val id: String = "",
    val subjectId: String = "",
    val localPracticeDate: String = "",
    val questionIds: List<String> = emptyList(),
    val answers: List<Map<String, Any>> = emptyList(),
    val correctCount: Long = 0L,
    val questionCount: Long = 0L,
    val selfAssessmentScore: Long? = null,
    val sourceVersion: Long = 1L,
    val completedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "exams")
data class ExamEntry(
    @PrimaryKey
    val id: String = "",
    val title: String = "",
    val subjectId: String = "",
    val examDate: String = "",
    val chapterIds: List<String> = emptyList(),
    val score: Long? = null,
    val maxScore: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "mock_attempts")
data class MockAttempt(
    @PrimaryKey
    val id: String = "",
    val subjectId: String = "",
    val questionIds: List<String> = emptyList(),
    val answers: List<Map<String, Any>> = emptyList(),
    val score: Long = 0L,
    val maxScore: Long = 0L,
    val durationSeconds: Long = 0L,
    val questionBankVersion: Long = 1L,
    val startedAtMillis: Long = System.currentTimeMillis(),
    val completedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "notes")
data class StudyNote(
    @PrimaryKey
    val id: String = "",
    val subjectId: String = "",
    val chapterId: String? = null,
    val title: String = "",
    val bodyText: String = "",
    val localAttachmentIds: List<String> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "chapter_progress")
data class ChapterProgressRecord(
    @PrimaryKey
    val id: String = "",
    val subjectId: String = "",
    val chapterId: String = "",
    val status: String = ChapterStatus.NOT_STARTED.key,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "badges")
data class EarnedBadge(
    @PrimaryKey
    val badgeId: String = "",
    val earnedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "focus_sessions")
data class FocusSessionRecord(
    @PrimaryKey
    val id: String = "",
    val subjectId: String = "general",
    val subjectName: String = "General Study",
    val modeKey: String = "pomodoro",
    val durationMinutes: Int = 25,
    val goalText: String = "",
    val completedDate: String = "",
    val completedAtMillis: Long = System.currentTimeMillis()
)
