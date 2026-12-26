package com.example.data.model

import androidx.compose.runtime.Immutable
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class DocumentFormat(val label: String, val extension: String) {
    PDF("PDF", "pdf"),
    EPUB("EPUB", "epub"),
    CBZ("CBZ", "cbz");

    companion object {
        fun fromString(value: String): DocumentFormat =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PDF
    }
}

enum class TranslatorPreference(val id: String, val label: String, val description: String) {
    ASK(
        id = "ask",
        label = "Preguntar siempre",
        description = "Muestra botones directos para DeepL y Google Traductor"
    ),
    DEEPL(
        id = "deepl",
        label = "DeepL",
        description = "Envía el texto directamente a DeepL"
    ),
    GOOGLE_TRANSLATE(
        id = "google",
        label = "Google Traductor",
        description = "Envía el texto directamente a Google Traductor"
    );

    companion object {
        fun fromId(id: String): TranslatorPreference =
            entries.firstOrNull { it.id == id } ?: ASK
    }
}

enum class AppLanguage(val id: String, val label: String) {
    ES("es", "Español"),
    EN("en", "English");

    companion object {
        fun deviceDefault(): AppLanguage =
            if (java.util.Locale.getDefault().language.equals("es", ignoreCase = true)) ES else EN

        fun fromId(id: String): AppLanguage =
            entries.firstOrNull { it.id == id } ?: EN
    }
}

enum class LibraryViewMode(val id: String) {
    LIST("list"),
    GRID("grid");

    companion object {
        fun fromId(id: String): LibraryViewMode =
            entries.firstOrNull { it.id == id } ?: LIST
    }
}

enum class AppTheme(val id: String) {
    LIGHT("light"),
    DARK("dark"),
    AUTO("auto");

    companion object {
        fun fromId(id: String): AppTheme =
            entries.firstOrNull { it.id == id } ?: LIGHT
    }
}

enum class ReadingTheme(val id: String) {
    WHITE("white"),
    BLACK("black"),
    AMOLED("amoled");

    val isDark: Boolean
        get() = this != WHITE

    companion object {
        fun fromId(id: String): ReadingTheme =
            entries.firstOrNull { it.id == id } ?: WHITE
    }
}

enum class LibrarySection(val id: String) {
    BOOKS("BOOKS"),
    MANGA("MANGA");

    companion object {
        fun fromId(id: String?): LibrarySection =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: BOOKS
    }
}

@Immutable
data class SingleTapZone(
    val xFraction: Float,
    val yFraction: Float,
    val widthFraction: Float,
    val heightFraction: Float
) {
    /** Distance from the right edge of the container to the pill's right edge. */
    val rightEdgeInset: Float
        get() = 1f - (xFraction + widthFraction)

    fun clamped(): SingleTapZone {
        val w = widthFraction.coerceIn(0.05f, 0.32f)
        val h = heightFraction.coerceIn(0.12f, 0.92f)
        // Allow up to 75% of the pill to tuck softly past screen edges
        val x = xFraction.coerceIn(-w * 0.75f, 1f - w * 0.25f)
        val y = yFraction.coerceIn(-h * 0.75f, 1f - h * 0.25f)
        return copy(xFraction = x, yFraction = y, widthFraction = w, heightFraction = h)
    }
}

@Immutable
data class TapZoneConfig(
    val prevZone: SingleTapZone = defaultPrevZone(),
    val nextZone: SingleTapZone = defaultNextZone(),
    val transparencyPercent: Float = 100f
) {
    fun clamped(): TapZoneConfig = TapZoneConfig(
        prevZone = prevZone.clamped(),
        nextZone = nextZone.clamped(),
        transparencyPercent = transparencyPercent.coerceIn(0f, 100f)
    )

    fun isMirrored(tolerance: Float = 0.002f): Boolean {
        return kotlin.math.abs(prevZone.widthFraction - nextZone.widthFraction) <= tolerance &&
            kotlin.math.abs(prevZone.heightFraction - nextZone.heightFraction) <= tolerance &&
            kotlin.math.abs(prevZone.yFraction - nextZone.yFraction) <= tolerance &&
            kotlin.math.abs(prevZone.xFraction - nextZone.rightEdgeInset) <= tolerance
    }

    /**
     * Synchronizes both pills to identical size, vertical position, and distance from
     * their respective left/right screen edges.
     */
    fun mirrored(
        widthFraction: Float = (prevZone.widthFraction + nextZone.widthFraction) * 0.5f,
        heightFraction: Float = (prevZone.heightFraction + nextZone.heightFraction) * 0.5f,
        yFraction: Float = (prevZone.yFraction + nextZone.yFraction) * 0.5f,
        edgeInset: Float = (prevZone.xFraction + nextZone.rightEdgeInset) * 0.5f
    ): TapZoneConfig {
        val w = widthFraction.coerceIn(0.05f, 0.32f)
        val h = heightFraction.coerceIn(0.12f, 0.92f)
        val maxEdge = (0.5f - w - 0.01f).coerceAtLeast(-w * 0.75f)
        val edge = edgeInset.coerceIn(-w * 0.75f, maxEdge)
        val y = yFraction.coerceIn(-h * 0.75f, 1f - h * 0.25f)
        return copy(
            prevZone = SingleTapZone(
                xFraction = edge,
                yFraction = y,
                widthFraction = w,
                heightFraction = h
            ),
            nextZone = SingleTapZone(
                xFraction = 1f - w - edge,
                yFraction = y,
                widthFraction = w,
                heightFraction = h
            ),
            transparencyPercent = transparencyPercent.coerceIn(0f, 100f)
        )
    }

    companion object {
        fun defaultPrevZone() = SingleTapZone(
            xFraction = 0.015f,
            yFraction = 0.20f,
            widthFraction = 0.075f,
            heightFraction = 0.60f
        )

        fun defaultNextZone() = SingleTapZone(
            xFraction = 0.910f,
            yFraction = 0.20f,
            widthFraction = 0.075f,
            heightFraction = 0.60f
        )
    }
}

@Immutable
data class ReaderPreferences(
    val appTheme: AppTheme = AppTheme.LIGHT,
    val readingTheme: ReadingTheme = ReadingTheme.WHITE,
    val fontSizeSp: Float = 18f,
    val lineHeightMultiplier: Float = 1.55f,
    val translatorPreference: TranslatorPreference = TranslatorPreference.ASK,
    val pdfDarkFilter: Boolean = true,
    val appLanguage: AppLanguage = AppLanguage.deviceDefault(),
    val libraryViewMode: LibraryViewMode = LibraryViewMode.LIST,
    val tapTurnPagesEnabled: Boolean = true,
    val hasSeenTapZonesGuide: Boolean = false,
    val hasSeenSelectionAdjustGuide: Boolean = false,
    val hasSeenTranslateSaveTip: Boolean = false,
    val tapZoneConfig: TapZoneConfig = TapZoneConfig(),
    val autoScanFoliumFolder: Boolean = true,
    val foliumFolderUri: String? = null,
    val hasCompletedOnboarding: Boolean = false,
    val showReaderOcrButton: Boolean = true
) {
    fun resolvedIsDark(systemDark: Boolean): Boolean = when (appTheme) {
        AppTheme.LIGHT -> false
        AppTheme.DARK -> true
        AppTheme.AUTO -> systemDark
    }
}

@Immutable
@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val author: String,
    val format: String, // "PDF", "EPUB", or "CBZ"
    val librarySection: String = LibrarySection.BOOKS.id, // "BOOKS" or "MANGA"
    val localPath: String,
    val coverPath: String? = null,
    val isFavorite: Boolean = false,
    val totalUnits: Int = 1,
    val currentUnit: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = System.currentTimeMillis(),
    val isStarter: Boolean = false
) {
    val documentFormat: DocumentFormat
        get() = DocumentFormat.fromString(format)

    val section: LibrarySection
        get() = LibrarySection.fromId(librarySection)

    val progressFraction: Float
        get() = if (totalUnits <= 1) {
            if (currentUnit > 0) 1f else 0f
        } else {
            ((currentUnit + 1).toFloat() / totalUnits.toFloat()).coerceIn(0f, 1f)
        }
}

enum class AnnotationKind(val id: String) {
    NOTE("NOTE"),
    TRANSLATION("TRANSLATION"),
    CROP("CROP");

    companion object {
        fun fromId(id: String?): AnnotationKind =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: NOTE
    }
}

@Immutable
@Entity(
    tableName = "annotations",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["bookId"])]
)
data class AnnotationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long?,
    val unitIndex: Int,
    val unitLabel: String,
    val selectedText: String,
    val note: String = "",
    val toneId: String = "sand",
    val imagePath: String? = null,
    val kind: String = AnnotationKind.NOTE.id,
    val bookTitle: String = "",
    val bookFormat: String = DocumentFormat.PDF.name,
    val librarySection: String = LibrarySection.BOOKS.id,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val annotationKind: AnnotationKind
        get() = AnnotationKind.fromId(kind)

    val documentFormat: DocumentFormat
        get() = DocumentFormat.fromString(bookFormat)

    val section: LibrarySection
        get() = LibrarySection.fromId(librarySection)
}

@Immutable
@Entity(
    tableName = "pdf_page_texts",
    primaryKeys = ["bookId", "pageIndex"],
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["bookId"])]
)
data class PdfPageTextEntity(
    val bookId: Long,
    val pageIndex: Int,
    val textJson: String
)

@Immutable
data class BookWithAnnotationCount(
    @Embedded val book: BookEntity,
    val annotationCount: Int
)

@Immutable
data class AnnotationWithBook(
    @Embedded val annotation: AnnotationEntity,
    @androidx.room.Relation(
        parentColumn = "bookId",
        entityColumn = "id"
    )
    val book: BookEntity?
) {
    val displayTitle: String
        get() = book?.title?.takeIf { it.isNotBlank() }
            ?: annotation.bookTitle.takeIf { it.isNotBlank() }
            ?: "Documento"

    val displayFormat: DocumentFormat
        get() = book?.documentFormat ?: annotation.documentFormat

    val displaySection: LibrarySection
        get() = book?.section ?: annotation.section

    val isBookAvailable: Boolean
        get() = book != null && annotation.bookId != null
}
