package com.example

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiAssistantViewModel
import com.example.ai.data.AiChatRepository
import com.example.ai.model.AiAssistantProvider
import com.example.ai.model.AiChatMessageUi
import com.example.ai.model.AiChatRole
import com.example.ai.model.AiCompletionRequest
import com.example.ai.model.AiResponseState
import com.example.ai.model.AiStreamChunk
import com.example.ai.model.AssistantLanguage
import com.example.ai.model.StudyIntent
import com.example.ai.model.VerificationStatus
import com.example.ai.provider.PlaceholderAiAssistantProvider
import com.example.ai.security.AuthorizationException
import com.example.ai.security.StudentAuthorizationGuard
import com.example.ai.security.ToolValidationException
import com.example.ai.tools.AuthorizedStudyDataGateway
import com.example.ai.tools.StudyToolRegistry
import com.example.data.content.ContentRepository
import com.example.data.local.StudyDatabase
import com.example.data.local.StudyRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiAssistantTest {

    private lateinit var context: Context
    private lateinit var db: StudyDatabase
    private lateinit var studyRepo: StudyRepository
    private lateinit var contentRepo: ContentRepository
    private lateinit var guard: StudentAuthorizationGuard
    private lateinit var gateway: AuthorizedStudyDataGateway
    private lateinit var toolRegistry: StudyToolRegistry
    private lateinit var chatRepo: AiChatRepository

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, StudyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        studyRepo = StudyRepository(db)
        contentRepo = ContentRepository(context)
        guard = StudentAuthorizationGuard()
        gateway = AuthorizedStudyDataGateway(studyRepo, contentRepo, guard, reminderScheduler = null)
        toolRegistry = StudyToolRegistry(gateway, guard)
        chatRepo = AiChatRepository(db, guard)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private suspend fun setupClass9Student() {
        val subjects = contentRepo.getSubjectsForClass(9).take(3) // maths_9, science_9, english_9
        studyRepo.completeInitialSetup(
            classLevel = 9,
            bundledSubjects = subjects,
            customSubjectNames = emptyList()
        ).getOrThrow()
    }

    private fun pumpMainLooper() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    private suspend fun awaitIdleMessages(
        vm: AiAssistantViewModel,
        minMessages: Int
    ): List<AiChatMessageUi> {
        return try {
            withTimeout(5_000L) {
                while (true) {
                    pumpMainLooper()
                    val state = vm.responseState.value
                    if (state is AiResponseState.Error) {
                        throw AssertionError("AI returned error state: ${state.userMessage}")
                    }
                    val msgs = vm.messages.value
                    if (state !is AiResponseState.Streaming && msgs.size >= minMessages) {
                        return@withTimeout msgs
                    }
                    delay(15L)
                }
                @Suppress("UNREACHABLE_CODE")
                emptyList()
            }
        } catch (e: Throwable) {
            throw AssertionError(
                "Timed out waiting for $minMessages messages. actualMsgs=${vm.messages.value.size}, " +
                    "state=${vm.responseState.value}, activeSession=${vm.activeSession.value?.id}, " +
                    "headerAuth=${vm.headerState.value.isAuthorized}",
                e
            )
        }
    }

    @Test
    fun `security guard enforces session authorization, cross-student isolation, and input validation`() = runBlocking {
        setupClass9Student()
        val profile = studyRepo.observeProfile().first()
        val subjects = studyRepo.observeSubjects().first()
        val userProfile = (profile as com.example.data.local.ProfileLoadState.Present).profile
        val token = guard.issueAuthorizedSession(userProfile, subjects.map { it.subjectId }.toSet())
        assertNotNull(token)

        // Locked session fails authorization
        val lockedToken = guard.issueAuthorizedSession(userProfile, subjects.map { it.subjectId }.toSet(), isLockedOut = true)
        assertEquals(null, lockedToken)
        var threwAuth = false
        try {
            guard.requireAuthorized(lockedToken, "main")
        } catch (_: AuthorizationException) {
            threwAuth = true
        }
        assertTrue(threwAuth)

        // Cross-student access rejected by tool registry
        val crossStudentResult = toolRegistry.invokeValidated(
            session = token,
            targetStudentId = "other_student_999",
            toolName = "get_student_progress",
            arguments = emptyMap()
        )
        assertFalse(crossStudentResult.success)
        assertTrue(crossStudentResult.summary.contains("Access denied", ignoreCase = true))

        // Unknown / unrestricted tool rejected
        val unknownToolResult = toolRegistry.invokeValidated(
            session = token,
            targetStudentId = "main",
            toolName = "raw_sql_query",
            arguments = mapOf("sql" to "SELECT * FROM homework")
        )
        assertFalse(unknownToolResult.success)
        assertTrue(unknownToolResult.summary.contains("allowlist", ignoreCase = true))

        // SQL injection string rejected
        var threwValidation = false
        try {
            guard.sanitizeTextInput("Solve; DROP TABLE homework", maxLength = 160, fieldName = "title")
        } catch (_: ToolValidationException) {
            threwValidation = true
        }
        assertTrue(threwValidation)

        // Invalid date & unenrolled subject rejected
        val badDateResult = toolRegistry.invokeValidated(
            session = token,
            targetStudentId = "main",
            toolName = "manage_reminder",
            arguments = mapOf(
                "action" to "create",
                "subjectId" to "maths_9",
                "title" to "Test HW",
                "dueDate" to "15-12-2026"
            )
        )
        assertFalse(badDateResult.success)
        assertTrue(badDateResult.summary.contains("YYYY-MM-DD"))

        val badSubjectResult = toolRegistry.invokeValidated(
            session = token,
            targetStudentId = "main",
            toolName = "create_study_plan",
            arguments = mapOf("subjectId" to "unknown_subject_12")
        )
        assertFalse(badSubjectResult.success)
    }

    @Test
    fun `tool-calling workflows execute progress, resource search, study plan, quiz, and reminder creation`() = runBlocking {
        setupClass9Student()
        val profile = (studyRepo.observeProfile().first() as com.example.data.local.ProfileLoadState.Present).profile
        val subjects = studyRepo.observeSubjects().first()
        val token = guard.issueAuthorizedSession(profile, subjects.map { it.subjectId }.toSet())!!

        studyRepo.saveExam(
            examId = "ex_m9",
            isNew = true,
            title = "Maths Unit Test",
            subjectId = "maths_9",
            examDate = "2026-12-28",
            chapterIds = listOf("m9_c1", "m9_c2")
        ).getOrThrow()

        // 1. Progress tool
        val progRes = toolRegistry.invokeValidated(token, "main", "get_student_progress", emptyMap())
        assertTrue(progRes.success)
        assertEquals("9", progRes.structuredData["classLevel"])

        // 2. Resource search tool
        val searchRes = toolRegistry.invokeValidated(
            token,
            "main",
            "search_educational_resources",
            mapOf("query" to "Polynomials")
        )
        assertTrue(searchRes.success)
        assertTrue(searchRes.chapters.any { it.title.contains("Polynomials", ignoreCase = true) })

        // 3. Study plan tool
        val planRes = toolRegistry.invokeValidated(
            token,
            "main",
            "create_study_plan",
            mapOf("subjectId" to "maths_9", "days" to "4")
        )
        assertTrue(planRes.success)
        assertTrue(planRes.structuredData["formattedPlan"].orEmpty().isNotBlank())

        // 4. Quiz generation tool
        val quizRes = toolRegistry.invokeValidated(
            token,
            "main",
            "generate_quiz",
            mapOf("subjectId" to "science_9", "count" to "2")
        )
        assertTrue(quizRes.success)
        assertEquals(2, quizRes.questions.size)

        // 5. Reminder creation & listing tool
        val createRemRes = toolRegistry.invokeValidated(
            token,
            "main",
            "manage_reminder",
            mapOf(
                "action" to "create",
                "subjectId" to "maths_9",
                "title" to "Solve Ex 2.4 Polynomials",
                "dueDate" to "2026-12-20"
            )
        )
        assertTrue(createRemRes.success)
        val savedHw = studyRepo.observeHomework().first()
        assertEquals(1, savedHw.size)
        assertEquals("Solve Ex 2.4 Polynomials", savedHw.first().title)
    }

    @Test
    fun `contextual follow-up resolves prior subject and chapter without repeating information`() = runBlocking {
        setupClass9Student()
        val vm = AiAssistantViewModel(
            studyRepository = studyRepo,
            contentRepository = contentRepo,
            chatRepository = chatRepo,
            provider = PlaceholderAiAssistantProvider(chunkDelayMs = 0L),
            guard = guard,
            toolRegistry = toolRegistry,
            gateway = gateway
        )
        vm.ensureSessionInitialized()
        pumpMainLooper()
        delay(40L)
        pumpMainLooper()

        // Turn 1: Ask about Polynomials
        vm.sendMessage("Explain Polynomials")
        val afterTurn1 = awaitIdleMessages(vm, minMessages = 2)
        val reply1 = afterTurn1.last()
        assertTrue(reply1.content.contains("Polynomials"))
        assertEquals("maths_9", vm.activeSession.value?.activeSubjectId)

        // Turn 2: Incomplete contextual follow-up referring to prior turn
        vm.sendMessage("Give me an example")
        val afterTurn2 = awaitIdleMessages(vm, minMessages = 4)
        val reply2 = afterTurn2.last()
        assertEquals(StudyIntent.FOLLOW_UP, reply2.detectedIntent)
        assertTrue(reply2.content.contains("Polynomials"))
        assertTrue(reply2.content.contains("Sample Mode"))
    }

    @Test
    fun `ambiguous question asks clarifying question and resolves on next short reply`() = runBlocking {
        setupClass9Student()
        val vm = AiAssistantViewModel(
            studyRepository = studyRepo,
            contentRepository = contentRepo,
            chatRepository = chatRepo,
            provider = PlaceholderAiAssistantProvider(chunkDelayMs = 0L),
            guard = guard,
            toolRegistry = toolRegistry,
            gateway = gateway
        )
        vm.ensureSessionInitialized()
        pumpMainLooper()
        delay(40L)
        pumpMainLooper()

        // Ambiguous prompt without subject
        vm.sendMessage("Explain chapter 2")
        val afterTurn1 = awaitIdleMessages(vm, minMessages = 2)
        val clarification = afterTurn1.last()
        assertEquals(StudyIntent.CLARIFICATION_NEEDED, clarification.detectedIntent)
        assertTrue(clarification.clarificationOptions.contains("Science"))

        // Student picks Science in next turn
        vm.sendMessage("Science")
        val afterTurn2 = awaitIdleMessages(vm, minMessages = 4)
        val resolved = afterTurn2.last()
        assertTrue(resolved.content.contains("Is Matter Around Us Pure") || resolved.content.contains("Science"))
        assertEquals("science_9", vm.activeSession.value?.activeSubjectId)
    }

    @Test
    fun `multilingual questions work in English, Hindi Devanagari, and Hinglish`() = runBlocking {
        setupClass9Student()
        val vm = AiAssistantViewModel(
            studyRepository = studyRepo,
            contentRepository = contentRepo,
            chatRepository = chatRepo,
            provider = PlaceholderAiAssistantProvider(chunkDelayMs = 0L),
            guard = guard,
            toolRegistry = toolRegistry,
            gateway = gateway
        )
        vm.ensureSessionInitialized()
        pumpMainLooper()
        delay(40L)
        pumpMainLooper()

        // Hindi Devanagari
        vm.sendMessage("मेरा प्रोग्रेस दिखाओ")
        val afterHindi = awaitIdleMessages(vm, minMessages = 2)
        val hindiReply = afterHindi.last()
        assertEquals(AssistantLanguage.HINDI, hindiReply.language)
        assertTrue(hindiReply.content.contains("प्रगति"))

        // Hinglish
        vm.sendMessage("Science ka Motion chapter Hinglish mein samjhao")
        val afterHinglish = awaitIdleMessages(vm, minMessages = 4)
        val hinglishReply = afterHinglish.last()
        assertEquals(AssistantLanguage.HINGLISH, hinglishReply.language)
        assertTrue(hinglishReply.content.contains("Sample Mode"))
        assertTrue(hinglishReply.content.contains("Motion"))
    }

    @Test
    fun `educational explanation adapts to class level and avoids fabricating missing references`() = runBlocking {
        // Set up Class 10 student
        val class10Subjects = contentRepo.getSubjectsForClass(10).take(2)
        studyRepo.completeInitialSetup(
            classLevel = 10,
            bundledSubjects = class10Subjects,
            customSubjectNames = emptyList()
        ).getOrThrow()

        val vm = AiAssistantViewModel(
            studyRepository = studyRepo,
            contentRepository = contentRepo,
            chatRepository = chatRepo,
            provider = PlaceholderAiAssistantProvider(chunkDelayMs = 0L),
            guard = guard,
            toolRegistry = toolRegistry,
            gateway = gateway
        )
        vm.ensureSessionInitialized()
        pumpMainLooper()
        delay(40L)
        pumpMainLooper()

        // Verified Class 10 chapter
        vm.sendMessage("Explain Quadratic Equations")
        val afterVerified = awaitIdleMessages(vm, minMessages = 2)
        val verifiedReply = afterVerified.last()
        assertEquals(VerificationStatus.VERIFIED_CBSE_SYLLABUS, verifiedReply.verificationStatus)
        assertTrue(verifiedReply.content.contains("Class 10"))
        assertTrue(verifiedReply.content.contains("Quadratic Equations"))

        // Unverified out-of-syllabus topic -> honest notice, no fake page numbers
        vm.sendMessage("Explain quantum chromodynamics lattice gauge theory")
        val afterUnknown = awaitIdleMessages(vm, minMessages = 4)
        val unknownReply = afterUnknown.last()
        assertEquals(VerificationStatus.UNCERTAIN_NEEDS_CHECK, unknownReply.verificationStatus)
        assertTrue(unknownReply.content.contains("found no exact chapter match", ignoreCase = true))
    }

    @Test
    fun `replaceable provider interface allows swapping AI backend cleanly`() = runBlocking {
        setupClass9Student()
        val customProvider = object : AiAssistantProvider {
            override val providerName: String = "Custom Test Provider"
            override val isLiveCloudBackend: Boolean = true
            override fun streamReply(request: AiCompletionRequest): Flow<AiStreamChunk> = flow {
                emit(AiStreamChunk.TextDelta("Swapped provider ok"))
                emit(
                    AiStreamChunk.Completed(
                        finalText = "Swapped provider ok for Class ${request.studentSummary.classLevel}",
                        detectedIntent = StudyIntent.GENERAL_STUDY,
                        verificationStatus = VerificationStatus.SAMPLE_UNVERIFIED,
                        language = AssistantLanguage.ENGLISH,
                        isSamplePlaceholder = false
                    )
                )
            }
        }

        val vm = AiAssistantViewModel(
            studyRepository = studyRepo,
            contentRepository = contentRepo,
            chatRepository = chatRepo,
            provider = customProvider,
            guard = guard,
            toolRegistry = toolRegistry,
            gateway = gateway
        )
        assertTrue(vm.isLiveCloudBackend)
        vm.ensureSessionInitialized()
        pumpMainLooper()
        delay(40L)
        pumpMainLooper()
        vm.sendMessage("Hello")
        val msgs = awaitIdleMessages(vm, minMessages = 2)
        assertEquals("Swapped provider ok for Class 9", msgs.last().content)
    }

    @Test
    fun `bookmarking and renaming a chat preserves custom title and tracks preview and message count`() = runBlocking {
        setupClass9Student()
        val vm = AiAssistantViewModel(
            studyRepository = studyRepo,
            contentRepository = contentRepo,
            chatRepository = chatRepo,
            provider = PlaceholderAiAssistantProvider(chunkDelayMs = 0L),
            guard = guard,
            toolRegistry = toolRegistry,
            gateway = gateway
        )
        vm.ensureSessionInitialized()
        pumpMainLooper()
        delay(40L)
        pumpMainLooper()

        vm.sendMessage("Explain Polynomials")
        awaitIdleMessages(vm, minMessages = 2)
        val sessionId = vm.activeSession.value!!.id
        assertEquals(2, vm.activeSession.value?.messageCount)
        assertFalse(vm.activeSession.value?.lastMessagePreview.orEmpty().contains("[Sample Mode"))

        vm.saveAndRenameSession(sessionId, "Board Exam Polynomials", markSaved = true)
        withTimeout(3_000L) {
            while (vm.activeSession.value?.isSaved != true) {
                pumpMainLooper()
                delay(15L)
            }
        }
        assertTrue(vm.activeSession.value?.hasCustomTitle == true)
        assertEquals("Board Exam Polynomials", vm.activeSession.value?.title)

        // Subsequent follow-up must keep the user's custom chat title intact
        vm.sendMessage("Give me an example")
        awaitIdleMessages(vm, minMessages = 4)
        assertEquals("Board Exam Polynomials", vm.activeSession.value?.title)
        assertEquals(4, vm.activeSession.value?.messageCount)
        assertTrue(vm.activeSession.value?.isSaved == true)

        vm.toggleSaveSession(sessionId)
        withTimeout(3_000L) {
            while (vm.activeSession.value?.isSaved != false) {
                pumpMainLooper()
                delay(15L)
            }
        }
        assertFalse(vm.activeSession.value!!.isSaved)
    }

    @Test
    fun `saving individual AI reply and full chat transcript to Subject Notes enforces authorization`() = runBlocking {
        setupClass9Student()
        val vm = AiAssistantViewModel(
            studyRepository = studyRepo,
            contentRepository = contentRepo,
            chatRepository = chatRepo,
            provider = PlaceholderAiAssistantProvider(chunkDelayMs = 0L),
            guard = guard,
            toolRegistry = toolRegistry,
            gateway = gateway
        )
        vm.ensureSessionInitialized()
        pumpMainLooper()
        delay(40L)
        pumpMainLooper()

        vm.sendMessage("Explain Polynomials")
        val msgs = awaitIdleMessages(vm, minMessages = 2)
        val reply = msgs.last()
        val sessionId = vm.activeSession.value!!.id

        vm.saveReplyToNotes(reply.content, suggestedTitle = "Polynomials Summary")
        withTimeout(3_000L) {
            while (studyRepo.observeNotes().first().isEmpty()) {
                pumpMainLooper()
                delay(15L)
            }
        }
        val firstNote = studyRepo.observeNotes().first().first()
        assertEquals("Polynomials Summary", firstNote.title)
        assertEquals("maths_9", firstNote.subjectId)
        assertFalse(firstNote.bodyText.contains("[Sample Mode"))

        vm.saveFullChatToNotes(sessionId)
        withTimeout(3_000L) {
            while (studyRepo.observeNotes().first().size < 2) {
                pumpMainLooper()
                delay(15L)
            }
        }
        val exportedNote = studyRepo.observeNotes().first().first { it.title.endsWith("(AI Chat)") }
        assertTrue(exportedNote.bodyText.contains("You:"))
        assertTrue(exportedNote.bodyText.contains("AI Tutor:"))

        // Locked session cannot save notes
        vm.toggleSessionLock()
        pumpMainLooper()
        vm.saveReplyToNotes("Blocked note attempt")
        withTimeout(3_000L) {
            while (vm.responseState.value !is AiResponseState.Error) {
                pumpMainLooper()
                delay(15L)
            }
        }
        assertTrue(vm.responseState.value is AiResponseState.Error)
        assertEquals(2, studyRepo.observeNotes().first().size)
    }
}
