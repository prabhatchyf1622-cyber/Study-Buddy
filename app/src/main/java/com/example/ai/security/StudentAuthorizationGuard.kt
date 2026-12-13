package com.example.ai.security

import com.example.ai.model.ToolScope
import com.example.data.model.UserProfile
import com.example.domain.StudyDate

class AuthorizationException(message: String) : SecurityException(message)

class ToolValidationException(message: String) : IllegalArgumentException(message)

data class StudentSessionToken(
    val studentId: String,
    val classLevel: Int,
    val isAuthenticated: Boolean,
    val allowedSubjectIds: Set<String>,
    val grantedScopes: Set<ToolScope>,
    val issuedAtMillis: Long = System.currentTimeMillis()
) {
    fun hasScope(scope: ToolScope): Boolean = isAuthenticated && scope in grantedScopes
}

data class ToolAuditEntry(
    val timestampMillis: Long,
    val studentId: String,
    val toolName: String,
    val allowed: Boolean,
    val reason: String
)

/**
 * Enforces student session authorization and validates all AI-requested parameters
 * before any read or write touches student data. Never permits raw database queries.
 */
class StudentAuthorizationGuard {

    private val auditLock = Any()
    private val auditTrail = ArrayDeque<ToolAuditEntry>(MAX_AUDIT_ENTRIES)

    fun issueAuthorizedSession(
        profile: UserProfile?,
        activeSubjectIds: Set<String>,
        isLockedOut: Boolean = false
    ): StudentSessionToken? {
        if (profile == null || profile.id.isBlank() || isLockedOut) return null
        val allowed = (profile.selectedSubjectIds + activeSubjectIds).toSet()
        return StudentSessionToken(
            studentId = profile.id,
            classLevel = profile.classLevel.toInt().coerceIn(9, 10),
            isAuthenticated = true,
            allowedSubjectIds = allowed,
            grantedScopes = ToolScope.entries.toSet()
        )
    }

    fun requireAuthorized(
        session: StudentSessionToken?,
        targetStudentId: String,
        requiredScope: ToolScope? = null
    ): StudentSessionToken {
        if (session == null || !session.isAuthenticated || session.studentId.isBlank()) {
            recordAudit(targetStudentId, requiredScope?.name ?: "SESSION", false, "Unauthenticated session")
            throw AuthorizationException("Student session is not authorized. Please unlock or finish setup first.")
        }
        if (targetStudentId.isBlank() || session.studentId != targetStudentId) {
            recordAudit(targetStudentId, requiredScope?.name ?: "SESSION", false, "Cross-student access denied")
            throw AuthorizationException("Access denied: cannot access another student's private data.")
        }
        if (requiredScope != null && !session.hasScope(requiredScope)) {
            recordAudit(session.studentId, requiredScope.name, false, "Missing required scope ${requiredScope.name}")
            throw AuthorizationException("Permission denied for action: ${requiredScope.name}.")
        }
        return session
    }

    fun requireValidSubjectAccess(
        session: StudentSessionToken,
        subjectId: String
    ): String {
        val clean = sanitizeTextInput(subjectId, maxLength = 64, fieldName = "subjectId")
        if (session.allowedSubjectIds.isNotEmpty() && clean !in session.allowedSubjectIds) {
            throw ToolValidationException("Subject '$clean' is not in your enrolled study shelf.")
        }
        return clean
    }

    fun sanitizeTextInput(
        raw: String,
        maxLength: Int,
        fieldName: String,
        allowEmpty: Boolean = false
    ): String {
        val trimmed = raw.trim()
        if (!allowEmpty && trimmed.isEmpty()) {
            throw ToolValidationException("$fieldName cannot be empty.")
        }
        if (trimmed.length > maxLength) {
            throw ToolValidationException("$fieldName exceeds maximum allowed length ($maxLength).")
        }
        if (containsDangerousQueryPattern(trimmed)) {
            throw ToolValidationException("$fieldName contains disallowed query or control syntax.")
        }
        return trimmed
    }

    fun validateIsoDate(raw: String, fieldName: String = "dueDate"): String {
        val clean = sanitizeTextInput(raw, maxLength = 10, fieldName = fieldName)
        if (StudyDate.parse(clean) == null) {
            throw ToolValidationException("Invalid $fieldName '$clean'. Expected YYYY-MM-DD.")
        }
        return clean
    }

    fun recordAudit(
        studentId: String,
        toolName: String,
        allowed: Boolean,
        reason: String
    ) {
        synchronized(auditLock) {
            if (auditTrail.size >= MAX_AUDIT_ENTRIES) {
                auditTrail.removeFirst()
            }
            auditTrail.addLast(
                ToolAuditEntry(
                    timestampMillis = System.currentTimeMillis(),
                    studentId = studentId.ifBlank { "anonymous" },
                    toolName = toolName,
                    allowed = allowed,
                    reason = reason.take(120)
                )
            )
        }
    }

    fun recentAuditEntries(): List<ToolAuditEntry> = synchronized(auditLock) {
        auditTrail.toList()
    }

    private fun containsDangerousQueryPattern(value: String): Boolean {
        val upper = value.uppercase()
        return SQL_INJECTION_PATTERNS.any { pattern -> pattern.containsMatchIn(upper) }
    }

    companion object {
        private const val MAX_AUDIT_ENTRIES = 50
        private val SQL_INJECTION_PATTERNS = listOf(
            Regex("""\b(DROP|ALTER|TRUNCATE)\s+(TABLE|DATABASE)\b"""),
            Regex("""\bDELETE\s+FROM\b"""),
            Regex("""\bUNION\s+SELECT\b"""),
            Regex("""\bSELECT\s+\*\s+FROM\b"""),
            Regex(""";\s*(SELECT|INSERT|UPDATE|DELETE|DROP)\b""")
        )
    }
}
