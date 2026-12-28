package com.raihan.aiagent.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raihan.aiagent.ui.navigation.AppScreen
import com.raihan.aiagent.ui.state.MainViewModel
import com.raihan.aiagent.ui.theme.ErrorRose
import com.raihan.aiagent.ui.theme.GlassCard
import com.raihan.aiagent.ui.theme.LocalGlassColors

@Composable
fun TerminalScreen(viewModel: MainViewModel) {
    val g = LocalGlassColors.current
    val entries by viewModel.terminalEntries.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val runningTask by viewModel.runningTerminalTaskId.collectAsState()
    var command by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        if (settings.backendUrl.isBlank()) {
            GlassCard(glowRgb = true, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = g.accentMagenta)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Cloud Linux Backend is not configured. Commands run only in an isolated Linux container — never on the Android host.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.navigate(AppScreen.Settings) }) { Text("Setup") }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Isolated Linux Terminal", style = MaterialTheme.typography.titleMedium, color = g.accentCyan)
            Row {
                if (runningTask != null) {
                    TextButton(onClick = viewModel::stopRunningTerminalTask) {
                        Text("Stop Task", color = ErrorRose)
                    }
                }
                TextButton(onClick = viewModel::clearTerminal) { Text("Clear") }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(entries, key = { it.id }) { e ->
                GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(10.dp)) {
                    Text(
                        text = "$ ${e.command}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = g.accentEmerald
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = e.output,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        color = if ((e.exitCode ?: 0) != 0) ErrorRose else g.textPrimary
                    )
                    if (e.exitCode != null) {
                        Text(
                            text = "exit code: ${e.exitCode}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = g.textSecondary
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = command,
                onValueChange = { command = it },
                placeholder = { Text("gradle, git, node, python3...") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    viewModel.runTerminalCommand(command)
                    command = ""
                },
                enabled = command.isNotBlank()
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Run")
            }
        }
    }
}
