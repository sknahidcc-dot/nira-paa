package com.nira.assistant.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nira.assistant.data.model.AgentStatus
import com.nira.assistant.ui.theme.NiraEmerald
import com.nira.assistant.ui.theme.NiraEmeraldSoft

@Composable
fun NiraOrb(
    status: AgentStatus,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp
) {
    val active = status != AgentStatus.IDLE
    val infinite = rememberInfiniteTransition(label = "nira_orb_anim")

    val pulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = if (active) 1.12f else 1.01f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active) 950 else 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )

    val ringAlpha by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = if (active) 0.72f else 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active) 850 else 2400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_alpha"
    )

    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val baseRadius = (this.size.minDimension / 2f) * 0.62f

        // Outer ambient halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    NiraEmerald.copy(alpha = if (active) 0.32f else 0.14f),
                    Color.Transparent
                ),
                center = center,
                radius = baseRadius * 1.55f * pulse
            ),
            radius = baseRadius * 1.55f * pulse,
            center = center
        )

        // Precision orbital ring
        drawCircle(
            color = NiraEmerald.copy(alpha = ringAlpha),
            radius = baseRadius * 1.14f * pulse,
            center = center,
            style = Stroke(width = if (active) 3.5f else 2f)
        )

        // Core sphere
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF86EFAC),
                    NiraEmerald,
                    NiraEmeraldSoft.copy(alpha = 0.85f),
                    Color(0xFF0B2416)
                ),
                center = Offset(center.x - baseRadius * 0.22f, center.y - baseRadius * 0.22f),
                radius = baseRadius * 1.3f
            ),
            radius = baseRadius * (if (active) 0.95f + (pulse - 1f) * 0.4f else 0.9f),
            center = center
        )
    }
}
