package com.raihan.aiagent.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.raihan.aiagent.domain.model.Conversation
import com.raihan.aiagent.ui.navigation.AppScreen
import com.raihan.aiagent.ui.theme.JarvisThinkingOrb
import com.raihan.aiagent.ui.theme.LocalGlassColors

@Composable
fun DrawerSidebar(
    conversations: List<Conversation>,
    activeConversationId: String?,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onNewChat: () -> Unit,
    onSelectConversation: (Conversation) -> Unit,
    onRenameConversation: (Conversation, String) -> Unit,
    onDeleteConversation: (Conversation) -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onNewProject: () -> Unit
) {
    val g = LocalGlassColors.current
    var renamingConv by remember { mutableStateOf<Conversation?>(null) }
    var renameText by remember { mutableStateOf("") }

    ModalDrawerSheet(
        drawerContainerColor = g.background,
        drawerContentColor = g.textPrimary,
        modifier = Modifier.width(305.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                JarvisThinkingOrb(size = 34.dp, active = true)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        "RAIHAN AI AGENT",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = g.accentCyan
                    )
                    Text(
                        "Ultimate Edition",
                        style = MaterialTheme.typography.labelSmall,
                        color = g.textSecondary
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onNewChat,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Chat", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onNewProject,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Project", maxLines = 1)
                }
            }

            Spacer(Modifier.height(10.dp))

            DrawerNavItem(Icons.Default.List, "Projects & Workspaces") { onNavigate(AppScreen.Projects) }
            DrawerNavItem(Icons.Default.Edit, "Code Editor") { onNavigate(AppScreen.CodeEditor) }
            DrawerNavItem(Icons.Default.PlayArrow, "AI Terminal") { onNavigate(AppScreen.Terminal) }
            DrawerNavItem(Icons.Default.Build, "APK Build Console") { onNavigate(AppScreen.BuildConsole) }
            DrawerNavItem(Icons.Default.Info, "Live Preview") { onNavigate(AppScreen.Preview) }
            DrawerNavItem(Icons.Default.Settings, "Settings & API Keys") { onNavigate(AppScreen.Settings) }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = g.borderGlass)

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search chats...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))
            Text(
                "CHAT HISTORY",
                style = MaterialTheme.typography.labelSmall,
                color = g.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(conversations, key = { it.id }) { conv ->
                    val selected = conv.id == activeConversationId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) g.accentCyan.copy(alpha = 0.14f) else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable { onSelectConversation(conv) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Email,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (selected) g.accentCyan else g.textSecondary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = conv.title,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (selected) g.accentCyan else g.textPrimary
                        )
                        IconButton(
                            onClick = {
                                renamingConv = conv
                                renameText = conv.title
                            },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename", modifier = Modifier.size(14.dp), tint = g.textSecondary)
                        }
                        IconButton(
                            onClick = { onDeleteConversation(conv) },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(14.dp), tint = g.textSecondary)
                        }
                    }
                }
            }
        }
    }

    renamingConv?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingConv = null },
            title = { Text("Rename Conversation") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (renameText.isNotBlank()) onRenameConversation(target, renameText)
                    renamingConv = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingConv = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DrawerNavItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    val g = LocalGlassColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = g.accentCyan)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
    }
}
