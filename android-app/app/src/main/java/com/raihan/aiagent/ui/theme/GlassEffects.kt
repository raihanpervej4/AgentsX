package com.raihan.aiagent.ui.theme

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Full-screen futuristic atmospheric background with subtle RGB radial halos.
 */
@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val g = LocalGlassColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(g.background)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(g.accentCyan.copy(alpha = if (g.isDark) 0.14f else 0.09f), Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.12f),
                        radius = size.width * 0.85f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(g.accentViolet.copy(alpha = if (g.isDark) 0.14f else 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.35f),
                        radius = size.width * 0.78f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(g.accentMagenta.copy(alpha = if (g.isDark) 0.10f else 0.05f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.92f),
                        radius = size.width * 0.75f
                    )
                )
            },
        content = content
    )
}

/**
 * Reusable Liquid Glass card with optional animated RGB neon border.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    glowRgb: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val g = LocalGlassColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (glowRgb) {
        val transition = rememberInfiniteTransition(label = "rgbGlow")
        val shift by transition.animateFloat(
            initialValue = 0f,
            targetValue = 600f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Reverse),
            label = "shift"
        )
        Brush.linearGradient(
            colors = listOf(g.accentCyan, g.accentViolet, g.accentMagenta, g.accentEmerald, g.accentCyan),
            start = Offset(shift - 300f, 0f),
            end = Offset(shift + 300f, 200f)
        )
    } else {
        Brush.linearGradient(listOf(g.borderGlass, g.accentViolet.copy(alpha = 0.18f)))
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(g.surfaceGlass)
            .border(width = if (glowRgb) 1.4.dp else 1.dp, brush = borderBrush, shape = shape)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Animated futuristic AI Thinking Orb (JARVIS-style spinning gradient halo).
 */
@Composable
fun JarvisThinkingOrb(
    size: Dp = 26.dp,
    active: Boolean = true
) {
    val g = LocalGlassColors.current
    val transition = rememberInfiniteTransition(label = "orb")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (active) 1600 else 5000, easing = LinearEasing)),
        label = "rot"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .rotate(rotation)
                .border(
                    width = 2.dp,
                    brush = Brush.sweepGradient(
                        listOf(g.accentCyan, g.accentViolet, g.accentMagenta, g.accentEmerald, g.accentCyan)
                    ),
                    shape = CircleShape
                )
        )
        Box(
            modifier = Modifier
                .size(size * 0.44f)
                .clip(CircleShape)
                .background(g.accentCyan.copy(alpha = if (active) pulse else 0.7f))
        )
    }
}
