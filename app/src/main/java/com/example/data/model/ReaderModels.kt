package com.example.data.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class DocumentFormat(val label: String, val extension: String) {
    PDF("PDF", "pdf"),
    EPUB("EPUB", "epub");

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
        fun fromId(id: String): AppLanguage =
            entries.firstOrNull { it.id == id } ?: ES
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

data class ReaderPreferences(
    val isDarkMode: Boolean = false,
    val fontSizeSp: Float = 18f,
    val lineHeightMultiplier: Float = 1.55f,
    val translatorPreference: TranslatorPreference = TranslatorPreference.ASK,
    val pdfDarkFilter: Boolean = true,
    val appLanguage: AppLanguage = AppLanguage.ES,
    val libraryViewMode: LibraryViewMode = LibraryViewMode.LIST
)

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val author: String,
    val format: String, // "PDF" or "EPUB"
    val localPath: String,
    val totalUnits: Int = 1,
    val currentUnit: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = System.currentTimeMillis(),
    val isStarter: Boolean = false
) {
    val documentFormat: DocumentFormat
        get() = DocumentFormat.fromString(format)

    val progressFraction: Float
        get() = if (totalUnits <= 1) {
            if (currentUnit > 0) 1f else 0f
        } else {
            ((currentUnit + 1).toFloat() / totalUnits.toFloat()).coerceIn(0f, 1f)
        }
}

@Entity(
    tableName = "annotations",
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
data class AnnotationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val unitIndex: Int,
    val unitLabel: String,
    val selectedText: String,
    val note: String = "",
    val toneId: String = "sand",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class BookWithAnnotationCount(
    @Embedded val book: BookEntity,
    val annotationCount: Int
)
