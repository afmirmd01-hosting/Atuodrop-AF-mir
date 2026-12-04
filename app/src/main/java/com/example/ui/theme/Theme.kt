package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AFMirDarkColorScheme = darkColorScheme(
    primary = NeonGreen,
    onPrimary = DarkOnGreen,
    primaryContainer = DeepEmerald,
    onPrimaryContainer = TextPrimary,
    secondary = EmeraldGreen,
    onSecondary = DarkOnGreen,
    secondaryContainer = ElevatedCarbon,
    onSecondaryContainer = TextPrimary,
    tertiary = WhatsAppGreen,
    onTertiary = DarkOnGreen,
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = DeepCarbon,
    onSurface = TextPrimary,
    surfaceVariant = CardCarbon,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    outlineVariant = BorderActive,
    error = AlertRed,
    onError = TextPrimary,
    errorContainer = AlertRedContainer,
    onErrorContainer = AlertRed
)

val AFMirShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun AFMirTyperboardTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AFMirDarkColorScheme,
        typography = Typography,
        shapes = AFMirShapes,
        content = content
    )
}
