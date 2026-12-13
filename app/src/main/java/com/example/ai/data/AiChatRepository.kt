package com.example.ai.data

import com.example.ai.model.AiChatMessageEntity
import com.example.ai.model.AiChatMessageUi
import com.example.ai.model.AiChatRole
import com.example.ai.model.AiChatSessionEntity
import com.example.ai.model.AiTurn
import com.example.ai.model.AssistantLanguage
import com.example.ai.model.StudyIntent
import com.example.ai.model.ToolExecutionRecord
import com.example.ai.model.VerificationStatus
import com.example.ai.security.StudentAuthorizationGuard
import com.example.ai.security.StudentSessionToken
import com.example.data.local.StudyDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class AiChatRepository(
    private val db: StudyDatabase,
    private val guard: StudentAuthorizationGuard
) {
    private val dao = db.aiChatDao()

    fun observeSessions(
        session: StudentSessionToken,
        studentId: String
    ): Flow<List<AiChatSessionEntity>> {
        val verified = guard.requireAuthorized(session, studentId)
        return dao.observeSessions(verified.studentId)
    }

    fun observeMessages(
        session: StudentSessionToken,
        studentId: String,
        chatSessionId: String
    ): Flow<List<AiChatMessageUi>> {
        val verified = guard.requireAuthorized(session, studentId)
        return dao.observeMessages(chatSessionId, verified.studentId).map { list ->
            list.map { it.toUiModel() }
        }
    }

    suspend fun getOrCreateLatestSession(
        session: StudentSessionToken,
        studentId: String,
        classLevel: Int,
        initialSubjectId: String? = null,
        initialSubjectName: String? = null
    ): AiChatSessionEntity {
        val verified = guard.requireAuthorized(session, studentId)
        val existing = dao.getLatestSession(verified.studentId)
        if (existing != null && initialSubjectId == null) {
            return if (existing.classLevel != classLevel) {
                val updated = existing.copy(classLevel = classLevel, updatedAtMillis = System.currentTimeMillis())
                dao.updateSession(updated)
                updated
            } else {
                existing
            }
        }
        if (existing != null && initialSubjectId != null && existing.activeSubjectId == initialSubjectId) {
            return existing
        }
        return createSession(
            session = verified,
            studentId = verified.studentId,
            classLevel = classLevel,
            initialSubjectId = initialSubjectId,
            initialSubjectName = initialSubjectName
        )
    }

    suspend fun createSession(
        session: StudentSessionToken,
        studentId: String,
        classLevel: Int,
        initialSubjectId: String? = null,
        initialSubjectName: String? = null,
        preferredLanguage: AssistantLanguage = AssistantLanguage.AUTO
    ): AiChatSessionEntity {
        val verified = guard.requireAuthorized(session, studentId)
        val now = System.currentTimeMillis()
        val title = initialSubjectName?.let { "$it Study Chat" } ?: "New Study Chat"
        val entity = AiChatSessionEntity(
            id = UUID.randomUUID().toString(),
            studentId = verified.studentId,
            title = title,
            classLevel = classLevel,
            activeSubjectId = initialSubjectId,
            activeSubjectName = initialSubjectName,
            preferredLanguageCode = preferredLanguage.code,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        dao.insertSession(entity)
        return entity
    }

    suspend fun getSession(
        session: StudentSessionToken,
        studentId: String,
        chatSessionId: String
    ): AiChatSessionEntity? {
        val verified = guard.requireAuthorized(session, studentId)
        return dao.getSessionById(chatSessionId, verified.studentId)
    }

    suspend fun updateSession(
        session: StudentSessionToken,
        entity: AiChatSessionEntity
    ) {
        val verified = guard.requireAuthorized(session, entity.studentId)
        dao.updateSession(
            entity.copy(
                studentId = verified.studentId,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteSession(
        session: StudentSessionToken,
        studentId: String,
        chatSessionId: String
    ) {
        val verified = guard.requireAuthorized(session, studentId)
        dao.deleteSession(chatSessionId, verified.studentId)
    }

    suspend fun getConversationWindow(
        session: StudentSessionToken,
        studentId: String,
        chatSessionId: String,
        maxTurns: Int = 14
    ): List<AiTurn> {
        val verified = guard.requireAuthorized(session, studentId)
        val messages = dao.getMessagesOnce(chatSessionId, verified.studentId)
        return messages.takeLast(maxTurns).map { msg ->
            AiTurn(
                role = AiChatRole.fromKey(msg.role),
                content = msg.content,
                intent = StudyIntent.fromKey(msg.detectedIntentKey)
            )
        }
    }

    suspend fun saveUserMessage(
        session: StudentSessionToken,
        studentId: String,
        chatSessionId: String,
        content: String,
        language: AssistantLanguage
    ): AiChatMessageEntity {
        val verified = guard.requireAuthorized(session, studentId)
        val clean = guard.sanitizeTextInput(content, maxLength = 2000, fieldName = "message")
        val now = System.currentTimeMillis()
        val msg = AiChatMessageEntity(
            id = UUID.randomUUID().toString(),
            sessionId = chatSessionId,
            studentId = verified.studentId,
            role = AiChatRole.USER.key,
            content = clean,
            languageCode = language.code,
            detectedIntentKey = StudyIntent.GENERAL_STUDY.key,
            verificationStatusKey = VerificationStatus.VERIFIED_STUDENT_DATA.key,
            isSamplePlaceholder = false,
            createdAtMillis = now
        )
        dao.upsertMessage(msg)

        val currentSession = dao.getSessionById(chatSessionId, verified.studentId)
        if (currentSession != null) {
            val updatedTitle = if (!currentSession.hasCustomTitle &&
                (currentSession.title == "New Study Chat" || currentSession.title.endsWith("Study Chat"))
            ) {
                clean.take(42) + if (clean.length > 42) "…" else ""
            } else {
                currentSession.title
            }
            val preview = clean.replace("\n", " ").trim().take(90)
            dao.updateSession(
                currentSession.copy(
                    title = updatedTitle,
                    lastMessagePreview = preview,
                    messageCount = currentSession.messageCount + 1,
                    updatedAtMillis = now
                )
            )
        }
        return msg
    }

    suspend fun saveAssistantMessage(
        session: StudentSessionToken,
        studentId: String,
        chatSessionId: String,
        content: String,
        language: AssistantLanguage,
        detectedIntent: StudyIntent,
        verificationStatus: VerificationStatus,
        toolRecords: List<ToolExecutionRecord>,
        clarificationOptions: List<String>,
        isSamplePlaceholder: Boolean
    ): AiChatMessageEntity {
        val verified = guard.requireAuthorized(session, studentId)
        val now = System.currentTimeMillis()
        val msg = AiChatMessageEntity(
            id = UUID.randomUUID().toString(),
            sessionId = chatSessionId,
            studentId = verified.studentId,
            role = AiChatRole.ASSISTANT.key,
            content = content,
            languageCode = language.code,
            detectedIntentKey = detectedIntent.key,
            verificationStatusKey = verificationStatus.key,
            toolRecordsJson = serializeToolRecords(toolRecords),
            clarificationOptions = clarificationOptions,
            isSamplePlaceholder = isSamplePlaceholder,
            createdAtMillis = now
        )
        dao.upsertMessage(msg)

        val currentSession = dao.getSessionById(chatSessionId, verified.studentId)
        if (currentSession != null) {
            val cleanedPreview = content
                .lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotBlank() && !it.startsWith("[Sample") && !it.startsWith("[सैंपल") }
                .orEmpty()
                .ifBlank { content.replace("\n", " ").trim() }
                .take(90)
            dao.updateSession(
                currentSession.copy(
                    lastMessagePreview = cleanedPreview,
                    messageCount = currentSession.messageCount + 1,
                    updatedAtMillis = now
                )
            )
        }
        return msg
    }

    suspend fun setSessionSaved(
        session: StudentSessionToken,
        studentId: String,
        chatSessionId: String,
        saved: Boolean,
        customTitle: String? = null
    ): AiChatSessionEntity? {
        val verified = guard.requireAuthorized(session, studentId)
        val existing = dao.getSessionById(chatSessionId, verified.studentId) ?: return null
        val cleanTitle = customTitle?.takeIf { it.isNotBlank() }?.let {
            guard.sanitizeTextInput(it, maxLength = 80, fieldName = "chatTitle")
        }
        val now = System.currentTimeMillis()
        val updated = existing.copy(
            title = cleanTitle ?: existing.title,
            hasCustomTitle = if (cleanTitle != null) true else existing.hasCustomTitle,
            isSaved = saved,
            savedAtMillis = if (saved) (existing.savedAtMillis ?: now) else null,
            updatedAtMillis = now
        )
        dao.updateSession(updated)
        return updated
    }

    suspend fun renameSession(
        session: StudentSessionToken,
        studentId: String,
        chatSessionId: String,
        newTitle: String
    ): AiChatSessionEntity? {
        val verified = guard.requireAuthorized(session, studentId)
        val cleanTitle = guard.sanitizeTextInput(newTitle, maxLength = 80, fieldName = "chatTitle")
        val existing = dao.getSessionById(chatSessionId, verified.studentId) ?: return null
        val updated = existing.copy(
            title = cleanTitle,
            hasCustomTitle = true,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.updateSession(updated)
        return updated
    }

    suspend fun getMessagesForExport(
        session: StudentSessionToken,
        studentId: String,
        chatSessionId: String
    ): List<AiChatMessageEntity> {
        val verified = guard.requireAuthorized(session, studentId)
        return dao.getMessagesOnce(chatSessionId, verified.studentId)
    }

    suspend fun clearAllForStudent(
        session: StudentSessionToken,
        studentId: String
    ) {
        val verified = guard.requireAuthorized(session, studentId)
        dao.clearMessagesForStudent(verified.studentId)
        dao.clearSessionsForStudent(verified.studentId)
    }

    private fun AiChatMessageEntity.toUiModel(): AiChatMessageUi = AiChatMessageUi(
        id = id,
        sessionId = sessionId,
        role = AiChatRole.fromKey(role),
        content = content,
        language = AssistantLanguage.fromCode(languageCode),
        detectedIntent = StudyIntent.fromKey(detectedIntentKey),
        verificationStatus = VerificationStatus.fromKey(verificationStatusKey),
        toolRecords = deserializeToolRecords(toolRecordsJson),
        clarificationOptions = clarificationOptions,
        isSamplePlaceholder = isSamplePlaceholder,
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun serializeToolRecords(records: List<ToolExecutionRecord>): String {
            val arr = JSONArray()
            records.forEach { rec ->
                arr.put(
                    JSONObject().apply {
                        put("toolName", rec.toolName)
                        put("displayTitle", rec.displayTitle)
                        put("success", rec.success)
                        put("summary", rec.summary)
                    }
                )
            }
            return arr.toString()
        }

        fun deserializeToolRecords(raw: String): List<ToolExecutionRecord> {
            if (raw.isBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        add(
                            ToolExecutionRecord(
                                toolName = obj.optString("toolName"),
                                displayTitle = obj.optString("displayTitle"),
                                success = obj.optBoolean("success", true),
                                summary = obj.optString("summary")
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
