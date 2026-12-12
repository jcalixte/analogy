package dev.apoena.analogy.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AnalogyColors = darkColorScheme(
    primary = Color(0xFFE8C39E),
    onPrimary = Color(0xFF2A1F16),
    secondary = Color(0xFF9A928A),
    background = Color(0xFF12100E),
    onBackground = Color(0xFFF5F1EA),
    surface = Color(0xFF1C1917),
    onSurface = Color(0xFFF5F1EA),
    surfaceVariant = Color(0xFF262220),
    onSurfaceVariant = Color(0xFFB5ADA4),
    error = Color(0xFFE39A8E),
)

@Composable
fun AnalogyTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = AnalogyColors, content = content)
