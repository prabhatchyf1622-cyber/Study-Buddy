package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.BundledChapter
import com.example.data.model.StudentSubject
import com.example.data.model.StudyNote
import com.example.data.model.ThemePreference
import com.example.data.model.TimetableEntry
import com.example.data.model.UserProfile
import com.example.domain.StudyLogic
import com.example.files.LocalAttachmentStore
import com.example.ui.FocusTimerUiState
import com.example.ui.StudyDashboardData
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LocalAttachmentsSection
import com.example.ui.components.StudyBackTopBar

@Composable
fun NotesListScreen(
    subjectIdFilter: String?,
    data: StudyDashboardData,
    onBack: () -> Unit,
    onCreateNote: (defaultSubjectId: String?) -> Unit,
    onEditNote: (StudyNote) -> Unit,
    onDeleteNote: (StudyNote) -> Unit,
    onOpenMenu: (() -> Unit)? = null
) {
    var searchQuery by remember { mutableStateOf("") }
    var deleteCandidate by remember { mutableStateOf<StudyNote?>(null) }

    val subjectMap = remember(data.subjects) { data.subjects.associateBy { it.subjectId } }
    val filteredNotes = remember(data.notes, subjectIdFilter, searchQuery) {
        val scoped = if (subjectIdFilter == null) data.notes else data.notes.filter { it.subjectId == subjectIdFilter }
        val q = searchQuery.trim()
        if (q.isEmpty()) scoped
        else scoped.filter {
            it.title.contains(q, ignoreCase = true) || it.bodyText.contains(q, ignoreCase = true)
        }
    }

    val title = subjectIdFilter?.let { subjectMap[it]?.displayName?.plus(" Notes") } ?: "All Notes"

    Scaffold(
        topBar = { StudyBackTopBar(title = title, onBack = onBack, onOpenMenu = onOpenMenu) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onCreateNote(subjectIdFilter) },
                modifier = Modifier.testTag("add_note_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Write note")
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
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
            ) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search notes by title or text…") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notes_search_input")
                    )
                }

                if (filteredNotes.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.EditNote,
                            title = if (searchQuery.isBlank()) "No notes yet" else "No matching notes",
                            description = if (searchQuery.isBlank()) "Create private typed notes for your chapters."
                            else "Try a different keyword.",
                            actionLabel = if (searchQuery.isBlank()) "New Note" else null,
                            onAction = if (searchQuery.isBlank()) ({ onCreateNote(subjectIdFilter) }) else null
                        )
                    }
                } else {
                    items(filteredNotes, key = { it.id }) { note ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEditNote(note) }
                                .testTag("note_card_${note.id}"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(note.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    if (note.bodyText.isNotBlank()) {
                                        Text(
                                            text = note.bodyText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = subjectMap[note.subjectId]?.displayName ?: "Subject",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (note.localAttachmentIds.isNotEmpty()) {
                                            Icon(Icons.Default.Photo, contentDescription = "Has local photo", modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                                IconButton(onClick = { deleteCandidate = note }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete note")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (deleteCandidate != null) {
        ConfirmDestructiveDialog(
            title = "Delete Note?",
            message = "This deletes \"${deleteCandidate!!.title}\" and removes any device-local photos attached to it.",
            onConfirm = {
                onDeleteNote(deleteCandidate!!)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    existingNote: StudyNote?,
    defaultSubjectId: String?,
    subjects: List<StudentSubject>,
    chaptersForSubject: (String) -> List<BundledChapter>,
    attachmentStore: LocalAttachmentStore,
    isBusy: Boolean,
    onSave: (subjectId: String, chapterId: String?, title: String, bodyText: String, attachmentIds: List<String>) -> Unit,
    onCancel: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val initSubject = existingNote?.subjectId ?: defaultSubjectId ?: subjects.firstOrNull()?.subjectId.orEmpty()
    val initTitle = existingNote?.title.orEmpty()
    val initBody = existingNote?.bodyText.orEmpty()

    var subjectId by remember { mutableStateOf(initSubject) }
    var chapterId by remember { mutableStateOf(existingNote?.chapterId) }
    var title by remember { mutableStateOf(initTitle) }
    var bodyText by remember { mutableStateOf(initBody) }
    val attachmentIds = remember {
        mutableStateListOf<String>().apply { addAll(existingNote?.localAttachmentIds.orEmpty()) }
    }
    var subjectMenuOpen by remember { mutableStateOf(false) }
    var chapterMenuOpen by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val availableChapters = remember(subjectId) { chaptersForSubject(subjectId) }
    val hasChanges = title != initTitle || bodyText != initBody

    BackHandler(enabled = hasChanges) { showDiscardDialog = true }

    Scaffold(
        topBar = {
            StudyBackTopBar(
                title = if (existingNote == null) "New Note" else "Edit Note",
                onBack = { if (hasChanges) showDiscardDialog = true else onCancel() }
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
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ExposedDropdownMenuBox(expanded = subjectMenuOpen, onExpandedChange = { subjectMenuOpen = it }) {
                    val subName = subjects.firstOrNull { it.subjectId == subjectId }?.displayName ?: "Select subject"
                    OutlinedTextField(
                        value = subName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Subject") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(subjectMenuOpen) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = subjectMenuOpen, onDismissRequest = { subjectMenuOpen = false }) {
                        subjects.forEach { sub ->
                            DropdownMenuItem(
                                text = { Text(sub.displayName) },
                                onClick = {
                                    subjectId = sub.subjectId
                                    chapterId = null
                                    subjectMenuOpen = false
                                }
                            )
                        }
                    }
                }

                if (availableChapters.isNotEmpty()) {
                    ExposedDropdownMenuBox(expanded = chapterMenuOpen, onExpandedChange = { chapterMenuOpen = it }) {
                        val chName = availableChapters.firstOrNull { it.chapterId == chapterId }?.title ?: "General / No chapter"
                        OutlinedTextField(
                            value = chName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Chapter (optional)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(chapterMenuOpen) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(expanded = chapterMenuOpen, onDismissRequest = { chapterMenuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("General / No chapter") },
                                onClick = { chapterId = null; chapterMenuOpen = false }
                            )
                            availableChapters.forEach { ch ->
                                DropdownMenuItem(
                                    text = { Text("${ch.order}. ${ch.title}") },
                                    onClick = { chapterId = ch.chapterId; chapterMenuOpen = false }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("Note title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("note_title_input")
                )

                OutlinedTextField(
                    value = bodyText,
                    onValueChange = { bodyText = it },
                    label = { Text("Write your study notes…") },
                    minLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("note_body_input")
                )

                LocalAttachmentsSection(
                    attachmentIds = attachmentIds,
                    attachmentStore = attachmentStore,
                    onAddAttachment = { attachmentIds.add(it) },
                    onRemoveAttachment = { id ->
                        attachmentIds.remove(id)
                        if (existingNote == null) attachmentStore.deleteAttachments(listOf(id))
                    },
                    onError = onShowMessage
                )

                if (validationError != null) {
                    Text(validationError!!, color = MaterialTheme.colorScheme.error)
                }

                Button(
                    onClick = {
                        if (title.trim().isEmpty()) {
                            validationError = "Enter a note title."
                        } else {
                            onSave(subjectId, chapterId, title, bodyText, attachmentIds.toList())
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("save_note_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (isBusy) CircularProgressIndicator(modifier = Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary)
                    else Text("Save Note", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard changes?") },
            text = { Text("You have unsaved text in this note.") },
            confirmButton = {
                TextButton(onClick = { showDiscardDialog = false; onCancel() }) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Keep Editing") }
            }
        )
    }
}

@Composable
fun TimetableScreen(
    data: StudyDashboardData,
    onBack: () -> Unit,
    onSaveEntry: (
        existing: TimetableEntry?,
        dayOfWeek: Int,
        periodIndex: Int,
        startTime: String,
        endTime: String,
        subjectId: String,
        roomOrLabel: String?,
        onSaved: () -> Unit
    ) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onOpenMenu: (() -> Unit)? = null
) {
    val days = listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
    var selectedDay by remember { mutableIntStateOf(1) }
    var showAddDialog by remember { mutableStateOf(false) }

    val subjectMap = remember(data.subjects) { data.subjects.associateBy { it.subjectId } }
    val dayEntries = remember(data.timetable, selectedDay) {
        data.timetable.filter { it.dayOfWeek.toInt() == selectedDay }.sortedBy { it.periodIndex }
    }

    Scaffold(
        topBar = { StudyBackTopBar(title = "Weekly Timetable", onBack = onBack, onOpenMenu = onOpenMenu) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("add_timetable_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add class period")
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier.widthIn(max = 720.dp).fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(days) { (num, label) ->
                        FilterChip(
                            selected = selectedDay == num,
                            onClick = { selectedDay = num },
                            label = { Text(label) }
                        )
                    }
                }

                if (dayEntries.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.CalendarMonth,
                        title = "No periods on ${days.first { it.first == selectedDay }.second}",
                        description = "Add your school periods for this day to stay organized.",
                        actionLabel = "Add Period",
                        onAction = { showAddDialog = true }
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(dayEntries, key = { it.id }) { entry ->
                            val subName = subjectMap[entry.subjectId]?.displayName ?: "Subject"
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                        Text(
                                            text = "P${entry.periodIndex}",
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(subName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        val roomSuffix = entry.roomOrLabel?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
                                        Text(
                                            text = "${entry.startTime} – ${entry.endTime}$roomSuffix",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteEntry(entry.id) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Remove period")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddTimetableDialog(
            dayOfWeek = selectedDay,
            subjects = data.subjects,
            existingEntries = data.timetable,
            onSave = { period, start, end, subId, room ->
                onSaveEntry(null, selectedDay, period, start, end, subId, room) {
                    showAddDialog = false
                }
            },
            onDismiss = { showAddDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTimetableDialog(
    dayOfWeek: Int,
    subjects: List<StudentSubject>,
    existingEntries: List<TimetableEntry>,
    onSave: (period: Int, start: String, end: String, subjectId: String, room: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var period by remember { mutableStateOf("1") }
    var startTime by remember { mutableStateOf("08:30") }
    var endTime by remember { mutableStateOf("09:15") }
    var selectedSub by remember { mutableStateOf(subjects.firstOrNull()?.subjectId.orEmpty()) }
    var room by remember { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val overlapWarning = remember(startTime, endTime, dayOfWeek, existingEntries) {
        StudyLogic.hasTimetableOverlap(existingEntries, dayOfWeek, startTime, endTime)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Period") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(expanded = menuOpen, onExpandedChange = { menuOpen = it }) {
                    val name = subjects.firstOrNull { it.subjectId == selectedSub }?.displayName ?: "Subject"
                    OutlinedTextField(
                        value = name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Subject") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(menuOpen) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        subjects.forEach { s ->
                            DropdownMenuItem(text = { Text(s.displayName) }, onClick = { selectedSub = s.subjectId; menuOpen = false })
                        }
                    }
                }
                OutlinedTextField(value = period, onValueChange = { period = it }, label = { Text("Period (1-12)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = startTime, onValueChange = { startTime = it }, label = { Text("Start HH:mm") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = endTime, onValueChange = { endTime = it }, label = { Text("End HH:mm") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Room / label (optional)") }, singleLine = true)
                if (overlapWarning) {
                    Text(
                        "Time overlaps an existing period or end <= start.",
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val p = period.trim().toIntOrNull()
                val sMin = StudyLogic.parseHhMmToMinutes(startTime.trim())
                val eMin = StudyLogic.parseHhMmToMinutes(endTime.trim())
                when {
                    selectedSub.isBlank() -> error = "Pick a subject."
                    p == null || p !in 1..12 -> error = "Period must be 1 to 12."
                    sMin == null || eMin == null -> error = "Use 24h HH:mm format (e.g. 08:30)."
                    sMin >= eMin -> error = "End time must be after start time."
                    else -> onSave(p, startTime.trim(), endTime.trim(), selectedSub, room.trim().ifEmpty { null })
                }
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun FocusTimerScreen(
    state: FocusTimerUiState,
    onBack: () -> Unit,
    onSelectMinutes: (Int) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit
) {
    val progress = if (state.totalSeconds > 0) {
        state.remainingSeconds.toFloat() / state.totalSeconds.toFloat()
    } else 0f
    val ringColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Scaffold(
        topBar = { StudyBackTopBar(title = "Focus Timer", subtitle = state.subjectName, onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Box(modifier = Modifier.size(230.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round)
                        drawArc(trackColor, startAngle = -90f, sweepAngle = 360f, useCenter = false, style = stroke)
                        drawArc(ringColor, startAngle = -90f, sweepAngle = 360f * progress, useCenter = false, style = stroke)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val mins = state.remainingSeconds / 60
                        val secs = state.remainingSeconds % 60
                        Text(
                            text = "%02d:%02d".format(mins, secs),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                state.isCompleted -> "Session complete!"
                                state.isRunning -> "Focusing…"
                                else -> "Ready"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(15, 25, 45).forEach { preset ->
                        FilterChip(
                            selected = state.totalSeconds == preset * 60,
                            onClick = { onSelectMinutes(preset) },
                            enabled = !state.isRunning,
                            label = { Text("$preset min") }
                        )
                    }
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("Custom duration: ${state.totalSeconds / 60} min", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = (state.totalSeconds / 60).toFloat(),
                        onValueChange = { onSelectMinutes(it.toInt()) },
                        valueRange = 5f..90f,
                        enabled = !state.isRunning
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { if (state.isRunning) onPause() else onStartOrResume() },
                        modifier = Modifier.weight(1f).height(52.dp).testTag("focus_start_pause_button")
                    ) {
                        Icon(if (state.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (state.isRunning) "Pause" else if (state.remainingSeconds < state.totalSeconds) "Resume" else "Start")
                    }
                    OutlinedButton(
                        onClick = onReset,
                        modifier = Modifier.height(52.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset timer")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    profile: UserProfile,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSwitchClass: (Int) -> Unit,
    onSetTheme: (ThemePreference) -> Unit,
    onUpdateReminders: (evening: String, morning: String) -> Unit,
    onResetAllData: () -> Unit
) {
    val context = LocalContext.current
    val notifGranted = remember {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    var showEveningPicker by remember { mutableStateOf(false) }
    var showMorningPicker by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showResetDataDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { StudyBackTopBar(title = "Settings", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Local privacy card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Text("Stored Privately on Device", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "No sign-in required. All your subjects, homework, notes, practice streaks, and photos are stored securely on this device.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Class switcher
                Text("Class Level", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(9, 10).forEach { cls ->
                        FilterChip(
                            selected = profile.classLevel.toInt() == cls,
                            onClick = { if (profile.classLevel.toInt() != cls) onSwitchClass(cls) },
                            label = { Text("Class $cls") }
                        )
                    }
                }

                // Theme switcher
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemePreference.entries.forEach { pref ->
                        FilterChip(
                            selected = ThemePreference.fromKey(profile.themeMode) == pref,
                            onClick = { onSetTheme(pref) },
                            label = { Text(pref.label) }
                        )
                    }
                }

                // Reminders
                Text("Homework Reminder Times", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { showEveningPicker = true }, modifier = Modifier.weight(1f)) {
                        Text("Evening: ${profile.reminderEveningTime}")
                    }
                    OutlinedButton(onClick = { showMorningPicker = true }, modifier = Modifier.weight(1f)) {
                        Text("Morning: ${profile.reminderMorningTime}")
                    }
                }
                Text(
                    text = if (notifGranted) "Notifications allowed on this device."
                    else "Notification permission is disabled in Android settings.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = { showPrivacyDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Privacy Notice & App Version (v1.0)")
                }

                Button(
                    onClick = { showResetDataDialog = true },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().testTag("settings_reset_data_button")
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Reset & Delete All Data")
                }
            }
        }
    }

    if (showEveningPicker) {
        ReminderTimePickerDialog(
            initialHhMm = profile.reminderEveningTime,
            title = "Evening-before reminder",
            onConfirm = { newTime ->
                onUpdateReminders(newTime, profile.reminderMorningTime)
                showEveningPicker = false
            },
            onDismiss = { showEveningPicker = false }
        )
    }

    if (showMorningPicker) {
        ReminderTimePickerDialog(
            initialHhMm = profile.reminderMorningTime,
            title = "Morning-of reminder",
            onConfirm = { newTime ->
                onUpdateReminders(profile.reminderEveningTime, newTime)
                showMorningPicker = false
            },
            onDismiss = { showMorningPicker = false }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy Notice") },
            text = { Text(stringResource(R.string.privacy_notice_body), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") }
            }
        )
    }

    if (showResetDataDialog) {
        ConfirmDestructiveDialog(
            title = "Reset & Delete All Data?",
            message = "This permanently deletes all your subjects, homework, notes, practice history, exams, and attached photos on this device.",
            confirmLabel = "Delete Everything",
            onConfirm = {
                showResetDataDialog = false
                onResetAllData()
            },
            onDismiss = { showResetDataDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimePickerDialog(
    initialHhMm: String,
    title: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val mins = StudyLogic.parseHhMmToMinutes(initialHhMm) ?: (19 * 60)
    val state = rememberTimePickerState(initialHour = mins / 60, initialMinute = mins % 60, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = {
                onConfirm("%02d:%02d".format(state.hour, state.minute))
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
