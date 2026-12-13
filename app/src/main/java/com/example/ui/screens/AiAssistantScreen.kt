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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.unit.dp
import com.example.ai.AiAssistantHeaderState
import com.example.ai.model.AiChatMessageUi
import com.example.ai.model.AiChatRole
import com.example.ai.model.AiChatSessionEntity
import com.example.ai.model.AiResponseState
import com.example.ai.model.AssistantLanguage
import com.example.ai.model.ToolExecutionRecord
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StudyBackTopBar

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
    onBack: () -> Unit,
    onOpenMenu: (() -> Unit)? = null,
    onSendMessage: (String) -> Unit,
    onStopStreaming: () -> Unit,
    onStartNewChat: () -> Unit,
    onSelectSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onSelectLanguage: (AssistantLanguage) -> Unit,
    onSelectSubjectContext: (String?) -> Unit,
    onToggleLock: () -> Unit,
    onDismissError: () -> Unit
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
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
                    activeSession?.activeChapterTitle?.let { append(" · $it") }
                },
                onBack = onBack,
                onOpenMenu = onOpenMenu,
                actions = {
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
                    IconButton(
                        onClick = { showHistorySheet = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_history_button")
                    ) {
                        Icon(Icons.Default.History, contentDescription = "Chat history")
                    }
                    IconButton(
                        onClick = onStartNewChat,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_new_chat_button")
                    ) {
                        Icon(Icons.Default.AddComment, contentDescription = "New study chat")
                    }
                }
            )
        },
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
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Sample Mode: Live Gemini AI features require Firebase. Sample replies still use your real CBSE syllabus, progress, and reminders.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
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
                            label = { Text(lang.label) },
                            modifier = Modifier.testTag("ai_lang_${lang.code}")
                        )
                    }
                    if (headerState.subjects.isNotEmpty()) {
                        item {
                            FilterChip(
                                selected = activeSession?.activeSubjectId == null,
                                onClick = { onSelectSubjectContext(null) },
                                label = { Text("All Subjects") }
                            )
                        }
                        items(headerState.subjects, key = { it.subjectId }) { sub ->
                            FilterChip(
                                selected = activeSession?.activeSubjectId == sub.subjectId,
                                onClick = { onSelectSubjectContext(sub.subjectId) },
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
                                onSelectClarification = { option -> onSendMessage(option) }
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
                    Surface(
                        tonalElevation = 2.dp,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (onOpenMenu == null) Modifier.navigationBarsPadding() else Modifier)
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

    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Study Chat History", style = MaterialTheme.typography.titleLarge)
                    OutlinedButton(onClick = {
                        showHistorySheet = false
                        onStartNewChat()
                    }) {
                        Text("New Chat")
                    }
                }
                HorizontalDivider()
                if (sessions.isEmpty()) {
                    Text(
                        "No saved conversations yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sessions, key = { it.id }) { session ->
                            val isSelected = session.id == activeSession?.id
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showHistorySheet = false
                                        onSelectSession(session.id)
                                    },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = session.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "Class ${session.classLevel}" +
                                                (session.activeSubjectName?.let { " · $it" } ?: ""),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteSession(session.id) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete chat")
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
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
    onSelectClarification: (String) -> Unit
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
                containerColor = if (isUser) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface
            ),
            border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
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
                        color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer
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
                                label = { Text(option) }
                            )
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
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
