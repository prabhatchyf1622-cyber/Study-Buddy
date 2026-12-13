package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiAssistantHeaderState
import com.example.ai.model.AiChatMessageUi
import com.example.ai.model.AiChatRole
import com.example.ai.model.AiChatSessionEntity
import com.example.ai.model.AiResponseState
import com.example.ai.model.AssistantLanguage
import com.example.ai.model.StudyIntent
import com.example.ai.model.ToolExecutionRecord
import com.example.ai.model.VerificationStatus
import com.example.data.content.ContentRepository
import com.example.data.local.ProfileLoadState
import com.example.data.local.StudyDatabase
import com.example.data.local.StudyRepository
import com.example.data.model.FocusSessionRecord
import com.example.data.model.HomeworkItem
import com.example.data.model.QuestionType
import com.example.data.model.StudentSubject
import com.example.data.model.UserProfile
import com.example.domain.StudyDate
import com.example.ui.ALL_SUBJECTS_PRACTICE_ID
import com.example.ui.FocusMode
import com.example.ui.FocusTimerUiState
import com.example.ui.StudyDashboardData
import com.example.ui.components.StudyBottomNavBar
import com.example.ui.components.StudyNavTab
import com.example.ui.components.StudyNavigationRail
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.ChatHistorySheetContent
import com.example.ui.screens.FocusTimerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PracticeScreen
import com.example.ui.screens.SaveAndOrganizeChatContent
import com.example.ui.screens.SetupScreen
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import com.example.data.model.ThemePreference
import com.example.ui.theme.StudyBuddyTheme
import com.example.ui.theme.studyColors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app_name matches Study Buddy`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Study Buddy", appName)
    }

    @Test
    fun `setup screen launches directly without authentication and lets student pick class and subjects`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val contentRepo = ContentRepository(context)
        var completedClass = 0
        var completedSubjectsCount = 0

        composeTestRule.setContent {
            StudyBuddyTheme {
                SetupScreen(
                    bundledSubjectsForClass = { contentRepo.getSubjectsForClass(it) },
                    isBusy = false,
                    onCompleteSetup = { cls, bundled, _ ->
                        completedClass = cls
                        completedSubjectsCount = bundled.size
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("setup_class_9").assertIsDisplayed()
        composeTestRule.onNodeWithTag("setup_class_10").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Start Studying").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("setup_complete_button").performClick()

        assertEquals(10, completedClass)
        assertTrue(completedSubjectsCount > 0)
    }

    @Test
    fun `local Room repository saves setup homework practice badges and resets cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, StudyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = StudyRepository(db)
            val contentRepo = ContentRepository(context)
            val class9 = contentRepo.getSubjectsForClass(9).take(2)

            assertTrue(repo.observeProfile().first() is ProfileLoadState.Missing)

            val setupRes = repo.completeInitialSetup(
                classLevel = 9,
                bundledSubjects = class9,
                customSubjectNames = listOf("Computer Applications")
            )
            assertTrue(setupRes.isSuccess)

            val profileState = repo.observeProfile().first()
            assertTrue(profileState is ProfileLoadState.Present)
            assertEquals(9L, (profileState as ProfileLoadState.Present).profile.classLevel)
            assertEquals(3, repo.observeSubjects().first().size)

            val hwRes = repo.saveHomework(
                homeworkId = "hw_1",
                isNew = true,
                subjectId = class9.first().subjectId,
                title = "Ex 1.2 Q1-Q5",
                description = "NCERT",
                dueDate = "2026-12-20",
                done = false,
                reminderEnabled = false,
                chapterId = null,
                localAttachmentIds = emptyList(),
                previousRevision = 0L
            )
            assertTrue(hwRes.isSuccess)
            val hwList = repo.observeHomework().first()
            assertEquals(1, hwList.size)
            assertTrue(repo.toggleHomeworkDone(hwList.first()).isSuccess)
            assertTrue(repo.observeHomework().first().first().done)

            val sessionRes = repo.savePracticeSessionAndBadges(
                sessionId = "sess_1",
                subjectId = class9.first().subjectId,
                localPracticeDate = "2026-12-12",
                questionIds = listOf("q1"),
                answers = listOf(mapOf("questionId" to "q1", "correct" to true)),
                correctCount = 1,
                questionCount = 1,
                selfAssessmentScore = null,
                sourceVersion = 1,
                badgeIdsToAward = listOf("first_practice"),
                existingBadgeIds = emptySet()
            )
            assertTrue(sessionRes.isSuccess)
            assertEquals(1, repo.observeBadges().first().size)

            assertTrue(repo.deleteAllLocalData().isSuccess)
            assertTrue(repo.observeProfile().first() is ProfileLoadState.Missing)
            assertTrue(repo.observeHomework().first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `bundled CBSE syllabus and approved question bank load cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ContentRepository(context)

        val syllabus = repo.loadSyllabus()
        assertEquals("CBSE", syllabus.board)
        assertTrue(syllabus.classes.any { it.classLevel == 9 })
        assertTrue(syllabus.classes.any { it.classLevel == 10 })

        val class9Subjects = repo.getSubjectsForClass(9)
        val class10Subjects = repo.getSubjectsForClass(10)
        assertTrue(class9Subjects.isNotEmpty())
        assertTrue(class10Subjects.isNotEmpty())

        val bank = repo.loadApprovedQuestionBank()
        assertTrue(bank.questions.isNotEmpty())
        assertTrue(bank.questions.all { it.reviewStatus == "approved" })
    }

    @Test
    fun `question bank parser skips draft or unapproved entries`() {
        val rawJson = """
            {
              "contentVersion": 1,
              "board": "CBSE",
              "questions": [
                {
                  "id": "q_ok",
                  "classLevel": 9,
                  "subjectId": "maths_9",
                  "chapterId": "m9_ch1",
                  "type": "SHORT",
                  "prompt": "What is 2 + 2?",
                  "acceptedAnswers": ["4"],
                  "reviewStatus": "approved"
                },
                {
                  "id": "q_draft",
                  "classLevel": 9,
                  "subjectId": "maths_9",
                  "chapterId": "m9_ch1",
                  "type": "SHORT",
                  "prompt": "Draft item",
                  "acceptedAnswers": ["1"],
                  "reviewStatus": "draft"
                }
              ]
            }
        """.trimIndent()

        val parsed = ContentRepository.parseQuestionBankJson(rawJson)
        assertEquals(1, parsed.questions.size)
        assertEquals("q_ok", parsed.questions.first().id)
    }

    @Test
    fun `bottom navigation bar displays all tabs and triggers selection`() {
        var selected: StudyNavTab = StudyNavTab.HOME
        composeTestRule.setContent {
            StudyBuddyTheme {
                StudyBottomNavBar(
                    selectedTab = selected,
                    pendingHomeworkCount = 3,
                    onSelectTab = { selected = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_home").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_homework").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_ai_tutor").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_notes").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_progress").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_ai_tutor").performClick()
        assertEquals(StudyNavTab.AI_TUTOR, selected)
    }

    @Test
    fun `home screen hides hamburger menu and exposes focus timer and ai tutor shortcuts`() {
        var focusOpened = false
        var aiOpened = false

        composeTestRule.setContent {
            StudyBuddyTheme {
                HomeScreen(
                    data = StudyDashboardData(
                        profileState = ProfileLoadState.Present(UserProfile(classLevel = 10L)),
                        subjects = listOf(
                            StudentSubject(
                                subjectId = "maths_10",
                                displayName = "Mathematics",
                                classLevel = 10L,
                                custom = false,
                                colorKey = "cobalt",
                                sortOrder = 0L
                            )
                        )
                    ),
                    profile = UserProfile(classLevel = 10L),
                    onOpenSubject = {},
                    onOpenTimetable = {},
                    onOpenProgress = {},
                    onOpenSettings = {},
                    onQuickAddHomework = {},
                    onQuickAddNote = {},
                    onAddCustomSubject = { _, _ -> },
                    onDismissTour = {},
                    onOpenHomeworkAll = {},
                    onOpenDailyPractice = {},
                    onOpenAiAssistant = { aiOpened = true },
                    onOpenFocusTimer = { focusOpened = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_menu_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("home_focus_timer_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(focusOpened)
        composeTestRule.onNodeWithTag("home_ai_tutor_card").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(aiOpened)
    }

    @Test
    fun `navigation rail displays all sections including ai tutor and schedule on wide layouts`() {
        var selected = StudyNavTab.HOME

        composeTestRule.setContent {
            StudyBuddyTheme {
                StudyNavigationRail(
                    selectedTab = selected,
                    pendingHomeworkCount = 2,
                    onSelectTab = { selected = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("side_navigation_rail").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_ai_tutor").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_timetable").assertIsDisplayed().performClick()
        assertEquals(StudyNavTab.TIMETABLE, selected)
    }

    @Test
    fun `ai assistant screen supports save chat button, history button, new chat, and save reply to notes`() {
        var sentText = ""
        var lockToggled = false
        var newChatTriggered = false
        var savedNoteBody = ""

        val savedSession = AiChatSessionEntity(
            id = "s_saved",
            studentId = "main",
            classLevel = 10,
            title = "Quadratic Revision",
            isSaved = true,
            hasCustomTitle = true,
            activeSubjectName = "Mathematics",
            lastMessagePreview = "Discriminant D = b^2 - 4ac",
            messageCount = 4,
            updatedAtMillis = 200L
        )
        val recentSession = AiChatSessionEntity(
            id = "s1",
            studentId = "main",
            classLevel = 10,
            title = "Chapter 2 Question",
            isSaved = false,
            activeSubjectName = "Science",
            lastMessagePreview = "Which subject does chapter 2 refer to?",
            messageCount = 2,
            updatedAtMillis = 100L
        )
        val sampleMessages = listOf(
            AiChatMessageUi(
                id = "m1",
                sessionId = "s1",
                role = AiChatRole.USER,
                content = "Explain chapter 2",
                language = AssistantLanguage.ENGLISH,
                detectedIntent = StudyIntent.GENERAL_STUDY,
                verificationStatus = VerificationStatus.VERIFIED_STUDENT_DATA,
                toolRecords = emptyList(),
                clarificationOptions = emptyList(),
                isSamplePlaceholder = false,
                createdAtMillis = 1L
            ),
            AiChatMessageUi(
                id = "m2",
                sessionId = "s1",
                role = AiChatRole.ASSISTANT,
                content = "[Sample Mode] Which subject does chapter 2 refer to?",
                language = AssistantLanguage.ENGLISH,
                detectedIntent = StudyIntent.CLARIFICATION_NEEDED,
                verificationStatus = VerificationStatus.SAMPLE_UNVERIFIED,
                toolRecords = listOf(
                    ToolExecutionRecord("search_educational_resources", "Searched CBSE Syllabus & Notes", true, "Found matches")
                ),
                clarificationOptions = listOf("Science", "Mathematics"),
                isSamplePlaceholder = true,
                createdAtMillis = 2L
            )
        )

        composeTestRule.setContent {
            StudyBuddyTheme {
                AiAssistantScreen(
                    headerState = AiAssistantHeaderState(classLevel = 10, isAuthorized = true, isLocked = false),
                    activeSession = recentSession,
                    sessions = listOf(savedSession, recentSession),
                    messages = sampleMessages,
                    responseState = AiResponseState.Idle,
                    preferredLanguage = AssistantLanguage.AUTO,
                    isLiveCloudBackend = false,
                    onBack = {},
                    onSendMessage = { sentText = it },
                    onStopStreaming = {},
                    onStartNewChat = { newChatTriggered = true },
                    onSelectSession = {},
                    onSaveReplyToNotes = { body, _ -> savedNoteBody = body },
                    onDeleteSession = {},
                    onSelectLanguage = {},
                    onSelectSubjectContext = {},
                    onToggleLock = { lockToggled = true },
                    onDismissError = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ai_firebase_notice_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Searched CBSE Syllabus & Notes").assertIsDisplayed()
        composeTestRule.onNodeWithText("Science").assertIsDisplayed().performClick()
        assertEquals("Science", sentText)

        // Save individual AI reply directly to Subject Notes
        composeTestRule.onNodeWithTag("ai_save_reply_note_m2").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(savedNoteBody.contains("Which subject does chapter 2 refer to?"))

        composeTestRule.onNodeWithTag("ai_save_chat_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_history_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_new_chat_button").performClick()
        assertTrue(newChatTriggered)

        composeTestRule.onNodeWithTag("ai_lock_toggle_button").performClick()
        assertTrue(lockToggled)
    }

    @Test
    fun `save chat dialog content supports custom title bookmarking and full chat export`() {
        var savedTitle = ""
        var exportedNoteTitle = ""
        val recentSession = AiChatSessionEntity(
            id = "s1",
            studentId = "main",
            classLevel = 10,
            title = "Chapter 2 Question",
            isSaved = false,
            activeSubjectName = "Science",
            lastMessagePreview = "Which subject does chapter 2 refer to?",
            messageCount = 2,
            updatedAtMillis = 100L
        )

        composeTestRule.setContent {
            StudyBuddyTheme {
                SaveAndOrganizeChatContent(
                    session = recentSession,
                    onDismiss = {},
                    onSaveBookmark = { savedTitle = it },
                    onSaveToNotes = { exportedNoteTitle = it },
                    onRemoveBookmark = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("save_chat_title_input").performTextReplacement("Science Ch 2 Revision")
        composeTestRule.onNodeWithTag("save_chat_to_notes_button").performClick()
        assertEquals("Science Ch 2 Revision", exportedNoteTitle)

        composeTestRule.onNodeWithTag("confirm_save_chat_button").performClick()
        assertEquals("Science Ch 2 Revision", savedTitle)
    }

    @Test
    fun `chat history sheet content supports sections, search, saved filter, bookmark toggle, and new chat`() {
        var toggledBookmarkId = ""
        var newChatClicked = false
        val savedSession = AiChatSessionEntity(
            id = "s_saved",
            studentId = "main",
            classLevel = 10,
            title = "Quadratic Revision",
            isSaved = true,
            hasCustomTitle = true,
            activeSubjectName = "Mathematics",
            lastMessagePreview = "Discriminant D = b^2 - 4ac",
            messageCount = 4,
            updatedAtMillis = 200L
        )
        val recentSession = AiChatSessionEntity(
            id = "s1",
            studentId = "main",
            classLevel = 10,
            title = "Chapter 2 Question",
            isSaved = false,
            activeSubjectName = "Science",
            lastMessagePreview = "Which subject does chapter 2 refer to?",
            messageCount = 2,
            updatedAtMillis = 100L
        )

        composeTestRule.setContent {
            StudyBuddyTheme {
                ChatHistorySheetContent(
                    sessions = listOf(savedSession, recentSession),
                    activeSessionId = recentSession.id,
                    onStartNewChat = { newChatClicked = true },
                    onSelectSession = {},
                    onToggleSave = { toggledBookmarkId = it },
                    onOpenSaveDialog = {},
                    onSaveToNotes = {},
                    onRequestDelete = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ai_history_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Saved Chats").assertIsDisplayed()
        composeTestRule.onNodeWithText("Recent Chats").assertIsDisplayed()
        composeTestRule.onNodeWithTag("history_toggle_save_s1").performScrollTo().performClick()
        assertEquals("s1", toggledBookmarkId)

        composeTestRule.onNodeWithTag("history_filter_saved").performClick()
        composeTestRule.onNodeWithText("Quadratic Revision").assertIsDisplayed()
        composeTestRule.onNodeWithTag("history_search_input").performTextReplacement("Quadratic")
        composeTestRule.onNodeWithText("Quadratic Revision").assertIsDisplayed()
        composeTestRule.onNodeWithTag("history_new_chat_button").performClick()
        assertTrue(newChatClicked)
    }

    @Test
    fun `every bundled CBSE subject in class 9 and 10 has daily 5 and mock test questions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ContentRepository(context)

        listOf(9, 10).forEach { cls ->
            val subjects = repo.getSubjectsForClass(cls)
            assertTrue("Class $cls should have 5 subjects", subjects.size >= 5)
            subjects.forEach { subject ->
                val approved = repo.getApprovedQuestionsForSubject(subject.subjectId)
                assertTrue("${subject.subjectId} should have at least 5 approved questions", approved.size >= 5)
                val objective = approved.filter { it.type != QuestionType.LONG }
                assertTrue("${subject.subjectId} should have at least 5 objective mock questions", objective.size >= 5)
            }
        }
    }

    @Test
    fun `focus session records persist in Room and clear on reset`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, StudyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = StudyRepository(db)
            val saveRes = repo.saveFocusSession(
                FocusSessionRecord(
                    id = "focus_1",
                    subjectId = "science_10",
                    subjectName = "Science",
                    modeKey = FocusMode.POMODORO.key,
                    durationMinutes = 25,
                    goalText = "Chemical equations",
                    completedDate = StudyDate.today().toIsoString(),
                    completedAtMillis = 123456L
                )
            )
            assertTrue(saveRes.isSuccess)
            val records = repo.observeFocusSessions().first()
            assertEquals(1, records.size)
            assertEquals("Science", records.first().subjectName)
            assertEquals(25, records.first().durationMinutes)

            assertTrue(repo.deleteAllLocalData().isSuccess)
            assertTrue(repo.observeFocusSessions().first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `home daily 5 opens all subjects when multiple subjects exist`() {
        val subjects = listOf(
            StudentSubject("maths_9", "Mathematics", 9L, false, "cobalt", 0L),
            StudentSubject("english_9", "English", 9L, false, "coral", 1L),
            StudentSubject("hindi_9", "Hindi", 9L, false, "plum", 2L)
        )
        var launchedSubjectId = ""

        composeTestRule.setContent {
            StudyBuddyTheme {
                HomeScreen(
                    data = StudyDashboardData(
                        profileState = ProfileLoadState.Present(UserProfile(classLevel = 9L)),
                        subjects = subjects
                    ),
                    profile = UserProfile(classLevel = 9L),
                    onOpenSubject = {},
                    onOpenTimetable = {},
                    onOpenProgress = {},
                    onOpenSettings = {},
                    onQuickAddHomework = {},
                    onQuickAddNote = {},
                    onAddCustomSubject = { _, _ -> },
                    onDismissTour = {},
                    onOpenHomeworkAll = {},
                    onOpenDailyPractice = { launchedSubjectId = it },
                    onOpenAiAssistant = {},
                    onOpenFocusTimer = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("today_practice_tile").performScrollTo().performClick()
        assertEquals(ALL_SUBJECTS_PRACTICE_ID, launchedSubjectId)
    }

    @Test
    fun `practice screen switches cleanly between all subjects and individual subjects`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val contentRepo = ContentRepository(context)
        val subjects = listOf(
            StudentSubject("maths_9", "Mathematics", 9L, false, "cobalt", 0L),
            StudentSubject("english_9", "English", 9L, false, "coral", 1L),
            StudentSubject("hindi_9", "Hindi", 9L, false, "plum", 2L)
        )

        composeTestRule.setContent {
            StudyBuddyTheme {
                PracticeScreen(
                    subjectId = ALL_SUBJECTS_PRACTICE_ID,
                    data = StudyDashboardData(
                        profileState = ProfileLoadState.Present(UserProfile(classLevel = 9L)),
                        subjects = subjects
                    ),
                    chaptersForSubject = { contentRepo.getChaptersForSubject(it) },
                    buildDailyQuestions = { subId ->
                        if (subId == ALL_SUBJECTS_PRACTICE_ID) {
                            contentRepo.getApprovedQuestionsForSubjects(subjects.map { it.subjectId }.toSet()).take(5)
                        } else {
                            contentRepo.getApprovedQuestionsForSubject(subId).take(5)
                        }
                    },
                    isBusy = false,
                    onBack = {},
                    onSaveSession = { _, _, _, _, _, _, _, _ -> },
                    onSaveCustomQuestion = { _, _, _, _, _, _, _, _, _ -> },
                    onDeleteCustomQuestion = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("All Subjects Practice").assertIsDisplayed()
        composeTestRule.onNodeWithTag("practice_subject_chip_english_9").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("English Practice").assertIsDisplayed()
    }

    @Test
    fun `focus timer screen shows daily stats, subject switcher, modes, goal input, and controls`() {
        val subjects = listOf(
            StudentSubject("maths_9", "Mathematics", 9L, false, "cobalt", 0L),
            StudentSubject("science_9", "Science", 9L, false, "emerald", 1L)
        )
        var selectedSubject = ""
        var selectedMode: FocusMode? = null
        var adjustedDelta = 0
        var goalTyped = ""
        var keepScreenToggled = false
        var alertToggled = false

        composeTestRule.setContent {
            StudyBuddyTheme {
                FocusTimerScreen(
                    state = FocusTimerUiState(
                        subjectId = "general",
                        subjectName = "General Study",
                        mode = FocusMode.POMODORO,
                        totalSeconds = 25 * 60,
                        remainingSeconds = 25 * 60
                    ),
                    subjects = subjects,
                    pendingHomework = listOf(
                        HomeworkItem(id = "hw1", subjectId = "maths_9", title = "Solve Ex 2.4", done = false)
                    ),
                    focusSessions = listOf(
                        FocusSessionRecord(
                            id = "f1",
                            subjectId = "maths_9",
                            subjectName = "Mathematics",
                            durationMinutes = 25,
                            completedDate = StudyDate.today().toIsoString()
                        )
                    ),
                    onBack = {},
                    onSelectSubject = { id, _ -> selectedSubject = id },
                    onSelectMode = { selectedMode = it },
                    onSelectMinutes = {},
                    onAdjustMinutes = { adjustedDelta = it },
                    onGoalChange = { goalTyped = it },
                    onToggleKeepScreenOn = { keepScreenToggled = true },
                    onToggleAlert = { alertToggled = true },
                    onToggleAutoBreakPrompt = {},
                    onStartBreak = {},
                    onStartNextRound = {},
                    onStartOrResume = {},
                    onPause = {},
                    onReset = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("focus_today_stats_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("25 min · 1 sessions").assertIsDisplayed()
        composeTestRule.onNodeWithTag("focus_subject_chip_maths_9").performScrollTo().performClick()
        assertEquals("maths_9", selectedSubject)

        composeTestRule.onNodeWithTag("focus_mode_sprint").performScrollTo().performClick()
        assertEquals(FocusMode.SPRINT, selectedMode)

        composeTestRule.onNodeWithTag("focus_plus_5_button").performScrollTo().performClick()
        assertEquals(5, adjustedDelta)

        composeTestRule.onNodeWithTag("focus_goal_input").performScrollTo().performTextReplacement("Finish Algebra sheet")
        assertEquals("Finish Algebra sheet", goalTyped)

        composeTestRule.onNodeWithTag("focus_keep_screen_switch").performScrollTo().performClick()
        assertTrue(keepScreenToggled)

        composeTestRule.onNodeWithTag("focus_alert_switch").performScrollTo().performClick()
        assertTrue(alertToggled)
    }

    @Test
    fun `default lavender and iris light theme exposes exact requested color tokens`() {
        assertEquals(ThemePreference.LIGHT.key, UserProfile().themeMode)

        var primaryColor: Color? = null
        var dashboardBg: Color? = null
        var cardSurface: Color? = null
        var sidebarBg: Color? = null
        var navBarBg: Color? = null
        var selectedNavTab: Color? = null
        var secondaryBtn: Color? = null
        var inputFieldBg: Color? = null
        var searchBarBg: Color? = null
        var aiBubbleBg: Color? = null
        var userBubbleBg: Color? = null
        var dividerColor: Color? = null

        composeTestRule.setContent {
            StudyBuddyTheme {
                primaryColor = MaterialTheme.colorScheme.primary
                dashboardBg = MaterialTheme.colorScheme.background
                cardSurface = MaterialTheme.colorScheme.surface
                sidebarBg = MaterialTheme.studyColors.sidebarBackground
                navBarBg = MaterialTheme.studyColors.navigationBarBackground
                selectedNavTab = MaterialTheme.studyColors.selectedNavTab
                secondaryBtn = MaterialTheme.studyColors.secondaryButtonContainer
                inputFieldBg = MaterialTheme.studyColors.inputFieldContainer
                searchBarBg = MaterialTheme.studyColors.searchBarContainer
                aiBubbleBg = MaterialTheme.studyColors.aiMessageContainer
                userBubbleBg = MaterialTheme.studyColors.userMessageContainer
                dividerColor = MaterialTheme.studyColors.divider
            }
        }
        composeTestRule.waitForIdle()

        assertEquals(Color(0xFFFFFFFF), sidebarBg)
        assertEquals(Color(0xFFF8F7FC), dashboardBg)
        assertEquals(Color(0xFFFFFFFF), cardSurface)
        assertEquals(Color(0xFF6254A6), primaryColor)
        assertEquals(Color(0xFFEFECF8), secondaryBtn)
        assertEquals(Color(0xFFFFFFFF), navBarBg)
        assertEquals(Color(0xFFEAE6F6), selectedNavTab)
        assertEquals(Color(0xFFFAF9FC), inputFieldBg)
        assertEquals(Color(0xFFF3F1F8), searchBarBg)
        assertEquals(Color(0xFFF1EFF8), aiBubbleBg)
        assertEquals(Color(0xFFE8EDFA), userBubbleBg)
        assertEquals(Color(0xFFEAE8F0), dividerColor)
    }
}
