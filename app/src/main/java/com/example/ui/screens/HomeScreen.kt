package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.StudentSubject
import com.example.data.model.UserProfile
import com.example.domain.StudyDate
import com.example.domain.StudyLogic
import com.example.ui.ALL_SUBJECTS_PRACTICE_ID
import com.example.ui.StudyDashboardData
import com.example.ui.components.iconForSubject
import com.example.ui.components.studyDividerBorder
import com.example.ui.components.studyFilterChipColors
import com.example.ui.components.studyInputFieldColors
import com.example.ui.components.studySecondaryOutlinedButtonColors
import com.example.ui.components.subjectContainerColor
import com.example.ui.theme.studyColors
import com.example.ui.theme.subjectPaletteForKey

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    data: StudyDashboardData,
    profile: UserProfile,
    onOpenSubject: (String) -> Unit,
    onOpenTimetable: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenSettings: () -> Unit,
    onQuickAddHomework: () -> Unit,
    onQuickAddNote: () -> Unit,
    onAddCustomSubject: (name: String, colorKey: String) -> Unit,
    onDismissTour: () -> Unit,
    onOpenHomeworkAll: () -> Unit,
    onOpenDailyPractice: (subjectId: String) -> Unit,
    onOpenAiAssistant: () -> Unit = {},
    onOpenFocusTimer: () -> Unit = {}
) {
    var showQuickAddSheet by remember { mutableStateOf(false) }
    var showAddSubjectDialog by remember { mutableStateOf(false) }

    val hwGroups = remember(data.homework) { StudyLogic.groupHomework(data.homework) }
    val pendingDueCount = hwGroups.overdue.size + hwGroups.dueToday.size
    val today = remember { StudyDate.today() }
    val todayIso = remember(today) { today.toIsoString() }
    val todayFocusMinutes = remember(data.focusSessions, todayIso) {
        data.focusSessions.filter { it.completedDate == todayIso }.sumOf { it.durationMinutes }
    }
    val nextExam = remember(data.exams, today) {
        data.exams
            .filter {
                val d = StudyDate.parse(it.examDate)
                d != null && d >= today
            }
            .minByOrNull { it.examDate }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Study Buddy",
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Class ${profile.classLevel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenTimetable,
                        modifier = Modifier.testTag("home_timetable_button")
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = "Weekly timetable")
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showQuickAddSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("home_quick_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Quick add homework or note")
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
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
            ) {
                if (!profile.tourCompleted) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Welcome to Subject Shelves",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "Tap any subject card below to see its homework, daily practice, tests, notes, and focus timer. Use Quick Add (+) anytime.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                IconButton(onClick = onDismissTour) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Dismiss tour",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // Today Strip
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = studyDividerBorder(),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Today", style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        today.toDisplayString(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.LocalFireDepartment,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "${data.streak.currentStreak}d",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(onClick = onOpenHomeworkAll)
                                        .testTag("today_homework_tile"),
                                    color = MaterialTheme.studyColors.inputFieldContainer,
                                    border = studyDividerBorder(),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Icon(
                                            Icons.Default.AssignmentTurnedIn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = if (pendingDueCount == 0) "No urgent due" else "$pendingDueCount due soon",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "${hwGroups.overdue.size} overdue · ${hwGroups.dueToday.size} today",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(enabled = data.subjects.isNotEmpty()) {
                                            val target = if (data.subjects.size > 1) ALL_SUBJECTS_PRACTICE_ID
                                            else data.subjects.first().subjectId
                                            onOpenDailyPractice(target)
                                        }
                                        .testTag("today_practice_tile"),
                                    color = MaterialTheme.studyColors.inputFieldContainer,
                                    border = studyDividerBorder(),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Icon(
                                            Icons.Default.Quiz,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = if (data.streak.practicedToday) "Practiced today" else "Daily 5 ready",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = if (data.subjects.size > 1) "All subjects · Quick recap"
                                            else data.subjects.firstOrNull()?.displayName ?: "Practice",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (data.subjects.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.studyColors.secondaryButtonContainer)
                                        .clickable(onClick = onOpenFocusTimer)
                                        .testTag("home_focus_timer_button")
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Timer,
                                        contentDescription = null,
                                        tint = MaterialTheme.studyColors.secondaryButtonContent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (todayFocusMinutes > 0) {
                                            "Focus Timer · $todayFocusMinutes min studied today"
                                        } else {
                                            "Focus Timer · Pomodoro & study sprints"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.studyColors.secondaryButtonContent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (nextExam != null) {
                                val daysLeft = StudyDate.parse(nextExam.examDate)?.let {
                                    StudyDate.daysBetween(today, it)
                                } ?: 0
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                                        .clickable { onOpenSubject(nextExam.subjectId) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "Next exam: ${nextExam.title} (${if (daysLeft == 0) "today" else "in $daysLeft d"})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // AI Study Tutor Card
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_ai_tutor_card")
                            .clickable(onClick = onOpenAiAssistant),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.studyColors.aiMessageContainer
                        ),
                        border = studyDividerBorder(),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Ask AI Study Tutor",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Concepts, study plans, quizzes & reminders in English, हिंदी, or Hinglish",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = "Subject Shelves",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                items(data.subjects, key = { it.subjectId }) { subject ->
                    val subjectHw = data.homework.filter { it.subjectId == subject.subjectId && !it.done }
                    val subjectNotesCount = data.notes.count { it.subjectId == subject.subjectId }
                    SubjectShelfCard(
                        subject = subject,
                        pendingHomeworkCount = subjectHw.size,
                        notesCount = subjectNotesCount,
                        onClick = { onOpenSubject(subject.subjectId) }
                    )
                }

                // Add subject dashed-feel card
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .testTag("add_subject_shelf_card")
                            .clickable { showAddSubjectDialog = true },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = studyDividerBorder(),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Add Subject",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQuickAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickAddSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Quick Add", style = MaterialTheme.typography.headlineSmall)
                Button(
                    onClick = {
                        showQuickAddSheet = false
                        onQuickAddHomework()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("quick_add_homework_button")
                ) {
                    Icon(Icons.Default.AssignmentTurnedIn, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("Add Homework")
                }
                OutlinedButton(
                    onClick = {
                        showQuickAddSheet = false
                        onQuickAddNote()
                    },
                    colors = studySecondaryOutlinedButtonColors(),
                    border = studyDividerBorder(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("quick_add_note_button")
                ) {
                    Icon(Icons.Default.EditNote, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("Write a Note")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showAddSubjectDialog) {
        AddCustomSubjectDialog(
            onConfirm = { name, color ->
                onAddCustomSubject(name, color)
                showAddSubjectDialog = false
            },
            onDismiss = { showAddSubjectDialog = false }
        )
    }
}

@Composable
private fun SubjectShelfCard(
    subject: StudentSubject,
    pendingHomeworkCount: Int,
    notesCount: Int,
    onClick: () -> Unit
) {
    val palette = subjectPaletteForKey(subject.colorKey)
    val container = subjectContainerColor(subject.colorKey)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
            .testTag("subject_card_${subject.subjectId}")
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = container),
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.25f)),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(palette.accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForSubject(subject.subjectId, subject.displayName),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                if (pendingHomeworkCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.accent
                    ) {
                        Text(
                            text = "$pendingHomeworkCount due",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Column {
                Text(
                    text = subject.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (pendingHomeworkCount == 0 && notesCount == 0) "Tap to open"
                    else "$notesCount notes",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AddCustomSubjectDialog(
    onConfirm: (name: String, colorKey: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var colorKey by remember { mutableStateOf("teal") }
    val colors = listOf("cobalt", "emerald", "coral", "amber", "plum", "teal")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Subject") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Subject name") },
                    singleLine = true,
                    colors = studyInputFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Accent color", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    colors.take(4).forEach { key ->
                        FilterChip(
                            selected = colorKey == key,
                            onClick = { colorKey = key },
                            colors = studyFilterChipColors(),
                            label = { Text(key.replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name, colorKey) },
                enabled = name.trim().isNotEmpty()
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
