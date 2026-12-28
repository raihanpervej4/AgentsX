package com.raihan.aiagent.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.unit.dp
import com.raihan.aiagent.ui.navigation.AppScreen
import com.raihan.aiagent.ui.state.MainViewModel
import com.raihan.aiagent.ui.theme.GlassCard
import com.raihan.aiagent.ui.theme.LocalGlassColors

@Composable
fun WorkspaceScreen(
    viewModel: MainViewModel,
    onNewProject: () -> Unit
) {
    val g = LocalGlassColors.current
    val context = LocalContext.current
    val project by viewModel.activeProject.collectAsState()
    val files by viewModel.workspaceFiles.collectAsState()
    val settings by viewModel.settings.collectAsState()

    var showPushDialog by remember { mutableStateOf(false) }

    if (project == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            GlassCard(glowRgb = true) {
                Text("No active workspace selected.", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Button(onClick = onNewProject) { Text("Create Project") }
            }
        }
        return
    }

    val active = project!!
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            GlassCard(glowRgb = true, modifier = Modifier.fillMaxWidth()) {
                Text(active.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = g.accentCyan)
                Text(active.type.displayName, style = MaterialTheme.typography.labelMedium, color = g.accentEmerald)
                if (active.description.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(active.description, style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.navigate(AppScreen.Chat) }) { Text("AI Agent") }
                    OutlinedButton(onClick = { viewModel.navigate(AppScreen.CodeEditor) }) { Text("Editor") }
                    OutlinedButton(onClick = { viewModel.navigate(AppScreen.Preview) }) { Text("Preview") }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.navigate(AppScreen.Terminal) }) { Text("Terminal") }
                    OutlinedButton(onClick = { viewModel.navigate(AppScreen.BuildConsole) }) { Text("Build APK") }
                    OutlinedButton(onClick = { viewModel.shareExportZip(context, active) }) { Text("Export ZIP") }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { showPushDialog = true },
                    enabled = settings.githubStatus.connected && settings.backendUrl.isNotBlank()
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (settings.githubStatus.connected) "Push to GitHub"
                        else "Connect GitHub in Settings"
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Project Files (${files.count { !it.isDirectory }})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { viewModel.refreshWorkspaceFiles(active) }) { Text("Refresh") }
            }
        }

        items(files, key = { it.relativePath }) { f ->
            GlassCard(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !f.isDirectory) { viewModel.openFileInEditor(f.relativePath) }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (f.isDirectory) Icons.Default.List else Icons.Default.Create,
                        contentDescription = null,
                        tint = if (f.isDirectory) g.accentViolet else g.accentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(f.relativePath, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    if (!f.isDirectory) {
                        Text("${f.sizeBytes} B", style = MaterialTheme.typography.labelSmall, color = g.textSecondary)
                    }
                }
            }
        }
    }

    if (showPushDialog) {
        var repoName by remember { mutableStateOf(active.name.lowercase().replace(Regex("[^a-z0-9-]"), "-")) }
        var commitMsg by remember { mutableStateOf("Update from RAIHAN AI AGENT") }
        var isPrivate by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showPushDialog = false },
            title = { Text("Push Project to GitHub") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = repoName, onValueChange = { repoName = it }, label = { Text("Repository Name") }, singleLine = true)
                    OutlinedTextField(value = commitMsg, onValueChange = { commitMsg = it }, label = { Text("Commit Message") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isPrivate, onCheckedChange = { isPrivate = it })
                        Text("Private Repository")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.pushActiveProjectToGitHub(repoName, isPrivate, commitMsg)
                    showPushDialog = false
                }) { Text("Push") }
            },
            dismissButton = { TextButton(onClick = { showPushDialog = false }) { Text("Cancel") } }
        )
    }
}
