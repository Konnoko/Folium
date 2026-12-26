package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AnnotationEntity
import com.example.data.model.BookEntity
import com.example.data.model.PdfPageTextEntity

@Database(
    entities = [BookEntity::class, AnnotationEntity::class, PdfPageTextEntity::class],
    version = 6,
    exportSchema = false
)
abstract class FolioDatabase : RoomDatabase() {
    abstract fun folioDao(): FolioDao

    companion object {
        @Volatile
        private var INSTANCE: FolioDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN coverPath TEXT")
                db.execSQL("ALTER TABLE books ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN librarySection TEXT NOT NULL DEFAULT 'BOOKS'")
                db.execSQL("UPDATE books SET librarySection = 'MANGA' WHERE format = 'CBZ'")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE annotations ADD COLUMN imagePath TEXT")
            }
        }

        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `annotations_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookId` INTEGER,
                        `unitIndex` INTEGER NOT NULL,
                        `unitLabel` TEXT NOT NULL,
                        `selectedText` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `toneId` TEXT NOT NULL,
                        `imagePath` TEXT,
                        `kind` TEXT NOT NULL,
                        `bookTitle` TEXT NOT NULL,
                        `bookFormat` TEXT NOT NULL,
                        `librarySection` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `annotations_new` (
                        `id`, `bookId`, `unitIndex`, `unitLabel`, `selectedText`,
                        `note`, `toneId`, `imagePath`, `kind`, `bookTitle`,
                        `bookFormat`, `librarySection`, `createdAt`, `updatedAt`
                    )
                    SELECT
                        a.`id`,
                        a.`bookId`,
                        a.`unitIndex`,
                        a.`unitLabel`,
                        a.`selectedText`,
                        a.`note`,
                        a.`toneId`,
                        a.`imagePath`,
                        CASE
                            WHEN COALESCE(b.`librarySection`, 'BOOKS') = 'MANGA' THEN 'TRANSLATION'
                            ELSE 'NOTE'
                        END,
                        COALESCE(b.`title`, ''),
                        COALESCE(b.`format`, 'PDF'),
                        COALESCE(b.`librarySection`, 'BOOKS'),
                        a.`createdAt`,
                        a.`updatedAt`
                    FROM `annotations` a
                    LEFT JOIN `books` b ON b.`id` = a.`bookId`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `annotations`")
                db.execSQL("ALTER TABLE `annotations_new` RENAME TO `annotations`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_annotations_bookId` ON `annotations` (`bookId`)")
            }
        }

        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pdf_page_texts` (
                        `bookId` INTEGER NOT NULL,
                        `pageIndex` INTEGER NOT NULL,
                        `textJson` TEXT NOT NULL,
                        PRIMARY KEY(`bookId`, `pageIndex`),
                        FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pdf_page_texts_bookId` ON `pdf_page_texts` (`bookId`)")
            }
        }

        fun getInstance(context: Context): FolioDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FolioDatabase::class.java,
                    "folio_reader.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
