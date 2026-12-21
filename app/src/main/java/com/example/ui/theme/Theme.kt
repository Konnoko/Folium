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
import com.example.data.model.ReadingTheme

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

private val ReaderWhiteColorScheme = lightColorScheme(
    primary = ReaderWhiteInk,
    onPrimary = ReaderWhiteBg,
    primaryContainer = ReaderWhiteContainerHigh,
    onPrimaryContainer = ReaderWhiteInk,
    secondary = ReaderWhiteInk,
    onSecondary = ReaderWhiteBg,
    secondaryContainer = ReaderWhiteCard,
    onSecondaryContainer = ReaderWhiteInk,
    tertiary = ReaderWhiteMuted,
    onTertiary = ReaderWhiteBg,
    background = ReaderWhiteBg,
    onBackground = ReaderWhiteInk,
    surface = ReaderWhiteBg,
    onSurface = ReaderWhiteInk,
    surfaceVariant = ReaderWhiteCard,
    onSurfaceVariant = ReaderWhiteMuted,
    surfaceContainer = ReaderWhiteContainer,
    surfaceContainerHigh = ReaderWhiteContainerHigh,
    surfaceContainerLow = ReaderWhiteBg,
    outline = ReaderWhiteOutline,
    outlineVariant = ReaderWhiteDivider,
    error = MatteLightError,
    onError = ReaderWhiteBg
)

private val ReaderBlackColorScheme = darkColorScheme(
    primary = ReaderBlackInk,
    onPrimary = ReaderBlackBg,
    primaryContainer = ReaderBlackContainerHigh,
    onPrimaryContainer = ReaderBlackInk,
    secondary = MatteStone,
    onSecondary = ReaderBlackBg,
    secondaryContainer = ReaderBlackCard,
    onSecondaryContainer = ReaderBlackInk,
    tertiary = ReaderBlackMuted,
    onTertiary = ReaderBlackBg,
    background = ReaderBlackBg,
    onBackground = ReaderBlackInk,
    surface = ReaderBlackBg,
    onSurface = ReaderBlackInk,
    surfaceVariant = ReaderBlackCard,
    onSurfaceVariant = ReaderBlackMuted,
    surfaceContainer = ReaderBlackContainer,
    surfaceContainerHigh = ReaderBlackContainerHigh,
    surfaceContainerLow = ReaderBlackBg,
    outline = ReaderBlackOutline,
    outlineVariant = ReaderBlackDivider,
    error = MatteDarkError,
    onError = ReaderBlackBg
)

private val ReaderAmoledColorScheme = darkColorScheme(
    primary = ReaderAmoledInk,
    onPrimary = ReaderAmoledBg,
    primaryContainer = ReaderAmoledContainerHigh,
    onPrimaryContainer = ReaderAmoledInk,
    secondary = MatteStone,
    onSecondary = ReaderAmoledBg,
    secondaryContainer = ReaderAmoledCard,
    onSecondaryContainer = ReaderAmoledInk,
    tertiary = ReaderAmoledMuted,
    onTertiary = ReaderAmoledBg,
    background = ReaderAmoledBg,
    onBackground = ReaderAmoledInk,
    surface = ReaderAmoledBg,
    onSurface = ReaderAmoledInk,
    surfaceVariant = ReaderAmoledCard,
    onSurfaceVariant = ReaderAmoledMuted,
    surfaceContainer = ReaderAmoledContainer,
    surfaceContainerHigh = ReaderAmoledContainerHigh,
    surfaceContainerLow = ReaderAmoledBg,
    outline = ReaderAmoledOutline,
    outlineVariant = ReaderAmoledDivider,
    error = MatteDarkError,
    onError = ReaderAmoledBg
)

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

@Composable
fun FolioReaderTheme(
    readingTheme: ReadingTheme = ReadingTheme.WHITE,
    content: @Composable () -> Unit
) {
    val targetScheme = when (readingTheme) {
        ReadingTheme.WHITE -> ReaderWhiteColorScheme
        ReadingTheme.BLACK -> ReaderBlackColorScheme
        ReadingTheme.AMOLED -> ReaderAmoledColorScheme
    }
    MaterialTheme(
        colorScheme = animatedScheme(targetScheme),
        typography = AppTypography,
        shapes = FolioShapes,
        content = content
    )
}
