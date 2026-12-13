package com.example.ai.tools

import com.example.ai.model.StudyToolDescriptor
import com.example.ai.model.ToolInvocationResult
import com.example.ai.model.ToolScope
import com.example.ai.model.VerificationStatus
import com.example.ai.security.AuthorizationException
import com.example.ai.security.StudentAuthorizationGuard
import com.example.ai.security.StudentSessionToken
import com.example.ai.security.ToolValidationException
import com.example.domain.StudyDate
import kotlinx.coroutines.CancellationException

interface StudyTool {
    val name: String
    val displayTitle: String
    val description: String
    val requiredScope: ToolScope
    val parametersDescription: String

    suspend fun execute(
        session: StudentSessionToken,
        targetStudentId: String,
        gateway: AuthorizedStudyDataGateway,
        guard: StudentAuthorizationGuard,
        arguments: Map<String, String>
    ): ToolInvocationResult
}

/**
 * Extensible tool registry enforcing allowlisted tools, authorization scopes,
 * and strict argument validation before executing any action.
 */
class StudyToolRegistry(
    private val gateway: AuthorizedStudyDataGateway,
    private val guard: StudentAuthorizationGuard,
    tools: List<StudyTool> = defaultTools()
) {
    private val toolMap: Map<String, StudyTool> = tools.associateBy { it.name }

    fun descriptors(): List<StudyToolDescriptor> = toolMap.values.map { tool ->
        StudyToolDescriptor(
            name = tool.name,
            description = tool.description,
            requiredScope = tool.requiredScope,
            parametersDescription = tool.parametersDescription
        )
    }

    suspend fun invokeValidated(
        session: StudentSessionToken?,
        targetStudentId: String,
        toolName: String,
        arguments: Map<String, String>
    ): ToolInvocationResult {
        val tool = toolMap[toolName]
        if (tool == null) {
            guard.recordAudit(targetStudentId, toolName, false, "Unknown tool rejected")
            return ToolInvocationResult(
                toolName = toolName,
                displayTitle = "Unsupported Action",
                success = false,
                summary = "Action '$toolName' is not in the authorized study tool allowlist."
            )
        }

        return try {
            val verified = guard.requireAuthorized(session, targetStudentId, tool.requiredScope)
            val result = tool.execute(verified, targetStudentId, gateway, guard, arguments)
            guard.recordAudit(verified.studentId, tool.name, result.success, result.summary)
            result
        } catch (ce: CancellationException) {
            throw ce
        } catch (authErr: AuthorizationException) {
            guard.recordAudit(targetStudentId, tool.name, false, authErr.message ?: "Unauthorized")
            ToolInvocationResult(
                toolName = tool.name,
                displayTitle = tool.displayTitle,
                success = false,
                summary = authErr.message ?: "Not authorized to run this action."
            )
        } catch (valErr: ToolValidationException) {
            guard.recordAudit(targetStudentId, tool.name, false, valErr.message ?: "Validation failed")
            ToolInvocationResult(
                toolName = tool.name,
                displayTitle = tool.displayTitle,
                success = false,
                summary = valErr.message ?: "Invalid tool parameters."
            )
        } catch (t: Throwable) {
            guard.recordAudit(targetStudentId, tool.name, false, "Execution error: ${t.javaClass.simpleName}")
            ToolInvocationResult(
                toolName = tool.name,
                displayTitle = tool.displayTitle,
                success = false,
                summary = t.localizedMessage ?: "Could not complete action."
            )
        }
    }

    companion object {
        fun defaultTools(): List<StudyTool> = listOf(
            GetStudentProgressTool(),
            SearchEducationalResourcesTool(),
            CreateStudyPlanTool(),
            GenerateQuizTool(),
            ManageReminderTool()
        )
    }
}

class GetStudentProgressTool : StudyTool {
    override val name = "get_student_progress"
    override val displayTitle = "Checked Student Progress"
    override val description = "Retrieves the authorized student's streak, homework completion, chapter progress, and upcoming exams."
    override val requiredScope = ToolScope.READ_PROGRESS
    override val parametersDescription = "none"

    override suspend fun execute(
        session: StudentSessionToken,
        targetStudentId: String,
        gateway: AuthorizedStudyDataGateway,
        guard: StudentAuthorizationGuard,
        arguments: Map<String, String>
    ): ToolInvocationResult {
        val snap = gateway.getProgressSnapshot(session, targetStudentId)
        val completionText = snap.homeworkCompletionPercent?.let { "$it%" } ?: "No homework yet"
        val examSummary = snap.upcomingExams.firstOrNull()?.let {
            val subName = snap.subjectNamesById[it.subjectId] ?: it.subjectId
            "${it.title} ($subName on ${it.examDate})"
        } ?: "No upcoming exams scheduled"

        return ToolInvocationResult(
            toolName = name,
            displayTitle = displayTitle,
            success = true,
            summary = "Class ${snap.classLevel} · Streak ${snap.currentStreakDays}d · Homework $completionText (${snap.pendingHomeworkCount} pending) · Next exam: $examSummary",
            structuredData = mapOf(
                "classLevel" to snap.classLevel.toString(),
                "currentStreakDays" to snap.currentStreakDays.toString(),
                "longestStreakDays" to snap.longestStreakDays.toString(),
                "practicedToday" to snap.practicedToday.toString(),
                "totalPracticeSessions" to snap.totalPracticeSessions.toString(),
                "pendingHomeworkCount" to snap.pendingHomeworkCount.toString(),
                "overdueHomeworkCount" to snap.overdueHomeworkCount.toString(),
                "dueTodayHomeworkCount" to snap.dueTodayHomeworkCount.toString(),
                "homeworkCompletionPercent" to (snap.homeworkCompletionPercent?.toString() ?: "none"),
                "completedChaptersCount" to snap.completedChaptersCount.toString(),
                "inProgressChaptersCount" to snap.inProgressChaptersCount.toString(),
                "nextExam" to examSummary
            ),
            verificationStatus = VerificationStatus.VERIFIED_STUDENT_DATA
        )
    }
}

class SearchEducationalResourcesTool : StudyTool {
    override val name = "search_educational_resources"
    override val displayTitle = "Searched CBSE Syllabus & Notes"
    override val description = "Searches bundled CBSE Class 9/10 syllabus chapters, approved questions, and the student's private notes."
    override val requiredScope = ToolScope.READ_RESOURCES
    override val parametersDescription = "query (required), subjectId (optional)"

    override suspend fun execute(
        session: StudentSessionToken,
        targetStudentId: String,
        gateway: AuthorizedStudyDataGateway,
        guard: StudentAuthorizationGuard,
        arguments: Map<String, String>
    ): ToolInvocationResult {
        val query = arguments["query"].orEmpty()
        val subjectId = arguments["subjectId"]
        val result = gateway.searchEducationalResources(session, targetStudentId, query, subjectId)
        val notesCount = result.hits.count { it.sourceType == "STUDENT_NOTE" }
        val summary = if (result.hits.isEmpty()) {
            "No exact chapter or question bank match found in bundled CBSE resources for \"$query\"."
        } else {
            "Found ${result.verifiedChapters.size} CBSE chapter(s), ${result.verifiedQuestions.size} approved question(s), and $notesCount personal note(s)."
        }
        return ToolInvocationResult(
            toolName = name,
            displayTitle = displayTitle,
            success = true,
            summary = summary,
            structuredData = mapOf(
                "hitCount" to result.hits.size.toString(),
                "notesCount" to notesCount.toString(),
                "topMatchSubjectId" to (result.hits.firstOrNull()?.subjectId ?: ""),
                "topMatchSubjectName" to (result.hits.firstOrNull()?.subjectName ?: ""),
                "topNoteTitle" to (result.hits.firstOrNull { it.note != null }?.note?.title ?: "")
            ),
            chapters = result.verifiedChapters,
            questions = result.verifiedQuestions,
            verificationStatus = VerificationStatus.VERIFIED_CBSE_SYLLABUS
        )
    }
}

class CreateStudyPlanTool : StudyTool {
    override val name = "create_study_plan"
    override val displayTitle = "Built Revision Plan"
    override val description = "Creates a day-by-day study/revision schedule using upcoming exams and uncompleted chapters."
    override val requiredScope = ToolScope.WRITE_STUDY_PLAN
    override val parametersDescription = "subjectId (required), days (optional, 1-30)"

    override suspend fun execute(
        session: StudentSessionToken,
        targetStudentId: String,
        gateway: AuthorizedStudyDataGateway,
        guard: StudentAuthorizationGuard,
        arguments: Map<String, String>
    ): ToolInvocationResult {
        val subjectId = arguments["subjectId"].orEmpty()
        val days = arguments["days"]?.toIntOrNull() ?: 5
        val plan = gateway.buildStudyPlan(session, targetStudentId, subjectId, days)
        val formattedDays = plan.days.joinToString("\n") { day ->
            val chList = day.chapters.joinToString(", ") { "${it.order}. ${it.title}" }
            "• ${day.date.toDisplayString()}: $chList"
        }
        val summary = if (plan.days.isNotEmpty()) {
            "${plan.subjectName}: ${plan.days.size}-day revision schedule ready (${plan.days.sumOf { it.chapters.size }} chapters)."
        } else {
            plan.note ?: "${plan.subjectName}: no pending chapters to schedule."
        }
        return ToolInvocationResult(
            toolName = name,
            displayTitle = displayTitle,
            success = true,
            summary = summary,
            structuredData = mapOf(
                "subjectId" to plan.subjectId,
                "subjectName" to plan.subjectName,
                "examTitle" to (plan.examTitle ?: ""),
                "examDate" to (plan.examDate ?: ""),
                "formattedPlan" to formattedDays,
                "planNote" to (plan.note ?: "")
            ),
            chapters = plan.days.flatMap { it.chapters } + plan.unscheduledRemaining,
            verificationStatus = VerificationStatus.VERIFIED_STUDENT_DATA
        )
    }
}

class GenerateQuizTool : StudyTool {
    override val name = "generate_quiz"
    override val displayTitle = "Prepared Practice Quiz"
    override val description = "Generates practice quiz questions from the verified CBSE bank and the student's custom questions."
    override val requiredScope = ToolScope.WRITE_QUIZ
    override val parametersDescription = "subjectId (required), chapterId (optional), count (optional, 1-5)"

    override suspend fun execute(
        session: StudentSessionToken,
        targetStudentId: String,
        gateway: AuthorizedStudyDataGateway,
        guard: StudentAuthorizationGuard,
        arguments: Map<String, String>
    ): ToolInvocationResult {
        val subjectId = arguments["subjectId"].orEmpty()
        val chapterId = arguments["chapterId"]
        val count = (arguments["count"]?.toIntOrNull() ?: 3).coerceIn(1, 5)
        val questions = gateway.getPracticeQuizQuestions(session, targetStudentId, subjectId, chapterId, count)
        val summary = if (questions.isEmpty()) {
            "No bundled practice questions exist for this subject yet."
        } else {
            "Prepared ${questions.size} verified practice question(s)."
        }
        return ToolInvocationResult(
            toolName = name,
            displayTitle = displayTitle,
            success = true,
            summary = summary,
            questions = questions,
            verificationStatus = VerificationStatus.VERIFIED_CBSE_SYLLABUS
        )
    }
}

class ManageReminderTool : StudyTool {
    override val name = "manage_reminder"
    override val displayTitle = "Managed Homework Reminder"
    override val description = "Lists pending homework reminders or creates a validated homework reminder for the student."
    override val requiredScope = ToolScope.WRITE_REMINDER
    override val parametersDescription = "action ('list' or 'create'), subjectId (required for create), title (required for create), dueDate (YYYY-MM-DD, optional)"

    override suspend fun execute(
        session: StudentSessionToken,
        targetStudentId: String,
        gateway: AuthorizedStudyDataGateway,
        guard: StudentAuthorizationGuard,
        arguments: Map<String, String>
    ): ToolInvocationResult {
        val action = guard.sanitizeTextInput(arguments["action"] ?: "list", maxLength = 20, fieldName = "action").lowercase()
        return when (action) {
            "list" -> {
                val pending = gateway.listPendingReminders(session, targetStudentId, arguments["subjectId"])
                val lines = pending.take(6).joinToString("\n") { item ->
                    "• ${item.title} (Due: ${item.dueDate})"
                }
                ToolInvocationResult(
                    toolName = name,
                    displayTitle = "Listed Homework Reminders",
                    success = true,
                    summary = if (pending.isEmpty()) "No pending homework reminders." else "${pending.size} pending homework reminder(s).",
                    structuredData = mapOf(
                        "count" to pending.size.toString(),
                        "formattedList" to lines
                    ),
                    verificationStatus = VerificationStatus.VERIFIED_STUDENT_DATA
                )
            }
            "create" -> {
                val subjectId = arguments["subjectId"].orEmpty()
                val title = arguments["title"].orEmpty()
                val dueDate = arguments["dueDate"]?.takeIf { it.isNotBlank() }
                    ?: StudyDate.today().plusDays(1).toIsoString()
                val description = arguments["description"].orEmpty()
                val created = gateway.createHomeworkReminder(
                    session = session,
                    targetStudentId = targetStudentId,
                    subjectId = subjectId,
                    title = title,
                    description = description,
                    dueDateIso = dueDate
                )
                ToolInvocationResult(
                    toolName = name,
                    displayTitle = "Saved Homework Reminder",
                    success = true,
                    summary = "Scheduled reminder \"${created.title}\" for ${created.dueDate}.",
                    structuredData = mapOf(
                        "homeworkId" to created.id,
                        "title" to created.title,
                        "dueDate" to created.dueDate,
                        "subjectId" to created.subjectId
                    ),
                    verificationStatus = VerificationStatus.VERIFIED_STUDENT_DATA
                )
            }
            else -> throw ToolValidationException("Unsupported reminder action '$action'. Use 'list' or 'create'.")
        }
    }
}
