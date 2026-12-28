package com.raihan.aiagent.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raihan.aiagent.ui.components.SyntaxHighlighter
import com.raihan.aiagent.ui.state.MainViewModel
import com.raihan.aiagent.ui.theme.ErrorRose
import com.raihan.aiagent.ui.theme.GlassCard
import com.raihan.aiagent.ui.theme.LocalGlassColors

@Composable
fun CodeEditorScreen(viewModel: MainViewModel) {
    val g = LocalGlassColors.current
    val project by viewModel.activeProject.collectAsState()
    val files by viewModel.workspaceFiles.collectAsState()
    val tabs by viewModel.editorTabs.collectAsState()
    val activePath by viewModel.activeTabPath.collectAsState()

    var showExplorer by remember { mutableStateOf(tabs.isEmpty()) }
    var highlightMode by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showReplaceDialog by remember { mutableStateOf(false) }

    val activeTab = tabs.firstOrNull { it.relativePath == activePath }

    if (project == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Create or select a project to use the Code Editor.", color = g.textSecondary)
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        // Toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = { showExplorer = !showExplorer }) {
                Icon(Icons.Default.List, contentDescription = "Explorer", tint = g.accentCyan)
            }
            IconButton(onClick = { showNewFileDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "New File", tint = g.textPrimary)
            }
            IconButton(onClick = { showReplaceDialog = true }, enabled = activeTab != null) {
                Icon(Icons.Default.Search, contentDescription = "Search & Replace", tint = g.textPrimary)
            }
            IconButton(onClick = { highlightMode = !highlightMode }, enabled = activeTab != null) {
                Icon(
                    if (highlightMode) Icons.Default.Edit else Icons.Default.Info,
                    contentDescription = "Toggle Syntax View",
                    tint = g.accentEmerald
                )
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = viewModel::saveActiveTab,
                enabled = activeTab?.isDirty == true,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.Done, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save")
            }
        }

        // Open Tabs Strip
        if (tabs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tabs.forEach { tab ->
                    val selected = tab.relativePath == activePath
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) g.accentCyan.copy(alpha = 0.2f) else g.surfaceGlass)
                            .clickable { viewModel.selectTab(tab.relativePath) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = (if (tab.isDirty) "● " else "") + tab.fileName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) g.accentCyan else g.textPrimary
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close tab",
                            modifier = Modifier.size(14.dp).clickable { viewModel.closeTab(tab.relativePath) },
                            tint = g.textSecondary
                        )
                    }
                }
            }
        }

        if (showExplorer) {
            GlassCard(
                modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
                contentPadding = PaddingValues(8.dp)
            ) {
                Text("File Explorer", style = MaterialTheme.typography.labelMedium, color = g.accentCyan)
                LazyColumn {
                    items(files.filter { !it.isDirectory }, key = { it.relativePath }) { file ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.openFileInEditor(file.relativePath)
                                    showExplorer = false
                                }
                                .padding(vertical = 5.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Create, contentDescription = null, modifier = Modifier.size(15.dp), tint = g.accentViolet)
                            Spacer(Modifier.width(8.dp))
                            Text(file.relativePath, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = { viewModel.deleteWorkspaceFile(file.relativePath) },
                                modifier = Modifier.size(22.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(14.dp), tint = ErrorRose)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (activeTab == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Select a file from File Explorer or create a new file.", color = g.textSecondary)
            }
        } else if (highlightMode) {
            val highlighted = remember(activeTab.content, g.isDark) {
                SyntaxHighlighter.highlight(activeTab.content, g.isDark)
            }
            GlassCard(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                ) {
                    Text(
                        text = highlighted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        } else {
            OutlinedTextField(
                value = activeTab.content,
                onValueChange = viewModel::updateActiveTabContent,
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    color = g.textPrimary
                ),
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }
    }

    if (showNewFileDialog) {
        var newPath by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("Create File") },
            text = {
                OutlinedTextField(
                    value = newPath,
                    onValueChange = { newPath = it },
                    label = { Text("Relative path (e.g. src/Utils.kt)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newPath.isNotBlank()) viewModel.createWorkspaceFile(newPath)
                    showNewFileDialog = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") } }
        )
    }

    if (showReplaceDialog) {
        var find by remember { mutableStateOf("") }
        var replace by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReplaceDialog = false },
            title = { Text("Search & Replace") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = find, onValueChange = { find = it }, label = { Text("Find") }, singleLine = true)
                    OutlinedTextField(value = replace, onValueChange = { replace = it }, label = { Text("Replace with") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.replaceInActiveTab(find, replace)
                    showReplaceDialog = false
                }) { Text("Replace All") }
            },
            dismissButton = { TextButton(onClick = { showReplaceDialog = false }) { Text("Cancel") } }
        )
    }
}
