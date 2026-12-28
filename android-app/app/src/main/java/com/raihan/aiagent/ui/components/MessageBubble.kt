package com.raihan.aiagent.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raihan.aiagent.domain.model.ChatMessage
import com.raihan.aiagent.domain.model.MessageRole
import com.raihan.aiagent.domain.model.ToolExecutionRecord
import com.raihan.aiagent.ui.theme.ErrorRose
import com.raihan.aiagent.ui.theme.JarvisThinkingOrb
import com.raihan.aiagent.ui.theme.LocalGlassColors

@Composable
fun MessageBubble(
    message: ChatMessage,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val g = LocalGlassColors.current
    val isUser = message.role == MessageRole.USER

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (!isUser) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 4.dp, start = 4.dp)
            ) {
                JarvisThinkingOrb(size = 18.dp, active = message.isStreaming)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (message.isError) "RAIHAN AI • ERROR" else "RAIHAN AI AGENT",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (message.isError) ErrorRose else g.accentCyan,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        val bubbleColor = when {
            isUser -> g.accentViolet.copy(alpha = if (g.isDark) 0.28f else 0.16f)
            message.isError -> ErrorRose.copy(alpha = 0.14f)
            else -> g.surfaceGlass
        }
        val borderColor = when {
            isUser -> g.accentViolet.copy(alpha = 0.55f)
            message.isError -> ErrorRose.copy(alpha = 0.65f)
            else -> g.borderGlass
        }

        Column(
            modifier = Modifier
                .widthIn(max = 330.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 18.dp
                    )
                )
                .background(bubbleColor)
                .border(
                    1.dp,
                    borderColor,
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 18.dp
                    )
                )
                .padding(12.dp)
        ) {
            if (!message.attachmentName.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(g.accentCyan.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = g.accentCyan)
                    Spacer(Modifier.width(4.dp))
                    Text(message.attachmentName, style = MaterialTheme.typography.labelSmall, color = g.accentCyan)
                }
            }

            if (message.toolCalls.isNotEmpty()) {
                ToolTraceSection(message.toolCalls)
                Spacer(Modifier.height(8.dp))
            }

            val segments = remember(message.content) { parseMarkdownSegments(message.content) }
            segments.forEachIndexed { idx, seg ->
                when (seg) {
                    is MarkdownSegment.Plain -> {
                        Text(
                            text = seg.text,
                            color = if (message.isError) ErrorRose else g.textPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 20.sp
                        )
                    }
                    is MarkdownSegment.Code -> {
                        CodeBlockCard(language = seg.language, code = seg.content)
                    }
                }
                if (idx != segments.lastIndex) Spacer(Modifier.height(8.dp))
            }

            if (!isUser && !message.isStreaming && !message.isError && message.content.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(
                        onClick = { onSpeak(message.content) },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            Icons.Default.Notifications,
                            contentDescription = "Read aloud",
                            modifier = Modifier.size(15.dp),
                            tint = g.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolTraceSection(records: List<ToolExecutionRecord>) {
    val g = LocalGlassColors.current
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(g.accentCyan.copy(alpha = 0.08f))
            .border(1.dp, g.accentCyan.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(15.dp), tint = g.accentEmerald)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Agent executed ${records.size} tool(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = g.accentEmerald,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Icon(
                if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = "Toggle trace",
                modifier = Modifier.size(16.dp),
                tint = g.textSecondary
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 6.dp)) {
                records.forEach { rec ->
                    Row(
                        modifier = Modifier.padding(vertical = 3.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            if (rec.succeeded) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp).padding(top = 2.dp),
                            tint = if (rec.succeeded) g.accentEmerald else ErrorRose
                        )
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "${rec.toolName}: ${rec.summary}",
                                style = MaterialTheme.typography.labelSmall,
                                color = g.textPrimary,
                                fontWeight = FontWeight.Medium
                            )
                            if (rec.output.isNotBlank()) {
                                Text(
                                    text = rec.output.take(260),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    color = g.textSecondary,
                                    maxLines = 4
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
