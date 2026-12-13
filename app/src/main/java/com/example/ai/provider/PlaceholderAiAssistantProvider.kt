package com.example.ai.provider

import com.example.ai.model.AiAssistantProvider
import com.example.ai.model.AiChatRole
import com.example.ai.model.AiCompletionRequest
import com.example.ai.model.AiStreamChunk
import com.example.ai.model.AssistantLanguage
import com.example.ai.model.StudyIntent
import com.example.ai.model.ToolExecutionRecord
import com.example.ai.model.ToolInvocationRequest
import com.example.ai.model.ToolInvocationResult
import com.example.ai.model.VerificationStatus
import com.example.data.model.BundledChapter
import com.example.data.model.BundledQuestion
import com.example.data.model.QuestionType
import com.example.domain.StudyDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Sample / Placeholder AI provider used when Firebase AI Logic is not enabled.
 * Routed behind [AiAssistantProvider] so live Gemini AI Logic can replace it cleanly
 * without changing ViewModel, UI, Tools, or Database layers.
 *
 * All responses are clearly labeled as sample responses and still execute real,
 * validated tools over the student's authorized local data and bundled CBSE syllabus.
 */
class PlaceholderAiAssistantProvider(
    private val chunkDelayMs: Long = 18L
) : AiAssistantProvider {

    override val providerName: String = "Sample Mode (Firebase Required for Live Gemini)"
    override val isLiveCloudBackend: Boolean = false

    override fun streamReply(request: AiCompletionRequest): Flow<AiStreamChunk> = flow {
        val rawInput = request.userMessage.trim()
        val language = detectLanguage(rawInput, request.preferredLanguage, request.sessionContext.preferredLanguage)
        val context = request.sessionContext
        val subjects = request.studentSummary.subjectNamesById
        val toolsUsed = mutableListOf<ToolExecutionRecord>()

        emit(AiStreamChunk.Thinking(thinkingLabel(language)))

        // Resolve whether the user is answering a prior clarification question
        val combinedMessage = if (!context.pendingClarificationTopic.isNullOrBlank() &&
            looksLikeShortClarificationReply(rawInput, subjects)
        ) {
            "${context.pendingClarificationTopic} $rawInput"
        } else {
            rawInput
        }

        val resolvedSubject = matchSubject(combinedMessage, subjects)
            ?: context.activeSubjectId?.let { id ->
                subjects[id]?.let { name -> id to name }
            }

        val intent = classifyIntent(combinedMessage, request, resolvedSubject != null)

        var activeSubjectId = resolvedSubject?.first
        var activeSubjectName = resolvedSubject?.second
        var activeChapterId = context.activeChapterId
        var activeChapterTitle = context.activeChapterTitle
        var topicSummary = context.lastTopicSummary
        var pendingClarification: String? = null
        var clarificationOptions: List<String> = emptyList()
        var verificationStatus = VerificationStatus.SAMPLE_UNVERIFIED

        val replyText: String = when (intent) {
            StudyIntent.CLARIFICATION_NEEDED -> {
                pendingClarification = combinedMessage
                clarificationOptions = subjects.values.take(4).ifEmpty {
                    listOf("Mathematics", "Science", "Social Science", "English")
                }
                verificationStatus = VerificationStatus.SAMPLE_UNVERIFIED
                buildClarificationResponse(
                    rawQuery = rawInput,
                    classLevel = request.studentSummary.classLevel,
                    language = language,
                    options = clarificationOptions
                )
            }

            StudyIntent.PROGRESS_CHECK -> {
                emit(AiStreamChunk.ToolRunning("get_student_progress", toolRunningLabel(language, "progress")))
                val res = request.toolInvoker(ToolInvocationRequest("get_student_progress"))
                val rec = res.toRecord()
                toolsUsed += rec
                emit(AiStreamChunk.ToolFinished(rec))
                verificationStatus = if (res.success) VerificationStatus.VERIFIED_STUDENT_DATA else VerificationStatus.SAMPLE_UNVERIFIED
                buildProgressResponse(res, language)
            }

            StudyIntent.REMINDER_MANAGEMENT -> {
                val wantsCreate = isCreateReminderRequest(combinedMessage)
                if (wantsCreate) {
                    val targetSub = resolvedSubject ?: subjects.entries.firstOrNull()?.let { it.key to it.value }
                    if (targetSub == null) {
                        pendingClarification = combinedMessage
                        clarificationOptions = listOf("Mathematics", "Science", "English")
                        buildClarificationResponse(rawInput, request.studentSummary.classLevel, language, clarificationOptions)
                    } else {
                        activeSubjectId = targetSub.first
                        activeSubjectName = targetSub.second
                        val dueDate = parseDueDateFromMessage(combinedMessage)
                        val reminderTitle = extractReminderTitle(combinedMessage, activeChapterTitle, activeSubjectName)
                        emit(AiStreamChunk.ToolRunning("manage_reminder", toolRunningLabel(language, "reminder")))
                        val res = request.toolInvoker(
                            ToolInvocationRequest(
                                toolName = "manage_reminder",
                                arguments = mapOf(
                                    "action" to "create",
                                    "subjectId" to targetSub.first,
                                    "title" to reminderTitle,
                                    "dueDate" to dueDate,
                                    "description" to "Created via Study Buddy AI Assistant"
                                )
                            )
                        )
                        val rec = res.toRecord()
                        toolsUsed += rec
                        emit(AiStreamChunk.ToolFinished(rec))
                        verificationStatus = if (res.success) VerificationStatus.VERIFIED_STUDENT_DATA else VerificationStatus.SAMPLE_UNVERIFIED
                        buildReminderCreatedResponse(res, targetSub.second, language)
                    }
                } else {
                    emit(AiStreamChunk.ToolRunning("manage_reminder", toolRunningLabel(language, "reminder")))
                    val res = request.toolInvoker(
                        ToolInvocationRequest(
                            toolName = "manage_reminder",
                            arguments = buildMap {
                                put("action", "list")
                                activeSubjectId?.let { put("subjectId", it) }
                            }
                        )
                    )
                    val rec = res.toRecord()
                    toolsUsed += rec
                    emit(AiStreamChunk.ToolFinished(rec))
                    verificationStatus = if (res.success) VerificationStatus.VERIFIED_STUDENT_DATA else VerificationStatus.SAMPLE_UNVERIFIED
                    buildReminderListResponse(res, language)
                }
            }

            StudyIntent.STUDY_PLAN -> {
                val targetSub = resolvedSubject
                if (targetSub == null) {
                    pendingClarification = combinedMessage
                    clarificationOptions = subjects.values.take(4).toList()
                    buildClarificationResponse(rawInput, request.studentSummary.classLevel, language, clarificationOptions)
                } else {
                    activeSubjectId = targetSub.first
                    activeSubjectName = targetSub.second
                    val days = extractDayCount(combinedMessage) ?: 5
                    emit(AiStreamChunk.ToolRunning("create_study_plan", toolRunningLabel(language, "plan")))
                    val res = request.toolInvoker(
                        ToolInvocationRequest(
                            toolName = "create_study_plan",
                            arguments = mapOf(
                                "subjectId" to targetSub.first,
                                "days" to days.toString()
                            )
                        )
                    )
                    val rec = res.toRecord()
                    toolsUsed += rec
                    emit(AiStreamChunk.ToolFinished(rec))
                    verificationStatus = if (res.success) VerificationStatus.VERIFIED_STUDENT_DATA else VerificationStatus.SAMPLE_UNVERIFIED
                    buildStudyPlanResponse(res, targetSub.second, request.studentSummary.classLevel, language)
                }
            }

            StudyIntent.QUIZ_GENERATION -> {
                val targetSub = resolvedSubject
                if (targetSub == null) {
                    pendingClarification = combinedMessage
                    clarificationOptions = subjects.values.take(4).toList()
                    buildClarificationResponse(rawInput, request.studentSummary.classLevel, language, clarificationOptions)
                } else {
                    activeSubjectId = targetSub.first
                    activeSubjectName = targetSub.second
                    emit(AiStreamChunk.ToolRunning("generate_quiz", toolRunningLabel(language, "quiz")))
                    val res = request.toolInvoker(
                        ToolInvocationRequest(
                            toolName = "generate_quiz",
                            arguments = buildMap {
                                put("subjectId", targetSub.first)
                                activeChapterId?.let { put("chapterId", it) }
                                put("count", "3")
                            }
                        )
                    )
                    val rec = res.toRecord()
                    toolsUsed += rec
                    emit(AiStreamChunk.ToolFinished(rec))
                    verificationStatus = if (res.questions.isNotEmpty()) VerificationStatus.VERIFIED_CBSE_SYLLABUS else VerificationStatus.SAMPLE_UNVERIFIED
                    buildQuizResponse(res, targetSub.second, request.studentSummary.classLevel, language)
                }
            }

            StudyIntent.FOLLOW_UP -> {
                val followUpQuery = buildString {
                    activeChapterTitle?.let { append(it).append(" ") }
                    activeSubjectName?.let { append(it).append(" ") }
                    append(combinedMessage)
                }.trim()
                emit(AiStreamChunk.ToolRunning("search_educational_resources", toolRunningLabel(language, "search")))
                val searchRes = request.toolInvoker(
                    ToolInvocationRequest(
                        toolName = "search_educational_resources",
                        arguments = buildMap {
                            put("query", followUpQuery.ifEmpty { "revision" })
                            activeSubjectId?.let { put("subjectId", it) }
                        }
                    )
                )
                val rec = searchRes.toRecord()
                toolsUsed += rec
                emit(AiStreamChunk.ToolFinished(rec))
                val topCh = searchRes.chapters.firstOrNull()
                if (topCh != null) {
                    activeChapterId = topCh.chapterId
                    activeChapterTitle = topCh.title
                }
                verificationStatus = if (searchRes.chapters.isNotEmpty() || searchRes.questions.isNotEmpty()) {
                    VerificationStatus.VERIFIED_CBSE_SYLLABUS
                } else {
                    VerificationStatus.UNCERTAIN_NEEDS_CHECK
                }
                buildFollowUpResponse(
                    userMessage = rawInput,
                    classLevel = request.studentSummary.classLevel,
                    subjectName = activeSubjectName,
                    chapter = topCh,
                    previousTopic = topicSummary ?: activeChapterTitle,
                    history = request.history,
                    searchResult = searchRes,
                    language = language
                )
            }

            StudyIntent.CONCEPT_EXPLANATION,
            StudyIntent.SYLLABUS_LOOKUP,
            StudyIntent.GENERAL_STUDY -> {
                emit(AiStreamChunk.ToolRunning("search_educational_resources", toolRunningLabel(language, "search")))
                val searchQuery = buildString {
                    append(combinedMessage)
                    if (activeChapterTitle != null && combinedMessage.length < 25) {
                        append(" ").append(activeChapterTitle)
                    }
                }
                val searchRes = request.toolInvoker(
                    ToolInvocationRequest(
                        toolName = "search_educational_resources",
                        arguments = buildMap {
                            put("query", searchQuery)
                            resolvedSubject?.first?.let { put("subjectId", it) }
                        }
                    )
                )
                val rec = searchRes.toRecord()
                toolsUsed += rec
                emit(AiStreamChunk.ToolFinished(rec))

                val topChapter = searchRes.chapters.firstOrNull()
                if (topChapter != null) {
                    activeChapterId = topChapter.chapterId
                    activeChapterTitle = topChapter.title
                    topicSummary = topChapter.title
                } else if (resolvedSubject != null) {
                    topicSummary = combinedMessage.take(80)
                }
                val topSubId = searchRes.structuredData["topMatchSubjectId"]?.takeIf { it.isNotBlank() }
                val topSubName = searchRes.structuredData["topMatchSubjectName"]?.takeIf { it.isNotBlank() }
                if (activeSubjectId == null && topSubId != null) {
                    activeSubjectId = topSubId
                    activeSubjectName = topSubName
                }

                verificationStatus = if (topChapter != null || searchRes.questions.isNotEmpty()) {
                    VerificationStatus.VERIFIED_CBSE_SYLLABUS
                } else {
                    VerificationStatus.UNCERTAIN_NEEDS_CHECK
                }

                buildEducationalResponse(
                    query = rawInput,
                    classLevel = request.studentSummary.classLevel,
                    subjectName = activeSubjectName,
                    chapter = topChapter,
                    searchResult = searchRes,
                    language = language
                )
            }
        }

        // Stream in readable chunks so UI streaming & cancellation behave cleanly
        val words = replyText.split(Regex("(?<=\\s)"))
        val chunkBuilder = StringBuilder()
        for (word in words) {
            chunkBuilder.append(word)
            if (chunkBuilder.length >= 18) {
                emit(AiStreamChunk.TextDelta(chunkBuilder.toString()))
                chunkBuilder.clear()
                if (chunkDelayMs > 0L) delay(chunkDelayMs)
            }
        }
        if (chunkBuilder.isNotEmpty()) {
            emit(AiStreamChunk.TextDelta(chunkBuilder.toString()))
        }

        emit(
            AiStreamChunk.Completed(
                finalText = replyText,
                detectedIntent = intent,
                verificationStatus = verificationStatus,
                language = language,
                updatedSubjectId = activeSubjectId,
                updatedSubjectName = activeSubjectName,
                updatedChapterId = activeChapterId,
                updatedChapterTitle = activeChapterTitle,
                updatedTopicSummary = topicSummary ?: activeChapterTitle,
                pendingClarificationTopic = pendingClarification,
                clarificationOptions = clarificationOptions,
                toolRecords = toolsUsed,
                isSamplePlaceholder = true
            )
        )
    }

    private fun detectLanguage(
        text: String,
        explicitPreferred: AssistantLanguage,
        sessionPreferred: AssistantLanguage
    ): AssistantLanguage {
        if (explicitPreferred != AssistantLanguage.AUTO) return explicitPreferred
        val lower = text.lowercase()
        if (lower.contains("in hindi") || lower.contains("hindi me") || lower.contains("hindi mein") || lower.contains("हिंदी में")) {
            return if (text.any { it in '\u0900'..'\u097F' }) AssistantLanguage.HINDI else AssistantLanguage.HINGLISH
        }
        if (lower.contains("hinglish")) return AssistantLanguage.HINGLISH
        if (lower.contains("in english")) return AssistantLanguage.ENGLISH
        if (text.any { it in '\u0900'..'\u097F' }) return AssistantLanguage.HINDI
        val hinglishHits = HINGLISH_MARKERS.count { marker ->
            Regex("""\b${Regex.escape(marker)}\b""").containsMatchIn(lower)
        }
        if (hinglishHits >= 1) return AssistantLanguage.HINGLISH
        return if (sessionPreferred != AssistantLanguage.AUTO) sessionPreferred else AssistantLanguage.ENGLISH
    }

    private fun looksLikeShortClarificationReply(
        input: String,
        subjects: Map<String, String>
    ): Boolean {
        val clean = input.trim()
        if (clean.length > 40) return false
        return matchSubject(clean, subjects) != null ||
            clean.split(Regex("\\s+")).size <= 3
    }

    private fun matchSubject(text: String, subjects: Map<String, String>): Pair<String, String>? {
        val lower = text.lowercase()
        subjects.entries.forEach { (id, name) ->
            val n = name.lowercase()
            if (n in lower || id.lowercase() in lower) return id to name
            if (n.startsWith("math") && ("math" in lower || "ganit" in lower || "maths" in lower)) return id to name
            if (n.startsWith("sci") && ("science" in lower || "vigyan" in lower || "physics" in lower || "chem" in lower || "bio" in lower)) return id to name
            if (n.startsWith("soc") && ("social" in lower || "sst" in lower || "history" in lower || "civics" in lower || "geo" in lower)) return id to name
            if (n.startsWith("eng") && "english" in lower) return id to name
            if (n.startsWith("hin") && ("hindi" in lower || "हिंदी" in lower)) return id to name
        }
        return null
    }

    private fun classifyIntent(
        text: String,
        request: AiCompletionRequest,
        hasResolvedSubject: Boolean
    ): StudyIntent {
        val lower = text.lowercase().trim()
        val words = lower.split(Regex("\\s+")).filter { it.isNotBlank() }

        val genericWords = AMBIGUOUS_STANDALONE + setOf("me", "it", "please", "sir", "madam", "tutor", "do", "karo", "yaar")
        val hasSpecificTopicTerm = words.any { it !in genericWords && it.length >= 3 }

        // Ambiguous short queries without enough context
        if (lower in AMBIGUOUS_STANDALONE ||
            (Regex("""^(explain|teach|help|samjhao|batao)\s+(chapter|ch|unit)\s*\d+$""").matches(lower) && !hasResolvedSubject) ||
            (!hasSpecificTopicTerm && !hasResolvedSubject && request.history.isEmpty() && !isProgressQuery(lower) && !isReminderQuery(lower))
        ) {
            return StudyIntent.CLARIFICATION_NEEDED
        }

        if (isProgressQuery(lower)) return StudyIntent.PROGRESS_CHECK
        if (isReminderQuery(lower)) return StudyIntent.REMINDER_MANAGEMENT
        if (isStudyPlanQuery(lower)) return StudyIntent.STUDY_PLAN
        if (isQuizQuery(lower)) return StudyIntent.QUIZ_GENERATION

        // Contextual follow-ups referring to prior turns
        val hasHistory = request.history.isNotEmpty() || request.sessionContext.activeChapterTitle != null
        val isFollowUpPhrase = FOLLOW_UP_PHRASES.any { it in lower } ||
            (words.size <= 5 && hasHistory && matchSubject(lower, request.studentSummary.subjectNamesById) == null &&
                listOf("it", "this", "that", "iska", "isko", "step", "example", "again", "more", "why", "kaise", "aur", "simple").any { it in lower })
        if (hasHistory && isFollowUpPhrase) {
            return StudyIntent.FOLLOW_UP
        }

        if ("syllabus" in lower || "chapters" in lower || "chapter list" in lower) {
            return StudyIntent.SYLLABUS_LOOKUP
        }

        return StudyIntent.CONCEPT_EXPLANATION
    }

    private fun isProgressQuery(lower: String): Boolean = listOf(
        "progress", "streak", "how am i doing", "score", "marks", "mera progress",
        "kitna hua", "stats", "pending work", "प्रोग्रेस", "प्रगति", "स्ट्रीक"
    ).any { it in lower }

    private fun isReminderQuery(lower: String): Boolean = listOf(
        "remind", "reminder", "homework", "due", "task", "kal ka", "yaad dilao",
        "list homework", "रिमाइंडर", "होमवर्क", "याद दिला"
    ).any { it in lower }

    private fun isCreateReminderRequest(lower: String): Boolean = listOf(
        "remind me", "set a reminder", "set reminder", "add homework", "create reminder",
        "add reminder", "yaad dilao", "reminder set", "homework add", "याद दिला", "रिमाइंडर सेट"
    ).any { it in lower }

    private fun isStudyPlanQuery(lower: String): Boolean = listOf(
        "study plan", "revision plan", "schedule", "time table", "prepare for",
        "exam prep", "plan banao", "tayari", "प्लान", "रिवीज़न", "तैयारी"
    ).any { it in lower }

    private fun isQuizQuery(lower: String): Boolean = listOf(
        "quiz", "practice question", "test me", "mcq", "sample question",
        "prashn", "sawal", "क्विज़", "अभ्यास प्रश्न", "टेस्ट"
    ).any { it in lower }

    private fun extractDayCount(text: String): Int? {
        val m = Regex("""(\d{1,2})\s*(days?|din)""", RegexOption.IGNORE_CASE).find(text)
        return m?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 30)
    }

    private fun parseDueDateFromMessage(text: String): String {
        val isoMatch = Regex("""\b(\d{4}-\d{2}-\d{2})\b""").find(text)?.groupValues?.getOrNull(1)
        if (isoMatch != null && StudyDate.parse(isoMatch) != null) return isoMatch
        val lower = text.lowercase()
        val today = StudyDate.today()
        return when {
            "today" in lower || "aaj" in lower -> today.toIsoString()
            "day after" in lower || "parso" in lower -> today.plusDays(2).toIsoString()
            "next week" in lower -> today.plusDays(7).toIsoString()
            else -> today.plusDays(1).toIsoString()
        }
    }

    private fun extractReminderTitle(text: String, activeChapter: String?, subjectName: String): String {
        val cleaned = text
            .replace(Regex("""^(please\s+)?(set\s+a?\s*reminder|remind\s+me\s+(to|about)?|add\s+(a\s+)?(homework|reminder)\s*(to|for)?)\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(tomorrow|today|kal|aaj)\b""", RegexOption.IGNORE_CASE), "")
            .trim()
        return when {
            cleaned.length >= 4 -> cleaned.take(120)
            !activeChapter.isNullOrBlank() -> "Revise $activeChapter ($subjectName)"
            else -> "Review $subjectName practice"
        }
    }

    private fun thinkingLabel(language: AssistantLanguage): String = when (language) {
        AssistantLanguage.HINDI -> "सोच रहा हूँ…"
        AssistantLanguage.HINGLISH -> "Soch raha hoon…"
        else -> "Thinking…"
    }

    private fun toolRunningLabel(language: AssistantLanguage, kind: String): String = when (language) {
        AssistantLanguage.HINDI -> when (kind) {
            "progress" -> "आपकी प्रगति देख रहा हूँ…"
            "plan" -> "रिवीज़न प्लान बना रहा हूँ…"
            "quiz" -> "अभ्यास प्रश्न तैयार कर रहा हूँ…"
            "reminder" -> "रिमाइंडर जांच/सेव कर रहा हूँ…"
            else -> "CBSE सिलेबस खोज रहा हूँ…"
        }
        AssistantLanguage.HINGLISH -> when (kind) {
            "progress" -> "Aapka progress check kar raha hoon…"
            "plan" -> "Revision plan bana raha hoon…"
            "quiz" -> "Practice quiz taiyar kar raha hoon…"
            "reminder" -> "Homework reminder check/save kar raha hoon…"
            else -> "CBSE syllabus search kar raha hoon…"
        }
        else -> when (kind) {
            "progress" -> "Checking your study progress…"
            "plan" -> "Building your revision plan…"
            "quiz" -> "Preparing verified practice questions…"
            "reminder" -> "Checking homework reminders…"
            else -> "Searching CBSE syllabus & notes…"
        }
    }

    private fun sampleHeader(language: AssistantLanguage): String = when (language) {
        AssistantLanguage.HINDI -> "[सैंपल मोड — लाइव Gemini AI के लिए Firebase आवश्यक है]"
        AssistantLanguage.HINGLISH -> "[Sample Mode — Live Gemini AI ke liye Firebase enable karna zaroori hai]"
        else -> "[Sample Mode — Live Gemini AI requires Firebase]"
    }

    private fun buildClarificationResponse(
        rawQuery: String,
        classLevel: Int,
        language: AssistantLanguage,
        options: List<String>
    ): String {
        val optsText = options.joinToString(", ")
        return when (language) {
            AssistantLanguage.HINDI -> """
                ${sampleHeader(language)}

                आपका प्रश्न ("$rawQuery") थोड़ा अस्पष्ट है। कृपया बताएं कि कक्षा $classLevel के किस विषय या अध्याय में मदद चाहिए?
                आप इनमें से चुन सकते हैं: $optsText
            """.trimIndent()

            AssistantLanguage.HINGLISH -> """
                ${sampleHeader(language)}

                Aapka sawal ("$rawQuery") thoda unclear hai. Class $classLevel ke kis subject ya chapter ke liye help chahiye?
                Neeche diye options mein se choose karein ya topic likhein: $optsText
            """.trimIndent()

            else -> """
                ${sampleHeader(language)}

                I want to give you the exact Class $classLevel help you need, so could you clarify which subject or chapter "$rawQuery" refers to?
                Pick a subject below or tell me the topic name: $optsText.
            """.trimIndent()
        }
    }

    private fun buildProgressResponse(res: ToolInvocationResult, language: AssistantLanguage): String {
        if (!res.success) return "${sampleHeader(language)}\n\n${res.summary}"
        val d = res.structuredData
        val streak = d["currentStreakDays"] ?: "0"
        val pendingHw = d["pendingHomeworkCount"] ?: "0"
        val overdueHw = d["overdueHomeworkCount"] ?: "0"
        val rawCompletion = d["homeworkCompletionPercent"]
        val completionLabel = if (rawCompletion.isNullOrBlank() || rawCompletion == "none") {
            if (language == AssistantLanguage.HINDI) "कोई कार्य नहीं" else "no tasks yet"
        } else {
            "$rawCompletion%"
        }
        val chaptersDone = d["completedChaptersCount"] ?: "0"
        val nextExam = d["nextExam"] ?: "None"
        return when (language) {
            AssistantLanguage.HINDI -> """
                ${sampleHeader(language)}

                आपकी सत्यापित अध्ययन प्रगति (कक्षा ${d["classLevel"]}):
                • अभ्यास स्ट्रीक: $streak दिन (आज अभ्यास: ${if (d["practicedToday"] == "true") "हाँ" else "अभी बाकी"})
                • होमवर्क: $pendingHw बाकी ($overdueHw समय-सीमा से आगे, पूर्णता: $completionLabel)
                • पूर्ण अध्याय: $chaptersDone
                • आगामी परीक्षा: $nextExam
            """.trimIndent()

            AssistantLanguage.HINGLISH -> """
                ${sampleHeader(language)}

                Yeh raha aapka verified study progress (Class ${d["classLevel"]}):
                • Practice Streak: $streak din (Aaj practice: ${if (d["practicedToday"] == "true") "Done" else "Abhi baaki"})
                • Homework: $pendingHw pending ($overdueHw overdue, completion: $completionLabel)
                • Completed Chapters: $chaptersDone
                • Next Exam: $nextExam

                Bataiye, kya main aapke liye ek study plan banaun ya pending homework dikhaun?
            """.trimIndent()

            else -> """
                ${sampleHeader(language)}

                Here is your verified study progress (Class ${d["classLevel"]}):
                • Practice Streak: $streak day(s) (Practiced today: ${if (d["practicedToday"] == "true") "Yes" else "Not yet"})
                • Homework: $pendingHw pending ($overdueHw overdue, completion: $completionLabel)
                • Chapters Completed: $chaptersDone
                • Next Exam: $nextExam

                Would you like me to build a revision plan or quiz you on an upcoming topic?
            """.trimIndent()
        }
    }

    private fun buildReminderCreatedResponse(res: ToolInvocationResult, subjectName: String, language: AssistantLanguage): String {
        if (!res.success) return "${sampleHeader(language)}\n\nCould not save reminder: ${res.summary}"
        val title = res.structuredData["title"].orEmpty()
        val due = res.structuredData["dueDate"].orEmpty()
        return when (language) {
            AssistantLanguage.HINDI -> """
                ${sampleHeader(language)}

                रिमाइंडर सेव हो गया है:
                • विषय: $subjectName
                • कार्य: $title
                • देय तिथि: $due
            """.trimIndent()

            AssistantLanguage.HINGLISH -> """
                ${sampleHeader(language)}

                Done! Aapka homework reminder save ho gaya hai:
                • Subject: $subjectName
                • Task: $title
                • Due Date: $due
            """.trimIndent()

            else -> """
                ${sampleHeader(language)}

                Saved your homework reminder:
                • Subject: $subjectName
                • Task: $title
                • Due Date: $due
            """.trimIndent()
        }
    }

    private fun buildReminderListResponse(res: ToolInvocationResult, language: AssistantLanguage): String {
        val listText = res.structuredData["formattedList"].orEmpty()
        return when (language) {
            AssistantLanguage.HINDI -> if (listText.isBlank()) {
                "${sampleHeader(language)}\n\nअभी कोई लंबित होमवर्क रिमाइंडर नहीं है।"
            } else {
                "${sampleHeader(language)}\n\nआपके लंबित होमवर्क रिमाइंडर:\n$listText"
            }

            AssistantLanguage.HINGLISH -> if (listText.isBlank()) {
                "${sampleHeader(language)}\n\nAbhi koi pending homework reminder nahi hai. Naya add karne ke liye bolein: \"Remind me to revise Science tomorrow\"."
            } else {
                "${sampleHeader(language)}\n\nAapke pending homework reminders:\n$listText"
            }

            else -> if (listText.isBlank()) {
                "${sampleHeader(language)}\n\nYou have no pending homework reminders right now. You can say \"Remind me to finish Algebra tomorrow\" to add one."
            } else {
                "${sampleHeader(language)}\n\nHere are your pending homework reminders:\n$listText"
            }
        }
    }

    private fun buildStudyPlanResponse(
        res: ToolInvocationResult,
        subjectName: String,
        classLevel: Int,
        language: AssistantLanguage
    ): String {
        val formattedPlan = res.structuredData["formattedPlan"].orEmpty()
        val planNote = res.structuredData["planNote"].orEmpty()
        val examTitle = res.structuredData["examTitle"].orEmpty()
        val headerLine = if (examTitle.isNotBlank()) "$subjectName ($examTitle)" else "$subjectName (Class $classLevel)"
        val body = formattedPlan.ifBlank { planNote.ifBlank { "No pending chapters found for $subjectName." } }
        return when (language) {
            AssistantLanguage.HINDI -> """
                ${sampleHeader(language)}

                $headerLine के लिए आपका रिवीज़न प्लान:
                $body
            """.trimIndent()

            AssistantLanguage.HINGLISH -> """
                ${sampleHeader(language)}

                $headerLine ke liye aapka step-by-step revision plan:
                $body

                Kisi ek chapter par quiz ya explanation chahiye ho toh bataiye!
            """.trimIndent()

            else -> """
                ${sampleHeader(language)}

                Here is a structured revision plan for $headerLine (prioritizing unstarted chapters first):
                $body

                Ask me to explain any chapter above or generate practice questions!
            """.trimIndent()
        }
    }

    private fun buildQuizResponse(
        res: ToolInvocationResult,
        subjectName: String,
        classLevel: Int,
        language: AssistantLanguage
    ): String {
        val questions: List<BundledQuestion> = res.questions
        if (questions.isEmpty()) {
            return "${sampleHeader(language)}\n\nNo verified practice questions are bundled for $subjectName (Class $classLevel) yet."
        }
        val formatted = questions.mapIndexed { idx, q ->
            val opts = if (q.type == QuestionType.MCQ && q.options.isNotEmpty()) {
                "\n" + q.options.joinToString("\n") { "   ${it.id.uppercase()}) ${it.text}" }
            } else ""
            val answerHint = q.correctOptionId?.uppercase() ?: q.acceptedAnswers.firstOrNull() ?: q.modelAnswer.orEmpty()
            "${idx + 1}. ${q.prompt}$opts\n   [Answer key: $answerHint]"
        }.joinToString("\n\n")

        return when (language) {
            AssistantLanguage.HINDI -> """
                ${sampleHeader(language)}

                कक्षा $classLevel ($subjectName) के सत्यापित अभ्यास प्रश्न:

                $formatted
            """.trimIndent()

            AssistantLanguage.HINGLISH -> """
                ${sampleHeader(language)}

                Class $classLevel $subjectName ke verified practice questions:

                $formatted
            """.trimIndent()

            else -> """
                ${sampleHeader(language)}

                Here are ${questions.size} verified CBSE Class $classLevel $subjectName practice questions:

                $formatted
            """.trimIndent()
        }
    }

    private fun buildFollowUpResponse(
        userMessage: String,
        classLevel: Int,
        subjectName: String?,
        chapter: BundledChapter?,
        previousTopic: String?,
        history: List<com.example.ai.model.AiTurn>,
        searchResult: ToolInvocationResult,
        language: AssistantLanguage
    ): String {
        val topic = chapter?.title ?: previousTopic ?: subjectName ?: "our current topic"
        val lower = userMessage.lowercase()
        val wantsExample = "example" in lower || "udaharan" in lower
        val wantsStep = "step" in lower || "detail" in lower || "simple" in lower
        val sampleQuestion = searchResult.questions.firstOrNull()
        val verifiedPart = chapter?.let {
            "Verified Class $classLevel Syllabus (${subjectName ?: "CBSE"}): Ch. ${it.order} — ${it.title}: ${it.summary}"
        } ?: "Continuing our discussion on \"$topic\" (Class $classLevel)."

        val detail = when {
            wantsExample && sampleQuestion != null ->
                "Worked Example from Verified Bank:\nQ: ${sampleQuestion.prompt}\nExplanation: ${sampleQuestion.explanation.ifBlank { sampleQuestion.modelAnswer.orEmpty() }}"
            wantsStep ->
                "Step-by-step breakdown for $topic:\nStep 1: Identify the core rule or definition from the chapter summary.\nStep 2: Apply the formula/concept cleanly with units or conditions.\nStep 3: Verify your answer against the question requirement."
            else ->
                "Continuing from our last step (${history.lastOrNull { it.role == AiChatRole.ASSISTANT }?.intent?.displayLabel ?: "study chat"}): focus on how $topic connects key definitions with exam problem solving."
        }

        return when (language) {
            AssistantLanguage.HINDI -> """
                ${sampleHeader(language)}

                पिछले संदर्भ ($topic) के आधार पर आगे की व्याख्या:
                • $verifiedPart
                • $detail

                नोट: यह सैंपल व्याख्या है; मैंने कोई बिना-जाँची NCERT पृष्ठ संख्या नहीं जोड़ी है।
            """.trimIndent()

            AssistantLanguage.HINGLISH -> """
                ${sampleHeader(language)}

                Pichle topic ($topic) ko continue karte hue:
                • $verifiedPart
                • $detail

                Note: Yeh ek sample explanation hai; live Gemini tutoring ke liye Firebase connect karein.
            """.trimIndent()

            else -> """
                ${sampleHeader(language)}

                Following up on **$topic**:
                • $verifiedPart
                • $detail

                Transparency note: Only retrieved CBSE syllabus/question bank entries above are verified; I have not invented any textbook page numbers.
            """.trimIndent()
        }
    }

    private fun buildEducationalResponse(
        query: String,
        classLevel: Int,
        subjectName: String?,
        chapter: BundledChapter?,
        searchResult: ToolInvocationResult,
        language: AssistantLanguage
    ): String {
        val verifiedBlock = if (chapter != null) {
            val subLabel = subjectName ?: searchResult.structuredData["topMatchSubjectName"] ?: "CBSE"
            val qHint = searchResult.questions.firstOrNull()?.let {
                "\n• Verified Practice Example: ${it.prompt}\n  Solution note: ${it.explanation.ifBlank { it.modelAnswer.orEmpty() }}"
            }.orEmpty()
            """
            Verified CBSE Class $classLevel Syllabus Match ($subLabel):
            • Chapter ${chapter.order}: ${chapter.title}
            • Key Scope: ${chapter.summary}$qHint
            """.trimIndent()
        } else {
            "Honesty Notice: I searched the bundled CBSE Class $classLevel syllabus and found no exact chapter match for \"$query\", so I cannot cite a specific NCERT page or chapter number."
        }

        val noteHint = searchResult.structuredData["topNoteTitle"]?.takeIf { it.isNotBlank() }?.let {
            "\n• Matching Personal Note Found: \"$it\""
        }.orEmpty()

        return when (language) {
            AssistantLanguage.HINDI -> """
                ${sampleHeader(language)}

                कक्षा $classLevel अध्ययन सहायता:
                $verifiedBlock$noteHint

                सैंपल अध्ययन चरण:
                1. मुख्य परिभाषा या नियम को अपने शब्दों में समझें।
                2. एक छोटा उदाहरण हल करें और परिणाम की जांच करें।
                3. यदि चाहें तो लिखें: "उदाहरण दो" या "इस पर क्विज़ बनाओ"।
            """.trimIndent()

            AssistantLanguage.HINGLISH -> """
                ${sampleHeader(language)}

                Class $classLevel Study Help:
                $verifiedBlock$noteHint

                Sample Step-by-Step Guide:
                1. Pehle core concept ya formula samjhein.
                2. Ek solved example practice karein aur steps verify karein.
                3. Follow-up ke liye pooch sakte hain: "example do", "Hindi mein samjhao", ya "quiz me".
            """.trimIndent()

            else -> """
                ${sampleHeader(language)}

                Class $classLevel Educational Support:
                $verifiedBlock$noteHint

                Sample Study Steps:
                1. Start with the core definition or rule listed in the chapter scope.
                2. Work through one example step by step, checking each condition or unit.
                3. Try a quick follow-up like "give me an example", "explain step 2", or "quiz me on this".
            """.trimIndent()
        }
    }

    private fun ToolInvocationResult.toRecord(): ToolExecutionRecord = ToolExecutionRecord(
        toolName = toolName,
        displayTitle = displayTitle,
        success = success,
        summary = summary
    )

    companion object {
        private val AMBIGUOUS_STANDALONE = setOf(
            "help", "madad", "explain", "samjhao", "batao", "chapter", "topic",
            "study", "padhai", "this", "that", "question", "doubt", "hi", "hello"
        )
        private val FOLLOW_UP_PHRASES = listOf(
            "give an example", "give example", "example do", "udaharan",
            "step 2", "step 1", "step 3", "explain more", "tell me more",
            "aur detail", "aur simple", "simpler", "in hindi", "hindi mein",
            "hindi me", "hinglish", "in english", "what about", "why does",
            "why is", "explain that", "isko samjhao"
        )
        private val HINGLISH_MARKERS = listOf(
            "kya", "kaise", "kyu", "kyon", "samjhao", "batao", "madad", "padhai",
            "kal", "aaj", "karo", "karna", "mujhe", "mera", "meri", "mere",
            "hai", "hain", "nahi", "chahiye", "mein", "isko", "iska", "banao",
            "dikhao", "yaad", "dilao", "aur", "thoda", "hindi"
        )
    }
}
