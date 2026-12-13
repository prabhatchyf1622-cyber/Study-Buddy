package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BundledChapter
import com.example.data.model.ChapterProgressRecord
import com.example.data.model.ChapterStatus
import com.example.ui.StudyDashboardData
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StudyBackTopBar
import com.example.ui.components.studyDividerBorder
import com.example.ui.components.studySecondaryButtonColors
import com.example.ui.components.subjectContainerColor
import com.example.ui.theme.subjectPaletteForKey

@Composable
fun SubjectDetailScreen(
    subjectId: String,
    data: StudyDashboardData,
    chapters: List<BundledChapter>,
    onBack: () -> Unit,
    onOpenHomework: () -> Unit,
    onOpenPractice: () -> Unit,
    onOpenTests: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenFocusTimer: (subjectName: String) -> Unit,
    onOpenAiAssistant: (() -> Unit)? = null,
    onCycleChapterStatus: (chapterId: String, current: ChapterStatus, exists: Boolean) -> Unit
) {
    val subject = data.subjects.firstOrNull { it.subjectId == subjectId }
    if (subject == null) {
        Scaffold(topBar = { StudyBackTopBar("Subject", onBack = onBack) }) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    title = "Subject not found",
                    description = "This subject is not on your current shelf.",
                    actionLabel = "Go back",
                    onAction = onBack
                )
            }
        }
        return
    }

    val hwDue = remember(data.homework, subjectId) {
        data.homework.count { it.subjectId == subjectId && !it.done }
    }
    val examCount = remember(data.exams, subjectId) {
        data.exams.count { it.subjectId == subjectId }
    }
    val notesCount = remember(data.notes, subjectId) {
        data.notes.count { it.subjectId == subjectId }
    }
    val sessionCount = remember(data.practiceSessions, subjectId) {
        data.practiceSessions.count { it.subjectId == subjectId }
    }
    val progressMap = remember(data.chapterProgress, subjectId) {
        data.chapterProgress.filter { it.subjectId == subjectId }.associateBy { it.chapterId }
    }

    val palette = subjectPaletteForKey(subject.colorKey)

    Scaffold(
        topBar = {
            StudyBackTopBar(
                title = subject.displayName,
                subtitle = if (subject.custom) "Custom Subject" else "CBSE Syllabus",
                onBack = onBack,
                actions = {
                    if (onOpenAiAssistant != null) {
                        FilledTonalButton(
                            onClick = onOpenAiAssistant,
                            colors = studySecondaryButtonColors(),
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .testTag("subject_ai_tutor_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("AI Tutor")
                        }
                    }
                    FilledTonalButton(
                        onClick = { onOpenFocusTimer(subject.displayName) },
                        colors = studySecondaryButtonColors(),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("subject_focus_timer_button")
                    ) {
                        Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Focus")
                    }
                }
            )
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SubjectModuleTile(
                            title = "Homework",
                            status = if (hwDue == 0) "All caught up" else "$hwDue pending",
                            icon = Icons.Default.AssignmentTurnedIn,
                            containerColor = subjectContainerColor(subject.colorKey),
                            accentColor = palette.accent,
                            onClick = onOpenHomework,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tile_homework")
                        )
                        SubjectModuleTile(
                            title = "Practice",
                            status = if (sessionCount == 0) "Daily 5 questions" else "$sessionCount sessions",
                            icon = Icons.Default.Quiz,
                            containerColor = MaterialTheme.colorScheme.surface,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            onClick = onOpenPractice,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tile_practice")
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SubjectModuleTile(
                            title = "Tests & Prep",
                            status = if (examCount == 0) "Exams & mocks" else "$examCount exams",
                            icon = Icons.Default.School,
                            containerColor = MaterialTheme.colorScheme.surface,
                            accentColor = MaterialTheme.colorScheme.primary,
                            onClick = onOpenTests,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tile_tests")
                        )
                        SubjectModuleTile(
                            title = "Notes",
                            status = if (notesCount == 0) "Typed notes" else "$notesCount notes",
                            icon = Icons.Default.EditNote,
                            containerColor = MaterialTheme.colorScheme.surface,
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            onClick = onOpenNotes,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tile_notes")
                        )
                    }
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Chapters", style = MaterialTheme.typography.titleLarge)
                        if (chapters.isNotEmpty()) {
                            val completedCount = chapters.count {
                                ChapterStatus.fromKey(progressMap[it.chapterId]?.status) == ChapterStatus.COMPLETED
                            }
                            Text(
                                text = "$completedCount / ${chapters.size} studied",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (chapters.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            title = "Custom Subject",
                            description = "You can still track homework, add your own practice questions, schedule exams, and keep notes for ${subject.displayName}."
                        )
                    }
                } else {
                    items(chapters, key = { it.chapterId }) { chapter ->
                        val record: ChapterProgressRecord? = progressMap[chapter.chapterId]
                        val status = ChapterStatus.fromKey(record?.status)
                        ChapterRowCard(
                            chapter = chapter,
                            status = status,
                            onToggle = {
                                onCycleChapterStatus(chapter.chapterId, status, record != null)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectModuleTile(
    title: String,
    status: String,
    icon: ImageVector,
    containerColor: androidx.compose.ui.graphics.Color,
    accentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(118.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = studyDividerBorder(),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(26.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    status,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ChapterRowCard(
    chapter: BundledChapter,
    status: ChapterStatus,
    onToggle: () -> Unit
) {
    val icon = when (status) {
        ChapterStatus.COMPLETED -> Icons.Default.CheckCircle
        ChapterStatus.IN_PROGRESS -> Icons.Default.Schedule
        ChapterStatus.NOT_STARTED -> Icons.Default.RadioButtonUnchecked
    }
    val tint = when (status) {
        ChapterStatus.COMPLETED -> MaterialTheme.colorScheme.tertiary
        ChapterStatus.IN_PROGRESS -> MaterialTheme.colorScheme.secondary
        ChapterStatus.NOT_STARTED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .testTag("chapter_${chapter.chapterId}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = studyDividerBorder(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = status.label, tint = tint, modifier = Modifier.size(24.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${chapter.order}. ${chapter.title}",
                    style = MaterialTheme.typography.titleMedium
                )
                if (chapter.summary.isNotBlank()) {
                    Text(
                        text = chapter.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = status.label,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
