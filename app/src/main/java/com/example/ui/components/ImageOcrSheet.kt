package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.reader.CloudTranslationStage
import com.example.ui.i18n.LocalFolioStrings

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CloudTranslationSheet(
    isTranslating: Boolean,
    stage: CloudTranslationStage,
    targetLanguageCode: String,
    translatedText: String,
    errorMessage: String?,
    noTextDetected: Boolean,
    usingCustomKey: Boolean = false,
    isSavingFavorite: Boolean = false,
    isFavoriteSaved: Boolean = false,
    onSelectTargetLanguage: (String) -> Unit,
    onRetry: () -> Unit,
    onSaveFavorite: ((translatedText: String, note: String) -> Unit)? = null,
    onCopy: (String) -> Unit,
    onAnnotate: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val s = LocalFolioStrings.current
    var editableTranslation by remember { mutableStateOf(translatedText) }
    var optionalNote by remember { mutableStateOf("") }
    LaunchedEffect(translatedText, isTranslating) {
        if (isTranslating || editableTranslation.isEmpty() || translatedText.isNotEmpty()) {
            editableTranslation = translatedText
        }
    }
    LaunchedEffect(isTranslating) {
        if (isTranslating) {
            optionalNote = ""
        }
    }
    val trimmedTranslation = editableTranslation.trim()
    val stageLabel = when {
        isSavingFavorite -> s.cloudTranslateSavingStage
        stage == CloudTranslationStage.CROPPING -> s.cloudTranslateStageCropping
        stage == CloudTranslationStage.SENDING -> s.cloudTranslateStageSending
        else -> s.cloudTranslateStageTranslating
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = s.cloudTranslateSheetTitle,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = if (usingCustomKey) s.cloudTranslateCustomKeySubtitle else s.cloudTranslateSheetSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Target language quick switch (Español / English)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "es" to s.languageEs,
                    "en" to s.languageEn
                ).forEach { (code, label) ->
                    val selected = targetLanguageCode.equals(code, ignoreCase = true)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(MaterialTheme.shapes.small)
                            .clickable(enabled = !isTranslating && !isSavingFavorite) {
                                if (!selected) onSelectTargetLanguage(code)
                            }
                            .testTag("cloud_translate_lang_$code"),
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (isTranslating || isSavingFavorite) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stageLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("cloud_translate_stage_label")
                        )
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(MaterialTheme.shapes.extraSmall)
                                .testTag("cloud_translate_progress_bar"),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }

            when {
                !isTranslating && !errorMessage.isNullOrBlank() -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = s.cloudTranslateErrorTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TranslationActionButton(
                                label = s.cloudTranslateRetry,
                                icon = FoliumIcons.Translate,
                                primary = true,
                                onClick = onRetry,
                                modifier = Modifier.testTag("cloud_translate_retry_button")
                            )
                        }
                    }
                }

                !isTranslating && (noTextDetected || trimmedTranslation.isEmpty()) -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = s.cloudTranslateNoTextTitle,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = s.cloudTranslateNoTextBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                trimmedTranslation.isNotEmpty() -> {
                    OutlinedTextField(
                        value = if (isTranslating) translatedText else editableTranslation,
                        onValueChange = { if (!isTranslating && !isSavingFavorite) editableTranslation = it },
                        readOnly = isTranslating || isSavingFavorite,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 110.dp, max = 260.dp)
                            .testTag("cloud_translated_text_field"),
                        label = { Text(s.cloudTranslateResultLabel) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )

                    if (!isTranslating) {
                        OutlinedTextField(
                            value = optionalNote,
                            onValueChange = { if (!isSavingFavorite) optionalNote = it },
                            enabled = !isSavingFavorite,
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cloud_translate_note_field"),
                            label = { Text(s.noteInputLabel) },
                            placeholder = { Text(s.cloudTranslateOptionalNotePlaceholder) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            )
                        )

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (onSaveFavorite != null) {
                                TranslationActionButton(
                                    label = if (isFavoriteSaved) s.cloudTranslateFavoritedButton else s.cloudTranslateFavoriteButton,
                                    icon = if (isFavoriteSaved) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    primary = !isFavoriteSaved,
                                    enabled = !isSavingFavorite && !isFavoriteSaved,
                                    onClick = { onSaveFavorite(trimmedTranslation, optionalNote.trim()) },
                                    modifier = Modifier.testTag("cloud_translate_favorite_button")
                                )
                            }

                            TranslationActionButton(
                                label = s.copy,
                                icon = FoliumIcons.ContentCopy,
                                primary = false,
                                enabled = !isSavingFavorite,
                                onClick = { onCopy(trimmedTranslation) },
                                modifier = Modifier.testTag("cloud_translate_copy_button")
                            )

                            if (onAnnotate != null) {
                                TranslationActionButton(
                                    label = s.annotate,
                                    icon = FoliumIcons.EditNote,
                                    primary = false,
                                    enabled = !isSavingFavorite,
                                    onClick = { onAnnotate(trimmedTranslation) },
                                    modifier = Modifier.testTag("cloud_translate_annotate_button")
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(MaterialTheme.shapes.small)
                    .clickable(onClick = onDismiss)
                    .testTag("cloud_translate_done_button"),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = s.close,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun TranslationActionButton(
    label: String,
    icon: ImageVector,
    primary: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.small)
            .clickable(enabled = enabled, onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        border = if (primary) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
