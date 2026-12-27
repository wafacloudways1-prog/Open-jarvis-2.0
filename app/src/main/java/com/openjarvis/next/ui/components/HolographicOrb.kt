package com.openjarvis.next.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openjarvis.next.orb.OrbState
import com.openjarvis.next.ui.theme.JarvisColors

@Composable
fun HolographicOrb(
    orbState: OrbState,
    micActive: Boolean,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    size: Dp = 200.dp,
    onClick: () -> Unit = {}
) {
    val transition = rememberInfiniteTransition(label = "jarvis_orb")
    val speedMs = when (orbState) {
        OrbState.IDLE -> 8000
        OrbState.LISTENING -> 2600
        OrbState.THINKING -> 1900
        OrbState.SPEAKING -> 2200
        OrbState.EXECUTING -> 1500
        OrbState.ERROR -> 2800
        OrbState.PAUSED -> 16000
    }
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(speedMs, easing = LinearEasing)),
        label = "orb_rotation"
    )
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(if (orbState == OrbState.IDLE) 1800 else 700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )
    val wave by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
        label = "orb_wave"
    )

    val (primary, accent) = when (orbState) {
        OrbState.IDLE -> JarvisColors.ElectricBlue to JarvisColors.Cyan
        OrbState.LISTENING -> JarvisColors.Cyan to Color(0xFF88FFFF)
        OrbState.THINKING -> Color(0xFF1A6BFF) to JarvisColors.CyanSoft
        OrbState.SPEAKING -> Color(0xFF00AAFF) to Color(0xFF00FFD8)
        OrbState.EXECUTING -> JarvisColors.ElectricBlue to Color(0xFF42F8FF)
        OrbState.ERROR -> JarvisColors.Error to Color(0xFFFF889C)
        OrbState.PAUSED -> Color(0xFF3A4D6B) to Color(0xFF7B93B2)
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)
            val baseR = minOf(w, h) / 2f * 0.88f
            val boost = if (orbState == OrbState.LISTENING || orbState == OrbState.SPEAKING) audioLevel * 0.14f else 0f

            // Ambient radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.48f + 0.16f * pulse),
                        primary.copy(alpha = 0.24f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseR * (1.02f + 0.08f * pulse + boost)
                ),
                radius = baseR * 1.12f,
                center = center
            )

            // Deep sphere core background
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF0B234A), Color(0xFF030A18)),
                    center = center,
                    radius = baseR * 0.74f
                ),
                radius = baseR * 0.72f,
                center = center
            )

            // Outer rotating arc segments
            val outerR = baseR * 0.84f
            drawArc(
                color = primary.copy(alpha = 0.9f),
                startAngle = rotation,
                sweepAngle = 112f,
                useCenter = false,
                topLeft = Offset(center.x - outerR, center.y - outerR),
                size = Size(outerR * 2, outerR * 2),
                style = Stroke(width = baseR * 0.058f, cap = StrokeCap.Round)
            )
            drawArc(
                color = primary.copy(alpha = 0.75f),
                startAngle = rotation + 180f,
                sweepAngle = 98f,
                useCenter = false,
                topLeft = Offset(center.x - outerR, center.y - outerR),
                size = Size(outerR * 2, outerR * 2),
                style = Stroke(width = baseR * 0.058f, cap = StrokeCap.Round)
            )

            // Counter-rotating cyan ring
            val midR = baseR * 0.65f
            listOf(0f, 130f, 245f).forEachIndexed { idx, offset ->
                drawArc(
                    color = accent.copy(alpha = 0.92f),
                    startAngle = -rotation * 1.45f + offset,
                    sweepAngle = if (idx == 0) 92f else 58f,
                    useCenter = false,
                    topLeft = Offset(center.x - midR, center.y - midR),
                    size = Size(midR * 2, midR * 2),
                    style = Stroke(width = baseR * 0.042f, cap = StrokeCap.Round)
                )
            }

            // Inner glowing arc
            val innerR = baseR * 0.46f
            drawArc(
                color = accent.copy(alpha = 0.45f + 0.35f * pulse),
                startAngle = rotation * 1.8f,
                sweepAngle = 250f,
                useCenter = false,
                topLeft = Offset(center.x - innerR, center.y - innerR),
                size = Size(innerR * 2, innerR * 2),
                style = Stroke(width = baseR * 0.025f, cap = StrokeCap.Round)
            )

            // Reactor core
            val coreR = baseR * (0.27f + 0.06f * pulse + boost * 0.45f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, accent, primary.copy(alpha = 0.7f), Color.Transparent),
                    center = Offset(center.x - coreR * 0.14f, center.y - coreR * 0.14f),
                    radius = coreR * 1.35f
                ),
                radius = coreR * 1.25f,
                center = center
            )

            // Expanding voice wave ring
            if (orbState == OrbState.LISTENING || orbState == OrbState.SPEAKING) {
                val wr = baseR * (0.35f + 0.56f * wave)
                drawCircle(
                    color = accent.copy(alpha = (1f - wave) * 0.7f),
                    radius = wr,
                    center = center,
                    style = Stroke(width = baseR * 0.022f)
                )
            }

            // Mic indicator dot
            val badgeCenter = Offset(center.x + baseR * 0.65f, center.y - baseR * 0.65f)
            val badgeR = baseR * 0.11f
            drawCircle(color = JarvisColors.NavyDeep, radius = badgeR * 1.3f, center = badgeCenter)
            drawCircle(
                color = when {
                    micActive -> JarvisColors.Success
                    orbState == OrbState.PAUSED -> JarvisColors.Warning
                    else -> Color(0xFF284166)
                },
                radius = badgeR,
                center = badgeCenter
            )
        }
    }
}

@Composable
fun JarvisCard(
    modifier: Modifier = Modifier,
    borderColor: Color = JarvisColors.NavyBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = JarvisColors.NavyCard),
        border = BorderStroke(1.dp, borderColor),
        content = content
    )
}

@Composable
fun JarvisTopBar(
    title: String,
    subtitle: String = "",
    onBack: (() -> Unit)? = null,
    onEmergencyStop: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(JarvisColors.NavyDeep)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = JarvisColors.Cyan
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = JarvisColors.TextPrimary,
                fontWeight = FontWeight.Bold
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisColors.TextSecondary
                )
            }
        }
        if (onEmergencyStop != null) {
            Button(
                onClick = onEmergencyStop,
                colors = ButtonDefaults.buttonColors(containerColor = JarvisColors.Error),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.StopCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("STOP", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun StatusPill(label: String, active: Boolean) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (active) JarvisColors.Success.copy(alpha = 0.16f)
                else JarvisColors.Warning.copy(alpha = 0.15f)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (active) JarvisColors.Success else JarvisColors.Warning)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) JarvisColors.Success else JarvisColors.Warning
        )
    }
}
