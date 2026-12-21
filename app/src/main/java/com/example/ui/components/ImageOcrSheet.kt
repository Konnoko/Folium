package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.data.model.TranslatorPreference
import com.example.reader.TextSelectionHelper
import com.example.reader.TranslatorTarget
import com.example.ui.i18n.LocalFolioStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageOcrSheet(
    isScanning: Boolean,
    initialText: String,
    errorMessage: String?,
    translatorPreference: TranslatorPreference,
    onCopy: (String) -> Unit,
    onTranslate: (TranslatorTarget, String) -> Unit,
    onScanAnotherImage: () -> Unit,
    onAnnotate: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val s = LocalFolioStrings.current
    var editableText by remember(initialText, isScanning) { mutableStateOf(initialText) }
    val trimmed = editableText.trim()
    val wordCount = remember(trimmed) { TextSelectionHelper.countWords(trimmed) }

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
                    text = s.ocrSheetTitle,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = s.ocrSheetSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when {
                isScanning -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp, horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = s.ocrScanning,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                !errorMessage.isNullOrBlank() -> {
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
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = s.ocrErrorTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                trimmed.isEmpty() -> {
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
                                text = s.ocrNoTextTitle,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = s.ocrNoTextBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                else -> {
                    OutlinedTextField(
                        value = editableText,
                        onValueChange = { editableText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 260.dp)
                            .testTag("ocr_extracted_text_field"),
                        label = { Text(s.ocrExtractedLabel) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )

                    Text(
                        text = s.selectionWordCount(wordCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        when (translatorPreference) {
                            TranslatorPreference.ASK -> {
                                OcrActionButton(
                                    label = "DeepL",
                                    icon = FoliumIcons.Translate,
                                    primary = true,
                                    onClick = { onTranslate(TranslatorTarget.DEEPL, trimmed) },
                                    modifier = Modifier.testTag("ocr_translate_deepl_button")
                                )
                                OcrActionButton(
                                    label = s.googleTranslateName,
                                    icon = FoliumIcons.Translate,
                                    primary = true,
                                    onClick = { onTranslate(TranslatorTarget.GOOGLE_TRANSLATE, trimmed) },
                                    modifier = Modifier.testTag("ocr_translate_google_button")
                                )
                            }
                            TranslatorPreference.DEEPL -> {
                                OcrActionButton(
                                    label = s.translateWithDeepL,
                                    icon = FoliumIcons.Translate,
                                    primary = true,
                                    onClick = { onTranslate(TranslatorTarget.DEEPL, trimmed) },
                                    modifier = Modifier.testTag("ocr_translate_deepl_button")
                                )
                                OcrActionButton(
                                    label = "Google",
                                    icon = FoliumIcons.Translate,
                                    primary = false,
                                    onClick = { onTranslate(TranslatorTarget.GOOGLE_TRANSLATE, trimmed) },
                                    modifier = Modifier.testTag("ocr_translate_google_button")
                                )
                            }
                            TranslatorPreference.GOOGLE_TRANSLATE -> {
                                OcrActionButton(
                                    label = s.googleTranslateName,
                                    icon = FoliumIcons.Translate,
                                    primary = true,
                                    onClick = { onTranslate(TranslatorTarget.GOOGLE_TRANSLATE, trimmed) },
                                    modifier = Modifier.testTag("ocr_translate_google_button")
                                )
                                OcrActionButton(
                                    label = "DeepL",
                                    icon = FoliumIcons.Translate,
                                    primary = false,
                                    onClick = { onTranslate(TranslatorTarget.DEEPL, trimmed) },
                                    modifier = Modifier.testTag("ocr_translate_deepl_button")
                                )
                            }
                        }

                        OcrActionButton(
                            label = s.copy,
                            icon = FoliumIcons.ContentCopy,
                            primary = false,
                            onClick = { onCopy(trimmed) },
                            modifier = Modifier.testTag("ocr_copy_button")
                        )

                        if (onAnnotate != null) {
                            OcrActionButton(
                                label = s.annotate,
                                icon = FoliumIcons.EditNote,
                                primary = false,
                                onClick = { onAnnotate(trimmed) },
                                modifier = Modifier.testTag("ocr_annotate_button")
                            )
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
                    .clickable(onClick = onScanAnotherImage)
                    .testTag("ocr_pick_another_image_button"),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = FoliumIcons.DocumentScanner,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Box(modifier = Modifier.padding(start = 8.dp)) {
                        Text(
                            text = s.ocrPickImageButton,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OcrActionButton(
    label: String,
    icon: ImageVector,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick),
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
