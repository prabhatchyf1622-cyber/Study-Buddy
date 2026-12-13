package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.AiAssistantViewModel
import com.example.ai.provider.PlaceholderAiAssistantProvider
import com.example.data.content.ContentRepository
import com.example.data.local.ProfileLoadState
import com.example.data.local.StudyDatabase
import com.example.data.local.StudyRepository
import com.example.data.model.ThemePreference
import com.example.files.LocalAttachmentStore
import com.example.notifications.ReminderScheduler
import com.example.ui.GENERAL_FOCUS_SUBJECT_ID
import com.example.ui.StudyViewModel
import com.example.ui.components.StudyBottomNavBar
import com.example.ui.components.StudyNavTab
import com.example.ui.components.StudyNavigationRail
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.FocusTimerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HomeworkEditorScreen
import com.example.ui.screens.HomeworkListScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.NotesListScreen
import com.example.ui.screens.PracticeScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.screens.SubjectDetailScreen
import com.example.ui.screens.TestsScreen
import com.example.ui.screens.TimetableScreen
import com.example.ui.theme.StudyBuddyTheme

object StudyRoutes {
    const val HOME = "home"
    const val SUBJECT = "subject/{subjectId}"
    const val HOMEWORK_LIST = "homework?subjectId={subjectId}"
    const val HOMEWORK_EDIT = "homework_edit?homeworkId={homeworkId}&subjectId={subjectId}"
    const val PRACTICE = "practice/{subjectId}"
    const val TESTS = "tests/{subjectId}"
    const val NOTES_LIST = "notes?subjectId={subjectId}"
    const val NOTE_EDIT = "note_edit?noteId={noteId}&subjectId={subjectId}"
    const val TIMETABLE = "timetable"
    const val PROGRESS = "progress"
    const val FOCUS_TIMER = "focus/{subjectId}/{subjectName}"
    const val SETTINGS = "settings"
    const val AI_ASSISTANT = "ai_assistant?subjectId={subjectId}"

    fun subject(subjectId: String) = "subject/$subjectId"
    fun homeworkList(subjectId: String? = null) =
        if (subjectId == null) "homework" else "homework?subjectId=$subjectId"
    fun homeworkEdit(homeworkId: String? = null, subjectId: String? = null): String {
        val params = listOfNotNull(
            homeworkId?.let { "homeworkId=$it" },
            subjectId?.let { "subjectId=$it" }
        )
        return if (params.isEmpty()) "homework_edit" else "homework_edit?${params.joinToString("&")}"
    }
    fun practice(subjectId: String) = "practice/$subjectId"
    fun tests(subjectId: String) = "tests/$subjectId"
    fun notesList(subjectId: String? = null) =
        if (subjectId == null) "notes" else "notes?subjectId=$subjectId"
    fun noteEdit(noteId: String? = null, subjectId: String? = null): String {
        val params = listOfNotNull(
            noteId?.let { "noteId=$it" },
            subjectId?.let { "subjectId=$it" }
        )
        return if (params.isEmpty()) "note_edit" else "note_edit?${params.joinToString("&")}"
    }
    fun focusTimer(subjectId: String, subjectName: String): String =
        "focus/$subjectId/${java.net.URLEncoder.encode(subjectName, "UTF-8")}"
    fun aiAssistant(subjectId: String? = null): String =
        if (subjectId == null) "ai_assistant" else "ai_assistant?subjectId=$subjectId"
}

private fun navigateTopLevelTab(navController: NavHostController, tab: StudyNavTab) {
    val route = when (tab) {
        StudyNavTab.HOME -> StudyRoutes.HOME
        StudyNavTab.HOMEWORK -> StudyRoutes.homeworkList()
        StudyNavTab.AI_TUTOR -> StudyRoutes.aiAssistant()
        StudyNavTab.NOTES -> StudyRoutes.notesList()
        StudyNavTab.TIMETABLE -> StudyRoutes.TIMETABLE
        StudyNavTab.PROGRESS -> StudyRoutes.PROGRESS
    }
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StudyBuddyAppRoot()
        }
    }
}

@Composable
fun StudyBuddyAppRoot() {
    val viewModel: StudyViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = StudyDatabase.getInstance(app)
                StudyViewModel(
                    repository = StudyRepository(db),
                    contentRepository = ContentRepository(app),
                    attachmentStore = LocalAttachmentStore(app),
                    reminderScheduler = ReminderScheduler(app)
                )
            }
        }
    )

    val aiViewModel: AiAssistantViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = StudyDatabase.getInstance(app)
                AiAssistantViewModel.create(
                    db = db,
                    studyRepository = StudyRepository(db),
                    contentRepository = ContentRepository(app),
                    reminderScheduler = ReminderScheduler(app),
                    provider = PlaceholderAiAssistantProvider()
                )
            }
        }
    )

    val data by viewModel.dashboardState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val focusState by viewModel.focusTimer.collectAsStateWithLifecycle()

    val themePref = when (val ps = data.profileState) {
        is ProfileLoadState.Present -> ThemePreference.fromKey(ps.profile.themeMode)
        else -> ThemePreference.LIGHT
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        val msg = feedback
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    StudyBuddyTheme(themePreference = themePref) {
        when (val ps = data.profileState) {
            ProfileLoadState.Loading -> {
                Scaffold { innerPadding ->
                    Box(
                        modifier = Modifier.fillMaxSize().padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text("Loading your shelf…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            ProfileLoadState.Missing -> {
                Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        SetupScreen(
                            bundledSubjectsForClass = { viewModel.bundledSubjectsForClass(it) },
                            isBusy = isBusy,
                            onCompleteSetup = { cls, bundled, customNames ->
                                viewModel.completeInitialSetup(cls, bundled, customNames)
                            }
                        )
                    }
                }
            }

            is ProfileLoadState.Present -> {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route
                val currentSubjectArg = navBackStackEntry?.arguments?.getString("subjectId")

                val aiStatus by aiViewModel.statusMessage.collectAsStateWithLifecycle()
                LaunchedEffect(aiStatus) {
                    val msg = aiStatus
                    if (msg != null) {
                        viewModel.showMessage(msg)
                        aiViewModel.clearStatusMessage()
                    }
                }

                val activeTab: StudyNavTab? = when (currentRoute) {
                    StudyRoutes.HOME -> StudyNavTab.HOME
                    StudyRoutes.HOMEWORK_LIST -> if (currentSubjectArg == null) StudyNavTab.HOMEWORK else null
                    StudyRoutes.AI_ASSISTANT -> if (currentSubjectArg == null) StudyNavTab.AI_TUTOR else null
                    StudyRoutes.NOTES_LIST -> if (currentSubjectArg == null) StudyNavTab.NOTES else null
                    StudyRoutes.TIMETABLE -> StudyNavTab.TIMETABLE
                    StudyRoutes.PROGRESS -> StudyNavTab.PROGRESS
                    else -> null
                }
                val pendingHomeworkCount = remember(data.homework) {
                    data.homework.count { !it.done }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        containerColor = MaterialTheme.colorScheme.background,
                        bottomBar = {
                            if (activeTab != null && !useNavRail) {
                                StudyBottomNavBar(
                                    selectedTab = activeTab,
                                    pendingHomeworkCount = pendingHomeworkCount,
                                    onSelectTab = { tab -> navigateTopLevelTab(navController, tab) }
                                )
                            }
                        },
                        contentWindowInsets = WindowInsets(0, 0, 0, 0)
                    ) { shellPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(shellPadding)
                                .consumeWindowInsets(shellPadding)
                        ) {
                            if (activeTab != null && useNavRail) {
                                StudyNavigationRail(
                                    selectedTab = activeTab,
                                    pendingHomeworkCount = pendingHomeworkCount,
                                    onSelectTab = { tab -> navigateTopLevelTab(navController, tab) }
                                )
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                NavHost(
                                    navController = navController,
                                    startDestination = StudyRoutes.HOME
                                ) {
                                    composable(StudyRoutes.HOME) {
                                        HomeScreen(
                                            data = data,
                                            profile = ps.profile,
                                            onOpenSubject = { subId -> navController.navigate(StudyRoutes.subject(subId)) },
                                            onOpenTimetable = { navigateTopLevelTab(navController, StudyNavTab.TIMETABLE) },
                                            onOpenProgress = { navigateTopLevelTab(navController, StudyNavTab.PROGRESS) },
                                            onOpenSettings = { navController.navigate(StudyRoutes.SETTINGS) },
                                            onQuickAddHomework = { navController.navigate(StudyRoutes.homeworkEdit()) },
                                            onQuickAddNote = { navController.navigate(StudyRoutes.noteEdit()) },
                                            onAddCustomSubject = { name, color -> viewModel.addCustomSubject(name, color) },
                                            onDismissTour = { viewModel.markTourCompleted() },
                                            onOpenHomeworkAll = { navigateTopLevelTab(navController, StudyNavTab.HOMEWORK) },
                                            onOpenDailyPractice = { subId -> navController.navigate(StudyRoutes.practice(subId)) },
                                            onOpenAiAssistant = { navigateTopLevelTab(navController, StudyNavTab.AI_TUTOR) },
                                            onOpenFocusTimer = {
                                                viewModel.openFocusTimer(GENERAL_FOCUS_SUBJECT_ID, "General Study")
                                                navController.navigate(StudyRoutes.focusTimer(GENERAL_FOCUS_SUBJECT_ID, "General Study"))
                                            }
                                        )
                                    }

                                        composable(StudyRoutes.SUBJECT) { entry ->
                                            val subjectId = entry.arguments?.getString("subjectId").orEmpty()
                                            SubjectDetailScreen(
                                                subjectId = subjectId,
                                                data = data,
                                                chapters = remember(subjectId) { viewModel.chaptersForSubject(subjectId) },
                                                onBack = { navController.popBackStack() },
                                                onOpenHomework = { navController.navigate(StudyRoutes.homeworkList(subjectId)) },
                                                onOpenPractice = { navController.navigate(StudyRoutes.practice(subjectId)) },
                                                onOpenTests = { navController.navigate(StudyRoutes.tests(subjectId)) },
                                                onOpenNotes = { navController.navigate(StudyRoutes.notesList(subjectId)) },
                                                onOpenFocusTimer = { subName ->
                                                    viewModel.openFocusTimer(subjectId, subName)
                                                    navController.navigate(StudyRoutes.focusTimer(subjectId, subName))
                                                },
                                                onOpenAiAssistant = { navController.navigate(StudyRoutes.aiAssistant(subjectId)) },
                                                onCycleChapterStatus = { chId, current, exists ->
                                                    viewModel.cycleChapterStatus(subjectId, chId, current, exists)
                                                }
                                            )
                                        }

                                        composable(
                                            route = StudyRoutes.HOMEWORK_LIST,
                                            arguments = listOf(navArgument("subjectId") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = null
                                            })
                                        ) { entry ->
                                            val subjectId = entry.arguments?.getString("subjectId")
                                            HomeworkListScreen(
                                                subjectIdFilter = subjectId,
                                                data = data,
                                                onBack = { navController.popBackStack() },
                                                onAddHomework = { defSub -> navController.navigate(StudyRoutes.homeworkEdit(subjectId = defSub)) },
                                                onEditHomework = { item -> navController.navigate(StudyRoutes.homeworkEdit(homeworkId = item.id)) },
                                                onToggleDone = { item -> viewModel.toggleHomeworkDone(item) },
                                                onDeleteHomework = { item -> viewModel.deleteHomework(item) },
                                                showBack = subjectId != null
                                            )
                                        }

                                        composable(
                                            route = StudyRoutes.HOMEWORK_EDIT,
                                            arguments = listOf(
                                                navArgument("homeworkId") { type = NavType.StringType; nullable = true; defaultValue = null },
                                                navArgument("subjectId") { type = NavType.StringType; nullable = true; defaultValue = null }
                                            )
                                        ) { entry ->
                                            val hwId = entry.arguments?.getString("homeworkId")
                                            val defSub = entry.arguments?.getString("subjectId")
                                            val existing = data.homework.firstOrNull { it.id == hwId }
                                            HomeworkEditorScreen(
                                                existingItem = existing,
                                                defaultSubjectId = defSub,
                                                subjects = data.subjects,
                                                attachmentStore = viewModel.attachmentStore,
                                                isBusy = isBusy,
                                                onSave = { subId, title, desc, due, rem, attachments ->
                                                    viewModel.saveHomework(
                                                        existingItem = existing,
                                                        subjectId = subId,
                                                        title = title,
                                                        description = desc,
                                                        dueDate = due,
                                                        reminderEnabled = rem,
                                                        chapterId = existing?.chapterId,
                                                        localAttachmentIds = attachments
                                                    ) {
                                                        navController.popBackStack()
                                                    }
                                                },
                                                onCancel = { navController.popBackStack() },
                                                onShowMessage = { viewModel.showMessage(it) }
                                            )
                                        }

                                        composable(StudyRoutes.PRACTICE) { entry ->
                                            val subjectId = entry.arguments?.getString("subjectId").orEmpty()
                                            PracticeScreen(
                                                subjectId = subjectId,
                                                data = data,
                                                chaptersForSubject = { subId -> viewModel.chaptersForSubject(subId) },
                                                buildDailyQuestions = { subId -> viewModel.buildDailyPracticeQuestions(subId) },
                                                isBusy = isBusy,
                                                onBack = { navController.popBackStack() },
                                                onSaveSession = { sessionId, targetSubId, qIds, answers, correct, total, selfScore, onSaved ->
                                                    viewModel.savePracticeSession(sessionId, targetSubId, qIds, answers, correct, total, selfScore, onSaved)
                                                },
                                                onSaveCustomQuestion = { targetSubId, chId, qType, prompt, opts, corrId, accepted, modelAns, onSaved ->
                                                    viewModel.saveCustomQuestion(targetSubId, chId, qType, prompt, opts, corrId, accepted, modelAns, onSaved)
                                                },
                                                onDeleteCustomQuestion = { qId -> viewModel.deleteCustomQuestion(qId) }
                                            )
                                        }

                                        composable(StudyRoutes.TESTS) { entry ->
                                            val subjectId = entry.arguments?.getString("subjectId").orEmpty()
                                            val pool = remember(subjectId) { viewModel.contentRepository.getApprovedQuestionsForSubject(subjectId) }
                                            TestsScreen(
                                                subjectId = subjectId,
                                                data = data,
                                                chapters = remember(subjectId) { viewModel.chaptersForSubject(subjectId) },
                                                mockPool = pool,
                                                onBack = { navController.popBackStack() },
                                                onSaveExam = { existing, title, date, chIds, onSaved ->
                                                    viewModel.saveExam(existing, title, subjectId, date, chIds, onSaved)
                                                },
                                                onRecordMarks = { exId, score, max -> viewModel.recordExamMarks(exId, score, max) },
                                                onDeleteExam = { exId -> viewModel.deleteExam(exId) },
                                                onSaveMockAttempt = { attId, qIds, answers, score, max, dur, startedMillis ->
                                                    viewModel.saveMockAttempt(attId, subjectId, qIds, answers, score, max, dur, startedMillis)
                                                }
                                            )
                                        }

                                        composable(
                                            route = StudyRoutes.NOTES_LIST,
                                            arguments = listOf(navArgument("subjectId") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = null
                                            })
                                        ) { entry ->
                                            val subjectId = entry.arguments?.getString("subjectId")
                                            NotesListScreen(
                                                subjectIdFilter = subjectId,
                                                data = data,
                                                onBack = { navController.popBackStack() },
                                                onCreateNote = { defSub -> navController.navigate(StudyRoutes.noteEdit(subjectId = defSub)) },
                                                onEditNote = { note -> navController.navigate(StudyRoutes.noteEdit(noteId = note.id)) },
                                                onDeleteNote = { note -> viewModel.deleteNote(note) },
                                                showBack = subjectId != null
                                            )
                                        }

                                        composable(
                                            route = StudyRoutes.NOTE_EDIT,
                                            arguments = listOf(
                                                navArgument("noteId") { type = NavType.StringType; nullable = true; defaultValue = null },
                                                navArgument("subjectId") { type = NavType.StringType; nullable = true; defaultValue = null }
                                            )
                                        ) { entry ->
                                            val noteId = entry.arguments?.getString("noteId")
                                            val defSub = entry.arguments?.getString("subjectId")
                                            val existing = data.notes.firstOrNull { it.id == noteId }
                                            NoteEditorScreen(
                                                existingNote = existing,
                                                defaultSubjectId = defSub,
                                                subjects = data.subjects,
                                                chaptersForSubject = { viewModel.chaptersForSubject(it) },
                                                attachmentStore = viewModel.attachmentStore,
                                                isBusy = isBusy,
                                                onSave = { subId, chId, title, body, attachments ->
                                                    viewModel.saveNote(existing, subId, chId, title, body, attachments) {
                                                        navController.popBackStack()
                                                    }
                                                },
                                                onCancel = { navController.popBackStack() },
                                                onShowMessage = { viewModel.showMessage(it) }
                                            )
                                        }

                                        composable(StudyRoutes.TIMETABLE) {
                                            TimetableScreen(
                                                data = data,
                                                onBack = { navController.popBackStack() },
                                                onSaveEntry = { existing, day, period, start, end, subId, room, onSaved ->
                                                    viewModel.saveTimetableEntry(existing, day, period, start, end, subId, room, onSaved)
                                                },
                                                onDeleteEntry = { entryId -> viewModel.deleteTimetableEntry(entryId) },
                                                showBack = true
                                            )
                                        }

                                        composable(StudyRoutes.PROGRESS) {
                                            ProgressScreen(
                                                data = data,
                                                onBack = { navController.popBackStack() },
                                                showBack = false
                                            )
                                        }

                                        composable(StudyRoutes.FOCUS_TIMER) {
                                            FocusTimerScreen(
                                                state = focusState,
                                                subjects = data.subjects,
                                                pendingHomework = data.homework,
                                                focusSessions = data.focusSessions,
                                                onBack = { navController.popBackStack() },
                                                onSelectSubject = { subId, subName -> viewModel.selectFocusSubject(subId, subName) },
                                                onSelectMode = { mode -> viewModel.selectFocusMode(mode) },
                                                onSelectMinutes = { viewModel.setFocusDurationMinutes(it) },
                                                onAdjustMinutes = { viewModel.adjustFocusMinutes(it) },
                                                onGoalChange = { viewModel.setFocusGoal(it) },
                                                onToggleKeepScreenOn = { viewModel.toggleKeepScreenOn() },
                                                onToggleAlert = { viewModel.toggleFocusAlert() },
                                                onToggleAutoBreakPrompt = { viewModel.toggleAutoBreakPrompt() },
                                                onStartBreak = { viewModel.startRecommendedBreak() },
                                                onStartNextRound = { viewModel.startNextFocusRound() },
                                                onStartOrResume = { viewModel.startOrResumeFocusTimer() },
                                                onPause = { viewModel.pauseFocusTimer() },
                                                onReset = { viewModel.resetFocusTimer() }
                                            )
                                        }

                                        composable(StudyRoutes.SETTINGS) {
                                            SettingsScreen(
                                                profile = ps.profile,
                                                isBusy = isBusy,
                                                onBack = { navController.popBackStack() },
                                                onSwitchClass = { cls -> viewModel.switchClassLevel(cls) },
                                                onSetTheme = { pref -> viewModel.setThemePreference(pref) },
                                                onUpdateReminders = { ev, mo -> viewModel.updateReminderTimes(ev, mo) },
                                                onResetAllData = {
                                                    viewModel.resetAllLocalData(
                                                        onComplete = { viewModel.showMessage("All local data deleted.") },
                                                        onFailure = { msg -> viewModel.showMessage(msg) }
                                                    )
                                                }
                                            )
                                        }

                                        composable(
                                            route = StudyRoutes.AI_ASSISTANT,
                                            arguments = listOf(navArgument("subjectId") {
                                                type = NavType.StringType
                                                nullable = true
                                                defaultValue = null
                                            })
                                        ) { entry ->
                                            val initialSubjectId = entry.arguments?.getString("subjectId")
                                            LaunchedEffect(initialSubjectId) {
                                                aiViewModel.ensureSessionInitialized(initialSubjectId)
                                            }
                                            val aiHeader by aiViewModel.headerState.collectAsStateWithLifecycle()
                                            val aiSession by aiViewModel.activeSession.collectAsStateWithLifecycle()
                                            val aiSessions by aiViewModel.sessions.collectAsStateWithLifecycle()
                                            val aiMessages by aiViewModel.messages.collectAsStateWithLifecycle()
                                            val aiResponse by aiViewModel.responseState.collectAsStateWithLifecycle()
                                            val aiLang by aiViewModel.preferredLanguage.collectAsStateWithLifecycle()

                                            AiAssistantScreen(
                                                headerState = aiHeader,
                                                activeSession = aiSession,
                                                sessions = aiSessions,
                                                messages = aiMessages,
                                                responseState = aiResponse,
                                                preferredLanguage = aiLang,
                                                isLiveCloudBackend = aiViewModel.isLiveCloudBackend,
                                                showBack = initialSubjectId != null,
                                                onBack = { navController.popBackStack() },
                                                onSendMessage = { aiViewModel.sendMessage(it) },
                                                onStopStreaming = { aiViewModel.stopStreaming() },
                                                onStartNewChat = { aiViewModel.startNewChat(initialSubjectId) },
                                                onSelectSession = { aiViewModel.selectSession(it) },
                                                onToggleSaveSession = { aiViewModel.toggleSaveSession(it) },
                                                onSaveAndRenameSession = { id, title, markSaved ->
                                                    aiViewModel.saveAndRenameSession(id, title, markSaved)
                                                },
                                                onSaveReplyToNotes = { content, title ->
                                                    aiViewModel.saveReplyToNotes(content, title)
                                                },
                                                onSaveFullChatToNotes = { id ->
                                                    aiViewModel.saveFullChatToNotes(id)
                                                },
                                                onDeleteSession = { aiViewModel.deleteSession(it) },
                                                onSelectLanguage = { aiViewModel.setPreferredLanguage(it) },
                                                onSelectSubjectContext = { aiViewModel.setActiveSubject(it) },
                                                onToggleLock = { aiViewModel.toggleSessionLock() },
                                                onDismissError = { aiViewModel.dismissError() }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
