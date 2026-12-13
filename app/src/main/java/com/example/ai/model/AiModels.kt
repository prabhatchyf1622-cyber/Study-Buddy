package com.example.ai.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.BundledChapter
import com.example.data.model.BundledQuestion
import kotlinx.coroutines.flow.Flow

enum class AssistantLanguage(val code: String, val label: String) {
    AUTO("auto", "Auto"),
    ENGLISH("en", "English"),
    HINDI("hi", "हिंदी"),
    HINGLISH("hi-Latn", "Hinglish");

    companion object {
        fun fromCode(code: String?): AssistantLanguage =
            entries.firstOrNull { it.code == code } ?: AUTO
    }
}

enum class StudyIntent(val key: String, val displayLabel: String) {
    CONCEPT_EXPLANATION("concept_explanation", "Concept Explanation"),
    CLARIFICATION_NEEDED("clarification_needed", "Needs Clarification"),
    PROGRESS_CHECK("progress_check", "Progress Check"),
    STUDY_PLAN("study_plan", "Study Plan"),
    QUIZ_GENERATION("quiz_generation", "Practice Quiz"),
    REMINDER_MANAGEMENT("reminder_management", "Homework & Reminders"),
    SYLLABUS_LOOKUP("syllabus_lookup", "CBSE Syllabus Lookup"),
    FOLLOW_UP("follow_up", "Follow-up"),
    GENERAL_STUDY("general_study", "Study Help");

    companion object {
        fun fromKey(key: String?): StudyIntent =
            entries.firstOrNull { it.key == key } ?: GENERAL_STUDY
    }
}

enum class VerificationStatus(val key: String, val badgeLabel: String) {
    VERIFIED_STUDENT_DATA("verified_student_data", "Sample · Your Study Data"),
    VERIFIED_CBSE_SYLLABUS("verified_cbse_syllabus", "Sample · CBSE Syllabus"),
    SAMPLE_UNVERIFIED("sample_unverified", "Sample · General Explanation"),
    UNCERTAIN_NEEDS_CHECK("uncertain_needs_check", "Sample · Verify With NCERT");

    companion object {
        fun fromKey(key: String?): VerificationStatus =
            entries.firstOrNull { it.key == key } ?: SAMPLE_UNVERIFIED
    }
}

enum class ToolScope {
    READ_PROGRESS,
    READ_RESOURCES,
    WRITE_STUDY_PLAN,
    WRITE_QUIZ,
    WRITE_REMINDER
}

enum class AiChatRole(val key: String) {
    USER("user"),
    ASSISTANT("assistant");

    companion object {
        fun fromKey(key: String?): AiChatRole =
            if (key == USER.key) USER else ASSISTANT
    }
}

data class ToolExecutionRecord(
    val toolName: String,
    val displayTitle: String,
    val success: Boolean,
    val summary: String
)

data class ConversationContextSnapshot(
    val sessionId: String,
    val classLevel: Int,
    val activeSubjectId: String? = null,
    val activeSubjectName: String? = null,
    val activeChapterId: String? = null,
    val activeChapterTitle: String? = null,
    val lastTopicSummary: String? = null,
    val lastIntent: StudyIntent? = null,
    val pendingClarificationTopic: String? = null,
    val preferredLanguage: AssistantLanguage = AssistantLanguage.AUTO
)

@Entity(tableName = "ai_chat_sessions")
data class AiChatSessionEntity(
    @PrimaryKey
    val id: String = "",
    val studentId: String = "",
    val title: String = "New Study Chat",
    val classLevel: Int = 9,
    val activeSubjectId: String? = null,
    val activeSubjectName: String? = null,
    val activeChapterId: String? = null,
    val activeChapterTitle: String? = null,
    val lastTopicSummary: String? = null,
    val lastIntentKey: String? = null,
    val pendingClarificationTopic: String? = null,
    val preferredLanguageCode: String = AssistantLanguage.AUTO.code,
    val isSaved: Boolean = false,
    val hasCustomTitle: Boolean = false,
    val lastMessagePreview: String = "",
    val messageCount: Int = 0,
    val savedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toContextSnapshot(): ConversationContextSnapshot = ConversationContextSnapshot(
        sessionId = id,
        classLevel = classLevel,
        activeSubjectId = activeSubjectId,
        activeSubjectName = activeSubjectName,
        activeChapterId = activeChapterId,
        activeChapterTitle = activeChapterTitle,
        lastTopicSummary = lastTopicSummary,
        lastIntent = lastIntentKey?.let { StudyIntent.fromKey(it) },
        pendingClarificationTopic = pendingClarificationTopic,
        preferredLanguage = AssistantLanguage.fromCode(preferredLanguageCode)
    )
}

@Entity(
    tableName = "ai_chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = AiChatSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId"), Index("studentId")]
)
data class AiChatMessageEntity(
    @PrimaryKey
    val id: String = "",
    val sessionId: String = "",
    val studentId: String = "",
    val role: String = AiChatRole.USER.key,
    val content: String = "",
    val languageCode: String = AssistantLanguage.AUTO.code,
    val detectedIntentKey: String = StudyIntent.GENERAL_STUDY.key,
    val verificationStatusKey: String = VerificationStatus.SAMPLE_UNVERIFIED.key,
    val toolRecordsJson: String = "[]",
    val clarificationOptions: List<String> = emptyList(),
    val isSamplePlaceholder: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class AiChatMessageUi(
    val id: String,
    val sessionId: String,
    val role: AiChatRole,
    val content: String,
    val language: AssistantLanguage,
    val detectedIntent: StudyIntent,
    val verificationStatus: VerificationStatus,
    val toolRecords: List<ToolExecutionRecord>,
    val clarificationOptions: List<String>,
    val isSamplePlaceholder: Boolean,
    val createdAtMillis: Long
)

data class AuthorizedStudentSummary(
    val studentId: String,
    val classLevel: Int,
    val subjectNamesById: Map<String, String>,
    val pendingHomeworkCount: Int,
    val overdueHomeworkCount: Int,
    val currentStreakDays: Int,
    val upcomingExamCount: Int
)

data class AiTurn(
    val role: AiChatRole,
    val content: String,
    val intent: StudyIntent = StudyIntent.GENERAL_STUDY,
    val subjectId: String? = null,
    val chapterTitle: String? = null
)

data class StudyToolDescriptor(
    val name: String,
    val description: String,
    val requiredScope: ToolScope,
    val parametersDescription: String
)

data class ToolInvocationRequest(
    val toolName: String,
    val arguments: Map<String, String> = emptyMap()
)

data class ToolInvocationResult(
    val toolName: String,
    val displayTitle: String,
    val success: Boolean,
    val summary: String,
    val structuredData: Map<String, String> = emptyMap(),
    val chapters: List<BundledChapter> = emptyList(),
    val questions: List<BundledQuestion> = emptyList(),
    val verificationStatus: VerificationStatus = VerificationStatus.VERIFIED_STUDENT_DATA
)

data class AiCompletionRequest(
    val studentSummary: AuthorizedStudentSummary,
    val sessionContext: ConversationContextSnapshot,
    val history: List<AiTurn>,
    val userMessage: String,
    val preferredLanguage: AssistantLanguage,
    val availableTools: List<StudyToolDescriptor>,
    val toolInvoker: suspend (ToolInvocationRequest) -> ToolInvocationResult
)

sealed interface AiStreamChunk {
    data class Thinking(val statusLabel: String) : AiStreamChunk
    data class ToolRunning(val toolName: String, val label: String) : AiStreamChunk
    data class ToolFinished(val record: ToolExecutionRecord) : AiStreamChunk
    data class TextDelta(val textChunk: String) : AiStreamChunk
    data class Completed(
        val finalText: String,
        val detectedIntent: StudyIntent,
        val verificationStatus: VerificationStatus,
        val language: AssistantLanguage,
        val updatedSubjectId: String? = null,
        val updatedSubjectName: String? = null,
        val updatedChapterId: String? = null,
        val updatedChapterTitle: String? = null,
        val updatedTopicSummary: String? = null,
        val pendingClarificationTopic: String? = null,
        val clarificationOptions: List<String> = emptyList(),
        val toolRecords: List<ToolExecutionRecord> = emptyList(),
        val isSamplePlaceholder: Boolean = true
    ) : AiStreamChunk
}

/**
 * Replaceable AI backend contract.
 * Swap PlaceholderAiAssistantProvider for a Firebase AI Logic / Gemini provider
 * without modifying ViewModel, UI, database, or tool orchestration.
 */
interface AiAssistantProvider {
    val providerName: String
    val isLiveCloudBackend: Boolean
    fun streamReply(request: AiCompletionRequest): Flow<AiStreamChunk>
}

sealed interface AiResponseState {
    data object Idle : AiResponseState
    data class Streaming(
        val partialText: String,
        val statusLabel: String,
        val activeTools: List<ToolExecutionRecord>
    ) : AiResponseState
    data class Error(
        val userMessage: String,
        val retryableMessage: String? = null
    ) : AiResponseState
}
