package com.example.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BundledChapter
import com.example.data.model.BundledQuestion
import com.example.data.model.ExamEntry
import com.example.data.model.QuestionType
import com.example.domain.StudyBadges
import com.example.domain.StudyDate
import com.example.domain.StudyLogic
import com.example.ui.StudyDashboardData
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StudyBackTopBar
import com.example.ui.components.StudyDatePickerDialog
import com.example.ui.components.studyDividerBorder
import com.example.ui.components.studyInputFieldColors
import com.example.ui.components.studySecondaryOutlinedButtonColors
import com.example.ui.theme.studyColors
import kotlinx.coroutines.delay
import java.util.UUID

@Composable
fun TestsScreen(
    subjectId: String,
    data: StudyDashboardData,
    chapters: List<BundledChapter>,
    mockPool: List<BundledQuestion>,
    onBack: () -> Unit,
    onSaveExam: (existing: ExamEntry?, title: String, examDate: String, chapterIds: List<String>, onSaved: () -> Unit) -> Unit,
    onRecordMarks: (examId: String, score: Int, maxScore: Int) -> Unit,
    onDeleteExam: (String) -> Unit,
    onSaveMockAttempt: (
        attemptId: String,
        questionIds: List<String>,
        answers: List<Map<String, Any>>,
        score: Int,
        maxScore: Int,
        durationSeconds: Int,
        startedAtMillis: Long
    ) -> Unit
) {
    val subjectName = data.subjects.firstOrNull { it.subjectId == subjectId }?.displayName ?: "Tests"
    val subjectExams = remember(data.exams, subjectId) { data.exams.filter { it.subjectId == subjectId } }
    val subjectMocks = remember(data.mockAttempts, subjectId) { data.mockAttempts.filter { it.subjectId == subjectId } }
    val progressMap = remember(data.chapterProgress, subjectId) {
        data.chapterProgress.filter { it.subjectId == subjectId }.associateBy { it.chapterId }
    }

    var showAddExam by remember { mutableStateOf(false) }
    var marksTargetExam by remember { mutableStateOf<ExamEntry?>(null) }
    var revisionPlanExam by remember { mutableStateOf<ExamEntry?>(null) }
    var activeMockQuestions by remember { mutableStateOf<List<BundledQuestion>?>(null) }

    if (activeMockQuestions != null) {
        MockTestRunnerScreen(
            subjectName = subjectName,
            questions = activeMockQuestions!!,
            onClose = { activeMockQuestions = null },
            onSubmitAttempt = { attemptId, qIds, answers, score, maxScore, durationSec, startedAt ->
                onSaveMockAttempt(attemptId, qIds, answers, score, maxScore, durationSec, startedAt)
            }
        )
        return
    }

    Scaffold(
        topBar = { StudyBackTopBar(title = "$subjectName Tests & Prep", onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddExam = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_exam_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add exam")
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
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
            ) {
                // Timed Mock Test card
                item {
                    val objectivePool = remember(mockPool) {
                        mockPool.filter { it.reviewStatus == "approved" && it.type != QuestionType.LONG }
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Timed Mock Test", style = MaterialTheme.typography.titleLarge)
                            }
                            Text(
                                text = if (objectivePool.isEmpty()) "No reviewed objective mock questions bundled for this subject yet."
                                else "${objectivePool.size} approved questions available · 10 min timed session.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Button(
                                onClick = { activeMockQuestions = objectivePool.take(10) },
                                enabled = objectivePool.isNotEmpty(),
                                modifier = Modifier.testTag("start_mock_test_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Start Mock Test")
                            }
                        }
                    }
                }

                item {
                    Text("Upcoming & Past Exams", style = MaterialTheme.typography.titleLarge)
                }

                if (subjectExams.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.AutoMirrored.Filled.EventNote,
                            title = "No exams added",
                            description = "Add your school tests or board prep dates to generate a revision plan and track marks.",
                            actionLabel = "Add Exam",
                            onAction = { showAddExam = true }
                        )
                    }
                } else {
                    items(subjectExams, key = { it.id }) { exam ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = studyDividerBorder()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(exam.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "Date: ${StudyDate.parse(exam.examDate)?.toDisplayString() ?: exam.examDate}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteExam(exam.id) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete exam")
                                    }
                                }
                                if (exam.score != null && exam.maxScore != null) {
                                    Text(
                                        text = "Marks: ${exam.score} / ${exam.maxScore}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { revisionPlanExam = exam },
                                        colors = studySecondaryOutlinedButtonColors(),
                                        border = studyDividerBorder()
                                    ) {
                                        Text("Revision Plan")
                                    }
                                    OutlinedButton(
                                        onClick = { marksTargetExam = exam },
                                        colors = studySecondaryOutlinedButtonColors(),
                                        border = studyDividerBorder()
                                    ) {
                                        Text(if (exam.score == null) "Record Marks" else "Update Marks")
                                    }
                                }
                            }
                        }
                    }
                }

                if (subjectMocks.isNotEmpty()) {
                    item {
                        Text("Recent Mock Attempts", style = MaterialTheme.typography.titleLarge)
                    }
                    items(subjectMocks.take(5), key = { it.id }) { attempt ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = studyDividerBorder()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Score: ${attempt.score} / ${attempt.maxScore}", style = MaterialTheme.typography.titleMedium)
                                Text("${attempt.durationSeconds}s", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddExam) {
        AddExamDialog(
            chapters = chapters,
            onSave = { title, date, chIds ->
                onSaveExam(null, title, date, chIds) { showAddExam = false }
            },
            onDismiss = { showAddExam = false }
        )
    }

    if (marksTargetExam != null) {
        RecordMarksDialog(
            exam = marksTargetExam!!,
            onSave = { score, maxScore ->
                onRecordMarks(marksTargetExam!!.id, score, maxScore)
                marksTargetExam = null
            },
            onDismiss = { marksTargetExam = null }
        )
    }

    if (revisionPlanExam != null) {
        val plan = StudyLogic.buildRevisionPlan(
            exam = revisionPlanExam!!,
            allSubjectChapters = chapters,
            progressMap = progressMap
        )
        AlertDialog(
            onDismissRequest = { revisionPlanExam = null },
            title = { Text("Revision Plan: ${revisionPlanExam!!.title}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (plan.message != null) {
                        Text(plan.message, style = MaterialTheme.typography.bodyMedium)
                    }
                    plan.days.forEach { day ->
                        Column {
                            Text(day.date.toDisplayString(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            day.chapters.forEach { ch ->
                                Text("• Ch ${ch.order}: ${ch.title}", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    plan.unscheduledRemaining.forEach { ch ->
                        Text("• Ch ${ch.order}: ${ch.title}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { revisionPlanExam = null }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun MockTestRunnerScreen(
    subjectName: String,
    questions: List<BundledQuestion>,
    onClose: () -> Unit,
    onSubmitAttempt: (
        attemptId: String,
        questionIds: List<String>,
        answers: List<Map<String, Any>>,
        score: Int,
        maxScore: Int,
        durationSeconds: Int,
        startedAtMillis: Long
    ) -> Unit
) {
    val attemptId = remember { UUID.randomUUID().toString() }
    val startedAtMillis = remember { System.currentTimeMillis() }
    val totalDurationSec = 10 * 60
    val startElapsedMs = remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var remainingSec by remember { mutableIntStateOf(totalDurationSec) }
    var currentIndex by remember { mutableIntStateOf(0) }
    val mcqResponses = remember { mutableStateMapOf<String, String>() }
    val shortResponses = remember { mutableStateMapOf<String, String>() }
    var submitted by remember { mutableStateOf(false) }

    fun submitNow() {
        if (submitted) return
        submitted = true
        val elapsedSec = ((SystemClock.elapsedRealtime() - startElapsedMs.longValue) / 1000L).toInt().coerceIn(0, totalDurationSec)
        val answersList = questions.map { q ->
            val correct = when (q.type) {
                QuestionType.MCQ -> StudyLogic.gradeMcq(q, mcqResponses[q.id])
                QuestionType.SHORT -> StudyLogic.gradeShortAnswer(q, shortResponses[q.id].orEmpty())
                QuestionType.LONG -> false
            }
            mapOf(
                "questionId" to q.id,
                "correct" to correct
            )
        }
        val score = answersList.count { it["correct"] == true }
        onSubmitAttempt(
            attemptId,
            questions.map { it.id },
            answersList,
            score,
            questions.size,
            elapsedSec,
            startedAtMillis
        )
    }

    LaunchedEffect(submitted) {
        while (!submitted) {
            val elapsed = ((SystemClock.elapsedRealtime() - startElapsedMs.longValue) / 1000L).toInt()
            val rem = (totalDurationSec - elapsed).coerceAtLeast(0)
            remainingSec = rem
            if (rem <= 0) {
                submitNow()
                break
            }
            delay(500L)
        }
    }

    Scaffold(
        topBar = {
            StudyBackTopBar(
                title = "$subjectName Mock Test",
                subtitle = "Time left: ${remainingSec / 60}:${"%02d".format(remainingSec % 60)}",
                onBack = onClose
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (submitted) {
                val score = questions.count { q ->
                    when (q.type) {
                        QuestionType.MCQ -> StudyLogic.gradeMcq(q, mcqResponses[q.id])
                        QuestionType.SHORT -> StudyLogic.gradeShortAnswer(q, shortResponses[q.id].orEmpty())
                        QuestionType.LONG -> false
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Mock Test Submitted", style = MaterialTheme.typography.headlineSmall)
                        Text("Score: $score / ${questions.size}", style = MaterialTheme.typography.titleLarge)
                        Button(onClick = onClose) { Text("Back to Tests") }
                    }
                }
            } else {
                val q = questions[currentIndex]
                Text("Question ${currentIndex + 1} of ${questions.size}", style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator(
                    progress = { (currentIndex + 1).toFloat() / questions.size.toFloat() },
                    modifier = Modifier.fillMaxWidth()
                )
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = studyDividerBorder()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(q.prompt, style = MaterialTheme.typography.titleLarge)
                        if (q.type == QuestionType.MCQ) {
                            q.options.forEach { opt ->
                                val chosen = mcqResponses[q.id] == opt.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { mcqResponses[q.id] = opt.id }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = chosen, onClick = { mcqResponses[q.id] = opt.id })
                                    Spacer(Modifier.width(8.dp))
                                    Text(opt.text, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = shortResponses[q.id].orEmpty(),
                                onValueChange = { shortResponses[q.id] = it },
                                label = { Text("Your answer") },
                                colors = studyInputFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    OutlinedButton(
                        onClick = { if (currentIndex > 0) currentIndex-- },
                        enabled = currentIndex > 0,
                        colors = studySecondaryOutlinedButtonColors(),
                        border = studyDividerBorder()
                    ) {
                        Text("Previous")
                    }
                    if (currentIndex < questions.lastIndex) {
                        Button(onClick = { currentIndex++ }) { Text("Next") }
                    } else {
                        Button(onClick = { submitNow() }) { Text("Submit Test") }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddExamDialog(
    chapters: List<BundledChapter>,
    onSave: (title: String, date: String, chapterIds: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var examDate by remember { mutableStateOf(StudyDate.today().plusDays(7).toIsoString()) }
    var showDatePicker by remember { mutableStateOf(false) }
    val selectedChapters = remember { mutableStateListOf<String>() }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Exam") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    label = { Text("Exam title *") },
                    singleLine = true,
                    colors = studyInputFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    colors = studySecondaryOutlinedButtonColors(),
                    border = studyDividerBorder(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Exam Date: ${StudyDate.parse(examDate)?.toDisplayString() ?: examDate}")
                }
                if (chapters.isNotEmpty()) {
                    Text("Chapters covered", style = MaterialTheme.typography.labelLarge)
                    chapters.forEach { ch ->
                        val checked = ch.chapterId in selectedChapters
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedChapters.remove(ch.chapterId)
                                    else selectedChapters.add(ch.chapterId)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (checked) selectedChapters.remove(ch.chapterId)
                                    else selectedChapters.add(ch.chapterId)
                                }
                            )
                            Text("${ch.order}. ${ch.title}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.trim().isEmpty()) {
                    error = "Enter an exam title."
                } else {
                    onSave(title, examDate, selectedChapters.toList())
                }
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        StudyDatePickerDialog(
            initialIsoDate = examDate,
            onDateSelected = { examDate = it },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
private fun RecordMarksDialog(
    exam: ExamEntry,
    onSave: (score: Int, maxScore: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var scoreText by remember { mutableStateOf(exam.score?.toString().orEmpty()) }
    var maxText by remember { mutableStateOf((exam.maxScore ?: 100L).toString()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Marks") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = scoreText,
                    onValueChange = { scoreText = it; error = null },
                    label = { Text("Marks scored") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = studyInputFieldColors()
                )
                OutlinedTextField(
                    value = maxText,
                    onValueChange = { maxText = it; error = null },
                    label = { Text("Maximum marks") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = studyInputFieldColors()
                )
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val s = scoreText.trim().toIntOrNull()
                val m = maxText.trim().toIntOrNull()
                when {
                    s == null || m == null -> error = "Enter valid whole numbers."
                    m <= 0 -> error = "Maximum marks must be greater than zero."
                    s < 0 || s > m -> error = "Score must be between 0 and $m."
                    else -> onSave(s, m)
                }
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ProgressScreen(
    data: StudyDashboardData,
    onBack: () -> Unit,
    showBack: Boolean = false
) {
    val earnedIds = remember(data.badges) { data.badges.map { it.badgeId }.toSet() }
    val scoredExams = remember(data.exams) {
        data.exams.filter { it.score != null && it.maxScore != null && it.maxScore > 0L }
    }
    val hwCompletion = remember(data.homework) { StudyLogic.homeworkCompletionRate(data.homework) }
    val hwGroups = remember(data.homework) { StudyLogic.groupHomework(data.homework) }

    Scaffold(
        topBar = { StudyBackTopBar(title = "Progress", onBack = onBack, showBack = showBack) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
            ) {
                // 1. Streak first (per Part 2.6)
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Practice Streak", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = "${data.streak.currentStreak} day current · ${data.streak.longestStreak} day longest",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "${data.streak.totalSessions} total sessions completed",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Icon(
                                Icons.Default.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    }
                }

                // 2. Marks over time
                item {
                    Text("Marks Over Time", style = MaterialTheme.typography.titleLarge)
                }
                item {
                    if (scoredExams.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Default.School,
                            title = "No exam marks recorded yet",
                            description = "Enter your marks under any subject's Tests & Prep page to see your trend."
                        )
                    } else {
                        val lineColor = MaterialTheme.colorScheme.primary
                        val trackColor = MaterialTheme.studyColors.divider
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = studyDividerBorder()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                ) {
                                    val percentages = scoredExams.map {
                                        ((it.score!!.toFloat() / it.maxScore!!.toFloat()) * 100f).coerceIn(0f, 100f)
                                    }
                                    // Horizontal guide lines
                                    listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                                        val y = size.height * (1f - frac)
                                        drawLine(trackColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 2f)
                                    }
                                    val stepX = if (percentages.size <= 1) size.width / 2f else size.width / (percentages.size - 1).toFloat()
                                    val points = percentages.mapIndexed { i, pct ->
                                        val x = if (percentages.size == 1) size.width / 2f else i * stepX
                                        val y = size.height * (1f - pct / 100f)
                                        Offset(x, y)
                                    }
                                    for (i in 0 until points.lastIndex) {
                                        drawLine(
                                            color = lineColor,
                                            start = points[i],
                                            end = points[i + 1],
                                            strokeWidth = 6f,
                                            cap = StrokeCap.Round
                                        )
                                    }
                                    points.forEach { pt ->
                                        drawCircle(color = lineColor, radius = 10f, center = pt)
                                    }
                                }
                                scoredExams.forEach { ex ->
                                    val pct = ((ex.score!!.toDouble() / ex.maxScore!!.toDouble()) * 100).toInt()
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(ex.title, style = MaterialTheme.typography.bodyMedium)
                                        Text("${ex.score}/${ex.maxScore} ($pct%)", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Homework completion below marks (per Part 2.6)
                item {
                    Text("Homework Completion", style = MaterialTheme.typography.titleLarge)
                }
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = studyDividerBorder()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (hwCompletion == null) {
                                Text("No homework recorded", style = MaterialTheme.typography.bodyMedium)
                            } else {
                                Text("$hwCompletion% completed (${hwGroups.completed.size} of ${data.homework.size})", style = MaterialTheme.typography.titleMedium)
                                LinearProgressIndicator(progress = { hwCompletion / 100f }, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }

                // Badges
                item {
                    Text("Badges", style = MaterialTheme.typography.titleLarge)
                }
                items(StudyBadges.ALL, key = { it.id }) { badge ->
                    val unlocked = badge.id in earnedIds
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (unlocked) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(badge.title, style = MaterialTheme.typography.titleMedium)
                                Text(badge.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface) {
                                Text(
                                    text = if (unlocked) "Earned" else "Locked",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
