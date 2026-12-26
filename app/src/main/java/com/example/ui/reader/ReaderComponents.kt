package com.example.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.example.ui.components.FoliumIcons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import com.example.data.model.AnnotationEntity
import com.example.data.model.AppLanguage
import com.example.data.model.ReaderPreferences
import com.example.data.model.ReadingTheme
import com.example.data.model.SingleTapZone
import com.example.data.model.TapZoneConfig
import com.example.data.model.TranslatorPreference
import com.example.reader.ActiveTextSelection
import com.example.reader.EpubBlockType
import com.example.reader.SelectionGranularity
import com.example.reader.TextSelectionHelper
import com.example.reader.TranslatorAvailability
import com.example.reader.TranslatorTarget
import com.example.ui.components.FoliumSmoothBottomSheet
import com.example.ui.i18n.LocalFolioStrings
import com.example.ui.library.NotePanelCaptureThumbnail
import com.example.ui.theme.HighlightTone
import com.example.ui.theme.NewsreaderFontFamily
import com.example.ui.theme.ReaderAmoledBg
import com.example.ui.theme.ReaderBlackBg
import com.example.ui.theme.ReaderWhiteBg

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
    onTapAnnotation: ((AnnotationEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var layoutResult by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val isSelectedBlock = activeSelection != null && activeSelection.blockIndex == blockIndex && text.isNotEmpty()
    val blockSelection = if (isSelectedBlock) activeSelection else null
    val selectionBg = MaterialTheme.colorScheme.primary
    val selectionFg = MaterialTheme.colorScheme.onPrimary
    val handleFill = MaterialTheme.colorScheme.primary
    val handleRing = MaterialTheme.colorScheme.background
    val headingAndBodyColor = MaterialTheme.colorScheme.onBackground
    val quoteColor = MaterialTheme.colorScheme.onSurfaceVariant

    val currentSelection by rememberUpdatedState(activeSelection)
    val currentLayout by rememberUpdatedState(layoutResult)
    val currentOnUpdateRange by rememberUpdatedState(onUpdateRange)
    val currentAnnotations by rememberUpdatedState(annotationsInUnit)
    val currentOnTapAnnotation by rememberUpdatedState(onTapAnnotation)

    val annotatedText = remember(text, annotationsInUnit, blockSelection, isDarkMode, selectionBg, selectionFg) {
        buildAnnotatedString {
            append(text)
            annotationsInUnit.forEach { annotation ->
                val snippet = annotation.selectedText
                if (snippet.length >= 2) {
                    val idx = text.indexOf(snippet, ignoreCase = false)
                    if (idx >= 0) {
                        val tone = HighlightTone.resolve(annotation.toneId)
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
            if (blockSelection != null) {
                val safeStart = blockSelection.range.first.coerceIn(0, text.length)
                val safeEnd = (blockSelection.range.last + 1).coerceIn(safeStart, text.length)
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

    val textStyle = remember(blockType, fontSizeSp, lineHeightMultiplier, headingAndBodyColor, quoteColor) {
        when (blockType) {
            EpubBlockType.HEADING -> TextStyle(
                fontFamily = NewsreaderFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = (fontSizeSp + 5f).sp,
                lineHeight = ((fontSizeSp + 5f) * 1.25f).sp,
                color = headingAndBodyColor
            )
            EpubBlockType.QUOTE -> TextStyle(
                fontFamily = NewsreaderFontFamily,
                fontStyle = FontStyle.Italic,
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp * lineHeightMultiplier).sp,
                color = quoteColor
            )
            EpubBlockType.PARAGRAPH -> TextStyle(
                fontFamily = NewsreaderFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp * lineHeightMultiplier).sp,
                color = headingAndBodyColor
            )
        }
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
                                    val matched = if (currentOnTapAnnotation != null) {
                                        currentAnnotations
                                            .filter { it.note.isNotBlank() && it.selectedText.length >= 2 }
                                            .mapNotNull { ann ->
                                                val idx = text.indexOf(ann.selectedText, ignoreCase = false)
                                                if (idx >= 0 && offset in idx until (idx + ann.selectedText.length)) {
                                                    ann to ann.selectedText.length
                                                } else null
                                            }
                                            .minByOrNull { it.second }
                                            ?.first
                                    } else null
                                    if (matched != null) {
                                        currentOnTapAnnotation?.invoke(matched)
                                    } else {
                                        onTapWord(offset)
                                    }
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
    onShrinkLeft: () -> Unit,
    onShrinkRight: () -> Unit,
    onExpandRight: () -> Unit,
    onTranslate: (TranslatorTarget) -> Unit,
    onHighlight: (String) -> Unit,
    onAnnotate: () -> Unit,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
    onPasteTranslation: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val s = LocalFolioStrings.current
    var showHighlightPalette by remember(selection.selectedText) { mutableStateOf(false) }
    var showCustomColorPicker by remember { mutableStateOf(false) }
    val canExpandLeft = remember(selection.fullBlockText, selection.range) {
        TextSelectionHelper.canExpandLeft(selection.fullBlockText, selection.range)
    }
    val canShrinkLeft = remember(selection.fullBlockText, selection.range) {
        TextSelectionHelper.canShrinkLeft(selection.fullBlockText, selection.range)
    }
    val canShrinkRight = remember(selection.fullBlockText, selection.range) {
        TextSelectionHelper.canShrinkRight(selection.fullBlockText, selection.range)
    }
    val canExpandRight = remember(selection.fullBlockText, selection.range) {
        TextSelectionHelper.canExpandRight(selection.fullBlockText, selection.range)
    }
    val wordCount = remember(selection.selectedText) { selection.wordCount }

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
            // Selected text header + word count badge + close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "«${selection.selectedText}»",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (wordCount > 0) {
                        Text(
                            text = s.selectionWordCount(wordCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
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

            // Granularity switcher + symmetrical Start/End edge adjusters
            if (selection.blockIndex >= 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Start edge: + adds previous word, - drops first word
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = s.selectionStartLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SelectionStepButton(
                                    icon = FoliumIcons.Add,
                                    contentDescription = s.expandStartDesc,
                                    enabled = canExpandLeft,
                                    onClick = onExpandLeft,
                                    modifier = Modifier.testTag("expand_left_button")
                                )
                                SelectionStepButton(
                                    icon = FoliumIcons.Remove,
                                    contentDescription = s.shrinkStartDesc,
                                    enabled = canShrinkLeft,
                                    onClick = onShrinkLeft,
                                    modifier = Modifier.testTag("shrink_left_button")
                                )
                            }
                        }

                        VerticalDivider(
                            modifier = Modifier
                                .height(28.dp)
                                .padding(horizontal = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        // End edge: - drops last word, + adds next word
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SelectionStepButton(
                                    icon = FoliumIcons.Remove,
                                    contentDescription = s.shrinkEndDesc,
                                    enabled = canShrinkRight,
                                    onClick = onShrinkRight,
                                    modifier = Modifier.testTag("shrink_right_button")
                                )
                                SelectionStepButton(
                                    icon = FoliumIcons.Add,
                                    contentDescription = s.expandEndDesc,
                                    enabled = canExpandRight,
                                    onClick = onExpandRight,
                                    modifier = Modifier.testTag("expand_right_button")
                                )
                            }
                            Text(
                                text = s.selectionEndLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                        }
                    }
                }
            }

            // Inline highlight color picker (6 default matte colors + 1 custom color button)
            AnimatedVisibility(
                visible = showHighlightPalette,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("highlight_palette_bar"),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    HighlightColorSwatchRow(
                        selectedToneId = "",
                        onSelectTone = { toneId ->
                            showHighlightPalette = false
                            onHighlight(toneId)
                        },
                        onOpenCustomPicker = { showCustomColorPicker = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Translator + Highlight + Annotate + Copy actions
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
                            icon = FoliumIcons.Translate,
                            onClick = { onTranslate(TranslatorTarget.DEEPL) },
                            modifier = Modifier.testTag("translate_deepl_button")
                        )
                        DockPrimaryButton(
                            label = s.googleTranslateName,
                            icon = FoliumIcons.Translate,
                            onClick = { onTranslate(TranslatorTarget.GOOGLE_TRANSLATE) },
                            modifier = Modifier.testTag("translate_google_button")
                        )
                    }
                    TranslatorPreference.DEEPL -> {
                        DockPrimaryButton(
                            label = s.translateWithDeepL,
                            icon = FoliumIcons.Translate,
                            onClick = { onTranslate(TranslatorTarget.DEEPL) },
                            modifier = Modifier.testTag("translate_deepl_button")
                        )
                        DockSecondaryButton(
                            label = "Google",
                            icon = FoliumIcons.Translate,
                            onClick = { onTranslate(TranslatorTarget.GOOGLE_TRANSLATE) },
                            modifier = Modifier.testTag("translate_google_button")
                        )
                    }
                    TranslatorPreference.GOOGLE_TRANSLATE -> {
                        DockPrimaryButton(
                            label = s.googleTranslateName,
                            icon = FoliumIcons.Translate,
                            onClick = { onTranslate(TranslatorTarget.GOOGLE_TRANSLATE) },
                            modifier = Modifier.testTag("translate_google_button")
                        )
                        DockSecondaryButton(
                            label = "DeepL",
                            icon = FoliumIcons.Translate,
                            onClick = { onTranslate(TranslatorTarget.DEEPL) },
                            modifier = Modifier.testTag("translate_deepl_button")
                        )
                    }
                }

                if (onPasteTranslation != null) {
                    DockPrimaryButton(
                        label = s.pasteTranslationAction,
                        icon = FoliumIcons.ContentCopy,
                        onClick = onPasteTranslation,
                        modifier = Modifier.testTag("paste_translation_button")
                    )
                }

                DockSecondaryButton(
                    label = s.highlight,
                    icon = FoliumIcons.Highlighter,
                    onClick = { showHighlightPalette = !showHighlightPalette },
                    modifier = Modifier.testTag("highlight_selection_button")
                )

                DockSecondaryButton(
                    label = s.annotate,
                    icon = FoliumIcons.EditNote,
                    onClick = onAnnotate,
                    modifier = Modifier.testTag("annotate_selection_button")
                )

                DockSecondaryButton(
                    label = s.copy,
                    icon = FoliumIcons.ContentCopy,
                    onClick = onCopy,
                    modifier = Modifier.testTag("copy_selection_button")
                )
            }
        }
    }

    if (showCustomColorPicker) {
        CustomColorPickerDialog(
            initialColor = HighlightTone.SAND.swatch,
            previewText = selection.selectedText.ifBlank { s.highlight },
            onConfirm = { pickedColor ->
                showCustomColorPicker = false
                showHighlightPalette = false
                onHighlight(HighlightTone.customIdFor(pickedColor))
            },
            onDismiss = { showCustomColorPicker = false }
        )
    }
}

@Composable
private fun SelectionStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.32f),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.size(30.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(15.dp)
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

@Composable
fun AnnotationEditorSheet(
    visible: Boolean,
    initialQuote: String,
    existingAnnotation: AnnotationEntity?,
    onSave: (quote: String, note: String, toneId: String) -> Unit,
    onDelete: ((Long) -> Unit)?,
    onDismiss: () -> Unit,
    initialNote: String = ""
) {
    val s = LocalFolioStrings.current
    var quoteText by remember { mutableStateOf(existingAnnotation?.selectedText ?: initialQuote) }
    var noteText by remember { mutableStateOf(existingAnnotation?.note ?: initialNote) }
    var selectedToneId by remember { mutableStateOf(existingAnnotation?.toneId ?: HighlightTone.SAND.id) }
    var showCustomColorPicker by remember { mutableStateOf(false) }

    LaunchedEffect(visible, initialQuote, initialNote, existingAnnotation) {
        if (visible) {
            quoteText = existingAnnotation?.selectedText ?: initialQuote
            noteText = existingAnnotation?.note ?: initialNote
            selectedToneId = existingAnnotation?.toneId ?: HighlightTone.SAND.id
            showCustomColorPicker = false
        }
    }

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
                HighlightColorSwatchRow(
                    selectedToneId = selectedToneId,
                    onSelectTone = { selectedToneId = it },
                    onOpenCustomPicker = { showCustomColorPicker = true },
                    modifier = Modifier.fillMaxWidth()
                )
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
                            imageVector = FoliumIcons.DeleteOutline,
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

    if (showCustomColorPicker) {
        val currentCustom = HighlightTone.parseCustomColor(selectedToneId) ?: HighlightTone.SAND.swatch
        CustomColorPickerDialog(
            initialColor = currentCustom,
            previewText = quoteText.ifBlank { s.highlightToneLabel },
            onConfirm = { pickedColor ->
                selectedToneId = HighlightTone.customIdFor(pickedColor)
                showCustomColorPicker = false
            },
            onDismiss = { showCustomColorPicker = false }
        )
    }
}

@Composable
internal fun HighlightColorSwatchRow(
    selectedToneId: String,
    onSelectTone: (String) -> Unit,
    onOpenCustomPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalFolioStrings.current
    val customColor = remember(selectedToneId) { HighlightTone.parseCustomColor(selectedToneId) }
    val isCustomSelected = customColor != null

    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HighlightTone.entries.forEach { tone ->
            val isSelected = tone.id == selectedToneId
            val checkTint = if (tone.swatch.luminance() > 0.55f) Color(0xFF141414) else Color(0xFFF5F3EE)
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable { onSelectTone(tone.id) }
                    .testTag("highlight_swatch_${tone.id}"),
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
                            modifier = Modifier.size(16.dp),
                            tint = checkTint
                        )
                    }
                } else {
                    Box(modifier = Modifier.semantics { contentDescription = tone.label })
                }
            }
        }

        // Custom color swatch (7th button: opens HSV picker)
        val rainbowBrush = remember {
            Brush.sweepGradient(
                listOf(
                    Color(0xFFD95B5B),
                    Color(0xFFD9B25B),
                    Color(0xFF6BA871),
                    Color(0xFF5B99C4),
                    Color(0xFF8B6EC4),
                    Color(0xFFD95BA6),
                    Color(0xFFD95B5B)
                )
            )
        }
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    if (customColor != null) {
                        Brush.linearGradient(listOf(customColor, customColor))
                    } else {
                        rainbowBrush
                    }
                )
                .border(
                    width = if (isCustomSelected) 2.5.dp else 1.dp,
                    color = if (isCustomSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = CircleShape
                )
                .clickable(onClick = onOpenCustomPicker)
                .semantics { contentDescription = s.customColorLabel }
                .testTag("highlight_custom_color_button"),
            contentAlignment = Alignment.Center
        ) {
            if (isCustomSelected && customColor != null) {
                val checkTint = if (customColor.luminance() > 0.55f) Color(0xFF141414) else Color(0xFFF5F3EE)
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = checkTint
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FoliumIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
internal fun CustomColorPickerDialog(
    initialColor: Color,
    previewText: String,
    onConfirm: (Color) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalFolioStrings.current
    val initialHsv = remember(initialColor) {
        val out = FloatArray(3)
        val argb = android.graphics.Color.rgb(
            (initialColor.red.coerceIn(0f, 1f) * 255f + 0.5f).toInt(),
            (initialColor.green.coerceIn(0f, 1f) * 255f + 0.5f).toInt(),
            (initialColor.blue.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        )
        android.graphics.Color.colorToHSV(argb, out)
        out
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0.20f, 1f)) }
    var brightness by remember { mutableFloatStateOf(initialHsv[2].coerceIn(0.25f, 1f)) }

    val selectedColor = remember(hue, saturation, brightness) {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, brightness)))
    }
    val hexCode = remember(selectedColor) {
        HighlightTone.customIdFor(selectedColor).removePrefix(HighlightTone.CUSTOM_PREFIX)
    }
    val isDarkBg = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val previewHighlight = remember(selectedColor, isDarkBg) {
        selectedColor.copy(alpha = if (isDarkBg) 0.34f else 0.38f)
    }
    val hueSpectrum = remember {
        Brush.horizontalGradient(
            listOf(
                Color(0xFFE53935),
                Color(0xFFFDD835),
                Color(0xFF43A047),
                Color(0xFF00ACC1),
                Color(0xFF1E88E5),
                Color(0xFF8E24AA),
                Color(0xFFE53935)
            )
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                text = s.customColorPickerTitle,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Live highlight preview
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(selectedColor)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = buildAnnotatedString {
                                    append(previewText)
                                    addStyle(
                                        SpanStyle(
                                            background = previewHighlight,
                                            textDecoration = TextDecoration.Underline
                                        ),
                                        0,
                                        previewText.length
                                    )
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = hexCode,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Hue slider with rainbow track
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = s.hueLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp)
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(hueSpectrum)
                        )
                        Slider(
                            value = hue,
                            onValueChange = { hue = it },
                            valueRange = 0f..360f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.85f, 0.90f))),
                                activeTrackColor = Color.Transparent,
                                inactiveTrackColor = Color.Transparent
                            ),
                            modifier = Modifier.testTag("custom_color_hue_slider")
                        )
                    }
                }

                // Saturation slider
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = s.saturationLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = saturation,
                        onValueChange = { saturation = it },
                        valueRange = 0.20f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = selectedColor,
                            activeTrackColor = selectedColor,
                            inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.testTag("custom_color_saturation_slider")
                    )
                }

                // Brightness slider
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = s.brightnessLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = brightness,
                        onValueChange = { brightness = it },
                        valueRange = 0.25f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = selectedColor,
                            activeTrackColor = selectedColor,
                            inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.testTag("custom_color_brightness_slider")
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(s.cancel)
            }
        },
        confirmButton = {
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onConfirm(selectedColor) }
                    .testTag("custom_color_apply_button"),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Text(
                    text = s.applyColor,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    )
}

@Composable
fun AnnotationsListSheet(
    visible: Boolean,
    annotations: List<AnnotationEntity>,
    onJumpToAnnotation: (AnnotationEntity) -> Unit,
    onEditAnnotation: (AnnotationEntity) -> Unit,
    onDeleteAnnotation: (Long) -> Unit,
    onExportAnnotations: () -> Unit,
    onAddPageNote: () -> Unit,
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
                        imageVector = FoliumIcons.BookmarkBorder,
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
                        val tone = HighlightTone.resolve(item.toneId)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onJumpToAnnotation(item) },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(5.dp)
                                        .fillMaxHeight()
                                        .background(tone.swatch)
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                                    imageVector = FoliumIcons.EditNote,
                                                    contentDescription = s.editAnnotationTitle,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(onClick = { onDeleteAnnotation(item.id) }) {
                                                Icon(
                                                    imageVector = FoliumIcons.DeleteOutline,
                                                    contentDescription = s.delete,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (!item.imagePath.isNullOrBlank()) {
                                        NotePanelCaptureThumbnail(
                                            imagePath = item.imagePath,
                                            maxHeight = 140.dp
                                        )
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

@Composable
fun TocSheet(
    visible: Boolean,
    title: String,
    items: List<String>,
    currentIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    FoliumSmoothBottomSheet(
        visible = visible,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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

@Composable
private fun ReadingThemeSelector(
    currentTheme: ReadingTheme,
    onSelectTheme: (ReadingTheme) -> Unit,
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
            ReadingTheme.entries.forEach { theme ->
                val isSelected = theme == currentTheme
                val swatch = when (theme) {
                    ReadingTheme.WHITE -> ReaderWhiteBg
                    ReadingTheme.BLACK -> ReaderBlackBg
                    ReadingTheme.AMOLED -> ReaderAmoledBg
                }
                val swatchBorder = when (theme) {
                    ReadingTheme.WHITE -> Color(0xFFCCCCCC)
                    ReadingTheme.BLACK -> Color(0xFF4F4D47)
                    ReadingTheme.AMOLED -> Color(0xFF555555)
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("reading_theme_option_${theme.id}")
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
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(1.dp, swatchBorder, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = s.readingThemeName(theme),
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
fun ReaderSettingsSheet(
    visible: Boolean,
    preferences: ReaderPreferences,
    isPdf: Boolean,
    isCbz: Boolean,
    isFavorite: Boolean,
    availability: TranslatorAvailability,
    onToggleFavorite: () -> Unit,
    onSelectReadingTheme: (ReadingTheme) -> Unit,
    onTogglePdfDarkFilter: (Boolean) -> Unit,
    onToggleTapTurnPages: (Boolean) -> Unit,
    onTransparencyChange: (Float) -> Unit,
    onShowTapZonesGuide: () -> Unit,
    onAdjustFontSize: (Float) -> Unit,
    onSetLineHeight: (Float) -> Unit,
    onOpenTranslatorPicker: () -> Unit,
    onToggleShowReaderOcrButton: (Boolean) -> Unit,
    isExternalUnsaved: Boolean = false,
    onOpenSaveExternal: () -> Unit = {},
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.readingSettingsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isExternalUnsaved) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("reader_settings_save_external_button")
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(onClick = onOpenSaveExternal),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = FoliumIcons.CreateNewFolder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = s.externalSaveButton,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            if (!isCbz) {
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
            }

            // Default translator summary row
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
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
                        imageVector = FoliumIcons.Translate,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Reading theme: White / Black / AMOLED
            ReadingThemeSelector(
                currentTheme = preferences.readingTheme,
                onSelectTheme = onSelectReadingTheme
            )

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

            if (isPdf || isCbz) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                        modifier = Modifier.testTag("reader_ocr_toggle_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            if (!isExternalUnsaved) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Favorite book card row
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("reader_favorite_pill")
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClick = onToggleFavorite),
                    shape = MaterialTheme.shapes.medium,
                    color = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = if (isFavorite) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(
                        1.dp,
                        if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isFavorite) s.bookInFavorites else s.addBookToFavorites,
                                style = MaterialTheme.typography.titleSmall
                            )
                            if (isFavorite) {
                                Text(
                                    text = s.removeFromFavorites,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Reading gestures at the end
            com.example.ui.components.MatteGesturesSection(
                tapTurnPagesEnabled = preferences.tapTurnPagesEnabled,
                transparencyPercent = preferences.tapZoneConfig.transparencyPercent,
                onToggleTapTurnPages = onToggleTapTurnPages,
                onTransparencyChange = onTransparencyChange,
                onShowTapZonesHint = onShowTapZonesGuide
            )
        }
    }
}

private enum class TapZoneTarget {
    PREV,
    NEXT
}

private enum class TapZoneEditScope {
    BOTH,
    SEPARATE
}

@Composable
fun CustomTapZoneOverlay(
    config: TapZoneConfig,
    canGoPrev: Boolean,
    canGoNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalFolioStrings.current
    val safe = remember(config) { config.clamped() }
    val opacity = remember(safe.transparencyPercent) {
        ((100f - safe.transparencyPercent) / 100f).coerceIn(0f, 1f)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        listOf(
            Triple(safe.prevZone, canGoPrev to onPrev, "tap_zone_prev" to s.prevPage),
            Triple(safe.nextZone, canGoNext to onNext, "tap_zone_next" to s.nextPage)
        ).forEachIndexed { idx, (zone, navAction, meta) ->
            val (enabled, onTap) = navAction
            val (tag, semanticsLabel) = meta
            val isPrev = idx == 0
            val wDp = (maxWidth * zone.widthFraction).coerceAtLeast(24.dp)
            val hDp = (maxHeight * zone.heightFraction).coerceAtLeast(36.dp)
            val xDp = if (isPrev) maxWidth * zone.xFraction else -(maxWidth * zone.rightEdgeInset)
            val yDp = maxHeight * zone.yFraction

            val isInvisible = opacity <= 0.02f
            val bgColor = if (isInvisible) {
                Color.Transparent
            } else {
                MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.42f * opacity)
            }
            val borderStroke = if (isInvisible) {
                null
            } else {
                BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f * opacity))
            }

            Surface(
                modifier = Modifier
                    .align(if (isPrev) Alignment.TopStart else Alignment.TopEnd)
                    .offset(x = xDp, y = yDp)
                    .size(width = wDp, height = hDp)
                    .clip(CircleShape)
                    .testTag(tag)
                    .semantics { contentDescription = semanticsLabel }
                    .clickable(
                        interactionSource = remember(tag) { MutableInteractionSource() },
                        indication = if (enabled) LocalIndication.current else null,
                        onClick = { if (enabled) onTap() }
                    ),
                shape = CircleShape,
                color = bgColor,
                border = borderStroke
            ) {
                if (!isInvisible && wDp >= 26.dp && hDp >= 32.dp) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (idx == 0) {
                                Icons.AutoMirrored.Outlined.KeyboardArrowLeft
                            } else {
                                Icons.AutoMirrored.Outlined.KeyboardArrowRight
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f * opacity)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TapZoneEditorOverlay(
    initialConfig: TapZoneConfig,
    onConfirm: (TapZoneConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalFolioStrings.current
    val density = LocalDensity.current
    var draft by remember(initialConfig) { mutableStateOf(initialConfig.clamped().mirrored()) }
    var editScope by remember { mutableStateOf(TapZoneEditScope.BOTH) }
    var activeTarget by remember { mutableStateOf(TapZoneTarget.NEXT) }
    val currentDraft by rememberUpdatedState(draft)
    val currentScope by rememberUpdatedState(editScope)

    val opacity = ((100f - draft.transparencyPercent) / 100f).coerceIn(0f, 1f)
    val activeZone = if (editScope == TapZoneEditScope.BOTH || activeTarget == TapZoneTarget.NEXT) {
        draft.nextZone
    } else {
        draft.prevZone
    }

    val heightSliderRange = 0.12f..0.92f
    val widthSliderRange = 0.05f..0.32f
    val heightPercent = (activeZone.heightFraction * 100f).roundToInt()
    val widthPercent = (activeZone.widthFraction * 100f).roundToInt()

    val updateZonesSize: (Float?, Float?) -> Unit = { newWidth, newHeight ->
        val d = currentDraft
        if (currentScope == TapZoneEditScope.BOTH) {
            val w = (newWidth ?: d.prevZone.widthFraction).coerceIn(widthSliderRange)
            val h = (newHeight ?: d.prevZone.heightFraction).coerceIn(heightSliderRange)
            val centerY = d.prevZone.yFraction + d.prevZone.heightFraction * 0.5f
            val sharedY = centerY - h * 0.5f
            draft = d.mirrored(
                widthFraction = w,
                heightFraction = h,
                yFraction = sharedY,
                edgeInset = d.prevZone.xFraction
            )
        } else {
            val targetZone = if (activeTarget == TapZoneTarget.PREV) d.prevZone else d.nextZone
            val w = (newWidth ?: targetZone.widthFraction).coerceIn(widthSliderRange)
            val h = (newHeight ?: targetZone.heightFraction).coerceIn(heightSliderRange)
            val centerY = targetZone.yFraction + targetZone.heightFraction * 0.5f
            val centerX = targetZone.xFraction + targetZone.widthFraction * 0.5f
            val updated = targetZone.copy(
                xFraction = centerX - w * 0.5f,
                yFraction = centerY - h * 0.5f,
                widthFraction = w,
                heightFraction = h
            )
            draft = (if (activeTarget == TapZoneTarget.PREV) {
                d.copy(prevZone = updated)
            } else {
                d.copy(nextZone = updated)
            }).clamped()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.50f))
            .testTag("tap_zones_guide_overlay")
    ) {
        val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val containerHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        // Render clean Pill bars without corner handles
        listOf(
            TapZoneTarget.PREV to draft.prevZone,
            TapZoneTarget.NEXT to draft.nextZone
        ).forEach { (target, zone) ->
            val isPrev = target == TapZoneTarget.PREV
            val isSelected = editScope == TapZoneEditScope.BOTH || target == activeTarget
            val wDp = (maxWidth * zone.widthFraction).coerceAtLeast(24.dp)
            val hDp = (maxHeight * zone.heightFraction).coerceAtLeast(36.dp)
            val xDp = if (isPrev) maxWidth * zone.xFraction else -(maxWidth * zone.rightEdgeInset)
            val yDp = maxHeight * zone.yFraction
            val previewFillAlpha = (0.14f + 0.70f * opacity).coerceIn(0.14f, 0.86f)
            val labelText = if (isPrev) s.tapZonePrevLabel else s.tapZoneNextLabel

            Surface(
                modifier = Modifier
                    .align(if (isPrev) Alignment.TopStart else Alignment.TopEnd)
                    .zIndex(if (isSelected) 2f else 1f)
                    .offset(x = xDp, y = yDp)
                    .size(width = wDp, height = hDp)
                    .clip(CircleShape)
                    .testTag(if (isPrev) "editable_tap_zone_prev" else "editable_tap_zone_next")
                    .clickable {
                        if (editScope == TapZoneEditScope.SEPARATE) {
                            activeTarget = target
                        }
                    }
                    .pointerInput(target, containerWidthPx, containerHeightPx) {
                        detectDragGestures(
                            onDragStart = {
                                if (currentScope == TapZoneEditScope.SEPARATE) {
                                    activeTarget = target
                                }
                            },
                            onDrag = { change, drag ->
                                change.consume()
                                val d = currentDraft
                                val dx = drag.x / containerWidthPx
                                val dy = drag.y / containerHeightPx
                                if (currentScope == TapZoneEditScope.BOTH) {
                                    val newEdge = if (isPrev) {
                                        d.prevZone.xFraction + dx
                                    } else {
                                        d.nextZone.rightEdgeInset - dx
                                    }
                                    val sharedY = d.prevZone.yFraction + dy
                                    draft = d.mirrored(
                                        widthFraction = d.prevZone.widthFraction,
                                        heightFraction = d.prevZone.heightFraction,
                                        yFraction = sharedY,
                                        edgeInset = newEdge
                                    )
                                } else {
                                    val z = if (target == TapZoneTarget.PREV) d.prevZone else d.nextZone
                                    val updated = z.copy(
                                        xFraction = z.xFraction + dx,
                                        yFraction = z.yFraction + dy
                                    )
                                    draft = (if (target == TapZoneTarget.PREV) {
                                        d.copy(prevZone = updated)
                                    } else {
                                        d.copy(nextZone = updated)
                                    }).clamped()
                                }
                            }
                        )
                    },
                shape = CircleShape,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = previewFillAlpha)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer.copy(alpha = (previewFillAlpha * 0.8f).coerceAtLeast(0.10f))
                },
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.2.dp,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    }
                )
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (target == TapZoneTarget.PREV) {
                            Icons.AutoMirrored.Outlined.KeyboardArrowLeft
                        } else {
                            Icons.AutoMirrored.Outlined.KeyboardArrowRight
                        },
                        contentDescription = labelText,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Centered compact control panel (leaves both edge pills free to drag)
        Surface(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .widthIn(max = 310.dp)
                .zIndex(3f),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = FoliumIcons.TouchApp,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = s.tapZonesGuideTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    text = s.tapZonesGuideSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Scope toggle: Both sides first, then Separate
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        TapZoneEditScope.BOTH to s.tapZoneBothLabel,
                        TapZoneEditScope.SEPARATE to s.tapZoneSeparateLabel
                    ).forEach { (scope, label) ->
                        val selected = scope == editScope
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("editor_scope_${scope.name.lowercase()}")
                                .clip(CircleShape)
                                .clickable {
                                    if (scope == TapZoneEditScope.BOTH && editScope != TapZoneEditScope.BOTH) {
                                        draft = currentDraft.mirrored()
                                    }
                                    editScope = scope
                                },
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Side selector visible only when customizing separately
                androidx.compose.animation.AnimatedVisibility(
                    visible = editScope == TapZoneEditScope.SEPARATE
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            TapZoneTarget.PREV to s.tapZonePrevLabel,
                            TapZoneTarget.NEXT to s.tapZoneNextLabel
                        ).forEach { (target, label) ->
                            val selected = target == activeTarget
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("editor_select_${target.name.lowercase()}")
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable { activeTarget = target },
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Length (height) slider
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Text(
                        text = s.tapZoneHeightLabel(heightPercent),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Slider(
                        value = activeZone.heightFraction.coerceIn(heightSliderRange),
                        onValueChange = { h -> updateZonesSize(null, h) },
                        valueRange = heightSliderRange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_tap_zone_height_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )
                }

                // Width slider
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Text(
                        text = s.tapZoneWidthLabel(widthPercent),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Slider(
                        value = activeZone.widthFraction.coerceIn(widthSliderRange),
                        onValueChange = { w -> updateZonesSize(w, null) },
                        valueRange = widthSliderRange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_tap_zone_width_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )
                }

                // Transparency slider underneath size controls
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Text(
                        text = s.tapZoneTransparencyLabel(draft.transparencyPercent.roundToInt()),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Slider(
                        value = draft.transparencyPercent.coerceIn(0f, 100f),
                        onValueChange = { pct ->
                            draft = draft.copy(transparencyPercent = pct.coerceIn(0f, 100f))
                        },
                        valueRange = 0f..100f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_tap_zone_transparency_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { draft = TapZoneConfig() },
                        modifier = Modifier.testTag("reset_tap_zone_button")
                    ) {
                        Text(s.tapZoneResetLabel)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dismiss_tap_zones_guide_button")
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onConfirm(currentDraft) },
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Text(
                            text = s.tapZonesGuideDismiss,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SelectionAdjustGuideDialog(
    onDismiss: (dontRemindAgain: Boolean) -> Unit
) {
    val s = LocalFolioStrings.current
    var dontRemindAgain by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { onDismiss(dontRemindAgain) },
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.large,
        title = {
            Text(
                text = s.selectionGuideTitle,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = s.selectionGuideSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SelectionGuideRow(
                            label = s.selectionStartLabel,
                            icon = FoliumIcons.Add,
                            description = s.selectionGuideStartPlus
                        )
                        SelectionGuideRow(
                            label = s.selectionStartLabel,
                            icon = FoliumIcons.Remove,
                            description = s.selectionGuideStartMinus
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SelectionGuideRow(
                            label = s.selectionEndLabel,
                            icon = FoliumIcons.Remove,
                            description = s.selectionGuideEndMinus
                        )
                        SelectionGuideRow(
                            label = s.selectionEndLabel,
                            icon = FoliumIcons.Add,
                            description = s.selectionGuideEndPlus
                        )
                    }
                }

                Text(
                    text = s.selectionGuideDisabledNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(MaterialTheme.shapes.small)
                        .clickable { dontRemindAgain = !dontRemindAgain }
                        .testTag("selection_guide_dont_remind_checkbox"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = dontRemindAgain,
                        onCheckedChange = { dontRemindAgain = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = MaterialTheme.colorScheme.primary,
                            checkmarkColor = MaterialTheme.colorScheme.onPrimary,
                            uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    Text(
                        text = s.selectionGuideDontRemind,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onDismiss(dontRemindAgain) }
                    .testTag("selection_guide_got_it_button"),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Text(
                    text = s.selectionGuideGotIt,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    )
}

@Composable
private fun SelectionGuideRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.widthIn(min = 76.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                modifier = Modifier.size(22.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun TranslateSaveTipDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalFolioStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.large,
        title = {
            Text(
                text = s.translateSaveTipTitle,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = s.translateSaveTipBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = s.translateSaveTipGuideHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(s.cancel)
            }
        },
        confirmButton = {
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(MaterialTheme.shapes.small)
                    .clickable(onClick = onConfirm)
                    .testTag("translate_save_tip_confirm_button"),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Text(
                    text = s.translateSaveTipConfirm,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    )
}

@Composable
fun PendingTranslationSaveBanner(
    quote: String,
    translatedText: String,
    onSave: (toneId: String) -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalFolioStrings.current
    var selectedToneId by remember { mutableStateOf(HighlightTone.SKY.id) }
    var showCustomColorPicker by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pending_translation_banner"),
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = FoliumIcons.Translate,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = s.detectedTranslationTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("pending_translation_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = s.close,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "«$quote»",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = translatedText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            HighlightColorSwatchRow(
                selectedToneId = selectedToneId,
                onSelectTone = { selectedToneId = it },
                onOpenCustomPicker = { showCustomColorPicker = true },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("pending_translation_edit_button")
                ) {
                    Text(s.editAction)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(MaterialTheme.shapes.small)
                        .clickable { onSave(selectedToneId) }
                        .testTag("pending_translation_save_button"),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text(
                        text = s.saveTranslationAction,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }

    if (showCustomColorPicker) {
        val currentCustom = HighlightTone.parseCustomColor(selectedToneId) ?: HighlightTone.SKY.swatch
        CustomColorPickerDialog(
            initialColor = currentCustom,
            previewText = quote.ifBlank { s.detectedTranslationTitle },
            onConfirm = { pickedColor ->
                selectedToneId = HighlightTone.customIdFor(pickedColor)
                showCustomColorPicker = false
            },
            onDismiss = { showCustomColorPicker = false }
        )
    }
}

@Composable
fun SavedAnnotationPopupDialog(
    annotation: AnnotationEntity,
    isDarkMode: Boolean,
    onCopyNote: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalFolioStrings.current
    val tone = remember(annotation.toneId) { HighlightTone.resolve(annotation.toneId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.large,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(tone.swatch)
                )
                Text(
                    text = s.savedNotePopupTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = annotation.unitLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (annotation.selectedText.isNotBlank()) {
                    Text(
                        text = buildAnnotatedString {
                            append(annotation.selectedText)
                            addStyle(
                                SpanStyle(
                                    background = if (isDarkMode) tone.darkTint else tone.lightTint
                                ),
                                0,
                                annotation.selectedText.length
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = annotation.note,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onCopyNote,
                    modifier = Modifier.testTag("saved_popup_copy_button")
                ) {
                    Text(s.copy)
                }
                TextButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("saved_popup_edit_button")
                ) {
                    Text(s.editAction)
                }
            }
        },
        confirmButton = {
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(MaterialTheme.shapes.small)
                    .clickable(onClick = onDismiss)
                    .testTag("saved_popup_close_button"),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Text(
                    text = s.close,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    )
}


