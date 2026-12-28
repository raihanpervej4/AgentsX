package com.raihan.aiagent.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.raihan.aiagent.domain.model.AppLanguage
import com.raihan.aiagent.domain.model.SUPPORTED_GEMINI_MODELS
import com.raihan.aiagent.domain.model.ThemeMode
import com.raihan.aiagent.ui.state.MainViewModel
import com.raihan.aiagent.ui.theme.ErrorRose
import com.raihan.aiagent.ui.theme.GlassCard
import com.raihan.aiagent.ui.theme.LocalGlassColors

@Composable
fun SettingsScreen(viewModel: MainViewModel) {
    val g = LocalGlassColors.current
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val memoryItems by viewModel.memoryItems.collectAsState()

    var apiKeyInput by remember { mutableStateOf("") }
    var backendInput by remember(settings.backendUrl) { mutableStateOf(settings.backendUrl) }
    var firebaseKeyInput by remember(settings.firebaseWebApiKey) { mutableStateOf(settings.firebaseWebApiKey) }
    var ghClientInput by remember(settings.githubClientId) { mutableStateOf(settings.githubClientId) }
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var memKey by remember { mutableStateOf("") }
    var memVal by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Gemini API Settings
        item {
            GlassCard(glowRgb = true, modifier = Modifier.fillMaxWidth()) {
                Text("Gemini API Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = g.accentCyan)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (settings.hasGeminiKey) "Stored encrypted key: ${settings.maskedGeminiKey}"
                    else "No Gemini API key saved yet (stored locally with AES-256 Keystore encryption).",
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("Add / Update Gemini API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (apiKeyInput.isNotBlank()) {
                                viewModel.saveGeminiApiKey(apiKeyInput)
                                apiKeyInput = ""
                            }
                        },
                        enabled = apiKeyInput.isNotBlank()
                    ) { Text("Save Key") }
                    OutlinedButton(onClick = viewModel::testGeminiConnection) { Text("Test API") }
                    if (settings.hasGeminiKey) {
                        TextButton(onClick = viewModel::deleteGeminiApiKey) {
                            Text("Delete", color = ErrorRose)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Select Gemini Model", style = MaterialTheme.typography.labelMedium)
                SUPPORTED_GEMINI_MODELS.forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = settings.selectedModel == m.id, onClick = { viewModel.setModel(m.id) })
                        Column {
                            Text(m.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(m.description, style = MaterialTheme.typography.labelSmall, color = g.textSecondary)
                        }
                    }
                }
            }
        }

        // 2. Theme, Language, Voice
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Appearance, Language & Voice", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = g.accentCyan)
                Spacer(Modifier.height(8.dp))
                Text("Theme", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { viewModel.setTheme(mode) },
                            label = { Text(mode.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Language (Chat & Voice Recognition)", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = settings.language == lang,
                            onClick = { viewModel.setLanguage(lang) },
                            label = { Text(lang.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Auto Text-to-Speech (silent when off)", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = settings.ttsEnabled, onCheckedChange = viewModel::setTtsEnabled)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Require approval for destructive agent ops", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = settings.requireApprovalForDestructiveOps, onCheckedChange = viewModel::setRequireApproval)
                }
            }
        }

        // 3. Backend & Cloud Build
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Cloud Build & Secure Backend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = g.accentCyan)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = backendInput,
                    onValueChange = { backendInput = it },
                    label = { Text("Backend URL (e.g. https://your-server.com)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.setBackendUrl(backendInput) }) { Text("Save URL") }
                    OutlinedButton(onClick = viewModel::testBackendHealth) { Text("Check Health") }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Route Gemini calls via backend proxy", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = settings.useBackendProxyForGemini, onCheckedChange = viewModel::setUseBackendProxy)
                }
            }
        }

        // 4. GitHub OAuth Connection
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("GitHub OAuth Integration", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = g.accentCyan)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (settings.githubStatus.connected) "Connected as @${settings.githubStatus.username}"
                    else "Not connected. Enter your GitHub OAuth App Client ID and Backend URL.",
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textSecondary
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = ghClientInput,
                    onValueChange = { ghClientInput = it },
                    label = { Text("GitHub OAuth Client ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.setGitHubClientId(ghClientInput) }) { Text("Save ID") }
                    if (!settings.githubStatus.connected) {
                        OutlinedButton(
                            onClick = {
                                val cid = ghClientInput.trim()
                                val url = "https://github.com/login/oauth/authorize?client_id=$cid&scope=repo&redirect_uri=raihanai://oauth/github"
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            },
                            enabled = ghClientInput.isNotBlank() && settings.backendUrl.isNotBlank()
                        ) { Text("Connect GitHub") }
                    } else {
                        TextButton(onClick = viewModel::disconnectGitHub) {
                            Text("Disconnect", color = ErrorRose)
                        }
                    }
                }
            }
        }

        // 5. Firebase Authentication
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Firebase Authentication", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = g.accentCyan)
                Spacer(Modifier.height(4.dp))
                if (settings.firebaseUser != null) {
                    Text("Signed in: ${settings.firebaseUser!!.email}", style = MaterialTheme.typography.bodySmall, color = g.accentEmerald)
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = viewModel::firebaseSignOut) { Text("Sign Out") }
                } else {
                    OutlinedTextField(
                        value = firebaseKeyInput,
                        onValueChange = { firebaseKeyInput = it },
                        label = { Text("Firebase Web API Key") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = { viewModel.setFirebaseWebApiKey(firebaseKeyInput) }) { Text("Save Firebase Key") }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = emailInput, onValueChange = { emailInput = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.firebaseSignIn(emailInput, passwordInput) }) { Text("Sign In") }
                        OutlinedButton(onClick = { viewModel.firebaseSignUp(emailInput, passwordInput) }) { Text("Sign Up") }
                    }
                }
            }
        }

        // 6. User-Controlled Memory
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Project & User Memory", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = g.accentCyan)
                    Switch(checked = settings.memoryEnabled, onCheckedChange = viewModel::setMemoryEnabled)
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = memKey, onValueChange = { memKey = it }, label = { Text("Memory Key (e.g. Coding Style)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = memVal, onValueChange = { memVal = it }, label = { Text("Memory Value") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        if (memKey.isNotBlank() && memVal.isNotBlank()) {
                            viewModel.addMemory(memKey, memVal, projectOnly = false)
                            memKey = ""; memVal = ""
                        }
                    }) { Text("Add Memory") }
                    if (memoryItems.isNotEmpty()) {
                        TextButton(onClick = viewModel::clearAllMemory) { Text("Clear All", color = ErrorRose) }
                    }
                }
            }
        }

        items(memoryItems, key = { it.id }) { m ->
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(m.key, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(m.value, style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                    }
                    IconButton(onClick = { viewModel.deleteMemory(m.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete memory", tint = ErrorRose)
                    }
                }
            }
        }

        // 7. About & Privacy
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("About RAIHAN AI AGENT", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = g.accentCyan)
                Spacer(Modifier.height(4.dp))
                Text("Version 1.0.0 Ultimate Edition • Kotlin + Jetpack Compose + Material 3 + MVVM", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Privacy: API keys, Firebase tokens, and GitHub tokens are stored only in Android Keystore AES-256 encrypted storage. Untrusted commands are never executed on your phone.",
                    style = MaterialTheme.typography.labelSmall,
                    color = g.textSecondary
                )
            }
        }
    }
}
