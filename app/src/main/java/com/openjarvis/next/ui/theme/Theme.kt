package com.openjarvis.next.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object JarvisColors {
    val NavyDeep = Color(0xFF040914)
    val NavySurface = Color(0xFF091326)
    val NavyCard = Color(0xFF0D1B33)
    val NavyBorder = Color(0xFF1A3561)
    val ElectricBlue = Color(0xFF0077FF)
    val Cyan = Color(0xFF00E5FF)
    val CyanSoft = Color(0xFF66F0FF)
    val TextPrimary = Color(0xFFEBF4FF)
    val TextSecondary = Color(0xFF8AA8CC)
    val Success = Color(0xFF00E6A0)
    val Warning = Color(0xFFFFB020)
    val Error = Color(0xFFFF3B5C)
}

private val JarvisColorScheme = darkColorScheme(
    primary = JarvisColors.Cyan,
    onPrimary = JarvisColors.NavyDeep,
    secondary = JarvisColors.ElectricBlue,
    onSecondary = JarvisColors.TextPrimary,
    background = JarvisColors.NavyDeep,
    onBackground = JarvisColors.TextPrimary,
    surface = JarvisColors.NavySurface,
    onSurface = JarvisColors.TextPrimary,
    surfaceVariant = JarvisColors.NavyCard,
    onSurfaceVariant = JarvisColors.TextSecondary,
    error = JarvisColors.Error,
    onError = Color.White,
    outline = JarvisColors.NavyBorder
)

@Composable
fun OpenJarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisColorScheme,
        content = content
    )
}
