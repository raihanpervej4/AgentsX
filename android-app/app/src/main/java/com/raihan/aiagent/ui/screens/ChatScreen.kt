package com.raihan.aiagent.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.raihan.aiagent.ui.components.MessageBubble
import com.raihan.aiagent.ui.navigation.AppScreen
import com.raihan.aiagent.ui.state.MainViewModel
import com.raihan.aiagent.ui.theme.GlassCard
import com.raihan.aiagent.ui.theme.JarvisThinkingOrb
import com.raihan.aiagent.ui.theme.LocalGlassColors

@Composable
fun ChatScreen(
    viewModel: MainViewModel,
    onNewProject: () -> Unit
) {
    val g = LocalGlassColors.current
    val context = LocalContext.current
    val messages by viewModel.messages.collectAsState()
    val streaming by viewModel.streamingMessage.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()
    val statusText by viewModel.agentStatusText.collectAsState()
    val agentMode by viewModel.agentMode.collectAsState()
    val activeProject by viewModel.activeProject.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val isListening by viewModel.isListening.collectAsState()
    val isSpeaking by viewModel.isSpeaking.collectAsState()
    val attachedName by viewModel.attachedFileName.collectAsState()

    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.attachUri(context, uri)
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            viewModel.startVoiceInput { spoken -> inputText = spoken }
        } else {
            viewModel.showBanner("Microphone permission is needed for voice input.")
        }
    }

    val displayMessages = remember(messages, streaming) {
        if (streaming != null) messages + streaming!! else messages
    }

    LaunchedEffect(displayMessages.size, streaming?.content?.length) {
        if (displayMessages.isNotEmpty()) {
            listState.animateScrollToItem(displayMessages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Status ribbon: Agent Mode + Active Model + Stop Voice
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = agentMode,
                onClick = { viewModel.toggleAgentMode(!agentMode) },
                label = { Text(if (agentMode) "Agent Mode ON" else "Chat Mode", style = MaterialTheme.typography.labelSmall) },
                leadingIcon = {
                    Icon(
                        if (agentMode) Icons.Default.Star else Icons.Default.Email,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
            AssistChip(
                onClick = { viewModel.navigate(AppScreen.Settings) },
                label = { Text(settings.selectedModel, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
            )
            Spacer(Modifier.weight(1f))
            if (isSpeaking) {
                IconButton(onClick = viewModel::stopSpeaking, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Stop Voice", tint = g.accentMagenta)
                }
            }
        }

        if (!settings.hasGeminiKey && !(settings.useBackendProxyForGemini && settings.backendUrl.isNotBlank())) {
            GlassCard(
                glowRgb = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = g.accentCyan)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Add your Gemini API key to activate real AI chat & autonomous coding.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.navigate(AppScreen.Settings) }) {
                        Text("Setup")
                    }
                }
            }
        }

        // Chat stream or welcome state
        if (displayMessages.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                GlassCard(glowRgb = true, contentPadding = PaddingValues(24.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        JarvisThinkingOrb(size = 56.dp, active = true)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "RAIHAN AI AGENT",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = g.accentCyan
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Describe an Android app, website, or game in English, বাংলা, or हिन्दी. " +
                                "With Agent Mode ON, I plan, create real project files, edit code, and analyze build errors.",
                            style = MaterialTheme.typography.bodySmall,
                            color = g.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onNewProject) { Text("New Project") }
                            OutlinedButton(onClick = { viewModel.navigate(AppScreen.Projects) }) { Text("Workspaces") }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(displayMessages, key = { it.id }) { msg ->
                    MessageBubble(message = msg, onSpeak = viewModel::speakMessage)
                }
            }
        }

        if (isBusy) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                JarvisThinkingOrb(size = 20.dp, active = true)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = statusText.ifBlank { "Thinking..." },
                    style = MaterialTheme.typography.labelSmall,
                    color = g.accentCyan,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = viewModel::stopGeneration) {
                    Text("Stop", color = g.accentMagenta)
                }
            }
        }

        if (!attachedName.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(g.accentCyan.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp), tint = g.accentCyan)
                Spacer(Modifier.width(6.dp))
                Text(attachedName!!, style = MaterialTheme.typography.labelSmall, color = g.accentCyan)
                Spacer(Modifier.width(6.dp))
                IconButton(onClick = viewModel::clearAttachment, modifier = Modifier.size(20.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp))
                }
            }
        }

        // Premium glass message composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(g.surfaceGlass)
                .border(1.dp, g.borderGlass, RoundedCornerShape(24.dp))
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { filePicker.launch(arrayOf("text/*", "application/json", "*/*")) },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Attach file", tint = g.textSecondary)
            }
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        if (activeProject != null && agentMode) "Instruct agent for ${activeProject!!.name}..."
                        else "Ask RAIHAN AI anything..."
                    )
                },
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent
                ),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    if (isListening) {
                        viewModel.stopVoiceInput()
                    } else {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                            PackageManager.PERMISSION_GRANTED
                        if (granted) viewModel.startVoiceInput { spoken -> inputText = spoken }
                        else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    if (isListening) Icons.Default.Close else Icons.Default.Call,
                    contentDescription = "Voice Input",
                    tint = if (isListening) g.accentMagenta else g.accentCyan
                )
            }
            IconButton(
                onClick = {
                    val toSend = inputText
                    inputText = ""
                    viewModel.sendMessage(toSend)
                },
                enabled = inputText.isNotBlank() && !isBusy,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (inputText.isNotBlank() && !isBusy) g.accentCyan else g.borderGlass)
            ) {
                Icon(Icons.Default.Send, contentDescription = "Send", tint = g.background)
            }
        }
    }
}
