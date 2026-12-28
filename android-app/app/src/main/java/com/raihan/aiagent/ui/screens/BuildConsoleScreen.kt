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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raihan.aiagent.domain.model.BuildStatus
import com.raihan.aiagent.ui.navigation.AppScreen
import com.raihan.aiagent.ui.state.MainViewModel
import com.raihan.aiagent.ui.theme.ErrorRose
import com.raihan.aiagent.ui.theme.GlassCard
import com.raihan.aiagent.ui.theme.LocalGlassColors

@Composable
fun BuildConsoleScreen(viewModel: MainViewModel) {
    val g = LocalGlassColors.current
    val context = LocalContext.current
    val project by viewModel.activeProject.collectAsState()
    val builds by viewModel.buildJobs.collectAsState()
    val settings by viewModel.settings.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        GlassCard(glowRgb = true, modifier = Modifier.fillMaxWidth()) {
            Text("Cloud Android Build Pipeline", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = g.accentCyan)
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (settings.backendUrl.isNotBlank()) "Backend: ${settings.backendUrl}"
                else "Not configured — set your Cloud Build server URL in Settings. Builds never run faked.",
                style = MaterialTheme.typography.bodySmall,
                color = g.textSecondary
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { viewModel.startCloudApkBuild("debug-apk") },
                    enabled = project != null && settings.backendUrl.isNotBlank()
                ) {
                    Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Build Debug APK")
                }
                OutlinedButton(
                    onClick = { viewModel.navigate(AppScreen.Settings) }
                ) { Text("Config") }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Build History", style = MaterialTheme.typography.titleSmall, color = g.textSecondary)
        Spacer(Modifier.height(6.dp))

        if (builds.isEmpty()) {
            Text("No cloud builds triggered for this project yet.", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(builds, key = { it.id }) { job ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${job.target} • ${job.status}", fontWeight = FontWeight.Bold, color = when (job.status) {
                                BuildStatus.SUCCEEDED -> g.accentEmerald
                                BuildStatus.FAILED -> ErrorRose
                                else -> g.accentCyan
                            })
                            Text("${job.progress}%", style = MaterialTheme.typography.labelSmall)
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { (job.progress.coerceIn(0, 100)) / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (job.logs.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = job.logs.takeLast(1200),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp,
                                color = g.textSecondary,
                                maxLines = 12
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (job.status == BuildStatus.SUCCEEDED && !job.artifactUrl.isNullOrBlank()) {
                                Button(onClick = { viewModel.downloadAndShareApk(context, job) }) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Download APK")
                                }
                            }
                            if (job.status == BuildStatus.FAILED) {
                                OutlinedButton(onClick = { viewModel.askAiToFixBuildError(job) }) {
                                    Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("AI Fix Error")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
