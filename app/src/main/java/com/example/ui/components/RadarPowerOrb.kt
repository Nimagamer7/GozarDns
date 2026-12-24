package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.model.ConnectionPhase
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SlateCardBorder
import com.example.ui.theme.SlateElevated

@Composable
fun RadarPowerOrb(
    phase: ConnectionPhase,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "orb_scale"
    )

    val accentColor by animateColorAsState(
        targetValue = when (phase) {
            ConnectionPhase.CONNECTED -> SignalEmerald
            ConnectionPhase.CONNECTING -> SignalCyan
            ConnectionPhase.ERROR -> SignalCoral
            ConnectionPhase.DISCONNECTED -> SignalCyan.copy(alpha = 0.72f)
        },
        animationSpec = tween(280),
        label = "orb_accent"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "radar_pulse")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_wave"
    )
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_sweep"
    )

    val actionLabel = when (phase) {
        ConnectionPhase.CONNECTED -> "قطع اتصال DNS امن"
        ConnectionPhase.CONNECTING -> "لغو اتصال"
        ConnectionPhase.DISCONNECTED, ConnectionPhase.ERROR -> "اتصال DNS امن"
    }

    Box(
        modifier = modifier
            .size(192.dp)
            .scale(scale),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension / 2f

            // Outer ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (phase == ConnectionPhase.CONNECTED) 0.24f else 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius
                ),
                radius = maxRadius,
                center = center
            )

            // Animated ripple rings when connected or connecting
            if (phase == ConnectionPhase.CONNECTED || phase == ConnectionPhase.CONNECTING) {
                val r1 = maxRadius * (0.64f + 0.34f * pulseProgress)
                val a1 = (1f - pulseProgress) * 0.45f
                drawCircle(
                    color = accentColor.copy(alpha = a1),
                    radius = r1,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )

                val p2 = (pulseProgress + 0.5f) % 1f
                val r2 = maxRadius * (0.64f + 0.34f * p2)
                val a2 = (1f - p2) * 0.35f
                drawCircle(
                    color = accentColor.copy(alpha = a2),
                    radius = r2,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            } else {
                drawCircle(
                    color = SlateCardBorder.copy(alpha = 0.7f),
                    radius = maxRadius * 0.86f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Rotating radar arc
            rotate(degrees = sweepAngle, pivot = center) {
                val arcRadius = maxRadius * 0.73f
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to Color.Transparent,
                        0.7f to accentColor.copy(alpha = 0.08f),
                        1f to accentColor.copy(alpha = if (phase == ConnectionPhase.DISCONNECTED) 0.35f else 0.9f),
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = 210f,
                    useCenter = false,
                    topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                    size = Size(arcRadius * 2f, arcRadius * 2f),
                    style = Stroke(
                        width = if (phase == ConnectionPhase.CONNECTED) 4.dp.toPx() else 2.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                )
            }

            // Inner orb disc
            val discRadius = maxRadius * 0.60f
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(SlateElevated, ObsidianDeep),
                    startY = center.y - discRadius,
                    endY = center.y + discRadius
                ),
                radius = discRadius,
                center = center
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.55f),
                radius = discRadius,
                center = center,
                style = Stroke(width = 1.8.dp.toPx())
            )
        }

        Box(
            modifier = Modifier
                .size(118.dp)
                .clip(CircleShape)
                .semantics { contentDescription = actionLabel }
                .testTag("power_orb_button")
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true, color = accentColor),
                    role = Role.Button,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = when (phase) {
                        ConnectionPhase.CONNECTED -> Icons.Rounded.Shield
                        ConnectionPhase.CONNECTING -> Icons.Rounded.Sync
                        else -> Icons.Rounded.PowerSettingsNew
                    },
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(38.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = when (phase) {
                        ConnectionPhase.CONNECTED -> "قطع اتصال"
                        ConnectionPhase.CONNECTING -> "صبر کنید"
                        else -> "اتصال"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
