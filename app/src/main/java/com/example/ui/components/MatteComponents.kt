package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import kotlin.math.roundToInt
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import com.example.data.model.AppLanguage
import com.example.data.model.AppTheme
import com.example.data.model.LibraryViewMode
import com.example.data.model.ReaderPreferences
import com.example.data.model.TranslatorPreference
import com.example.reader.TranslatorAvailability
import com.example.reader.TranslatorTarget
import com.example.ui.i18n.LocalFolioStrings
import com.example.ui.theme.FoliumMotion
import com.example.ui.theme.MatteObsidian
import com.example.ui.theme.MattePaper

@Composable
fun MatteFormatBadge(
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun MatteThemeSelector(
    currentTheme: AppTheme,
    onSelectTheme: (AppTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalFolioStrings.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = s.themeLabel,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppTheme.entries.forEach { theme ->
                val isSelected = theme == currentTheme
                val swatchBorder = when (theme) {
                    AppTheme.LIGHT -> Color(0xFFBFB9AE)
                    AppTheme.DARK -> Color(0xFF474540)
                    AppTheme.AUTO -> Color(0xFF837F77)
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("theme_option_${theme.id}")
                        .clip(MaterialTheme.shapes.small)
                        .clickable { onSelectTheme(theme) },
                    shape = MaterialTheme.shapes.small,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (theme == AppTheme.AUTO) {
                            Row(
                                modifier = Modifier
                                    .size(13.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, swatchBorder, CircleShape)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .background(MattePaper)
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .background(MatteObsidian)
                                )
                            }
                        } else {
                            val swatch = if (theme == AppTheme.LIGHT) MattePaper else MatteObsidian
                            Box(
                                modifier = Modifier
                                    .size(13.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(1.dp, swatchBorder, CircleShape)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = s.themeName(theme),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MatteGesturesSection(
    tapTurnPagesEnabled: Boolean,
    transparencyPercent: Float,
    onToggleTapTurnPages: (Boolean) -> Unit,
    onTransparencyChange: (Float) -> Unit,
    onShowTapZonesHint: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val s = LocalFolioStrings.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = s.gesturesSectionTitle,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(s.tapCornersTitle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = s.tapCornersSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = tapTurnPagesEnabled,
                        onCheckedChange = onToggleTapTurnPages,
                        modifier = Modifier.testTag("tap_turn_pages_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }

                if (tapTurnPagesEnabled) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = s.tapZoneTransparencyLabel(transparencyPercent.roundToInt()),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Slider(
                            value = transparencyPercent.coerceIn(0f, 100f),
                            onValueChange = onTransparencyChange,
                            valueRange = 0f..100f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tap_zone_transparency_slider"),
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                            )
                        )
                    }

                    if (onShowTapZonesHint != null) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("show_tap_zones_button")
                                .clip(MaterialTheme.shapes.small)
                                .clickable(onClick = onShowTapZonesHint),
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = FoliumIcons.TouchApp,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = s.showTapZonesHint,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Calm, GPU-driven modal sheet overlay shared by Folium settings sheets so opening,
 * tapping outside on the scrim, dragging down, or switching sheets all animate smoothly
 * at 60-120Hz without abrupt Material Dialog pop-outs.
 */
@Composable
fun FoliumSmoothBottomSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    maxWidth: Dp = 600.dp,
    zIndex: Float = 20f,
    content: @Composable ColumnScope.() -> Unit
) {
    var isMounted by remember { mutableStateOf(visible) }
    if (visible && !isMounted) {
        isMounted = true
    }

    val progress = remember { Animatable(if (visible) 1f else 0f) }
    val dragOffsetPx = remember { Animatable(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    LaunchedEffect(visible) {
        if (visible) {
            isMounted = true
            dragOffsetPx.snapTo(0f)
            if (sheetHeightPx <= 0f) {
                withFrameNanos { }
            }
            progress.animateTo(
                targetValue = 1f,
                animationSpec = FoliumMotion.SheetEnterSpring
            )
        } else if (isMounted) {
            if (dragOffsetPx.value > 0f && sheetHeightPx > 0f) {
                val effective = (progress.value - dragOffsetPx.value / sheetHeightPx).coerceIn(0f, 1f)
                progress.snapTo(effective)
                dragOffsetPx.snapTo(0f)
            }
            progress.animateTo(
                targetValue = 0f,
                animationSpec = FoliumMotion.SheetExitTween
            )
            isMounted = false
        }
    }

    if (!isMounted) return

    BackHandler(enabled = visible) {
        latestOnDismiss()
    }

    val scrimColor = MaterialTheme.colorScheme.scrim
    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetTapConsumer = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(zIndex),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Scrim layer: pure drawBehind alpha fade + tap-outside dismiss
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val h = sheetHeightPx.coerceAtLeast(1f)
                    val effective = (progress.value - dragOffsetPx.value / h).coerceIn(0f, 1f)
                    if (effective > 0.001f) {
                        drawRect(color = scrimColor, alpha = 0.48f * effective)
                    }
                }
                .then(
                    if (visible) {
                        Modifier.clickable(
                            interactionSource = scrimInteraction,
                            indication = null,
                            onClick = { latestOnDismiss() }
                        )
                    } else {
                        Modifier
                    }
                )
        )

        Surface(
            modifier = Modifier
                .statusBarsPadding()
                .padding(top = 12.dp)
                .widthIn(max = maxWidth)
                .fillMaxWidth()
                .onSizeChanged { size ->
                    sheetHeightPx = size.height.toFloat()
                }
                .graphicsLayer {
                    val h = sheetHeightPx
                    if (h <= 0f) {
                        alpha = 0f
                    } else {
                        alpha = 1f
                        translationY = ((1f - progress.value) * h + dragOffsetPx.value).coerceAtLeast(0f)
                    }
                }
                .clickable(
                    interactionSource = sheetTapConsumer,
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .draggable(
                            enabled = visible,
                            orientation = Orientation.Vertical,
                            state = rememberDraggableState { delta ->
                                val next = (dragOffsetPx.value + delta).coerceAtLeast(0f)
                                scope.launch { dragOffsetPx.snapTo(next) }
                            },
                            onDragStopped = { velocity ->
                                val h = sheetHeightPx.coerceAtLeast(1f)
                                if (dragOffsetPx.value > h * 0.24f || velocity > 900f) {
                                    latestOnDismiss()
                                } else {
                                    scope.launch {
                                        dragOffsetPx.animateTo(
                                            targetValue = 0f,
                                            animationSpec = FoliumMotion.SheetEnterSpring
                                        )
                                    }
                                }
                            }
                        )
                        .padding(top = 12.dp, bottom = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    )
                }

                content()
            }
        }
    }
}

@Composable
fun LibrarySettingsSheet(
    visible: Boolean,
    preferences: ReaderPreferences,
    availability: TranslatorAvailability,
    foliumFolderPath: String,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectViewMode: (LibraryViewMode) -> Unit,
    onSelectTheme: (AppTheme) -> Unit,
    onToggleTapTurnPages: (Boolean) -> Unit,
    onTransparencyChange: (Float) -> Unit,
    onResetTapZonesGuide: () -> Unit,
    onToggleAutoScanFolium: (Boolean) -> Unit,
    onLinkFoliumFolder: () -> Unit,
    onScanFoliumFolderNow: () -> Unit,
    onOpenTranslatorSettings: () -> Unit,
    onToggleShowReaderOcrButton: (Boolean) -> Unit,
    customGeminiKeyMasked: String? = null,
    onSaveCustomGeminiKey: (String) -> Boolean = { false },
    onClearCustomGeminiKey: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val s = LocalFolioStrings.current
    val context = LocalContext.current
    var showCustomKeyDialog by remember { mutableStateOf(false) }
    var showConfirmClearKeyDialog by remember { mutableStateOf(false) }

    FoliumSmoothBottomSheet(
        visible = visible,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = s.settingsTitle,
                style = MaterialTheme.typography.titleLarge
            )

            // Language selector (ES / EN)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = s.languageLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val isSelected = lang == preferences.appLanguage
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("language_option_${lang.id}")
                                .clip(MaterialTheme.shapes.small)
                                .clickable { onSelectLanguage(lang) },
                            shape = MaterialTheme.shapes.small,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = lang.label,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            MatteThemeSelector(
                currentTheme = preferences.appTheme,
                onSelectTheme = onSelectTheme
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            MatteGesturesSection(
                tapTurnPagesEnabled = preferences.tapTurnPagesEnabled,
                transparencyPercent = preferences.tapZoneConfig.transparencyPercent,
                onToggleTapTurnPages = onToggleTapTurnPages,
                onTransparencyChange = onTransparencyChange,
                onShowTapZonesHint = onResetTapZonesGuide
            )

            // Folium Folder creation, auto-detection & scan controls
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = s.foliumFolderSectionTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(s.foliumFolderAutoScanTitle, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = s.foliumFolderAutoScanSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = preferences.autoScanFoliumFolder,
                                onCheckedChange = onToggleAutoScanFolium,
                                modifier = Modifier.testTag("folium_auto_scan_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Text(
                            text = if (!preferences.foliumFolderUri.isNullOrBlank()) {
                                "${s.foliumFolderPathLabel(foliumFolderPath)} · ${s.foliumFolderLinkedStatus}"
                            } else {
                                s.foliumFolderPathLabel(foliumFolderPath)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("link_folium_folder_button")
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable(onClick = onLinkFoliumFolder),
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = FoliumIcons.FolderOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = s.foliumFolderLinkButton,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("scan_folium_folder_button")
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable(onClick = onScanFoliumFolderNow),
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = s.foliumFolderScanNow,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Translator shortcut row
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(onClick = onOpenTranslatorSettings),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(s.translatorDefaultLabel, style = MaterialTheme.typography.titleSmall)
                        val installedSummary = buildList {
                            if (availability.deeplInstalled) add("DeepL")
                            if (availability.googleInstalled) add("Google")
                        }.joinToString(" · ").ifBlank { s.notInstalledApps }
                        Text(
                            text = "${s.translatorPrefLabel(preferences.translatorPreference)} ($installedSummary)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = FoliumIcons.Translate,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Reader OCR button toggle
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(s.ocrReaderButtonTitle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = s.ocrReaderButtonSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.showReaderOcrButton,
                        onCheckedChange = onToggleShowReaderOcrButton,
                        modifier = Modifier.testTag("library_ocr_toggle_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            // Optional user-owned Gemini API key (BYOK)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(s.customGeminiKeyTitle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (customGeminiKeyMasked != null) {
                                s.customGeminiKeyActiveStatus(customGeminiKeyMasked)
                            } else {
                                s.customGeminiKeyDefaultStatus
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(MaterialTheme.shapes.small)
                                .clickable { showCustomKeyDialog = true }
                                .testTag("custom_gemini_key_button"),
                            shape = MaterialTheme.shapes.small,
                            color = if (customGeminiKeyMasked != null) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primary,
                            contentColor = if (customGeminiKeyMasked != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary,
                            border = if (customGeminiKeyMasked != null) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (customGeminiKeyMasked != null) s.customGeminiKeyEdit else s.customGeminiKeyConfigure,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            }
                        }

                        if (customGeminiKeyMasked != null) {
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable { showConfirmClearKeyDialog = true }
                                    .testTag("custom_gemini_key_logout_button"),
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = s.customGeminiKeyClear,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.error,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomKeyDialog) {
        var keyDraft by remember { mutableStateOf("") }
        var showEmptyError by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCustomKeyDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = s.customGeminiKeyDialogTitle,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = s.customGeminiKeyDialogBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = {
                            keyDraft = it
                            showEmptyError = false
                        },
                        label = { Text(s.customGeminiKeyFieldLabel) },
                        placeholder = { Text(s.customGeminiKeyFieldPlaceholder) },
                        singleLine = true,
                        isError = showEmptyError,
                        supportingText = if (showEmptyError) {
                            { Text(s.customGeminiKeyInvalidMsg) }
                        } else null,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_gemini_key_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))
                                )
                            }
                        },
                        modifier = Modifier.testTag("custom_gemini_key_link_button")
                    ) {
                        Text(s.customGeminiKeyGetLink)
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (customGeminiKeyMasked != null) {
                        TextButton(
                            onClick = {
                                showCustomKeyDialog = false
                                showConfirmClearKeyDialog = true
                            },
                            modifier = Modifier.testTag("custom_gemini_key_clear_button")
                        ) {
                            Text(
                                text = s.customGeminiKeyClear,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    TextButton(onClick = { showCustomKeyDialog = false }) {
                        Text(s.cancel)
                    }
                }
            },
            confirmButton = {
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(MaterialTheme.shapes.small)
                        .clickable {
                            if (onSaveCustomGeminiKey(keyDraft)) {
                                showCustomKeyDialog = false
                            } else {
                                showEmptyError = true
                            }
                        }
                        .testTag("custom_gemini_key_save_button"),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text(
                        text = s.save,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        )
    }

    if (showConfirmClearKeyDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmClearKeyDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = s.customGeminiKeyConfirmClearTitle,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = s.customGeminiKeyConfirmClearBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClearKeyDialog = false }) {
                    Text(s.cancel)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearCustomGeminiKey()
                        showConfirmClearKeyDialog = false
                    },
                    modifier = Modifier.testTag("confirm_clear_gemini_key_button")
                ) {
                    Text(
                        text = s.customGeminiKeyClear,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        )
    }
}

@Composable
fun TranslatorSettingsSheet(
    visible: Boolean,
    currentPreference: TranslatorPreference,
    availability: TranslatorAvailability,
    onSelectPreference: (TranslatorPreference) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalFolioStrings.current

    FoliumSmoothBottomSheet(
        visible = visible,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = FoliumIcons.Translate,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = s.translatorTitle,
                    style = MaterialTheme.typography.titleLarge
                )
            }

            Text(
                text = s.translatorSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Installed apps status card (non-overlapping layout)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TranslatorStatusRow(
                        name = "DeepL",
                        installed = availability.deeplInstalled,
                        installedLabel = s.installedStatus,
                        notDetectedLabel = s.notDetectedStatus
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    TranslatorStatusRow(
                        name = s.googleTranslateName,
                        installed = availability.googleInstalled,
                        installedLabel = s.installedStatus,
                        notDetectedLabel = s.notDetectedStatus
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            TranslatorPreference.entries.forEach { pref ->
                val isSelected = pref == currentPreference
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("translator_pref_${pref.id}")
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onSelectPreference(pref) },
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Outlined.Check else FoliumIcons.RadioButtonUnchecked,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.translatorPrefLabel(pref),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = s.translatorPrefDesc(pref),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TranslatorStatusRow(
    name: String,
    installed: Boolean,
    installedLabel: String,
    notDetectedLabel: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (installed) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = if (installed) installedLabel else notDetectedLabel,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
                color = if (installed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun TranslatorNotInstalledDialog(
    target: TranslatorTarget,
    selectedText: String,
    otherInstalledTarget: TranslatorTarget?,
    onUseOtherApp: (TranslatorTarget) -> Unit,
    onOpenSystemChooser: () -> Unit,
    onOpenWeb: () -> Unit,
    onOpenPlayStore: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalFolioStrings.current
    val targetName = if (target == TranslatorTarget.GOOGLE_TRANSLATE) s.googleTranslateName else target.displayName
    val otherName = otherInstalledTarget?.let {
        if (it == TranslatorTarget.GOOGLE_TRANSLATE) s.googleTranslateName else it.displayName
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = s.translatorNotInstalledTitle(targetName),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = s.translatorNotInstalledBody(targetName, selectedText.take(80)),
                    style = MaterialTheme.typography.bodyMedium
                )
                if (otherInstalledTarget != null && otherName != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onUseOtherApp(otherInstalledTarget) },
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = FoliumIcons.Translate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = s.useOtherApp(otherName),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable(onClick = onOpenWeb),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = FoliumIcons.OpenInBrowser,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = s.openWebTranslator(targetName),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable(onClick = onOpenSystemChooser),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = FoliumIcons.Translate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = s.chooseAnotherApp,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenPlayStore) {
                Icon(
                    imageVector = FoliumIcons.Shop,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.playStore)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(s.close)
            }
        }
    )
}
