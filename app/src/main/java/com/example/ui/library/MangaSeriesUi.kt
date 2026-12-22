package com.example.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
    modifier: Modifier = Modifier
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
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.84f)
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
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.22f))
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
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.92f)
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
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.12f))
                )
            }
        }

        BookCoverThumbnail(
            coverPath = firstCover,
            title = title,
            formatLabel = formatLabel,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(width = frontWidth, height = frontHeight)
                .zIndex(2f)
        )
    }
}

@Composable
internal fun MatteSeriesListCard(
    group: MangaSeriesGroup,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val s = LocalFolioStrings.current
    val progressFraction = if (group.items.isNotEmpty()) {
        group.completedCount.toFloat() / group.items.size.toFloat()
    } else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("series_card_${group.key}")
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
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
                peekStepY = 4.dp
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

                    if (group.isFavorite) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = s.filterFavorites,
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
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

@Composable
internal fun MatteSeriesGridCard(
    group: MangaSeriesGroup,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val s = LocalFolioStrings.current
    val progressFraction = if (group.items.isNotEmpty()) {
        group.completedCount.toFloat() / group.items.size.toFloat()
    } else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(328.dp)
            .testTag("series_card_${group.key}")
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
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

                if (group.isFavorite) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 10.dp, end = 10.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = s.filterFavorites,
                            modifier = Modifier
                                .padding(5.dp)
                                .size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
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
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MangaSeriesDetailView(
    group: MangaSeriesGroup,
    onBack: () -> Unit,
    onOpenBook: (Long) -> Unit,
    onToggleFavorite: (BookEntity) -> Unit,
    onMoveToSection: (BookEntity, LibrarySection) -> Unit,
    onRequestDelete: (BookEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalFolioStrings.current
    val nextEntry = group.nextToRead
    val overallProgress = if (group.items.isNotEmpty()) {
        group.completedCount.toFloat() / group.items.size.toFloat()
    } else 0f

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("manga_series_detail_view")
    ) {
        // Header navigation row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("series_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = s.back,
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = group.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("series_chapters_list"),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 16.dp,
                bottom = 96.dp
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Series summary hero card
            item(key = "series_hero_${group.key}") {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StackedMangaCovers(
                            coverPaths = group.stackedCoverPaths,
                            totalVolumes = group.items.size,
                            title = group.title,
                            formatLabel = s.filterCbz.uppercase(),
                            frontWidth = 82.dp,
                            frontHeight = 120.dp,
                            peekStepX = 7.dp,
                            peekStepY = 4.dp
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            Button(
                                onClick = { onOpenBook(nextEntry.item.book.id) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("series_continue_button"),
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "${s.seriesContinueButton} · ${nextEntry.chapterLabel}",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            itemsIndexed(
                items = group.items,
                key = { _, entry -> entry.item.book.id }
            ) { index, entry ->
                MangaChapterRowCard(
                    index = index,
                    entry = entry,
                    isNextToRead = entry.item.book.id == nextEntry.item.book.id,
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .animateItem(),
                    onClick = { onOpenBook(entry.item.book.id) },
                    onToggleFavorite = { onToggleFavorite(entry.item.book) },
                    onMoveToSection = { target -> onMoveToSection(entry.item.book, target) },
                    onDeleteClick = { onRequestDelete(entry.item.book) }
                )
            }
        }
    }
}

@Composable
private fun MangaChapterRowCard(
    index: Int,
    entry: MangaChapterEntry,
    isNextToRead: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToSection: (LibrarySection) -> Unit,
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

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("series_chapter_row_${book.id}")
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (isNextToRead && !entry.isCompleted) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(62.dp)
            ) {
                BookCoverThumbnail(
                    coverPath = book.coverPath,
                    title = entry.chapterLabel,
                    formatLabel = (index + 1).toString().padStart(2, '0'),
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(2.dp)
                        .size(18.dp),
                    shape = CircleShape,
                    color = badgeBg,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.surface)
                ) {
                    Box(contentAlignment = Alignment.Center) {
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
