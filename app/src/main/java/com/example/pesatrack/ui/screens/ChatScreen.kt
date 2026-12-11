package com.example.pesatrack.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.pesatrack.ui.components.PesaTrackLogoIcon
import com.example.pesatrack.ui.theme.AlertRed
import com.example.pesatrack.ui.theme.EmeraldGreen
import com.example.pesatrack.util.LocalAppLanguage
import com.example.pesatrack.util.LocalAppStrings
import com.example.pesatrack.viewmodel.ChatMessage
import com.example.pesatrack.viewmodel.ChatSession
import com.example.pesatrack.viewmodel.ChatViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class WelcomePromptCard(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val prompt: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    voiceReaderEnabled: Boolean = true,
    autoReadReplies: Boolean = false,
    isSpeaking: Boolean = false,
    onSpeakText: (String) -> Unit = {},
    onStopSpeaking: () -> Unit = {}
) {
    val messages by viewModel.messages.collectAsState()
    val sessions by viewModel.sessions.collectAsState()
    val activeSessionId by viewModel.activeSessionId.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val liveSnapshot by viewModel.liveSnapshotSummary.collectAsState()
    val customApiKey by viewModel.customApiKey.collectAsState()

    val strings = LocalAppStrings.current
    val appLanguage = LocalAppLanguage.current

    var inputText by remember { mutableStateOf("") }
    var lastAutoReadId by remember { mutableStateOf<String?>(null) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showApiKeyDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    val quickPrompts = listOf(
        "📊 Analyze my spending",
        "💡 Spending leaks",
        "🎯 Savings goals",
        "💰 50/30/20 rule",
        "📱 M-PESA SMS tips"
    )

    val welcomeCards = remember {
        listOf(
            WelcomePromptCard(
                icon = Icons.Default.Analytics,
                title = "Analyze spending",
                subtitle = "Review my month & top categories",
                prompt = "Analyze my spending this month and tell me my top expense areas."
            ),
            WelcomePromptCard(
                icon = Icons.Default.Lightbulb,
                title = "Find spending leaks",
                subtitle = "Spot small habits draining cash",
                prompt = "Where am I losing money and how can I cut small recurring expenses?"
            ),
            WelcomePromptCard(
                icon = Icons.Default.TrackChanges,
                title = "Accelerate goals",
                subtitle = "Plan faster progress to targets",
                prompt = "How can I reach my active savings goals faster based on my current balance?"
            ),
            WelcomePromptCard(
                icon = Icons.Default.PieChart,
                title = "50/30/20 strategy",
                subtitle = "Split my income smartly",
                prompt = "Apply the 50/30/20 rule to my actual income and suggest an MMF contribution."
            )
        )
    }

    // Auto-scroll & optional TTS auto-read when a new bot reply arrives
    LaunchedEffect(messages.size, isLoading) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
            val latest = messages.last()
            if (autoReadReplies && voiceReaderEnabled && !latest.isUser && latest.id != lastAutoReadId) {
                lastAutoReadId = latest.id
                onSpeakText(latest.text)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { showHistorySheet = true }) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Previous Chats"
                        )
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PesaTrackLogoIcon(size = 30.dp, hasGlow = false)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = strings.advisorTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${appLanguage.flag} ${appLanguage.nativeName} • Gemini AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                },
                actions = {
                    if (isSpeaking) {
                        IconButton(onClick = onStopSpeaking) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = strings.stopReading,
                                tint = EmeraldGreen
                            )
                        }
                    }
                    IconButton(onClick = { showApiKeyDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = "Gemini API Key",
                            tint = if (viewModel.hasConfiguredApiKey()) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                AlertRed
                            }
                        )
                    }
                    IconButton(onClick = { viewModel.startNewChat() }) {
                        Icon(
                            imageVector = Icons.Default.AddComment,
                            contentDescription = "New Chat",
                            tint = EmeraldGreen
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (messages.isEmpty() && !isLoading) {
                // ChatGPT / Claude-inspired Welcome Landing View
                ChatWelcomeLanding(
                    userName = userName,
                    languageCode = appLanguage.code,
                    liveSnapshot = liveSnapshot,
                    sessionsCount = sessions.size,
                    cards = welcomeCards,
                    onPromptClick = { viewModel.sendMessage(it) },
                    onOpenHistory = { showHistorySheet = true },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            } else {
                // Active Chat Conversation Thread
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 14.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        ChatBubble(
                            message = msg,
                            voiceReaderEnabled = voiceReaderEnabled,
                            isSpeaking = isSpeaking,
                            readLabel = strings.readAloud,
                            stopLabel = strings.stopReading,
                            onSpeak = { onSpeakText(msg.text) },
                            onStop = onStopSpeaking
                        )
                    }

                    if (isLoading) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                PesaTrackLogoIcon(size = 24.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = EmeraldGreen
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "PesaBot is thinking...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Quick follow-up chips
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(quickPrompts) { prompt ->
                        SuggestionChip(
                            onClick = {
                                if (!isLoading) {
                                    viewModel.sendMessage(prompt)
                                }
                            },
                            label = { Text(prompt, style = MaterialTheme.typography.labelSmall) },
                            shape = RoundedCornerShape(20.dp)
                        )
                    }
                }
            }

            // Bottom Composer Bar (ChatGPT / Claude rounded pill)
            Surface(
                tonalElevation = 3.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text(strings.advisorPlaceholder) },
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        maxLines = 4,
                        shape = RoundedCornerShape(26.dp)
                    )

                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank() && !isLoading) {
                                val textToSend = inputText
                                inputText = ""
                                viewModel.sendMessage(textToSend)
                            }
                        },
                        enabled = inputText.isNotBlank() && !isLoading,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (inputText.isNotBlank() && !isLoading) EmeraldGreen
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = if (inputText.isNotBlank() && !isLoading) Color.White
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                }
            }
        }
    }

    // Bottom Sheet: Previous Chats & New Chat
    if (showHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false }
        ) {
            ChatHistorySheetContent(
                sessions = sessions,
                activeSessionId = activeSessionId,
                onNewChat = {
                    viewModel.startNewChat()
                    showHistorySheet = false
                },
                onSelectSession = { id ->
                    viewModel.selectChat(id)
                    showHistorySheet = false
                },
                onDeleteSession = { id ->
                    viewModel.deleteChat(id)
                }
            )
        }
    }

    // Dialog: Gemini API Key Setup / Troubleshooting
    if (showApiKeyDialog) {
        GeminiKeyDialog(
            currentKey = customApiKey,
            hasResolvedKey = viewModel.hasConfiguredApiKey(),
            onDismiss = { showApiKeyDialog = false },
            onSave = { newKey ->
                viewModel.saveCustomApiKey(newKey)
                showApiKeyDialog = false
            }
        )
    }
}

@Composable
private fun ChatWelcomeLanding(
    userName: String,
    languageCode: String,
    liveSnapshot: String,
    sessionsCount: Int,
    cards: List<WelcomePromptCard>,
    onPromptClick: (String) -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val firstOrFullName = remember(userName) { userName.trim().ifBlank { "Friend" } }
    val welcomeLine = remember(languageCode, firstOrFullName) {
        when (languageCode.lowercase()) {
            "sw" -> "Karibu, $firstOrFullName"
            "fr" -> "Bienvenue, $firstOrFullName"
            "af" -> "Welkom, $firstOrFullName"
            "es" -> "Bienvenido, $firstOrFullName"
            "it" -> "Benvenuto, $firstOrFullName"
            "de" -> "Willkommen, $firstOrFullName"
            "ar" -> "مرحباً، $firstOrFullName"
            else -> "Welcome, $firstOrFullName"
        }
    }
    val subLine = remember(languageCode) {
        when (languageCode.lowercase()) {
            "sw" -> "Naweza kukusaidiaje na fedha zako leo?"
            "fr" -> "Comment puis-je vous aider avec vos finances aujourd'hui ?"
            "af" -> "Hoe kan ek jou vandag met jou geldsake help?"
            "es" -> "¿Cómo puedo ayudarte con tus finanzas hoy?"
            "it" -> "Come posso aiutarti con le tue finanze oggi?"
            "de" -> "Wie kann ich dir heute bei deinen Finanzen helfen?"
            "ar" -> "كيف يمكنني مساعدتك في أموالك اليوم؟"
            else -> "How can I help with your money today?"
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // Glowing PesaTrack 'P' Emblem
        PesaTrackLogoIcon(
            size = 74.dp,
            hasGlow = true
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = welcomeLine,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = subLine,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        if (liveSnapshot.isNotBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = EmeraldGreen.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, EmeraldGreen.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = EmeraldGreen,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = liveSnapshot,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldGreen
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 2x2 ChatGPT / Claude-style Prompt Cards
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            cards.chunked(2).forEach { rowCards ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowCards.forEach { card ->
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onPromptClick(card.prompt) },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = card.icon,
                                    contentDescription = null,
                                    tint = EmeraldGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = card.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = card.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        if (sessionsCount > 0) {
            Spacer(modifier = Modifier.height(16.dp))
            TextButton(onClick = onOpenHistory) {
                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("View Previous Chats ($sessionsCount)")
            }
        }
    }
}

@Composable
private fun ChatHistorySheetContent(
    sessions: List<ChatSession>,
    activeSessionId: String?,
    onNewChat: () -> Unit,
    onSelectSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PesaTrackLogoIcon(size = 28.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "PesaBot Chats",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Button(
                onClick = onNewChat,
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("New Chat")
            }
        }

        HorizontalDivider()

        if (sessions.isEmpty()) {
            Text(
                text = "No previous conversations yet. Ask PesaBot anything to start your first chat!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 18.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sessions, key = { it.id }) { session ->
                    val isSelected = session.id == activeSessionId
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectSession(session.id) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) {
                                EmeraldGreen.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChatBubbleOutline,
                                contentDescription = null,
                                tint = if (isSelected) EmeraldGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${dateFormat.format(Date(session.updatedAt))} • ${session.messages.size} msgs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteSession(session.id) }) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete chat",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GeminiKeyDialog(
    currentKey: String,
    hasResolvedKey: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var keyText by remember(currentKey) { mutableStateOf(currentKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Key, contentDescription = null, tint = EmeraldGreen)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Gemini AI Key Setup", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (hasResolvedKey) {
                        "A Gemini API key is configured. If you see authentication errors, paste a fresh standard Google AI Studio key (starts with 'AIza...') below."
                    } else {
                        "Paste your free Gemini API key from aistudio.google.com/apikey (normally starts with 'AIza...') to activate PesaBot."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = keyText,
                    onValueChange = { keyText = it },
                    label = { Text("Gemini API Key (AIza...)") },
                    placeholder = { Text("Paste key override or leave blank for BuildConfig") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(keyText) }) {
                Text("Save Key")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ChatBubble(
    message: ChatMessage,
    voiceReaderEnabled: Boolean = true,
    isSpeaking: Boolean = false,
    readLabel: String = "Read Aloud",
    stopLabel: String = "Stop Reading",
    onSpeak: () -> Unit = {},
    onStop: () -> Unit = {}
) {
    val isUser = message.isUser
    val alignment = if (isUser) Alignment.End else Alignment.Start
    val clipboardManager = LocalClipboardManager.current
    var justCopied by remember { mutableStateOf(false) }

    LaunchedEffect(justCopied) {
        if (justCopied) {
            kotlinx.coroutines.delay(1500)
            justCopied = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (!isUser) {
                PesaTrackLogoIcon(
                    size = 26.dp,
                    modifier = Modifier.padding(top = 4.dp, end = 8.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(
                    topStart = if (isUser) 18.dp else 4.dp,
                    topEnd = if (isUser) 4.dp else 18.dp,
                    bottomStart = 18.dp,
                    bottomEnd = 18.dp
                ),
                color = if (isUser) EmeraldGreen else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (isUser) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.widthIn(max = 320.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    if (isUser) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        SelectionContainer {
                            FormattedMarkdownMessage(text = message.text)
                        }
                    }

                    if (!isUser) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (voiceReaderEnabled) {
                                TextButton(
                                    onClick = { if (isSpeaking) onStop() else onSpeak() },
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = if (isSpeaking) stopLabel else readLabel,
                                        tint = EmeraldGreen,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isSpeaking) stopLabel else readLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldGreen
                                    )
                                }
                            }

                            TextButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(message.text))
                                    justCopied = true
                                },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Icon(
                                    imageVector = if (justCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                                    contentDescription = "Copy reply",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (justCopied) "Copied" else "Copy",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormattedMarkdownMessage(text: String) {
    val lines = remember(text) { text.lines() }
    val codeBg = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val orderedRegex = remember { Regex("^(\\d+\\.)\\s+(.*)$") }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            when {
                trimmed.isEmpty() -> {
                    Spacer(modifier = Modifier.height(2.dp))
                }
                trimmed == "---" || trimmed == "***" -> {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
                trimmed.startsWith("### ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("### "), codeBg),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                trimmed.startsWith("## ") || trimmed.startsWith("# ") -> {
                    val headingText = trimmed.removePrefix("## ").removePrefix("# ")
                    Text(
                        text = parseInlineMarkdown(headingText, codeBg),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = EmeraldGreen,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                    val indentDp = ((rawLine.length - rawLine.trimStart().length) / 2).coerceIn(0, 2) * 10
                    val content = trimmed.drop(2).trimStart()
                    Row(
                        modifier = Modifier.padding(start = indentDp.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldGreen,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text(
                            text = parseInlineMarkdown(content, codeBg),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                else -> {
                    val orderedMatch = orderedRegex.matchEntire(trimmed)
                    if (orderedMatch != null) {
                        val numberLabel = orderedMatch.groupValues[1]
                        val content = orderedMatch.groupValues[2]
                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                text = numberLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldGreen,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            Text(
                                text = parseInlineMarkdown(content, codeBg),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Text(
                            text = parseInlineMarkdown(trimmed, codeBg),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}

private fun parseInlineMarkdown(input: String, codeBg: Color): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        val n = input.length
        while (i < n) {
            when {
                // Bold: **...**
                input.startsWith("**", i) -> {
                    val end = input.indexOf("**", i + 2)
                    if (end != -1) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(input.substring(i + 2, end))
                        }
                        i = end + 2
                    } else {
                        append("**")
                        i += 2
                    }
                }
                // Inline code: `...`
                input[i] == '`' -> {
                    val end = input.indexOf('`', i + 1)
                    if (end != -1) {
                        withStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                background = codeBg,
                                fontWeight = FontWeight.Medium
                            )
                        ) {
                            append(" ${input.substring(i + 1, end)} ")
                        }
                        i = end + 1
                    } else {
                        append('`')
                        i += 1
                    }
                }
                // Italic: *...*
                input[i] == '*' -> {
                    val end = input.indexOf('*', i + 1)
                    if (end != -1 && end > i + 1) {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            append(input.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        append('*')
                        i += 1
                    }
                }
                else -> {
                    append(input[i])
                    i += 1
                }
            }
        }
    }
}
