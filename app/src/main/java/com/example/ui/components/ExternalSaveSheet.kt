package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DocumentFormat
import com.example.data.model.LibrarySection
import com.example.reader.ExternalDocumentBridge
import com.example.reader.MangaSeriesTarget
import com.example.ui.i18n.LocalFolioStrings

private enum class ExternalSaveMode {
    NEW,
    ATTACH
}

@Composable
fun SaveExternalDocumentSheet(
    visible: Boolean,
    initialBaseName: String,
    format: DocumentFormat,
    existingMangaTargets: List<MangaSeriesTarget>,
    isSaving: Boolean,
    errorMessage: String? = null,
    onSave: (renamedBaseName: String, section: LibrarySection, attachToSeriesName: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalFolioStrings.current
    var fileNameInput by remember { mutableStateOf(initialBaseName) }
    var saveMode by remember { mutableStateOf(ExternalSaveMode.NEW) }
    var selectedSection by remember {
        mutableStateOf(if (format == DocumentFormat.CBZ) LibrarySection.MANGA else LibrarySection.BOOKS)
    }
    var selectedSeriesFolder by remember { mutableStateOf(existingMangaTargets.firstOrNull()?.folderName) }
    var localValidationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(visible, initialBaseName, format) {
        if (visible) {
            fileNameInput = initialBaseName
            saveMode = ExternalSaveMode.NEW
            selectedSection = if (format == DocumentFormat.CBZ) LibrarySection.MANGA else LibrarySection.BOOKS
            selectedSeriesFolder = existingMangaTargets.firstOrNull()?.folderName
            localValidationError = null
        }
    }
    LaunchedEffect(existingMangaTargets) {
        if (selectedSeriesFolder == null) {
            selectedSeriesFolder = existingMangaTargets.firstOrNull()?.folderName
        }
    }

    val displayError = localValidationError ?: errorMessage
    val canConfirm = !isSaving && when (saveMode) {
        ExternalSaveMode.NEW -> true
        ExternalSaveMode.ATTACH -> !selectedSeriesFolder.isNullOrBlank()
    }

    FoliumSmoothBottomSheet(
        visible = visible,
        onDismiss = { if (!isSaving) onDismiss() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = s.externalSaveSheetTitle,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = s.externalSaveSheetSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = fileNameInput,
                onValueChange = {
                    fileNameInput = it
                    if (localValidationError != null) localValidationError = null
                },
                enabled = !isSaving,
                singleLine = true,
                label = { Text(s.externalRenameLabel) },
                suffix = {
                    Text(
                        text = ".${format.extension}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("external_save_rename_input")
            )

            // Mode switch: Save as new vs Attach to existing manga
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SaveModeOptionChip(
                    label = s.externalSaveModeNew,
                    selected = saveMode == ExternalSaveMode.NEW,
                    enabled = !isSaving,
                    icon = FoliumIcons.CreateNewFolder,
                    onClick = {
                        saveMode = ExternalSaveMode.NEW
                        localValidationError = null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("external_save_mode_new")
                )
                SaveModeOptionChip(
                    label = s.externalSaveModeAttach,
                    selected = saveMode == ExternalSaveMode.ATTACH,
                    enabled = !isSaving,
                    icon = FoliumIcons.FolderOpen,
                    onClick = {
                        saveMode = ExternalSaveMode.ATTACH
                        if (selectedSeriesFolder == null) {
                            selectedSeriesFolder = existingMangaTargets.firstOrNull()?.folderName
                        }
                        localValidationError = null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("external_save_mode_attach")
                )
            }

            AnimatedVisibility(
                visible = saveMode == ExternalSaveMode.NEW,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = s.externalSaveSectionLabel,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionPillOption(
                            label = s.filterCbz,
                            selected = selectedSection == LibrarySection.MANGA,
                            enabled = !isSaving,
                            onClick = { selectedSection = LibrarySection.MANGA },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("external_save_section_manga")
                        )
                        SectionPillOption(
                            label = s.filterBooks,
                            selected = selectedSection == LibrarySection.BOOKS,
                            enabled = !isSaving,
                            onClick = { selectedSection = LibrarySection.BOOKS },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("external_save_section_books")
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = saveMode == ExternalSaveMode.ATTACH,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                if (existingMangaTargets.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = FoliumIcons.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = s.externalSaveNoMangaFolders,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                        ) {
                            items(
                                items = existingMangaTargets,
                                key = { it.folderName.lowercase() }
                            ) { target ->
                                val isSelected = selectedSeriesFolder.equals(target.folderName, ignoreCase = true)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clickable(enabled = !isSaving) {
                                            selectedSeriesFolder = target.folderName
                                            localValidationError = null
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = null,
                                        colors = RadioButtonDefaults.colors(
                                            selectedColor = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = target.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (target.chapterCount > 0) {
                                            Text(
                                                text = s.seriesChapterCount(target.chapterCount),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                if (target != existingMangaTargets.last()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                }
                            }
                        }
                    }
                }
            }

            if (isSaving) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("external_save_progress_bar"),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    Text(
                        text = s.externalSavingProgress,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!displayError.isNullOrBlank()) {
                Text(
                    text = displayError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("external_save_cancel_button")
                ) {
                    Text(
                        text = s.cancel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = {
                        val sanitized = ExternalDocumentBridge.sanitizeFileBaseName(
                            raw = fileNameInput,
                            fallback = initialBaseName.ifBlank { "Documento" }
                        )
                        if (saveMode == ExternalSaveMode.ATTACH) {
                            val chosenFolder = selectedSeriesFolder
                            if (chosenFolder.isNullOrBlank()) {
                                localValidationError = s.externalSaveSelectSeriesError
                                return@Button
                            }
                            onSave(sanitized, LibrarySection.MANGA, chosenFolder)
                        } else {
                            onSave(sanitized, selectedSection, null)
                        }
                    },
                    enabled = canConfirm,
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("external_save_confirm_button")
                ) {
                    Text(
                        text = s.externalSaveButton,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SaveModeOptionChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = enabled, onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionPillOption(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = enabled, onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
