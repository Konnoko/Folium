package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MatteLightColorScheme = lightColorScheme(
    primary = MatteBlackInk,
    onPrimary = MattePaper,
    primaryContainer = MattePaperContainerHigh,
    onPrimaryContainer = MatteBlackInk,
    secondary = MatteCharcoal,
    onSecondary = MattePaper,
    secondaryContainer = MattePaperCard,
    onSecondaryContainer = MatteBlackInk,
    tertiary = MatteMutedText,
    onTertiary = MattePaper,
    background = MattePaper,
    onBackground = MatteBlackInk,
    surface = MattePaper,
    onSurface = MatteBlackInk,
    surfaceVariant = MattePaperCard,
    onSurfaceVariant = MatteMutedText,
    surfaceContainer = MattePaperContainer,
    surfaceContainerHigh = MattePaperContainerHigh,
    surfaceContainerLow = MattePaper,
    outline = MatteLightOutline,
    outlineVariant = MatteLightDivider,
    error = MatteLightError,
    onError = MattePaper
)

private val MatteDarkColorScheme = darkColorScheme(
    primary = MatteIvory,
    onPrimary = MatteObsidian,
    primaryContainer = MatteObsidianContainerHigh,
    onPrimaryContainer = MatteIvory,
    secondary = MatteStone,
    onSecondary = MatteObsidian,
    secondaryContainer = MatteObsidianCard,
    onSecondaryContainer = MatteIvory,
    tertiary = MatteDarkMutedText,
    onTertiary = MatteObsidian,
    background = MatteObsidian,
    onBackground = MatteIvory,
    surface = MatteObsidian,
    onSurface = MatteIvory,
    surfaceVariant = MatteObsidianCard,
    onSurfaceVariant = MatteDarkMutedText,
    surfaceContainer = MatteObsidianContainer,
    surfaceContainerHigh = MatteObsidianContainerHigh,
    surfaceContainerLow = MatteObsidian,
    outline = MatteDarkOutline,
    outlineVariant = MatteDarkDivider,
    error = MatteDarkError,
    onError = MatteObsidian
)

val FolioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun FolioTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MatteDarkColorScheme else MatteLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = FolioShapes,
        content = content
    )
}
