package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiAssistantHeaderState
import com.example.ai.model.AiChatMessageUi
import com.example.ai.model.AiChatRole
import com.example.ai.model.AiChatSessionEntity
import com.example.ai.model.AiResponseState
import com.example.ai.model.AssistantLanguage
import com.example.ai.model.ToolExecutionRecord
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StudyBackTopBar
import com.example.ui.components.studyDividerBorder
import com.example.ui.components.studyFilterChipColors
import com.example.ui.components.studyInputFieldColors
import com.example.ui.components.studySearchBarColors
import com.example.ui.components.studySecondaryButtonColors
import com.example.ui.components.studySecondaryOutlinedButtonColors
import com.example.ui.theme.studyColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiAssistantScreen(
    headerState: AiAssistantHeaderState,
    activeSession: AiChatSessionEntity?,
    sessions: List<AiChatSessionEntity>,
    messages: List<AiChatMessageUi>,
    responseState: AiResponseState,
    preferredLanguage: AssistantLanguage,
    isLiveCloudBackend: Boolean,
    showBack: Boolean = false,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    onStopStreaming: () -> Unit,
    onStartNewChat: () -> Unit,
    onSelectSession: (String) -> Unit,
    onToggleSaveSession: (String) -> Unit = {},
    onSaveAndRenameSession: (sessionId: String, title: String, markSaved: Boolean) -> Unit = { _, _, _ -> },
    onSaveReplyToNotes: (content: String, suggestedTitle: String?) -> Unit = { _, _ -> },
    onSaveFullChatToNotes: (String) -> Unit = {},
    onDeleteSession: (String) -> Unit,
    onSelectLanguage: (AssistantLanguage) -> Unit,
    onSelectSubjectContext: (String?) -> Unit,
    onToggleLock: () -> Unit,
    onDismissError: () -> Unit
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    var saveDialogTarget by remember { mutableStateOf<AiChatSessionEntity?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<AiChatSessionEntity?>(null) }
    val listState = rememberLazyListState()

    val isStreaming = responseState is AiResponseState.Streaming

    LaunchedEffect(messages.size, responseState) {
        val total = messages.size + if (isStreaming) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Scaffold(
        topBar = {
            StudyBackTopBar(
                title = "AI Study Tutor",
                subtitle = buildString {
                    append("Class ${headerState.classLevel}")
                    activeSession?.activeSubjectName?.let { append(" · $it") }
                    if (activeSession?.isSaved == true) append(" · Saved")
                },
                onBack = onBack,
                showBack = showBack,
                actions = {
                    val isCurrentSaved = activeSession?.isSaved == true
                    IconButton(
                        onClick = {
                            if (activeSession != null && !headerState.isLocked) {
                                saveDialogTarget = activeSession
                            }
                        },
                        enabled = activeSession != null && !headerState.isLocked,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_save_chat_button")
                    ) {
                        Icon(
                            imageVector = if (isCurrentSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (isCurrentSaved) "Saved chat options" else "Save chat",
                            tint = if (isCurrentSaved) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { showHistorySheet = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_history_button")
                    ) {
                        Icon(Icons.Default.History, contentDescription = "Chat history")
                    }
                    IconButton(
                        onClick = {
                            inputText = ""
                            onStartNewChat()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_new_chat_button")
                    ) {
                        Icon(Icons.Default.AddComment, contentDescription = "New study chat")
                    }
                    IconButton(
                        onClick = onToggleLock,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_lock_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (headerState.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = if (headerState.isLocked) "Unlock AI session" else "Lock AI session"
                        )
                    }
                }
            )
        },
        contentWindowInsets = if (showBack) ScaffoldDefaultsInsets else WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
            ) {
                if (!isLiveCloudBackend) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .testTag("ai_firebase_notice_banner"),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.studyColors.aiMessageContainer,
                        border = studyDividerBorder()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Sample Mode: Live Gemini AI features require Firebase. Sample replies still use your real CBSE syllabus, progress, and reminders.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Language & Subject Context Strip
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(AssistantLanguage.entries) { lang ->
                        FilterChip(
                            selected = preferredLanguage == lang,
                            onClick = { onSelectLanguage(lang) },
                            colors = studyFilterChipColors(),
                            label = { Text(lang.label) },
                            modifier = Modifier.testTag("ai_lang_${lang.code}")
                        )
                    }
                    if (headerState.subjects.isNotEmpty()) {
                        item {
                            FilterChip(
                                selected = activeSession?.activeSubjectId == null,
                                onClick = { onSelectSubjectContext(null) },
                                colors = studyFilterChipColors(),
                                label = { Text("All Subjects") }
                            )
                        }
                        items(headerState.subjects, key = { it.subjectId }) { sub ->
                            FilterChip(
                                selected = activeSession?.activeSubjectId == sub.subjectId,
                                onClick = { onSelectSubjectContext(sub.subjectId) },
                                colors = studyFilterChipColors(),
                                label = { Text(sub.displayName) }
                            )
                        }
                    }
                }

                if (headerState.isLocked || !headerState.isAuthorized) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateCard(
                            icon = Icons.Default.Lock,
                            title = "Study Session Locked",
                            description = "To protect your private homework, notes, and study progress, unlock your student session before chatting with AI Tutor.",
                            actionLabel = "Unlock Session",
                            onAction = onToggleLock,
                            modifier = Modifier.testTag("ai_locked_card")
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (messages.isEmpty() && !isStreaming) {
                            item {
                                AiWelcomeStarterCard(
                                    classLevel = headerState.classLevel,
                                    activeSubjectName = activeSession?.activeSubjectName,
                                    onPickPrompt = { prompt ->
                                        onSendMessage(prompt)
                                    }
                                )
                            }
                        }

                        items(messages, key = { it.id }) { msg ->
                            AiChatBubble(
                                message = msg,
                                onSelectClarification = { option -> onSendMessage(option) },
                                onSaveToNotes = {
                                    onSaveReplyToNotes(
                                        msg.content,
                                        activeSession?.activeChapterTitle?.let { "$it — AI Note" }
                                            ?: activeSession?.title
                                    )
                                }
                            )
                        }

                        if (responseState is AiResponseState.Streaming) {
                            item(key = "streaming_bubble") {
                                AiStreamingBubble(
                                    partialText = responseState.partialText,
                                    statusLabel = responseState.statusLabel,
                                    activeTools = responseState.activeTools
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = responseState is AiResponseState.Error) {
                        val err = responseState as? AiResponseState.Error
                        if (err != null) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .testTag("ai_error_banner"),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = err.userMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (err.retryableMessage != null) {
                                        TextButton(onClick = { onSendMessage(err.retryableMessage) }) {
                                            Text("Retry")
                                        }
                                    } else {
                                        TextButton(onClick = onDismissError) {
                                            Text("Dismiss")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Chat Input Bar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (showBack) Modifier.navigationBarsPadding() else Modifier)
                    ) {
                        HorizontalDivider(color = MaterialTheme.studyColors.divider, thickness = 1.dp)
                        Surface(
                            tonalElevation = 0.dp,
                            color = MaterialTheme.studyColors.navigationBarBackground,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = inputText,
                                    onValueChange = { inputText = it },
                                    placeholder = { Text("Ask in English, हिंदी, or Hinglish…") },
                                    maxLines = 4,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(
                                        onSend = {
                                            if (!isStreaming && inputText.isNotBlank()) {
                                                val toSend = inputText
                                                inputText = ""
                                                onSendMessage(toSend)
                                            }
                                        }
                                    ),
                                    shape = RoundedCornerShape(24.dp),
                                    colors = studyInputFieldColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_chat_input")
                                )

                                FilledIconButton(
                                    onClick = {
                                        if (isStreaming) {
                                            onStopStreaming()
                                        } else if (inputText.isNotBlank()) {
                                            val toSend = inputText
                                            inputText = ""
                                            onSendMessage(toSend)
                                        }
                                    },
                                    enabled = isStreaming || inputText.isNotBlank(),
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .size(52.dp)
                                        .testTag("ai_send_button")
                                ) {
                                    Icon(
                                        imageVector = if (isStreaming) Icons.Default.Stop else Icons.AutoMirrored.Filled.Send,
                                        contentDescription = if (isStreaming) "Stop generating" else "Send message"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHistorySheet) {
        ChatHistoryBottomSheet(
            sessions = sessions,
            activeSessionId = activeSession?.id,
            onDismiss = { showHistorySheet = false },
            onStartNewChat = {
                showHistorySheet = false
                inputText = ""
                onStartNewChat()
            },
            onSelectSession = { sessionId ->
                showHistorySheet = false
                onSelectSession(sessionId)
            },
            onToggleSave = onToggleSaveSession,
            onOpenSaveDialog = { session -> saveDialogTarget = session },
            onSaveToNotes = onSaveFullChatToNotes,
            onRequestDelete = { session ->
                if (session.isSaved || session.messageCount > 0) {
                    deleteConfirmTarget = session
                } else {
                    onDeleteSession(session.id)
                }
            }
        )
    }

    saveDialogTarget?.let { target ->
        SaveAndOrganizeChatDialog(
            session = target,
            onDismiss = { saveDialogTarget = null },
            onSaveBookmark = { title ->
                onSaveAndRenameSession(target.id, title, true)
                saveDialogTarget = null
            },
            onSaveToNotes = { title ->
                if (title.isNotBlank() && title != target.title) {
                    onSaveAndRenameSession(target.id, title, target.isSaved)
                }
                onSaveFullChatToNotes(target.id)
                saveDialogTarget = null
            },
            onRemoveBookmark = {
                onToggleSaveSession(target.id)
                saveDialogTarget = null
            }
        )
    }

    deleteConfirmTarget?.let { target ->
        ConfirmDestructiveDialog(
            title = "Delete chat?",
            message = "Delete \"${target.title}\" and all its messages? This cannot be undone.",
            confirmLabel = "Delete",
            onConfirm = {
                onDeleteSession(target.id)
                deleteConfirmTarget = null
            },
            onDismiss = { deleteConfirmTarget = null }
        )
    }
}

private val ScaffoldDefaultsInsets: WindowInsets
    @Composable
    get() = androidx.compose.material3.ScaffoldDefaults.contentWindowInsets

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatHistoryBottomSheet(
    sessions: List<AiChatSessionEntity>,
    activeSessionId: String?,
    onDismiss: () -> Unit,
    onStartNewChat: () -> Unit,
    onSelectSession: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onOpenSaveDialog: (AiChatSessionEntity) -> Unit,
    onSaveToNotes: (String) -> Unit,
    onRequestDelete: (AiChatSessionEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        ChatHistorySheetContent(
            sessions = sessions,
            activeSessionId = activeSessionId,
            onStartNewChat = onStartNewChat,
            onSelectSession = onSelectSession,
            onToggleSave = onToggleSave,
            onOpenSaveDialog = onOpenSaveDialog,
            onSaveToNotes = onSaveToNotes,
            onRequestDelete = onRequestDelete
        )
    }
}

@Composable
internal fun ChatHistorySheetContent(
    sessions: List<AiChatSessionEntity>,
    activeSessionId: String?,
    onStartNewChat: () -> Unit,
    onSelectSession: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onOpenSaveDialog: (AiChatSessionEntity) -> Unit,
    onSaveToNotes: (String) -> Unit,
    onRequestDelete: (AiChatSessionEntity) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var savedOnlyFilter by remember { mutableStateOf(false) }

    val savedCount = remember(sessions) { sessions.count { it.isSaved } }
    val filtered = remember(sessions, searchQuery, savedOnlyFilter) {
        val q = searchQuery.trim()
        sessions.filter { s ->
            val matchesFilter = !savedOnlyFilter || s.isSaved
            val matchesQuery = q.isEmpty() ||
                s.title.contains(q, ignoreCase = true) ||
                (s.activeSubjectName?.contains(q, ignoreCase = true) == true) ||
                s.lastMessagePreview.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }
    val savedList = remember(filtered) { filtered.filter { it.isSaved } }
    val recentList = remember(filtered) { filtered.filterNot { it.isSaved } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .testTag("ai_history_sheet"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Study Chat History", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "$savedCount saved · ${sessions.size} total chats",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = onStartNewChat,
                colors = studySecondaryButtonColors(),
                modifier = Modifier.testTag("history_new_chat_button")
            ) {
                Icon(Icons.Default.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("New Chat")
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search saved & recent chats…") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = studySearchBarColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("history_search_input")
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !savedOnlyFilter,
                onClick = { savedOnlyFilter = false },
                colors = studyFilterChipColors(),
                label = { Text("All (${sessions.size})") },
                modifier = Modifier.testTag("history_filter_all")
            )
            FilterChip(
                selected = savedOnlyFilter,
                onClick = { savedOnlyFilter = true },
                colors = studyFilterChipColors(),
                leadingIcon = {
                    Icon(
                        Icons.Filled.Bookmark,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("Saved ($savedCount)") },
                modifier = Modifier.testTag("history_filter_saved")
            )
        }

        HorizontalDivider(color = MaterialTheme.studyColors.divider)

        if (filtered.isEmpty()) {
            Text(
                text = if (savedOnlyFilter) "No saved chats yet. Tap the bookmark icon on any chat to keep it here."
                else "No matching study conversations found.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (savedList.isNotEmpty()) {
                    item(key = "header_saved") {
                        Text(
                            text = "Saved Chats",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    items(savedList, key = { "saved_${it.id}" }) { session ->
                        HistorySessionCard(
                            session = session,
                            isSelected = session.id == activeSessionId,
                            onSelect = { onSelectSession(session.id) },
                            onToggleSave = { onToggleSave(session.id) },
                            onRename = { onOpenSaveDialog(session) },
                            onSaveToNotes = { onSaveToNotes(session.id) },
                            onDelete = { onRequestDelete(session) }
                        )
                    }
                }

                if (recentList.isNotEmpty()) {
                    item(key = "header_recent") {
                        Text(
                            text = "Recent Chats",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = if (savedList.isNotEmpty()) 6.dp else 2.dp)
                        )
                    }
                    items(recentList, key = { "recent_${it.id}" }) { session ->
                        HistorySessionCard(
                            session = session,
                            isSelected = session.id == activeSessionId,
                            onSelect = { onSelectSession(session.id) },
                            onToggleSave = { onToggleSave(session.id) },
                            onRename = { onOpenSaveDialog(session) },
                            onSaveToNotes = { onSaveToNotes(session.id) },
                            onDelete = { onRequestDelete(session) }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun HistorySessionCard(
    session: AiChatSessionEntity,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onToggleSave: () -> Unit,
    onRename: () -> Unit,
    onSaveToNotes: () -> Unit,
    onDelete: () -> Unit
) {
    val dateLabel = remember(session.updatedAtMillis) {
        SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(session.updatedAtMillis))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_session_${session.id}")
            .clickable(onClick = onSelect),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.studyColors.selectedNavTab
            else MaterialTheme.studyColors.inputFieldContainer
        ),
        border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        else studyDividerBorder()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (session.isSaved) {
                        Icon(
                            imageVector = Icons.Filled.Bookmark,
                            contentDescription = "Saved chat",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isSelected) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = "Active",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Text(
                text = buildString {
                    append("Class ${session.classLevel}")
                    session.activeSubjectName?.let { append(" · $it") }
                    append(" · ${session.messageCount} msgs · $dateLabel")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (session.lastMessagePreview.isNotBlank()) {
                Text(
                    text = session.lastMessagePreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleSave,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("history_toggle_save_${session.id}")
                ) {
                    Icon(
                        imageVector = if (session.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (session.isSaved) "Remove bookmark" else "Save chat",
                        tint = if (session.isSaved) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onRename,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("history_rename_${session.id}")
                ) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Rename chat",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onSaveToNotes,
                    enabled = session.messageCount > 0,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("history_export_${session.id}")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.NoteAdd,
                        contentDescription = "Save chat to Subject Notes",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("history_delete_${session.id}")
                ) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Delete chat",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SaveAndOrganizeChatDialog(
    session: AiChatSessionEntity,
    onDismiss: () -> Unit,
    onSaveBookmark: (title: String) -> Unit,
    onSaveToNotes: (title: String) -> Unit,
    onRemoveBookmark: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                if (session.isSaved) "Saved Study Chat" else "Save Study Chat",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            SaveAndOrganizeChatContent(
                session = session,
                onDismiss = onDismiss,
                onSaveBookmark = onSaveBookmark,
                onSaveToNotes = onSaveToNotes,
                onRemoveBookmark = onRemoveBookmark
            )
        },
        confirmButton = {},
        dismissButton = {}
    )
}

@Composable
internal fun SaveAndOrganizeChatContent(
    session: AiChatSessionEntity,
    onDismiss: () -> Unit,
    onSaveBookmark: (title: String) -> Unit,
    onSaveToNotes: (title: String) -> Unit,
    onRemoveBookmark: () -> Unit
) {
    var titleInput by remember(session.id) { mutableStateOf(session.title) }
    val trimmed = titleInput.trim()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Name this chat to bookmark it in History, or export the conversation directly to your Subject Notes.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = titleInput,
            onValueChange = { if (it.length <= 80) titleInput = it },
            label = { Text("Chat title") },
            singleLine = true,
            colors = studyInputFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("save_chat_title_input")
        )
        OutlinedButton(
            onClick = { onSaveToNotes(trimmed.ifBlank { session.title }) },
            enabled = session.messageCount > 0,
            colors = studySecondaryOutlinedButtonColors(),
            border = studyDividerBorder(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("save_chat_to_notes_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Save Full Chat to Notes")
        }
        if (session.isSaved) {
            TextButton(
                onClick = onRemoveBookmark,
                modifier = Modifier.testTag("remove_chat_bookmark_button")
            ) {
                Text("Remove from Saved Chats")
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { onSaveBookmark(trimmed) },
                enabled = trimmed.isNotEmpty(),
                modifier = Modifier.testTag("confirm_save_chat_button")
            ) {
                Text(if (session.isSaved) "Update Saved Chat" else "Save Chat")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiWelcomeStarterCard(
    classLevel: Int,
    activeSubjectName: String?,
    onPickPrompt: (String) -> Unit
) {
    val starters = remember(classLevel, activeSubjectName) {
        val subjectLabel = activeSubjectName ?: "Science"
        listOf(
            "Check my study progress",
            "Explain ${if (classLevel == 10) "Quadratic Equations" else "Polynomials"} step by step",
            "Make a 5-day revision plan for $subjectLabel",
            "Quiz me on $subjectLabel",
            "Hinglish mein $subjectLabel samjhao",
            "Remind me to revise $subjectLabel tomorrow"
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_starter_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = studyDividerBorder(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Column {
                    Text("Ask Your Class $classLevel Study Tutor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "English · हिंदी · Hinglish · Syllabus & Reminders",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                "Ask follow-ups naturally, switch languages anytime, or let Study Buddy check your progress, generate practice quizzes, and set homework reminders.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                starters.forEach { prompt ->
                    AssistChip(
                        onClick = { onPickPrompt(prompt) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.studyColors.inputFieldContainer
                        ),
                        border = AssistChipDefaults.assistChipBorder(
                            enabled = true,
                            borderColor = MaterialTheme.studyColors.divider
                        ),
                        label = { Text(prompt) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiChatBubble(
    message: AiChatMessageUi,
    onSelectClarification: (String) -> Unit,
    onSaveToNotes: () -> Unit
) {
    val isUser = message.role == AiChatRole.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .testTag(if (isUser) "ai_user_message" else "ai_assistant_message"),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = if (isUser) MaterialTheme.studyColors.userMessageContainer
                else MaterialTheme.studyColors.aiMessageContainer
            ),
            border = if (isUser) null else studyDividerBorder()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isUser) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = message.verificationStatus.badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "· ${message.detectedIntent.displayLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (message.toolRecords.isNotEmpty()) {
                        ToolRecordsRow(records = message.toolRecords)
                    }
                }

                SelectionContainer {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isUser) MaterialTheme.studyColors.userMessageContent
                        else MaterialTheme.colorScheme.onSurface
                    )
                }

                if (!isUser && message.clarificationOptions.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        message.clarificationOptions.forEach { option ->
                            AssistChip(
                                onClick = { onSelectClarification(option) },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                border = AssistChipDefaults.assistChipBorder(
                                    enabled = true,
                                    borderColor = MaterialTheme.studyColors.divider
                                ),
                                label = { Text(option) }
                            )
                        }
                    }
                }

                if (!isUser && message.content.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onSaveToNotes,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("ai_save_reply_note_${message.id}")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.NoteAdd,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("Save to Notes", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiStreamingBubble(
    partialText: String,
    statusLabel: String,
    activeTools: List<ToolExecutionRecord>
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .testTag("ai_streaming_bubble"),
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.studyColors.aiMessageContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (activeTools.isNotEmpty()) {
                    ToolRecordsRow(records = activeTools)
                }
                if (partialText.isNotBlank()) {
                    Text(
                        text = partialText,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolRecordsRow(records: List<ToolExecutionRecord>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        records.forEach { rec ->
            Surface(
                shape = RoundedCornerShape(50),
                color = if (rec.success) MaterialTheme.colorScheme.tertiaryContainer
                else MaterialTheme.colorScheme.errorContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (rec.success) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = if (rec.success) MaterialTheme.colorScheme.onTertiaryContainer
                        else MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = rec.displayTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (rec.success) MaterialTheme.colorScheme.onTertiaryContainer
                        else MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}
