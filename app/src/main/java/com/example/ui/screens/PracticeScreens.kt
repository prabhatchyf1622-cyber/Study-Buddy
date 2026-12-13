package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BundledChapter
import com.example.data.model.BundledQuestion
import com.example.data.model.CustomQuestion
import com.example.data.model.QuestionType
import com.example.domain.StudyBadges
import com.example.domain.StudyLogic
import com.example.ui.ALL_SUBJECTS_PRACTICE_ID
import com.example.ui.StudyDashboardData
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StudyBackTopBar
import com.example.ui.components.studyDividerBorder
import com.example.ui.components.studyFilterChipColors
import com.example.ui.components.studyInputFieldColors
import com.example.ui.components.studySecondaryOutlinedButtonColors
import com.example.ui.theme.studyColors
import java.util.UUID

@Composable
fun PracticeScreen(
    subjectId: String,
    data: StudyDashboardData,
    chaptersForSubject: (String) -> List<BundledChapter>,
    buildDailyQuestions: (String) -> List<BundledQuestion>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSaveSession: (
        sessionId: String,
        subjectId: String,
        questionIds: List<String>,
        answers: List<Map<String, Any>>,
        correctCount: Int,
        questionCount: Int,
        selfAssessmentScore: Int?,
        onSaved: (List<String>) -> Unit
    ) -> Unit,
    onSaveCustomQuestion: (
        targetSubjectId: String,
        chapterId: String,
        questionType: String,
        prompt: String,
        options: List<Map<String, String>>,
        correctOptionId: String?,
        acceptedAnswers: List<String>,
        modelAnswer: String?,
        onSaved: () -> Unit
    ) -> Unit,
    onDeleteCustomQuestion: (String) -> Unit
) {
    var selectedSubjectId by remember(subjectId) { mutableStateOf(subjectId) }
    val subjectNameMap = remember(data.subjects) {
        data.subjects.associate { it.subjectId to it.displayName }
    }
    val subjectName = if (selectedSubjectId == ALL_SUBJECTS_PRACTICE_ID) {
        "All Subjects"
    } else {
        subjectNameMap[selectedSubjectId] ?: "Practice"
    }
    var activeTab by remember { mutableIntStateOf(0) }
    var showCreateCustom by remember { mutableStateOf(false) }

    val dailyQuestions = remember(selectedSubjectId, data.subjects, data.customQuestions) {
        buildDailyQuestions(selectedSubjectId)
    }
    val customForSubject = remember(data.customQuestions, selectedSubjectId) {
        if (selectedSubjectId == ALL_SUBJECTS_PRACTICE_ID) data.customQuestions
        else data.customQuestions.filter { it.subjectId == selectedSubjectId }
    }
    val customTargetSubjectId = remember(selectedSubjectId, data.subjects) {
        if (selectedSubjectId == ALL_SUBJECTS_PRACTICE_ID) data.subjects.firstOrNull()?.subjectId.orEmpty()
        else selectedSubjectId
    }
    val chaptersForCustom = remember(customTargetSubjectId) {
        chaptersForSubject(customTargetSubjectId)
    }

    Scaffold(
        topBar = { StudyBackTopBar(title = "$subjectName Practice", onBack = onBack) },
        floatingActionButton = {
            if (activeTab == 1 && customTargetSubjectId.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { showCreateCustom = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_custom_question_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add custom question")
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
            ) {
                if (data.subjects.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("practice_subject_switcher")
                    ) {
                        item(key = ALL_SUBJECTS_PRACTICE_ID) {
                            FilterChip(
                                selected = selectedSubjectId == ALL_SUBJECTS_PRACTICE_ID,
                                onClick = { selectedSubjectId = ALL_SUBJECTS_PRACTICE_ID },
                                colors = studyFilterChipColors(),
                                label = { Text("All Subjects") },
                                modifier = Modifier.testTag("practice_subject_chip_all")
                            )
                        }
                        items(data.subjects, key = { it.subjectId }) { sub ->
                            FilterChip(
                                selected = selectedSubjectId == sub.subjectId,
                                onClick = { selectedSubjectId = sub.subjectId },
                                colors = studyFilterChipColors(),
                                label = { Text(sub.displayName) },
                                modifier = Modifier.testTag("practice_subject_chip_${sub.subjectId}")
                            )
                        }
                    }
                }

                TabRow(
                    selectedTabIndex = activeTab,
                    containerColor = MaterialTheme.studyColors.navigationBarBackground,
                    contentColor = MaterialTheme.colorScheme.primary,
                    divider = { HorizontalDivider(color = MaterialTheme.studyColors.divider) }
                ) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        text = { Text("Daily Set (${dailyQuestions.size})") }
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        text = { Text("My Questions (${customForSubject.size})") }
                    )
                }

                if (activeTab == 0) {
                    key(selectedSubjectId, dailyQuestions.map { it.id }) {
                        DailyPracticeRunner(
                            questions = dailyQuestions,
                            subjectNameMap = subjectNameMap,
                            isAllSubjects = selectedSubjectId == ALL_SUBJECTS_PRACTICE_ID,
                            isBusy = isBusy,
                            onSaveSession = { sessionId, qIds, answers, correct, total, selfScore, onSaved ->
                                onSaveSession(sessionId, selectedSubjectId, qIds, answers, correct, total, selfScore, onSaved)
                            },
                            onSwitchToCustom = {
                                activeTab = 1
                                showCreateCustom = true
                            }
                        )
                    }
                } else {
                    CustomQuestionsTab(
                        questions = customForSubject,
                        subjectNameMap = subjectNameMap,
                        onDelete = onDeleteCustomQuestion,
                        onAdd = { showCreateCustom = true }
                    )
                }
            }
        }
    }

    if (showCreateCustom && customTargetSubjectId.isNotEmpty()) {
        CreateCustomQuestionDialog(
            chapters = chaptersForCustom,
            onSave = { chId, qType, prompt, options, correctId, accepted, modelAns ->
                onSaveCustomQuestion(customTargetSubjectId, chId, qType, prompt, options, correctId, accepted, modelAns) {
                    showCreateCustom = false
                }
            },
            onDismiss = { showCreateCustom = false }
        )
    }
}

@Composable
private fun DailyPracticeRunner(
    questions: List<BundledQuestion>,
    subjectNameMap: Map<String, String>,
    isAllSubjects: Boolean,
    isBusy: Boolean,
    onSaveSession: (
        sessionId: String,
        questionIds: List<String>,
        answers: List<Map<String, Any>>,
        correctCount: Int,
        questionCount: Int,
        selfAssessmentScore: Int?,
        onSaved: (List<String>) -> Unit
    ) -> Unit,
    onSwitchToCustom: () -> Unit
) {
    if (questions.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            EmptyStateCard(
                icon = Icons.Default.Quiz,
                title = "No bundled questions for this subject yet",
                description = "Bundled practice questions cover all standard CBSE subjects. You can add your own questions for this custom subject anytime!",
                actionLabel = "Add My Own Question",
                onAction = onSwitchToCustom
            )
        }
        return
    }

    val stableSessionId = remember(questions) { UUID.randomUUID().toString() }
    var currentIndex by remember { mutableIntStateOf(0) }
    val mcqAnswers = remember { mutableStateMapOf<String, String>() }
    val shortAnswers = remember { mutableStateMapOf<String, String>() }
    val longResponses = remember { mutableStateMapOf<String, String>() }
    val longSelfMarks = remember { mutableStateMapOf<String, Int>() } // 0 = Needs Review, 1 = Got It
    var modelRevealedFor by remember { mutableStateOf(setOf<String>()) }
    var submitted by remember { mutableStateOf(false) }
    var savedOnce by remember { mutableStateOf(false) }
    var newlyEarnedBadges by remember { mutableStateOf<List<String>>(emptyList()) }
    var showLeaveWarning by remember { mutableStateOf(false) }

    val hasProgress = !submitted && (mcqAnswers.isNotEmpty() || shortAnswers.isNotEmpty() || longResponses.isNotEmpty())
    BackHandler(enabled = hasProgress) { showLeaveWarning = true }

    if (submitted) {
        val objectiveCorrect = questions.count { q ->
            when (q.type) {
                QuestionType.MCQ -> StudyLogic.gradeMcq(q, mcqAnswers[q.id])
                QuestionType.SHORT -> StudyLogic.gradeShortAnswer(q, shortAnswers[q.id].orEmpty())
                QuestionType.LONG -> false
            }
        }
        val objectiveTotal = questions.count { it.type != QuestionType.LONG }
        val longSelfTotal = longSelfMarks.values.sum()

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Practice Complete", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = if (objectiveTotal > 0) "Auto-marked score: $objectiveCorrect / $objectiveTotal" else "Self-assessed session",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (questions.any { it.type == QuestionType.LONG }) {
                            Text(
                                text = "Self-assessed long answers marked understood: $longSelfTotal",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (!savedOnce) {
                            Spacer(Modifier.height(6.dp))
                            Button(
                                onClick = {
                                    val answerMaps = questions.map { q ->
                                        when (q.type) {
                                            QuestionType.MCQ -> mapOf(
                                                "questionId" to q.id,
                                                "type" to "MCQ",
                                                "response" to (mcqAnswers[q.id] ?: ""),
                                                "correct" to StudyLogic.gradeMcq(q, mcqAnswers[q.id])
                                            )
                                            QuestionType.SHORT -> mapOf(
                                                "questionId" to q.id,
                                                "type" to "SHORT",
                                                "response" to (shortAnswers[q.id] ?: ""),
                                                "correct" to StudyLogic.gradeShortAnswer(q, shortAnswers[q.id].orEmpty())
                                            )
                                            QuestionType.LONG -> mapOf(
                                                "questionId" to q.id,
                                                "type" to "LONG",
                                                "selfRated" to (longSelfMarks[q.id] ?: 0)
                                            )
                                        }
                                    }
                                    onSaveSession(
                                        stableSessionId,
                                        questions.map { it.id },
                                        answerMaps,
                                        objectiveCorrect,
                                        questions.size,
                                        longSelfTotal.takeIf { questions.any { q -> q.type == QuestionType.LONG } }
                                    ) { badges ->
                                        savedOnce = true
                                        newlyEarnedBadges = badges
                                    }
                                },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("save_practice_session_button")
                            ) {
                                if (isBusy) CircularProgressIndicator(modifier = Modifier.size(20.dp))
                                else Text("Save Session & Update Streak")
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                Text("Saved to your streak!", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            if (newlyEarnedBadges.isNotEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            val names = newlyEarnedBadges.mapNotNull { id -> StudyBadges.ALL.firstOrNull { it.id == id }?.title }
                            Text("Badge unlocked: ${names.joinToString(", ")}", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }

            items(questions, key = { it.id }) { q ->
                val isCorrect = when (q.type) {
                    QuestionType.MCQ -> StudyLogic.gradeMcq(q, mcqAnswers[q.id])
                    QuestionType.SHORT -> StudyLogic.gradeShortAnswer(q, shortAnswers[q.id].orEmpty())
                    QuestionType.LONG -> (longSelfMarks[q.id] ?: 0) == 1
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = studyDividerBorder()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(q.prompt, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = when (q.type) {
                                QuestionType.LONG -> if (isCorrect) "Self-assessment: Got it" else "Self-assessment: Needs review"
                                else -> if (isCorrect) "Correct" else "Incorrect"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isCorrect) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                        )
                        if (q.explanation.isNotBlank()) {
                            Text(q.explanation, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        return
    }

    val question = questions[currentIndex]
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (questions.size < 5) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Showing ${questions.size} available reviewed questions for this subject.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Question ${currentIndex + 1} of ${questions.size}", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val qSubjectLabel = subjectNameMap[question.subjectId]
                if (isAllSubjects && qSubjectLabel != null) {
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                            text = qSubjectLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        text = question.type.name,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
        LinearProgressIndicator(
            progress = { (currentIndex + 1).toFloat() / questions.size.toFloat() },
            modifier = Modifier.fillMaxWidth()
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = studyDividerBorder()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(question.prompt, style = MaterialTheme.typography.titleLarge)

                when (question.type) {
                    QuestionType.MCQ -> {
                        val selected = mcqAnswers[question.id]
                        question.options.forEach { opt ->
                            val isChosen = selected == opt.id
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { mcqAnswers[question.id] = opt.id },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isChosen) MaterialTheme.studyColors.selectedNavTab
                                else MaterialTheme.studyColors.inputFieldContainer,
                                border = if (isChosen) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                else studyDividerBorder()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = isChosen, onClick = { mcqAnswers[question.id] = opt.id })
                                    Spacer(Modifier.width(8.dp))
                                    Text(opt.text, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    }

                    QuestionType.SHORT -> {
                        OutlinedTextField(
                            value = shortAnswers[question.id].orEmpty(),
                            onValueChange = { shortAnswers[question.id] = it },
                            label = { Text("Your answer") },
                            singleLine = true,
                            colors = studyInputFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("practice_short_input")
                        )
                    }

                    QuestionType.LONG -> {
                        OutlinedTextField(
                            value = longResponses[question.id].orEmpty(),
                            onValueChange = { longResponses[question.id] = it },
                            label = { Text("Write your key points (optional)") },
                            minLines = 3,
                            colors = studyInputFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        val revealed = question.id in modelRevealedFor
                        OutlinedButton(
                            onClick = { modelRevealedFor = modelRevealedFor + question.id },
                            colors = studySecondaryOutlinedButtonColors(),
                            border = studyDividerBorder()
                        ) {
                            Text(if (revealed) "Model Answer Shown" else "Reveal Model Answer & Self-Check")
                        }
                        if (revealed) {
                            Surface(
                                color = MaterialTheme.studyColors.aiMessageContainer,
                                border = studyDividerBorder(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Model Answer (Self-Assessment)", style = MaterialTheme.typography.labelLarge)
                                    Text(question.modelAnswer.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                                    question.rubricPoints.forEach { pt ->
                                        Text("• $pt", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        val mark = longSelfMarks[question.id]
                                        FilterChip(
                                            selected = mark == 1,
                                            onClick = { longSelfMarks[question.id] = 1 },
                                            colors = studyFilterChipColors(),
                                            label = { Text("Got It") }
                                        )
                                        FilterChip(
                                            selected = mark == 0,
                                            onClick = { longSelfMarks[question.id] = 0 },
                                            colors = studyFilterChipColors(),
                                            label = { Text("Needs Review") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(
                onClick = { if (currentIndex > 0) currentIndex-- },
                enabled = currentIndex > 0,
                colors = studySecondaryOutlinedButtonColors(),
                border = studyDividerBorder()
            ) {
                Text("Previous")
            }
            if (currentIndex < questions.lastIndex) {
                Button(onClick = { currentIndex++ }) {
                    Text("Next")
                }
            } else {
                Button(
                    onClick = { submitted = true },
                    modifier = Modifier.testTag("submit_practice_button")
                ) {
                    Text("Finish Practice")
                }
            }
        }
    }

    if (showLeaveWarning) {
        AlertDialog(
            onDismissRequest = { showLeaveWarning = false },
            title = { Text("Leave practice?") },
            text = { Text("Your current answers have not been saved yet.") },
            confirmButton = {
                TextButton(onClick = { showLeaveWarning = false }) { Text("Stay") }
            }
        )
    }
}

@Composable
private fun CustomQuestionsTab(
    questions: List<CustomQuestion>,
    subjectNameMap: Map<String, String>,
    onDelete: (String) -> Unit,
    onAdd: () -> Unit
) {
    if (questions.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            EmptyStateCard(
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                title = "No custom questions yet",
                description = "Add your own MCQ, short answer, or long answer questions to practice alongside the reviewed question bank.",
                actionLabel = "Add Question",
                onAction = onAdd
            )
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(questions, key = { it.id }) { q ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = studyDividerBorder()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val subLabel = subjectNameMap[q.subjectId]
                        val tagLine = if (subLabel != null) "${q.questionType} · $subLabel" else q.questionType
                        Text(tagLine, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(q.prompt, style = MaterialTheme.typography.titleMedium)
                    }
                    IconButton(onClick = { onDelete(q.id) }) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete custom question")
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateCustomQuestionDialog(
    chapters: List<BundledChapter>,
    onSave: (
        chapterId: String,
        questionType: String,
        prompt: String,
        options: List<Map<String, String>>,
        correctOptionId: String?,
        acceptedAnswers: List<String>,
        modelAnswer: String?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var qType by remember { mutableStateOf("SHORT") }
    var prompt by remember { mutableStateOf("") }
    var shortAnswer by remember { mutableStateOf("") }
    var optA by remember { mutableStateOf("") }
    var optB by remember { mutableStateOf("") }
    var optC by remember { mutableStateOf("") }
    var correctOpt by remember { mutableStateOf("a") }
    var modelAns by remember { mutableStateOf("") }
    val selectedChapter = chapters.firstOrNull()?.chapterId ?: "general"
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add My Question") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("SHORT", "MCQ", "LONG").forEach { t ->
                        FilterChip(
                            selected = qType == t,
                            onClick = { qType = t; error = null },
                            colors = studyFilterChipColors(),
                            label = { Text(t) }
                        )
                    }
                }
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it; error = null },
                    label = { Text("Question prompt *") },
                    minLines = 2,
                    colors = studyInputFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                when (qType) {
                    "SHORT" -> {
                        OutlinedTextField(
                            value = shortAnswer,
                            onValueChange = { shortAnswer = it; error = null },
                            label = { Text("Accepted answer(s), comma-separated *") },
                            colors = studyInputFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    "MCQ" -> {
                        OutlinedTextField(value = optA, onValueChange = { optA = it }, label = { Text("Option A *") }, colors = studyInputFieldColors())
                        OutlinedTextField(value = optB, onValueChange = { optB = it }, label = { Text("Option B *") }, colors = studyInputFieldColors())
                        OutlinedTextField(value = optC, onValueChange = { optC = it }, label = { Text("Option C (optional)") }, colors = studyInputFieldColors())
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("a", "b", "c").forEach { id ->
                                FilterChip(
                                    selected = correctOpt == id,
                                    onClick = { correctOpt = id },
                                    colors = studyFilterChipColors(),
                                    label = { Text("Correct: ${id.uppercase()}") }
                                )
                            }
                        }
                    }
                    "LONG" -> {
                        OutlinedTextField(
                            value = modelAns,
                            onValueChange = { modelAns = it; error = null },
                            label = { Text("Model answer *") },
                            minLines = 3,
                            colors = studyInputFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (prompt.trim().isEmpty()) {
                    error = "Enter the question text."
                    return@TextButton
                }
                when (qType) {
                    "SHORT" -> {
                        val variants = shortAnswer.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        if (variants.isEmpty()) {
                            error = "Enter at least one accepted answer."
                        } else {
                            onSave(selectedChapter, "SHORT", prompt, emptyList(), null, variants, null)
                        }
                    }
                    "MCQ" -> {
                        val opts = buildList {
                            if (optA.isNotBlank()) add(mapOf("id" to "a", "text" to optA.trim()))
                            if (optB.isNotBlank()) add(mapOf("id" to "b", "text" to optB.trim()))
                            if (optC.isNotBlank()) add(mapOf("id" to "c", "text" to optC.trim()))
                        }
                        if (opts.size < 2 || opts.none { it["id"] == correctOpt }) {
                            error = "Enter at least options A & B and pick a valid correct option."
                        } else {
                            onSave(selectedChapter, "MCQ", prompt, opts, correctOpt, emptyList(), null)
                        }
                    }
                    else -> {
                        if (modelAns.trim().isEmpty()) {
                            error = "Enter a model answer."
                        } else {
                            onSave(selectedChapter, "LONG", prompt, emptyList(), null, emptyList(), modelAns)
                        }
                    }
                }
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
