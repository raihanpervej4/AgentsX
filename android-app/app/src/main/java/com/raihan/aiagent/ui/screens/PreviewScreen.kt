package com.raihan.aiagent.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.raihan.aiagent.ui.state.MainViewModel
import com.raihan.aiagent.ui.theme.GlassCard
import com.raihan.aiagent.ui.theme.LocalGlassColors

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PreviewScreen(viewModel: MainViewModel) {
    val g = LocalGlassColors.current
    val project by viewModel.activeProject.collectAsState()
    var reloadKey by remember { mutableIntStateOf(0) }

    val htmlFile = remember(project, reloadKey) { viewModel.findPreviewHtmlFile() }

    if (project == null || htmlFile == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            GlassCard(glowRgb = true) {
                Text("Live Web Preview", style = MaterialTheme.typography.titleMedium, color = g.accentCyan)
                Spacer(Modifier.height(6.dp))
                Text(
                    "No index.html found in the active project. Create a Website or HTML5 Game project (or ask the AI Agent to generate index.html) to preview it live here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textSecondary
                )
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Previewing: ${htmlFile.name}", style = MaterialTheme.typography.labelMedium, color = g.accentEmerald)
            IconButton(onClick = { reloadKey++ }) {
                Icon(Icons.Default.Refresh, contentDescription = "Reload Preview", tint = g.accentCyan)
            }
        }

        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    webViewClient = WebViewClient()
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = true
                    settings.allowContentAccess = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    loadUrl("file://${htmlFile.absolutePath}")
                }
            },
            update = { webView ->
                webView.loadUrl("file://${htmlFile.absolutePath}")
            }
        )
    }
}
