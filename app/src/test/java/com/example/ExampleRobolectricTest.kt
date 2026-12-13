package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import com.example.data.model.UserProfile
import com.example.ui.StudyDashboardData
import com.example.ui.components.StudyBottomNavBar
import com.example.ui.components.StudyDrawerContent
import com.example.ui.components.StudyNavTab
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.theme.StudyBuddyTheme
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
@Config(sdk = [36])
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
    fun `home screen displays menu button and triggers drawer callback`() {
        var menuOpened = false

        composeTestRule.setContent {
            StudyBuddyTheme {
                HomeScreen(
                    data = StudyDashboardData(profileState = ProfileLoadState.Present(UserProfile(classLevel = 10L))),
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
                    onOpenMenu = { menuOpened = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_ai_tutor_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_menu_button").assertIsDisplayed().performClick()
        assertTrue(menuOpened)
    }

    @Test
    fun `navigation drawer menu exposes all study sections and actions`() {
        var openedSettings = false
        var openedFocus = false

        composeTestRule.setContent {
            StudyBuddyTheme {
                StudyDrawerContent(
                    classLevel = 10L,
                    selectedTab = StudyNavTab.HOME,
                    pendingHomeworkCount = 2,
                    hasSubjects = true,
                    onSelectTab = {},
                    onOpenFocusTimer = { openedFocus = true },
                    onOpenSettings = { openedSettings = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Subject Shelves").assertIsDisplayed()
        composeTestRule.onNodeWithText("All Homework").assertIsDisplayed()
        composeTestRule.onNodeWithText("AI Study Tutor").assertIsDisplayed()
        composeTestRule.onNodeWithText("All Notes").assertIsDisplayed()
        composeTestRule.onNodeWithText("Weekly Timetable").assertIsDisplayed()
        composeTestRule.onNodeWithText("Progress & Streaks").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawer_nav_ai_tutor").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawer_focus_timer").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("drawer_settings").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(openedFocus)
        assertTrue(openedSettings)
    }

    @Test
    fun `ai assistant screen displays Firebase sample notice, messages, clarification chips, and lock toggle`() {
        var sentText = ""
        var lockToggled = false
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
                    activeSession = AiChatSessionEntity(id = "s1", studentId = "main", classLevel = 10),
                    sessions = emptyList(),
                    messages = sampleMessages,
                    responseState = AiResponseState.Idle,
                    preferredLanguage = AssistantLanguage.AUTO,
                    isLiveCloudBackend = false,
                    onBack = {},
                    onSendMessage = { sentText = it },
                    onStopStreaming = {},
                    onStartNewChat = {},
                    onSelectSession = {},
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

        composeTestRule.onNodeWithTag("ai_lock_toggle_button").performClick()
        assertTrue(lockToggled)
    }
}
