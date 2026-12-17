package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.voice.VoiceListeningState

@Composable
fun JarvisOrb(
    listeningState: VoiceListeningState,
    isThinking: Boolean,
    audioLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "orb_rings")
    val outerAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isThinking || listeningState == VoiceListeningState.LISTENING) 2600 else 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_angle"
    )
    val innerAngle by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isThinking) 1900 else 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_angle"
    )
    val idlePulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idle_pulse"
    )
    val reactiveScale by animateFloatAsState(
        targetValue = if (listeningState == VoiceListeningState.LISTENING) 1f + audioLevel * 0.24f else idlePulse,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f),
        label = "reactive_scale"
    )

    val primaryColor = when {
        isThinking -> MaterialTheme.colorScheme.tertiary
        listeningState == VoiceListeningState.LISTENING -> MaterialTheme.colorScheme.secondary
        listeningState == VoiceListeningState.WAKE_STANDBY -> MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
        listeningState == VoiceListeningState.SPEAKING -> MaterialTheme.colorScheme.primary
        listeningState == VoiceListeningState.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val coreBg = MaterialTheme.colorScheme.surfaceContainer

    Box(
        modifier = modifier.size(184.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(184.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = (size.minDimension / 2f) - 6.dp.toPx()

            // Ambient radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryColor.copy(alpha = 0.28f), primaryColor.copy(alpha = 0f)),
                    center = center,
                    radius = maxRadius * reactiveScale
                ),
                radius = maxRadius * reactiveScale,
                center = center
            )

            // Outer segmented telemetry arc
            rotate(degrees = outerAngle, pivot = center) {
                val r = maxRadius * 0.90f
                val topLeft = Offset(center.x - r, center.y - r)
                val arcSize = Size(r * 2f, r * 2f)
                drawArc(
                    color = primaryColor.copy(alpha = 0.85f),
                    startAngle = 0f,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = secondaryColor.copy(alpha = 0.7f),
                    startAngle = 115f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = primaryColor.copy(alpha = 0.45f),
                    startAngle = 240f,
                    sweepAngle = 80f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Inner counter-rotating arc
            rotate(degrees = innerAngle, pivot = center) {
                val r = maxRadius * 0.72f * reactiveScale.coerceAtMost(1.1f)
                val topLeft = Offset(center.x - r, center.y - r)
                val arcSize = Size(r * 2f, r * 2f)
                drawArc(
                    color = tertiaryColor.copy(alpha = 0.75f),
                    startAngle = 30f,
                    sweepAngle = 100f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = primaryColor.copy(alpha = 0.9f),
                    startAngle = 190f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // Interactive Central Core
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.25f),
                            coreBg
                        )
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true),
                    onClick = onClick
                )
                .testTag("jarvis_voice_orb_button"),
            contentAlignment = Alignment.Center
        ) {
            val icon = when {
                listeningState == VoiceListeningState.LISTENING -> Icons.Filled.Stop
                listeningState == VoiceListeningState.SPEAKING -> Icons.Filled.VolumeUp
                isThinking -> Icons.Filled.GraphicEq
                else -> Icons.Filled.Mic
            }
            Icon(
                imageVector = icon,
                contentDescription = if (listeningState == VoiceListeningState.LISTENING) "Stop listening" else "Speak to Nova",
                tint = primaryColor,
                modifier = Modifier.size(36.dp)
            )
        }
    }
}
