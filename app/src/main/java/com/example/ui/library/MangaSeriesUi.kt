package com.example.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.model.BookEntity
import com.example.data.model.DocumentFormat
import com.example.data.model.LibrarySection
import com.example.ui.components.FoliumIcons
import com.example.ui.components.MatteFormatBadge
import com.example.ui.i18n.LocalFolioStrings

/**
 * Renders a manga series cover stack where volume 2 (and volume 3 if available)
 * peek cleanly behind volume 1 using straight parallel offsets (zero rotation stair-stepping).
 */
@Composable
private fun StackedMangaCovers(
    coverPaths: List<String>,
    totalVolumes: Int,
    title: String,
    formatLabel: String,
    frontWidth: Dp,
    frontHeight: Dp,
    peekStepX: Dp,
    peekStepY: Dp,
    modifier: Modifier = Modifier,
    maxDimPx: Int = 440
) {
    val firstCover = coverPaths.getOrNull(0)
    val secondCover = coverPaths.getOrNull(1)
    val thirdCover = coverPaths.getOrNull(2)
    val hasSecond = totalVolumes >= 2
    val hasThird = totalVolumes >= 3
    val extraLayers = (totalVolumes - 1).coerceIn(0, 2)
    val totalWidth = frontWidth + peekStepX * extraLayers
    val totalHeight = frontHeight + peekStepY * extraLayers

    Box(
        modifier = modifier.size(width = totalWidth, height = totalHeight)
    ) {
        if (hasThird) {
            val layer3Height = (frontHeight - 4.dp).coerceAtLeast(1.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = peekStepX * 2, bottom = peekStepY * 2)
                    .size(width = frontWidth, height = layer3Height)
                    .clip(MaterialTheme.shapes.small)
                    .zIndex(0f)
            ) {
                if (thirdCover != null) {
                    BookCoverThumbnail(
                        coverPath = thirdCover,
                        title = title,
                        formatLabel = formatLabel,
                        maxDimPx = maxDimPx,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {}
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.24f))
                )
            }
        }

        if (hasSecond) {
            val layer2Height = (frontHeight - 2.dp).coerceAtLeast(1.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = peekStepX, bottom = peekStepY)
                    .size(width = frontWidth, height = layer2Height)
                    .clip(MaterialTheme.shapes.small)
                    .zIndex(1f)
            ) {
                if (secondCover != null) {
                    BookCoverThumbnail(
                        coverPath = secondCover,
                        title = title,
                        formatLabel = formatLabel,
                        maxDimPx = maxDimPx,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {}
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.14f))
                )
            }
        }

        BookCoverThumbnail(
            coverPath = firstCover,
            title = title,
            formatLabel = formatLabel,
            maxDimPx = maxDimPx,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(width = frontWidth, height = frontHeight)
                .zIndex(2f)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MatteSeriesListCard(
    group: MangaSeriesGroup,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit = {},
    onRenameSeries: () -> Unit = {},
    onChangeCover: () -> Unit = {}
) {
    val s = LocalFolioStrings.current
    var menuExpanded by remember { mutableStateOf(false) }
    val progressFraction = if (group.items.isNotEmpty()) {
        group.completedCount.toFloat() / group.items.size.toFloat()
    } else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("series_card_${group.key}")
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true }
            ),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 136.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(136.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )

            Spacer(modifier = Modifier.width(12.dp))

            // Stacked real manga volume covers peeking behind volume 1
            StackedMangaCovers(
                coverPaths = group.stackedCoverPaths,
                totalVolumes = group.items.size,
                title = group.title,
                formatLabel = s.filterCbz.uppercase(),
                frontWidth = 68.dp,
                frontHeight = 102.dp,
                peekStepX = 6.dp,
                peekStepY = 4.dp,
                maxDimPx = 300
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MatteFormatBadge(label = s.filterCbz.uppercase())
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = s.seriesChapterCount(group.items.size),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (group.totalAnnotations > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = FoliumIcons.BookmarkBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${group.totalAnnotations}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.testTag("favorite_series_${group.key}")
                        ) {
                            Icon(
                                imageVector = if (group.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (group.isFavorite) s.removeFromFavorites else s.addToFavorites,
                                modifier = Modifier.size(19.dp),
                                tint = if (group.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.testTag("series_menu_${group.key}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = "${s.moreActions} ${group.title}",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            SeriesOptionsMenu(
                                expanded = menuExpanded,
                                seriesKey = group.key,
                                isFavorite = group.isFavorite,
                                onDismiss = { menuExpanded = false },
                                onToggleFavorite = {
                                    menuExpanded = false
                                    onToggleFavorite()
                                },
                                onRenameSeries = {
                                    menuExpanded = false
                                    onRenameSeries()
                                },
                                onChangeCover = {
                                    menuExpanded = false
                                    onChangeCover()
                                }
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = group.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = group.nextToRead.chapterLabel,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant
                    )
                    Text(
                        text = s.seriesProgress(group.completedCount, group.items.size),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier
                    .padding(end = 10.dp)
                    .size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MatteSeriesGridCard(
    group: MangaSeriesGroup,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit = {},
    onRenameSeries: () -> Unit = {},
    onChangeCover: () -> Unit = {}
) {
    val s = LocalFolioStrings.current
    var menuExpanded by remember { mutableStateOf(false) }
    val progressFraction = if (group.items.isNotEmpty()) {
        group.completedCount.toFloat() / group.items.size.toFloat()
    } else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(328.dp)
            .testTag("series_card_${group.key}")
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true }
            ),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(198.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f))
            ) {
                // Real stacked portrait covers peeking out behind volume 1
                StackedMangaCovers(
                    coverPaths = group.stackedCoverPaths,
                    totalVolumes = group.items.size,
                    title = group.title,
                    formatLabel = s.filterCbz.uppercase(),
                    frontWidth = 114.dp,
                    frontHeight = 162.dp,
                    peekStepX = 9.dp,
                    peekStepY = 5.dp,
                    maxDimPx = 440,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 6.dp, bottom = 2.dp)
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 10.dp, top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    MatteFormatBadge(label = s.filterCbz.uppercase())
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "${group.items.size}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 2.dp)
                        .testTag("favorite_series_${group.key}")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Icon(
                            imageVector = if (group.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (group.isFavorite) s.removeFromFavorites else s.addToFavorites,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(17.dp),
                            tint = if (group.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = group.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = s.seriesChapterCount(group.items.size),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = s.seriesProgress(group.completedCount, group.items.size),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.testTag("series_menu_${group.key}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = "${s.moreActions} ${group.title}",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            SeriesOptionsMenu(
                                expanded = menuExpanded,
                                seriesKey = group.key,
                                isFavorite = group.isFavorite,
                                onDismiss = { menuExpanded = false },
                                onToggleFavorite = {
                                    menuExpanded = false
                                    onToggleFavorite()
                                },
                                onRenameSeries = {
                                    menuExpanded = false
                                    onRenameSeries()
                                },
                                onChangeCover = {
                                    menuExpanded = false
                                    onChangeCover()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeriesOptionsMenu(
    expanded: Boolean,
    seriesKey: String,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRenameSeries: () -> Unit,
    onChangeCover: () -> Unit
) {
    val s = LocalFolioStrings.current
    if (!expanded) return
    DropdownMenu(
        expanded = true,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        DropdownMenuItem(
            text = { Text(if (isFavorite) s.removeFromFavorites else s.addToFavorites) },
            leadingIcon = {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            },
            onClick = onToggleFavorite,
            modifier = Modifier.testTag("toggle_favorite_series_$seriesKey")
        )
        DropdownMenuItem(
            text = { Text(s.renameSeriesAction) },
            leadingIcon = {
                Icon(
                    imageVector = FoliumIcons.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            onClick = onRenameSeries,
            modifier = Modifier.testTag("rename_series_$seriesKey")
        )
        DropdownMenuItem(
            text = { Text(s.changeCoverAction) },
            leadingIcon = {
                Icon(
                    imageVector = FoliumIcons.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            onClick = onChangeCover,
            modifier = Modifier.testTag("change_cover_series_$seriesKey")
        )
    }
}

@Composable
internal fun MangaSeriesDetailView(
    group: MangaSeriesGroup,
    onBack: () -> Unit,
    onOpenBook: (Long) -> Unit,
    onToggleSeriesFavorite: () -> Unit = {},
    onToggleFavorite: (BookEntity) -> Unit,
    onMoveToSection: (BookEntity, LibrarySection) -> Unit,
    onRenameBook: (BookEntity) -> Unit,
    onChangeCover: (BookEntity) -> Unit,
    onRequestDelete: (BookEntity) -> Unit,
    onBulkDelete: (List<BookEntity>) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalFolioStrings.current
    val nextEntry = group.nextToRead
    val overallProgress = if (group.items.isNotEmpty()) {
        group.completedCount.toFloat() / group.items.size.toFloat()
    } else 0f

    var isEditMode by remember(group.key) { mutableStateOf(false) }
    var selectedIds by remember(group.key) { mutableStateOf(setOf<Long>()) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    val allIds = remember(group.items, isEditMode) {
        if (isEditMode) group.items.map { it.item.book.id }.toSet() else emptySet()
    }
    val allSelected = allIds.isNotEmpty() && selectedIds.size == allIds.size

    BackHandler(onBack = {
        if (isEditMode) {
            isEditMode = false
            selectedIds = emptySet()
        } else {
            onBack()
        }
    })

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("manga_series_detail_view")
    ) {
        // Header navigation row (with Edit / multi-select mode)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (isEditMode) {
                        isEditMode = false
                        selectedIds = emptySet()
                    } else {
                        onBack()
                    }
                },
                modifier = Modifier.testTag("series_back_button")
            ) {
                Icon(
                    imageVector = if (isEditMode) FoliumIcons.Close else Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = if (isEditMode) s.cancel else s.back,
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = if (isEditMode) s.selectedCountLabel(selectedIds.size) else group.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp)
            )
            if (isEditMode) {
                TextButton(
                    onClick = {
                        selectedIds = if (allSelected) emptySet() else allIds
                    },
                    modifier = Modifier.testTag("series_select_all_button")
                ) {
                    Text(if (allSelected) s.deselectAllAction else s.selectAllAction)
                }
            } else {
                IconButton(
                    onClick = onToggleSeriesFavorite,
                    modifier = Modifier.testTag("series_detail_favorite_button")
                ) {
                    Icon(
                        imageVector = if (group.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (group.isFavorite) s.removeFromFavorites else s.addToFavorites,
                        modifier = Modifier.size(21.dp),
                        tint = if (group.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = {
                        isEditMode = true
                        selectedIds = emptySet()
                    },
                    modifier = Modifier.testTag("series_edit_button")
                ) {
                    Text(s.editChaptersAction)
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("series_chapters_list"),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 16.dp,
                bottom = if (isEditMode) 24.dp else 96.dp
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Series summary hero card
            if (!isEditMode) {
                item(key = "series_hero_${group.key}") {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .padding(vertical = 22.dp, horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                StackedMangaCovers(
                                    coverPaths = group.stackedCoverPaths,
                                    totalVolumes = group.items.size,
                                    title = group.title,
                                    formatLabel = s.filterCbz.uppercase(),
                                    frontWidth = 148.dp,
                                    frontHeight = 214.dp,
                                    peekStepX = 11.dp,
                                    peekStepY = 6.dp,
                                    maxDimPx = 640
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MatteFormatBadge(label = s.filterCbz.uppercase())
                                    Text(
                                        text = s.seriesChapterCount(group.items.size),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Text(
                                    text = group.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    LinearProgressIndicator(
                                        progress = { overallProgress },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(4.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.outlineVariant
                                    )
                                    Text(
                                        text = s.seriesProgress(group.completedCount, group.items.size),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Button(
                                    onClick = { onOpenBook(nextEntry.item.book.id) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("series_continue_button"),
                                    shape = MaterialTheme.shapes.medium,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                                ) {
                                    Text(
                                        text = s.seriesContinueButton,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            itemsIndexed(
                items = group.items,
                key = { _, entry -> entry.item.book.id },
                contentType = { _, _ -> "chapter_row" }
            ) { index, entry ->
                val bookId = entry.item.book.id
                val isSelected = selectedIds.contains(bookId)
                MangaChapterRowCard(
                    index = index,
                    entry = entry,
                    isNextToRead = bookId == nextEntry.item.book.id,
                    isEditMode = isEditMode,
                    isSelected = isSelected,
                    modifier = Modifier.widthIn(max = 680.dp),
                    onClick = {
                        if (isEditMode) {
                            selectedIds = if (isSelected) selectedIds - bookId else selectedIds + bookId
                        } else {
                            onOpenBook(bookId)
                        }
                    },
                    onToggleFavorite = { onToggleFavorite(entry.item.book) },
                    onMoveToSection = { target -> onMoveToSection(entry.item.book, target) },
                    onRenameBook = { onRenameBook(entry.item.book) },
                    onChangeCover = { onChangeCover(entry.item.book) },
                    onDeleteClick = { onRequestDelete(entry.item.book) }
                )
            }
        }

        if (isEditMode) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            isEditMode = false
                            selectedIds = emptySet()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.cancel)
                    }
                    Button(
                        onClick = { showBulkDeleteConfirm = true },
                        enabled = selectedIds.isNotEmpty(),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .minimumInteractiveComponentSize()
                            .testTag("series_bulk_delete_button")
                    ) {
                        Icon(
                            imageVector = FoliumIcons.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = s.deleteSelectedButton(selectedIds.size),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (showBulkDeleteConfirm) {
        val toDelete = group.items
            .map { it.item.book }
            .filter { selectedIds.contains(it.id) }
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(s.bulkDeleteTitle(toDelete.size), style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Text(s.bulkDeleteBody(toDelete.size), style = MaterialTheme.typography.bodyMedium)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBulkDeleteConfirm = false
                        isEditMode = false
                        selectedIds = emptySet()
                        onBulkDelete(toDelete)
                    },
                    modifier = Modifier.testTag("confirm_bulk_delete_button")
                ) {
                    Text(s.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) {
                    Text(s.cancel)
                }
            }
        )
    }
}

@Composable
private fun MangaChapterRowCard(
    index: Int,
    entry: MangaChapterEntry,
    isNextToRead: Boolean,
    isEditMode: Boolean,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToSection: (LibrarySection) -> Unit,
    onRenameBook: () -> Unit,
    onChangeCover: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val book = entry.item.book
    val s = LocalFolioStrings.current
    var menuExpanded by remember { mutableStateOf(false) }

    val badgeBg = when {
        entry.isCompleted -> MaterialTheme.colorScheme.secondaryContainer
        isNextToRead -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val badgeFg = when {
        entry.isCompleted -> MaterialTheme.colorScheme.onSecondaryContainer
        isNextToRead -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val rowShape = MaterialTheme.shapes.medium
    val rowBorderColor = when {
        isEditMode && isSelected -> MaterialTheme.colorScheme.primary
        isNextToRead && !entry.isCompleted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("series_chapter_row_${book.id}")
            .clip(rowShape)
            .background(MaterialTheme.colorScheme.surfaceVariant, rowShape)
            .border(1.dp, rowBorderColor, rowShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = if (isEditMode) 4.dp else 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isEditMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onClick() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = MaterialTheme.colorScheme.primary,
                        checkmarkColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("series_chapter_checkbox_${book.id}")
                )
            }
            Box(
                modifier = Modifier
                    .width(66.dp)
                    .height(96.dp)
            ) {
                BookCoverThumbnail(
                    coverPath = book.coverPath,
                    title = entry.chapterLabel,
                    formatLabel = (index + 1).toString().padStart(2, '0'),
                    maxDimPx = 280,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .size(20.dp)
                        .background(badgeBg, CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.surface, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (entry.isCompleted) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            modifier = Modifier.size(11.dp),
                            tint = badgeFg
                        )
                    } else {
                        Text(
                            text = (index + 1).toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.chapterLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isNextToRead) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (book.documentFormat != DocumentFormat.CBZ) {
                        MatteFormatBadge(label = book.documentFormat.label)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { book.progressFraction },
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant
                    )
                    val unitLabel = if (book.documentFormat == DocumentFormat.EPUB) {
                        s.chapterShort(book.currentUnit + 1, book.totalUnits)
                    } else {
                        s.pageShort(book.currentUnit + 1, book.totalUnits)
                    }
                    Text(
                        text = unitLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isEditMode) {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("favorite_book_${book.id}")
                ) {
                    Icon(
                        imageVector = if (book.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (book.isFavorite) s.removeFromFavorites else s.addToFavorites,
                        modifier = Modifier.size(18.dp),
                        tint = if (book.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("book_menu_${book.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "${s.moreActions} ${book.title}",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BookCardOptionsMenu(
                        expanded = menuExpanded,
                        book = book,
                        onDismiss = { menuExpanded = false },
                        onRenameClick = {
                            menuExpanded = false
                            onRenameBook()
                        },
                        onChangeCoverClick = {
                            menuExpanded = false
                            onChangeCover()
                        },
                        onMoveToSection = { target ->
                            menuExpanded = false
                            onMoveToSection(target)
                        },
                        onDeleteClick = {
                            menuExpanded = false
                            onDeleteClick()
                        }
                    )
                }
            }
        }
    }
}
