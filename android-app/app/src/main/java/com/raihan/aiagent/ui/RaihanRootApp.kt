package com.raihan.aiagent.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.raihan.aiagent.domain.model.ProjectType
import com.raihan.aiagent.ui.components.DrawerSidebar
import com.raihan.aiagent.ui.navigation.AppScreen
import com.raihan.aiagent.ui.screens.*
import com.raihan.aiagent.ui.state.MainViewModel
import com.raihan.aiagent.ui.theme.LiquidGlassBackground
import com.raihan.aiagent.ui.theme.LocalGlassColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RaihanRootApp(viewModel: MainViewModel) {
    val g = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    val screen by viewModel.currentScreen.collectAsState()
    val conversations by viewModel.conversations.collectAsState()
    val activeConvId by viewModel.activeConversationId.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val activeProject by viewModel.activeProject.collectAsState()
    val banner by viewModel.statusBanner.collectAsState()
    val pendingApproval by viewModel.pendingApproval.collectAsState()

    var showNewProjectDialog by remember { mutableStateOf(false) }

    LaunchedEffect(banner) {
        val msg = banner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        viewModel.clearBanner()
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            DrawerSidebar(
                conversations = conversations,
                activeConversationId = activeConvId,
                searchQuery = searchQuery,
                onSearchChange = viewModel::setSearchQuery,
                onNewChat = {
                    viewModel.newChat()
                    scope.launch { drawerState.close() }
                },
                onSelectConversation = {
                    viewModel.selectConversation(it)
                    scope.launch { drawerState.close() }
                },
                onRenameConversation = viewModel::renameConversation,
                onDeleteConversation = viewModel::deleteConversation,
                onNavigate = { target ->
                    viewModel.navigate(target)
                    scope.launch { drawerState.close() }
                },
                onNewProject = {
                    scope.launch { drawerState.close() }
                    showNewProjectDialog = true
                }
            )
        }
    ) {
        LiquidGlassBackground {
            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = g.background.copy(alpha = 0.72f),
                            titleContentColor = g.textPrimary
                        ),
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = g.accentCyan)
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = screen.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = g.accentCyan
                                )
                                activeProject?.let { proj ->
                                    Text(
                                        text = "${proj.name} • ${proj.type.badge}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = g.textSecondary
                                    )
                                }
                            }
                        },
                        actions = {
                            if (screen != AppScreen.Chat) {
                                IconButton(onClick = { viewModel.navigate(AppScreen.Chat) }) {
                                    Icon(Icons.Default.Home, contentDescription = "Chat", tint = g.accentCyan)
                                }
                            }
                            IconButton(onClick = { showNewProjectDialog = true }) {
                                Icon(Icons.Default.AddCircle, contentDescription = "New Project", tint = g.textPrimary)
                            }
                            IconButton(onClick = { viewModel.navigate(AppScreen.Settings) }) {
                                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = g.textPrimary)
                            }
                        }
                    )
                }
            ) { padding ->
                Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                    when (screen) {
                        AppScreen.Chat -> ChatScreen(viewModel = viewModel, onNewProject = { showNewProjectDialog = true })
                        AppScreen.Projects -> ProjectsScreen(viewModel = viewModel, onNewProject = { showNewProjectDialog = true })
                        AppScreen.Workspace -> WorkspaceScreen(viewModel = viewModel, onNewProject = { showNewProjectDialog = true })
                        AppScreen.CodeEditor -> CodeEditorScreen(viewModel = viewModel)
                        AppScreen.Terminal -> TerminalScreen(viewModel = viewModel)
                        AppScreen.BuildConsole -> BuildConsoleScreen(viewModel = viewModel)
                        AppScreen.Preview -> PreviewScreen(viewModel = viewModel)
                        AppScreen.Settings -> SettingsScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }

    if (showNewProjectDialog) {
        NewProjectDialog(
            onDismiss = { showNewProjectDialog = false },
            onCreate = { name, desc, type ->
                viewModel.createProject(name, desc, type, openWorkspace = true)
                showNewProjectDialog = false
            }
        )
    }

    pendingApproval?.let { approval ->
        AlertDialog(
            onDismissRequest = { viewModel.resolveApproval(false) },
            title = { Text(approval.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(approval.description, style = MaterialTheme.typography.bodyMedium)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = approval.details,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.resolveApproval(true) }) { Text("Approve") }
            },
            dismissButton = {
                OutlinedButton(onClick = { viewModel.resolveApproval(false) }) { Text("Deny") }
            }
        )
    }
}

@Composable
fun NewProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, ProjectType) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(ProjectType.ANDROID) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New Project") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Goal / Description") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Template", style = MaterialTheme.typography.labelMedium)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ProjectType.entries.forEach { type ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(
                                selected = selectedType == type,
                                onClick = { selectedType = type }
                            )
                            Text(type.displayName, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name.ifBlank { "MyProject" }, desc, selectedType) }
            ) { Text("Create Workspace") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
