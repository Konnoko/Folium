package com.example.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AnnotationEntity
import com.example.data.model.AppLanguage
import com.example.data.model.ReaderPreferences
import com.example.data.model.TranslatorPreference
import com.example.reader.ActiveTextSelection
import com.example.reader.EpubBlockType
import com.example.reader.SelectionGranularity
import com.example.reader.TranslatorAvailability
import com.example.reader.TranslatorTarget
import com.example.ui.i18n.LocalFolioStrings
import com.example.ui.theme.HighlightTone
import com.example.ui.theme.NewsreaderFontFamily

@Composable
fun SelectableReaderParagraph(
    blockIndex: Int,
    text: String,
    blockType: EpubBlockType,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    isDarkMode: Boolean,
    annotationsInUnit: List<AnnotationEntity>,
    activeSelection: ActiveTextSelection?,
    onTapWord: (Int) -> Unit,
    onDoubleTapSentence: (Int) -> Unit,
    onUpdateRange: (IntRange) -> Unit,
    modifier: Modifier = Modifier
) {
    var layoutResult by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val isSelectedBlock = activeSelection != null && activeSelection.blockIndex == blockIndex && text.isNotEmpty()
    val selectionBg = MaterialTheme.colorScheme.primary
    val selectionFg = MaterialTheme.colorScheme.onPrimary
    val handleFill = MaterialTheme.colorScheme.primary
    val handleRing = MaterialTheme.colorScheme.background

    val currentSelection by rememberUpdatedState(activeSelection)
    val currentLayout by rememberUpdatedState(layoutResult)
    val currentOnUpdateRange by rememberUpdatedState(onUpdateRange)

    val annotatedText = remember(text, annotationsInUnit, activeSelection, isDarkMode) {
        buildAnnotatedString {
            append(text)
            annotationsInUnit.forEach { annotation ->
                val snippet = annotation.selectedText
                if (snippet.length >= 2) {
                    val idx = text.indexOf(snippet, ignoreCase = false)
                    if (idx >= 0) {
                        val tone = HighlightTone.fromId(annotation.toneId)
                        addStyle(
                            style = SpanStyle(
                                background = if (isDarkMode) tone.darkTint else tone.lightTint,
                                textDecoration = TextDecoration.Underline
                            ),
                            start = idx,
                            end = (idx + snippet.length).coerceAtMost(text.length)
                        )
                    }
                }
            }
            if (isSelectedBlock && activeSelection != null) {
                val safeStart = activeSelection.range.first.coerceIn(0, text.length)
                val safeEnd = (activeSelection.range.last + 1).coerceIn(safeStart, text.length)
                if (safeEnd > safeStart) {
                    addStyle(
                        style = SpanStyle(
                            background = selectionBg,
                            color = selectionFg
                        ),
                        start = safeStart,
                        end = safeEnd
                    )
                }
            }
        }
    }

    val textStyle = when (blockType) {
        EpubBlockType.HEADING -> TextStyle(
            fontFamily = NewsreaderFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (fontSizeSp + 5f).sp,
            lineHeight = ((fontSizeSp + 5f) * 1.25f).sp,
            color = MaterialTheme.colorScheme.onBackground
        )
        EpubBlockType.QUOTE -> TextStyle(
            fontFamily = NewsreaderFontFamily,
            fontStyle = FontStyle.Italic,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * lineHeightMultiplier).sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        EpubBlockType.PARAGRAPH -> TextStyle(
            fontFamily = NewsreaderFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * lineHeightMultiplier).sp,
            color = MaterialTheme.colorScheme.onBackground
        )
    }

    val content = @Composable {
        Box(
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = annotatedText,
                style = textStyle,
                onTextLayout = { layoutResult = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(text) {
                        detectTapGestures(
                            onTap = { pos ->
                                currentLayout?.let { layout ->
                                    val offset = layout.getOffsetForPosition(pos)
                                    onTapWord(offset)
                                }
                            },
                            onDoubleTap = { pos ->
                                currentLayout?.let { layout ->
                                    val offset = layout.getOffsetForPosition(pos)
                                    onDoubleTapSentence(offset)
                                }
                            },
                            onLongPress = { pos ->
                                currentLayout?.let { layout ->
                                    val offset = layout.getOffsetForPosition(pos)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onTapWord(offset)
                                }
                            }
                        )
                    }
            )

            // Draggable matte selection handles ("agarradores")
            val layout = layoutResult
            if (isSelectedBlock && activeSelection != null && layout != null) {
                val safeStart = activeSelection.range.first.coerceIn(0, text.lastIndex)
                val safeEnd = activeSelection.range.last.coerceIn(safeStart, text.lastIndex)

                val startBox = layout.getBoundingBox(safeStart)
                val endBox = layout.getBoundingBox(safeEnd)
                val handleTouchSizePx = with(density) { 48.dp.roundToPx() }
                val handleHalfPx = handleTouchSizePx / 2
                val stemHeightPx = with(density) { 8.dp.roundToPx() }

                // Start handle: anchored at top-left of first selected character, pointing UP
                DraggableSelectionHandle(
                    isStart = true,
                    anchorX = startBox.left,
                    anchorY = startBox.top,
                    lineHeightPx = (startBox.bottom - startBox.top).coerceAtLeast(1f),
                    fillColor = handleFill,
                    ringColor = handleRing,
                    modifier = Modifier
                        .zIndex(2f)
                        .offset {
                            IntOffset(
                                x = (startBox.left - handleHalfPx).roundToInt(),
                                y = (startBox.top - handleTouchSizePx + 4f).roundToInt()
                            )
                        }
                        .testTag("selection_handle_start"),
                    onDragTo = { paragraphPos ->
                        val active = currentSelection ?: return@DraggableSelectionHandle
                        val activeLayout = currentLayout ?: return@DraggableSelectionHandle
                        val rawOffset = activeLayout.getOffsetForPosition(paragraphPos)
                            .coerceIn(0, text.lastIndex)
                        val fixedEnd = active.range.last.coerceIn(0, text.lastIndex)
                        val nextRange = if (rawOffset <= fixedEnd) {
                            rawOffset..fixedEnd
                        } else {
                            fixedEnd..rawOffset
                        }
                        if (nextRange != active.range) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnUpdateRange(nextRange)
                        }
                    },
                    stemHeightPx = stemHeightPx
                )

                // End handle: anchored at bottom-right of last selected character
                DraggableSelectionHandle(
                    isStart = false,
                    anchorX = endBox.right,
                    anchorY = endBox.bottom,
                    lineHeightPx = (endBox.bottom - endBox.top).coerceAtLeast(1f),
                    fillColor = handleFill,
                    ringColor = handleRing,
                    modifier = Modifier
                        .zIndex(2f)
                        .offset {
                            IntOffset(
                                x = (endBox.right - handleHalfPx).roundToInt(),
                                y = (endBox.bottom - 4f).roundToInt()
                            )
                        }
                        .testTag("selection_handle_end"),
                    onDragTo = { paragraphPos ->
                        val active = currentSelection ?: return@DraggableSelectionHandle
                        val activeLayout = currentLayout ?: return@DraggableSelectionHandle
                        val rawOffset = activeLayout.getOffsetForPosition(paragraphPos)
                            .coerceIn(0, text.lastIndex)
                        val fixedStart = active.range.first.coerceIn(0, text.lastIndex)
                        val nextRange = if (rawOffset >= fixedStart) {
                            fixedStart..rawOffset
                        } else {
                            rawOffset..fixedStart
                        }
                        if (nextRange != active.range) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnUpdateRange(nextRange)
                        }
                    },
                    stemHeightPx = stemHeightPx
                )
            }
        }
    }

    if (blockType == EpubBlockType.QUOTE) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(48.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Box(modifier = Modifier.weight(1f)) {
                content()
            }
        }
    } else {
        Box(modifier = modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun DraggableSelectionHandle(
    isStart: Boolean,
    anchorX: Float,
    anchorY: Float,
    lineHeightPx: Float,
    stemHeightPx: Int,
    fillColor: androidx.compose.ui.graphics.Color,
    ringColor: androidx.compose.ui.graphics.Color,
    onDragTo: (Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestAnchorX by rememberUpdatedState(anchorX)
    val latestAnchorY by rememberUpdatedState(anchorY)
    val latestLineHeight by rememberUpdatedState(lineHeightPx)
    val latestOnDragTo by rememberUpdatedState(onDragTo)

    Box(
        modifier = modifier
            .size(48.dp)
            .pointerInput(isStart) {
                var trackedParagraphPos = Offset.Zero
                detectDragGestures(
                    onDragStart = {
                        trackedParagraphPos = Offset(
                            x = latestAnchorX,
                            y = if (isStart) {
                                latestAnchorY + latestLineHeight * 0.45f
                            } else {
                                latestAnchorY - latestLineHeight * 0.45f
                            }
                        )
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        trackedParagraphPos += dragAmount
                        latestOnDragTo(trackedParagraphPos)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.size(48.dp)) {
            val centerX = size.width / 2f
            val knobRadius = 7.dp.toPx()
            val stemLen = stemHeightPx.toFloat().coerceAtLeast(6.dp.toPx())
            val stemAnchorY = if (isStart) size.height else 0f
            val knobCenter = if (isStart) {
                Offset(centerX, size.height - stemLen - knobRadius * 0.8f)
            } else {
                Offset(centerX, stemLen + knobRadius * 0.8f)
            }

            // Thin vertical pin attaching to the text line
            drawLine(
                color = fillColor,
                start = Offset(centerX, stemAnchorY),
                end = Offset(centerX, knobCenter.y),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Outer contrast ring
            drawCircle(
                color = ringColor,
                radius = knobRadius + 1.8.dp.toPx(),
                center = knobCenter
            )
            // Solid matte knob
            drawCircle(
                color = fillColor,
                radius = knobRadius,
                center = knobCenter
            )
            // Subtle inner detail ring for tactile precision
            drawCircle(
                color = ringColor.copy(alpha = 0.25f),
                radius = knobRadius * 0.42f,
                center = knobCenter,
                style = Stroke(width = 1.dp.toPx())
            )
        }
    }
}

@Composable
fun SelectionActionDock(
    selection: ActiveTextSelection,
    translatorPreference: TranslatorPreference,
    onGranularityChange: (SelectionGranularity) -> Unit,
    onExpandLeft: () -> Unit,
    onExpandRight: () -> Unit,
    onTranslate: (TranslatorTarget) -> Unit,
    onAnnotate: () -> Unit,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalFolioStrings.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("selection_action_dock"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Selected text header + close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "«${selection.selectedText}»",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_selection_dock_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = s.closeSelection,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Granularity switcher: Word vs Full Sentence + expand left/right
            if (selection.blockIndex >= 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GranularityPill(
                        label = s.wordPill,
                        selected = selection.granularity == SelectionGranularity.WORD,
                        onClick = { onGranularityChange(SelectionGranularity.WORD) },
                        modifier = Modifier.testTag("select_word_pill")
                    )
                    GranularityPill(
                        label = s.sentencePill,
                        selected = selection.granularity == SelectionGranularity.SENTENCE,
                        onClick = { onGranularityChange(SelectionGranularity.SENTENCE) },
                        modifier = Modifier.testTag("select_sentence_pill")
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(MaterialTheme.shapes.small)
                            .clickable(onClick = onExpandLeft)
                            .testTag("expand_left_button"),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                contentDescription = s.expandWord,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(s.expandWord, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(MaterialTheme.shapes.small)
                            .clickable(onClick = onExpandRight)
                            .testTag("expand_right_button"),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(s.expandWord, style = MaterialTheme.typography.labelSmall)
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = s.expandWord,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Translator + Annotate + Copy actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (translatorPreference) {
                    TranslatorPreference.ASK -> {
                        DockPrimaryButton(
                            label = "DeepL",
                            icon = Icons.Outlined.Translate,
                            onClick = { onTranslate(TranslatorTarget.DEEPL) },
                            modifier = Modifier.testTag("translate_deepl_button")
                        )
                        DockPrimaryButton(
                            label = s.googleTranslateName,
                            icon = Icons.Outlined.Translate,
                            onClick = { onTranslate(TranslatorTarget.GOOGLE_TRANSLATE) },
                            modifier = Modifier.testTag("translate_google_button")
                        )
                    }
                    TranslatorPreference.DEEPL -> {
                        DockPrimaryButton(
                            label = s.translateWithDeepL,
                            icon = Icons.Outlined.Translate,
                            onClick = { onTranslate(TranslatorTarget.DEEPL) },
                            modifier = Modifier.testTag("translate_deepl_button")
                        )
                        DockSecondaryButton(
                            label = "Google",
                            icon = Icons.Outlined.Translate,
                            onClick = { onTranslate(TranslatorTarget.GOOGLE_TRANSLATE) },
                            modifier = Modifier.testTag("translate_google_button")
                        )
                    }
                    TranslatorPreference.GOOGLE_TRANSLATE -> {
                        DockPrimaryButton(
                            label = s.googleTranslateName,
                            icon = Icons.Outlined.Translate,
                            onClick = { onTranslate(TranslatorTarget.GOOGLE_TRANSLATE) },
                            modifier = Modifier.testTag("translate_google_button")
                        )
                        DockSecondaryButton(
                            label = "DeepL",
                            icon = Icons.Outlined.Translate,
                            onClick = { onTranslate(TranslatorTarget.DEEPL) },
                            modifier = Modifier.testTag("translate_deepl_button")
                        )
                    }
                }

                DockSecondaryButton(
                    label = s.annotate,
                    icon = Icons.Outlined.EditNote,
                    onClick = onAnnotate,
                    modifier = Modifier.testTag("annotate_selection_button")
                )

                DockSecondaryButton(
                    label = s.copy,
                    icon = Icons.Outlined.ContentCopy,
                    onClick = onCopy,
                    modifier = Modifier.testTag("copy_selection_button")
                )
            }
        }
    }
}

@Composable
private fun GranularityPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun DockPrimaryButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary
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

@Composable
private fun DockSecondaryButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnotationEditorSheet(
    initialQuote: String,
    existingAnnotation: AnnotationEntity?,
    onSave: (quote: String, note: String, toneId: String) -> Unit,
    onDelete: ((Long) -> Unit)?,
    onDismiss: () -> Unit
) {
    val s = LocalFolioStrings.current
    var quoteText by remember(initialQuote, existingAnnotation) {
        mutableStateOf(existingAnnotation?.selectedText ?: initialQuote)
    }
    var noteText by remember(existingAnnotation) {
        mutableStateOf(existingAnnotation?.note ?: "")
    }
    var selectedToneId by remember(existingAnnotation) {
        mutableStateOf(existingAnnotation?.toneId ?: HighlightTone.SAND.id)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existingAnnotation == null) s.newAnnotationTitle else s.editAnnotationTitle,
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = quoteText,
                onValueChange = { quoteText = it },
                label = { Text(s.quoteInputLabel) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("annotation_quote_input"),
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text(s.noteInputLabel) },
                placeholder = { Text(s.noteInputPlaceholder) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("annotation_note_input"),
                minLines = 3,
                maxLines = 6,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = s.highlightToneLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HighlightTone.entries.forEach { tone ->
                        val isSelected = tone.id == selectedToneId
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { selectedToneId = tone.id },
                            shape = CircleShape,
                            color = tone.swatch,
                            border = BorderStroke(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            if (isSelected) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = tone.label,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (existingAnnotation != null && onDelete != null) {
                    TextButton(
                        onClick = { onDelete(existingAnnotation.id) },
                        modifier = Modifier.testTag("delete_annotation_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.delete, color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss) {
                        Text(s.cancel)
                    }
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(MaterialTheme.shapes.small)
                            .clickable(enabled = quoteText.isNotBlank() || noteText.isNotBlank()) {
                                onSave(quoteText, noteText, selectedToneId)
                            }
                            .testTag("save_annotation_button"),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Text(
                            text = s.save,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnotationsListSheet(
    annotations: List<AnnotationEntity>,
    onJumpToAnnotation: (AnnotationEntity) -> Unit,
    onEditAnnotation: (AnnotationEntity) -> Unit,
    onDeleteAnnotation: (Long) -> Unit,
    onExportAnnotations: () -> Unit,
    onAddPageNote: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalFolioStrings.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BookmarkBorder,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = s.annotationsTitle(annotations.size),
                        style = MaterialTheme.typography.titleLarge
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (annotations.isNotEmpty()) {
                        IconButton(
                            onClick = onExportAnnotations,
                            modifier = Modifier.testTag("export_annotations_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = s.exportAnnotations,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    TextButton(
                        onClick = onAddPageNote,
                        modifier = Modifier.testTag("add_page_note_button")
                    ) {
                        Text(s.addPageNote)
                    }
                }
            }

            if (annotations.isEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = s.emptyAnnotationsBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(annotations, key = { it.id }) { item ->
                        val tone = HighlightTone.fromId(item.toneId)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onJumpToAnnotation(item) },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .width(5.dp)
                                        .height(92.dp)
                                        .background(tone.swatch)
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.unitLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row {
                                            IconButton(onClick = { onEditAnnotation(item) }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.EditNote,
                                                    contentDescription = s.editAnnotationTitle,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(onClick = { onDeleteAnnotation(item.id) }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = s.delete,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "«${item.selectedText}»",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontStyle = FontStyle.Italic,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.note.isNotBlank()) {
                                        Text(
                                            text = item.note,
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
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TocSheet(
    title: String,
    items: List<String>,
    currentIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleLarge)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
            ) {
                itemsIndexed(items) { index, label ->
                    val isCurrent = index == currentIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .background(
                                if (isCurrent) MaterialTheme.colorScheme.surfaceVariant
                                else MaterialTheme.colorScheme.surface
                            )
                            .clickable {
                                onSelectIndex(index)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isCurrent) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Actual",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderSettingsSheet(
    preferences: ReaderPreferences,
    isPdf: Boolean,
    availability: TranslatorAvailability,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDarkMode: () -> Unit,
    onTogglePdfDarkFilter: (Boolean) -> Unit,
    onAdjustFontSize: (Float) -> Unit,
    onSetLineHeight: (Float) -> Unit,
    onOpenTranslatorPicker: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalFolioStrings.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(s.readingSettingsTitle, style = MaterialTheme.typography.titleLarge)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(s.languageLabel, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        GranularityPill(
                            label = lang.label,
                            selected = lang == preferences.appLanguage,
                            onClick = { onSelectLanguage(lang) }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(s.darkModeMatteTitle, style = MaterialTheme.typography.titleSmall)
                    Text(
                        s.darkModeMatteSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = preferences.isDarkMode,
                    onCheckedChange = { onToggleDarkMode() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }

            if (isPdf) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(s.pdfDarkFilterTitle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            s.pdfDarkFilterSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.pdfDarkFilter,
                        onCheckedChange = onTogglePdfDarkFilter,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Font size controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(s.fontSizeLabel, style = MaterialTheme.typography.titleSmall)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onAdjustFontSize(-1.5f) },
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            "A-",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                    Text(
                        text = "${preferences.fontSizeSp.toInt()} pt",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onAdjustFontSize(1.5f) },
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            "A+",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            // Line spacing controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(s.lineSpacingLabel, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        s.spacingCompact to 1.35f,
                        s.spacingMedium to 1.55f,
                        s.spacingWide to 1.8f
                    ).forEach { (label, mult) ->
                        val selected = kotlin.math.abs(preferences.lineHeightMultiplier - mult) < 0.08f
                        GranularityPill(
                            label = label,
                            selected = selected,
                            onClick = { onSetLineHeight(mult) }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Translator preference summary row
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(onClick = onOpenTranslatorPicker),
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
                        imageVector = Icons.Outlined.Translate,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
