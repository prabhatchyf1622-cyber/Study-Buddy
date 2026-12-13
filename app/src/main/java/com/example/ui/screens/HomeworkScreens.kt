package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.HomeworkItem
import com.example.data.model.StudentSubject
import com.example.domain.StudyDate
import com.example.domain.StudyLogic
import com.example.files.LocalAttachmentStore
import com.example.ui.StudyDashboardData
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LocalAttachmentsSection
import com.example.ui.components.StudyBackTopBar
import com.example.ui.components.StudyDatePickerDialog
import com.example.ui.components.studyDividerBorder
import com.example.ui.components.studyFilterChipColors
import com.example.ui.components.studyInputFieldColors
import com.example.ui.components.studySecondaryOutlinedButtonColors

enum class HomeworkFilter(val label: String) {
    ALL("All"),
    OVERDUE("Overdue"),
    TODAY("Today"),
    UPCOMING("Upcoming"),
    COMPLETED("Done")
}

@Composable
fun HomeworkListScreen(
    subjectIdFilter: String?,
    data: StudyDashboardData,
    onBack: () -> Unit,
    onAddHomework: (defaultSubjectId: String?) -> Unit,
    onEditHomework: (HomeworkItem) -> Unit,
    onToggleDone: (HomeworkItem) -> Unit,
    onDeleteHomework: (HomeworkItem) -> Unit,
    showBack: Boolean = true
) {
    var selectedFilter by remember { mutableStateOf(HomeworkFilter.ALL) }
    var deleteCandidate by remember { mutableStateOf<HomeworkItem?>(null) }

    val subjectMap = remember(data.subjects) { data.subjects.associateBy { it.subjectId } }
    val scopedItems = remember(data.homework, subjectIdFilter) {
        if (subjectIdFilter == null) data.homework
        else data.homework.filter { it.subjectId == subjectIdFilter }
    }
    val groups = remember(scopedItems) { StudyLogic.groupHomework(scopedItems) }
    val completionPct = remember(scopedItems) { StudyLogic.homeworkCompletionRate(scopedItems) }

    val displayedItems = remember(groups, selectedFilter) {
        when (selectedFilter) {
            HomeworkFilter.ALL -> groups.overdue + groups.dueToday + groups.upcoming + groups.completed
            HomeworkFilter.OVERDUE -> groups.overdue
            HomeworkFilter.TODAY -> groups.dueToday
            HomeworkFilter.UPCOMING -> groups.upcoming
            HomeworkFilter.COMPLETED -> groups.completed
        }
    }

    val title = subjectIdFilter?.let { subjectMap[it]?.displayName?.plus(" Homework") } ?: "All Homework"

    Scaffold(
        topBar = { StudyBackTopBar(title = title, onBack = onBack, showBack = showBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onAddHomework(subjectIdFilter) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_homework_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add homework")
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
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = studyDividerBorder()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Completion", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = completionPct?.let { "$it% (${groups.completed.size}/${scopedItems.size})" }
                                        ?: "No homework recorded",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (completionPct != null) {
                                LinearProgressIndicator(
                                    progress = { completionPct / 100f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(HomeworkFilter.entries) { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                colors = studyFilterChipColors(),
                                label = { Text(filter.label) }
                            )
                        }
                    }
                }

                if (displayedItems.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.AssignmentTurnedIn,
                            title = "No homework here",
                            description = "Tap + to add a homework task with a due date and reminder.",
                            actionLabel = "Add Homework",
                            onAction = { onAddHomework(subjectIdFilter) }
                        )
                    }
                } else {
                    items(displayedItems, key = { it.id }) { item ->
                        val today = remember { StudyDate.today() }
                        val parsedDue = StudyDate.parse(item.dueDate)
                        val isOverdue = !item.done && parsedDue != null && parsedDue < today
                        val subName = subjectMap[item.subjectId]?.displayName ?: "Subject"
                        HomeworkCard(
                            item = item,
                            subjectName = subName,
                            isOverdue = isOverdue,
                            onToggleDone = { onToggleDone(item) },
                            onClick = { onEditHomework(item) },
                            onDelete = { deleteCandidate = item }
                        )
                    }
                }
            }
        }
    }

    if (deleteCandidate != null) {
        ConfirmDestructiveDialog(
            title = "Delete Homework?",
            message = "This removes \"${deleteCandidate!!.title}\", cancels its reminders, and deletes any device-local photos attached to it.",
            onConfirm = {
                onDeleteHomework(deleteCandidate!!)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}

@Composable
private fun HomeworkCard(
    item: HomeworkItem,
    subjectName: String,
    isOverdue: Boolean,
    onToggleDone: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("homework_card_${item.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (isOverdue) BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
        else studyDividerBorder()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = item.done,
                onCheckedChange = { onToggleDone() },
                modifier = Modifier.testTag("homework_checkbox_${item.id}")
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (item.done) TextDecoration.LineThrough else null
                )
                if (item.description.isNotBlank()) {
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isOverdue) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = if (isOverdue) "Overdue · ${item.dueDate}" else "$subjectName · ${item.dueDate}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOverdue) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (item.reminderEnabled && !item.done) {
                        Icon(
                            Icons.Default.NotificationsActive,
                            contentDescription = "Reminders enabled",
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (item.localAttachmentIds.isNotEmpty()) {
                        Icon(
                            Icons.Default.Photo,
                            contentDescription = "Has local photos",
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete homework")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeworkEditorScreen(
    existingItem: HomeworkItem?,
    defaultSubjectId: String?,
    subjects: List<StudentSubject>,
    attachmentStore: LocalAttachmentStore,
    isBusy: Boolean,
    onSave: (
        subjectId: String,
        title: String,
        description: String,
        dueDate: String,
        reminderEnabled: Boolean,
        attachmentIds: List<String>
    ) -> Unit,
    onCancel: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val initialSubjectId = existingItem?.subjectId
        ?: defaultSubjectId
        ?: subjects.firstOrNull()?.subjectId.orEmpty()
    val initialTitle = existingItem?.title.orEmpty()
    val initialDesc = existingItem?.description.orEmpty()
    val initialDate = existingItem?.dueDate?.ifBlank { null } ?: StudyDate.today().plusDays(1).toIsoString()

    var subjectId by remember { mutableStateOf(initialSubjectId) }
    var title by remember { mutableStateOf(initialTitle) }
    var description by remember { mutableStateOf(initialDesc) }
    var dueDate by remember { mutableStateOf(initialDate) }
    var reminderEnabled by remember { mutableStateOf(existingItem?.reminderEnabled ?: true) }
    val attachmentIds = remember {
        mutableStateListOf<String>().apply {
            addAll(existingItem?.localAttachmentIds.orEmpty())
        }
    }

    var subjectDropdownOpen by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var notificationDeniedNote by remember { mutableStateOf(false) }

    val hasUnsavedChanges = title != initialTitle || description != initialDesc || dueDate != initialDate

    BackHandler(enabled = hasUnsavedChanges) {
        showDiscardDialog = true
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationDeniedNote = !granted
        if (!granted) {
            onShowMessage("Notification permission denied. Reminders won't appear, but homework is still saved.")
        }
    }

    Scaffold(
        topBar = {
            StudyBackTopBar(
                title = if (existingItem == null) "Add Homework" else "Edit Homework",
                onBack = {
                    if (hasUnsavedChanges) showDiscardDialog = true else onCancel()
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
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = subjectDropdownOpen,
                    onExpandedChange = { subjectDropdownOpen = it }
                ) {
                    val selectedName = subjects.firstOrNull { it.subjectId == subjectId }?.displayName ?: "Select subject"
                    OutlinedTextField(
                        value = selectedName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Subject") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subjectDropdownOpen) },
                        colors = studyInputFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = subjectDropdownOpen,
                        onDismissRequest = { subjectDropdownOpen = false }
                    ) {
                        subjects.forEach { sub ->
                            DropdownMenuItem(
                                text = { Text(sub.displayName) },
                                onClick = {
                                    subjectId = sub.subjectId
                                    subjectDropdownOpen = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        validationError = null
                    },
                    label = { Text("Homework title *") },
                    singleLine = true,
                    colors = studyInputFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("homework_title_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Details / page numbers (optional)") },
                    minLines = 3,
                    maxLines = 6,
                    colors = studyInputFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    colors = studySecondaryOutlinedButtonColors(),
                    border = studyDividerBorder(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("homework_due_date_button")
                ) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    val display = StudyDate.parse(dueDate)?.toDisplayString() ?: dueDate
                    Text("Due Date: $display")
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = studyDividerBorder()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Due Reminders", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Evening before & morning of due date",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (notificationDeniedNote) {
                                Text(
                                    "Notification permission is off in Android settings.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Switch(
                            checked = reminderEnabled,
                            onCheckedChange = { enabled ->
                                reminderEnabled = enabled
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                            }
                        )
                    }
                }

                LocalAttachmentsSection(
                    attachmentIds = attachmentIds,
                    attachmentStore = attachmentStore,
                    onAddAttachment = { attachmentIds.add(it) },
                    onRemoveAttachment = { id ->
                        attachmentIds.remove(id)
                        if (existingItem == null) attachmentStore.deleteAttachments(listOf(id))
                    },
                    onError = onShowMessage
                )

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Button(
                    onClick = {
                        when {
                            subjectId.isBlank() -> validationError = "Select a subject."
                            title.trim().isEmpty() -> validationError = "Enter a homework title."
                            StudyDate.parse(dueDate) == null -> validationError = "Pick a valid due date."
                            else -> onSave(subjectId, title, description, dueDate, reminderEnabled, attachmentIds.toList())
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_homework_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Text("Save Homework", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        StudyDatePickerDialog(
            initialIsoDate = dueDate,
            onDateSelected = { dueDate = it },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard changes?") },
            text = { Text("You have unsaved homework details.") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    onCancel()
                }) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Keep Editing") }
            }
        )
    }
}
