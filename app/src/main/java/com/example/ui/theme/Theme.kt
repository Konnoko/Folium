package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.AppTheme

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

private val MatteMossColorScheme = lightColorScheme(
    primary = MossInk,
    onPrimary = MossPaper,
    primaryContainer = MossPaperContainerHigh,
    onPrimaryContainer = MossInk,
    secondary = MossForest,
    onSecondary = MossPaper,
    secondaryContainer = MossPaperCard,
    onSecondaryContainer = MossInk,
    tertiary = MossMutedText,
    onTertiary = MossPaper,
    background = MossPaper,
    onBackground = MossInk,
    surface = MossPaper,
    onSurface = MossInk,
    surfaceVariant = MossPaperCard,
    onSurfaceVariant = MossMutedText,
    surfaceContainer = MossPaperContainer,
    surfaceContainerHigh = MossPaperContainerHigh,
    surfaceContainerLow = MossPaper,
    outline = MossOutline,
    outlineVariant = MossDivider,
    error = MossError,
    onError = MossPaper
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
private fun animatedScheme(target: ColorScheme): ColorScheme {
    @Composable
    fun anim(c: Color, label: String): Color {
        val state by animateColorAsState(targetValue = c, animationSpec = FoliumMotion.colorSpec, label = label)
        return state
    }
    return target.copy(
        primary = anim(target.primary, "primary"),
        onPrimary = anim(target.onPrimary, "onPrimary"),
        primaryContainer = anim(target.primaryContainer, "primaryContainer"),
        onPrimaryContainer = anim(target.onPrimaryContainer, "onPrimaryContainer"),
        secondary = anim(target.secondary, "secondary"),
        onSecondary = anim(target.onSecondary, "onSecondary"),
        secondaryContainer = anim(target.secondaryContainer, "secondaryContainer"),
        onSecondaryContainer = anim(target.onSecondaryContainer, "onSecondaryContainer"),
        tertiary = anim(target.tertiary, "tertiary"),
        onTertiary = anim(target.onTertiary, "onTertiary"),
        background = anim(target.background, "background"),
        onBackground = anim(target.onBackground, "onBackground"),
        surface = anim(target.surface, "surface"),
        onSurface = anim(target.onSurface, "onSurface"),
        surfaceVariant = anim(target.surfaceVariant, "surfaceVariant"),
        onSurfaceVariant = anim(target.onSurfaceVariant, "onSurfaceVariant"),
        surfaceContainer = anim(target.surfaceContainer, "surfaceContainer"),
        surfaceContainerHigh = anim(target.surfaceContainerHigh, "surfaceContainerHigh"),
        surfaceContainerLow = anim(target.surfaceContainerLow, "surfaceContainerLow"),
        outline = anim(target.outline, "outline"),
        outlineVariant = anim(target.outlineVariant, "outlineVariant"),
        error = anim(target.error, "error"),
        onError = anim(target.onError, "onError")
    )
}

@Composable
fun FolioTheme(
    appTheme: AppTheme = AppTheme.LIGHT,
    content: @Composable () -> Unit
) {
    val targetScheme = when (appTheme) {
        AppTheme.LIGHT -> MatteLightColorScheme
        AppTheme.MOSS -> MatteMossColorScheme
        AppTheme.DARK -> MatteDarkColorScheme
    }
    MaterialTheme(
        colorScheme = animatedScheme(targetScheme),
        typography = AppTypography,
        shapes = FolioShapes,
        content = content
    )
}
