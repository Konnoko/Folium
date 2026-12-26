package com.example.data.local

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.example.data.model.AnnotationEntity
import com.example.data.model.BookEntity
import com.example.data.model.DocumentFormat
import com.example.data.model.LibrarySection
import com.example.reader.ExternalDocumentBridge
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream

data class DiscoveredFoliumFile(
    val sourceKey: String,
    val displayName: String,
    val format: DocumentFormat,
    val suggestedSection: LibrarySection,
    val subPath: String = "",
    val fileSize: Long = 0L,
    val openStream: () -> InputStream?
)

data class FoliumScanResult(
    val importedCount: Int,
    val importedTitles: List<String>,
    val folderDisplayPath: String
)

data class FoliumSavedFileInfo(
    val savedFile: File,
    val relativePath: String,
    val sourceKey: String,
    val fileSize: Long
)

class FoliumFolderManager(private val context: Context) {

    companion object {
        const val FOLDER_NAME = "Folium"
        const val MAX_SCAN_DEPTH = 12
        private const val BACKUP_FILE_NAME = "folium_biblioteca.json"
        private const val README_FILE_NAME = "README_Folium.txt"

        private val GENERIC_SECTION_FOLDERS = setOf(
            "folium", "manga", "mangas", "comic", "comics", "cómic", "cómics",
            "manhwa", "manhua", "webtoon", "libros", "books", "novelas", "novels"
        )

        /**
         * Returns the top-most series folder name from a nested subfolder path,
         * e.g. "Manga/Berserk/Arc 1/Vol 01" -> "Berserk".
         */
        fun extractSeriesFolderName(subPath: String): String? {
            return subPath.split('/')
                .map { it.trim() }
                .firstOrNull { segment ->
                    segment.isNotBlank() && segment.lowercase() !in GENERIC_SECTION_FOLDERS
                }
        }
    }

    fun getAppFoliumFolder(): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, FOLDER_NAME).apply {
            if (!exists()) mkdirs()
        }
    }

    fun ensureFoliumWorkspaceCreated(): File {
        val root = getAppFoliumFolder()
        File(root, "Libros").apply { if (!exists()) mkdirs() }
        File(root, "Manga").apply { if (!exists()) mkdirs() }
        val readme = File(root, README_FILE_NAME)
        if (!readme.exists()) {
            runCatching {
                readme.writeText(
                    """
                    Folium — Carpeta de biblioteca y respaldo / Library & Backup Folder
                    ---------------------------------------------------------------
                    - Coloca archivos .pdf, .epub o .cbz aquí (o en cualquier subcarpeta como Libros / Manga) para que Folium los detecte al iniciar.
                    - Place .pdf, .epub, or .cbz files here (or inside any subfolder such as Libros / Manga) so Folium detects them on startup.
                    - $BACKUP_FILE_NAME guarda la información de tus libros, progreso y notas.
                    """.trimIndent()
                )
            }
        }
        return root
    }

    fun resolveFolderDisplayPath(treeUriString: String?): String {
        if (!treeUriString.isNullOrBlank()) {
            val uri = runCatching { Uri.parse(treeUriString) }.getOrNull()
            val docId = uri?.let { runCatching { DocumentsContract.getTreeDocumentId(it) }.getOrNull() }
            if (!docId.isNullOrBlank()) {
                val tail = docId.substringAfter(':', docId).trim('/')
                if (tail.isNotBlank()) return tail
            }
            val rootUri = uri?.let { resolvePickedSafRoot(it) }
            val name = rootUri?.let { queryDisplayName(it) }
            if (!name.isNullOrBlank()) return name
        }
        return "Documents/$FOLDER_NAME"
    }

    /**
     * Resolves the exact SAF folder the user picked without ever creating a nested "Folium" folder inside it.
     */
    fun resolvePickedSafRoot(treeUri: Uri): Uri? {
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return null
        return runCatching {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
        }.getOrNull()
    }

    fun writeLibraryBackup(
        books: List<BookEntity>,
        annotations: List<AnnotationEntity>,
        treeUriString: String?
    ) {
        val payload = buildBackupJson(books, annotations)
        val folder = ensureFoliumWorkspaceCreated()
        runCatching {
            File(folder, BACKUP_FILE_NAME).writeText(payload)
        }

        // Only mirror backup JSON into shared Documents/Folium when no custom SAF folder is linked,
        // so loading an existing user folder never spawns an extra unwanted Documents/Folium folder.
        if (treeUriString.isNullOrBlank()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                writeBackupToPublicDocuments(payload)
            }
        } else {
            runCatching {
                val treeUri = Uri.parse(treeUriString)
                val rootUri = resolvePickedSafRoot(treeUri) ?: return@runCatching
                val existingDoc = findChildByName(treeUri, rootUri, BACKUP_FILE_NAME)
                val targetUri = existingDoc ?: DocumentsContract.createDocument(
                    context.contentResolver,
                    rootUri,
                    "application/json",
                    BACKUP_FILE_NAME
                )
                if (targetUri != null) {
                    context.contentResolver.openOutputStream(targetUri, "wt")?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    }
                }
            }
        }
    }

    fun discoverFiles(treeUriString: String?): List<DiscoveredFoliumFile> {
        val discovered = mutableListOf<DiscoveredFoliumFile>()
        val seenKeys = mutableSetOf<String>()

        // 1. Scan the app-external Folium/ workspace recursively (works offline & zero permissions)
        val localRoot = ensureFoliumWorkspaceCreated()
        scanLocalDirectory(
            dir = localRoot,
            subPath = "",
            depth = 0,
            visitedPaths = mutableSetOf(),
            out = discovered,
            seenKeys = seenKeys
        )

        // 2. Scan the exact SAF folder linked by the user recursively (all subfolders up to MAX_SCAN_DEPTH)
        if (!treeUriString.isNullOrBlank()) {
            runCatching {
                val treeUri = Uri.parse(treeUriString)
                val rootUri = resolvePickedSafRoot(treeUri)
                if (rootUri != null) {
                    scanSafDirectory(
                        treeUri = treeUri,
                        dirDocUri = rootUri,
                        subPath = "",
                        depth = 0,
                        visitedDocIds = mutableSetOf(),
                        out = discovered,
                        seenKeys = seenKeys
                    )
                }
            }
        }

        return discovered
    }

    /**
     * Lists only direct manga series subfolders inside Folium's own Manga folder
     * (and linked SAF Manga subfolder if configured). Never scans external download directories.
     */
    fun listMangaFolderNames(treeUriString: String?): List<String> {
        val names = linkedMapOf<String, String>()
        val localMangaDir = File(ensureFoliumWorkspaceCreated(), "Manga")
        if (localMangaDir.exists() && localMangaDir.isDirectory) {
            localMangaDir.listFiles()
                ?.filter { it.isDirectory && !it.name.startsWith(".") }
                ?.forEach { dir ->
                    names.putIfAbsent(dir.name.lowercase(), dir.name)
                }
        }

        if (!treeUriString.isNullOrBlank()) {
            runCatching {
                val treeUri = Uri.parse(treeUriString)
                val rootUri = resolvePickedSafRoot(treeUri) ?: return@runCatching
                val mangaDirUri = findChildDirByName(treeUri, rootUri, "Manga") ?: return@runCatching
                listDirectChildDirs(treeUri, mangaDirUri).forEach { name ->
                    names.putIfAbsent(name.lowercase(), name)
                }
            }
        }

        return names.values.sortedWith(String.CASE_INSENSITIVE_ORDER)
    }

    /**
     * Saves only a single external document file into Folium's Libros/Manga folder (or inside
     * an existing Manga series subfolder), optionally mirroring that single file to a linked SAF folder.
     */
    fun saveSingleFileToFolium(
        sourceFile: File,
        renamedBaseName: String,
        format: DocumentFormat,
        section: LibrarySection,
        seriesFolderName: String?,
        treeUriString: String?
    ): FoliumSavedFileInfo {
        val safeBase = ExternalDocumentBridge.sanitizeFileBaseName(renamedBaseName)
        val sectionFolderName = if (section == LibrarySection.MANGA) "Manga" else "Libros"
        val safeSeries = seriesFolderName
            ?.takeIf { it.isNotBlank() }
            ?.let { ExternalDocumentBridge.sanitizeFileBaseName(it) }

        val root = ensureFoliumWorkspaceCreated()
        val targetDir = if (!safeSeries.isNullOrBlank()) {
            File(File(root, sectionFolderName), safeSeries)
        } else {
            File(root, sectionFolderName)
        }.apply { mkdirs() }

        val destFile = resolveUniqueFile(targetDir, safeBase, format.extension)
        sourceFile.inputStream().use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        }

        // Mirror only this single saved file to the linked SAF Folium folder if configured
        if (!treeUriString.isNullOrBlank()) {
            runCatching {
                val treeUri = Uri.parse(treeUriString)
                val rootUri = resolvePickedSafRoot(treeUri) ?: return@runCatching
                val sectionUri = findOrCreateSafChildDir(treeUri, rootUri, sectionFolderName) ?: return@runCatching
                val parentUri = if (!safeSeries.isNullOrBlank()) {
                    findOrCreateSafChildDir(treeUri, sectionUri, safeSeries) ?: sectionUri
                } else {
                    sectionUri
                }
                val existingDoc = findChildByName(treeUri, parentUri, destFile.name)
                if (existingDoc == null) {
                    val mime = mimeTypeForFormat(format)
                    val targetUri = DocumentsContract.createDocument(
                        context.contentResolver,
                        parentUri,
                        mime,
                        destFile.name
                    )
                    if (targetUri != null) {
                        context.contentResolver.openOutputStream(targetUri, "w")?.use { out ->
                            destFile.inputStream().use { input ->
                                input.copyTo(out, bufferSize = 64 * 1024)
                            }
                        }
                    }
                }
            }
        }

        val relPath = if (!safeSeries.isNullOrBlank()) {
            "$sectionFolderName/$safeSeries/${destFile.name}"
        } else {
            "$sectionFolderName/${destFile.name}"
        }
        val size = destFile.length()
        return FoliumSavedFileInfo(
            savedFile = destFile,
            relativePath = relPath,
            sourceKey = buildSourceKey(relPath, size),
            fileSize = size
        )
    }

    private fun resolveUniqueFile(dir: File, baseName: String, extension: String): File {
        val candidate = File(dir, "$baseName.$extension")
        if (!candidate.exists()) return candidate
        var counter = 2
        while (counter < 1000) {
            val numbered = File(dir, "${baseName}_$counter.$extension")
            if (!numbered.exists()) return numbered
            counter++
        }
        return File(dir, "${baseName}_${System.currentTimeMillis()}.$extension")
    }

    private fun mimeTypeForFormat(format: DocumentFormat): String = when (format) {
        DocumentFormat.PDF -> "application/pdf"
        DocumentFormat.EPUB -> "application/epub+zip"
        DocumentFormat.CBZ -> "application/vnd.comicbook+zip"
    }

    private fun scanLocalDirectory(
        dir: File,
        subPath: String,
        depth: Int,
        visitedPaths: MutableSet<String>,
        out: MutableList<DiscoveredFoliumFile>,
        seenKeys: MutableSet<String>
    ) {
        if (depth > MAX_SCAN_DEPTH || !dir.exists() || !dir.isDirectory) return
        val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
        if (!visitedPaths.add(canonical)) return

        val children = dir.listFiles() ?: return
        for (child in children) {
            if (child.name.startsWith(".")) continue
            if (child.isDirectory) {
                val nextSub = if (subPath.isBlank()) child.name else "$subPath/${child.name}"
                scanLocalDirectory(child, nextSub, depth + 1, visitedPaths, out, seenKeys)
            } else if (child.isFile) {
                val format = detectFormat(child.name) ?: continue
                val size = child.length()
                val relPath = if (subPath.isBlank()) child.name else "$subPath/${child.name}"
                val key = buildSourceKey(relPath, size)
                if (seenKeys.add(key)) {
                    out += DiscoveredFoliumFile(
                        sourceKey = key,
                        displayName = child.name,
                        format = format,
                        suggestedSection = inferSection(subPath, format),
                        subPath = subPath,
                        fileSize = size,
                        openStream = { runCatching { child.inputStream() }.getOrNull() }
                    )
                }
            }
        }
    }

    private fun scanSafDirectory(
        treeUri: Uri,
        dirDocUri: Uri,
        subPath: String,
        depth: Int,
        visitedDocIds: MutableSet<String>,
        out: MutableList<DiscoveredFoliumFile>,
        seenKeys: MutableSet<String>
    ) {
        if (depth > MAX_SCAN_DEPTH) return
        val dirId = runCatching { DocumentsContract.getDocumentId(dirDocUri) }.getOrNull() ?: return
        if (!visitedDocIds.add(dirId)) return

        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dirId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )

        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else continue
                    if (name.startsWith(".")) continue
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        val nextSub = if (subPath.isBlank()) name else "$subPath/$name"
                        scanSafDirectory(treeUri, childUri, nextSub, depth + 1, visitedDocIds, out, seenKeys)
                    } else {
                        val format = detectFormat(name, mime) ?: continue
                        val relPath = if (subPath.isBlank()) name else "$subPath/$name"
                        val key = buildSourceKey(relPath, size)
                        if (seenKeys.add(key)) {
                            out += DiscoveredFoliumFile(
                                sourceKey = key,
                                displayName = name,
                                format = format,
                                suggestedSection = inferSection(subPath, format),
                                subPath = subPath,
                                fileSize = size,
                                openStream = {
                                    runCatching { context.contentResolver.openInputStream(childUri) }.getOrNull()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun buildSourceKey(relPath: String, size: Long): String {
        return "${relPath.trim('/').lowercase()}|$size"
    }

    private fun findChildByName(treeUri: Uri, parentUri: Uri, targetName: String): Uri? {
        val parentId = runCatching { DocumentsContract.getDocumentId(parentUri) }.getOrNull() ?: return null
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )
        return runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    if (name.equals(targetName, ignoreCase = true)) {
                        val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                        if (!docId.isNullOrBlank()) {
                            return@use DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        }
                    }
                }
                null
            }
        }.getOrNull()
    }

    private fun findChildDirByName(treeUri: Uri, parentUri: Uri, targetName: String): Uri? {
        val parentId = runCatching { DocumentsContract.getDocumentId(parentUri) }.getOrNull() ?: return null
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        return runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR &&
                        name.equals(targetName, ignoreCase = true)
                    ) {
                        val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                        if (!docId.isNullOrBlank()) {
                            return@use DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        }
                    }
                }
                null
            }
        }.getOrNull()
    }

    private fun findOrCreateSafChildDir(treeUri: Uri, parentUri: Uri, targetName: String): Uri? {
        findChildDirByName(treeUri, parentUri, targetName)?.let { return it }
        return runCatching {
            DocumentsContract.createDocument(
                context.contentResolver,
                parentUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                targetName
            )
        }.getOrNull()
    }

    private fun listDirectChildDirs(treeUri: Uri, parentUri: Uri): List<String> {
        val parentId = runCatching { DocumentsContract.getDocumentId(parentUri) }.getOrNull() ?: return emptyList()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val result = mutableListOf<String>()
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR &&
                        name.isNotBlank() &&
                        !name.startsWith(".")
                    ) {
                        result += name
                    }
                }
            }
        }
        return result
    }

    private fun queryDisplayName(docUri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun writeBackupToPublicDocuments(jsonContent: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        runCatching {
            val resolver = context.contentResolver
            val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val relativePath = "${Environment.DIRECTORY_DOCUMENTS}/$FOLDER_NAME"

            val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
            resolver.delete(collection, selection, arrayOf(BACKUP_FILE_NAME, "%$FOLDER_NAME%"))

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, BACKUP_FILE_NAME)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val itemUri = resolver.insert(collection, values) ?: return@runCatching
            resolver.openOutputStream(itemUri)?.use { out ->
                out.write(jsonContent.toByteArray(Charsets.UTF_8))
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
        }
    }

    private fun buildBackupJson(
        books: List<BookEntity>,
        annotations: List<AnnotationEntity>
    ): String {
        val root = JSONObject()
        root.put("app", "Folium")
        root.put("updatedAt", System.currentTimeMillis())

        val booksArray = JSONArray()
        books.forEach { book ->
            booksArray.put(
                JSONObject().apply {
                    put("id", book.id)
                    put("title", book.title)
                    put("author", book.author)
                    put("format", book.format)
                    put("section", book.section.id)
                    put("isFavorite", book.isFavorite)
                    put("currentUnit", book.currentUnit)
                    put("totalUnits", book.totalUnits)
                }
            )
        }
        root.put("books", booksArray)

        val notesArray = JSONArray()
        annotations.forEach { note ->
            notesArray.put(
                JSONObject().apply {
                    put("bookId", note.bookId ?: JSONObject.NULL)
                    put("kind", note.kind)
                    put("bookTitle", note.bookTitle)
                    put("bookFormat", note.bookFormat)
                    put("librarySection", note.librarySection)
                    put("unitIndex", note.unitIndex)
                    put("unitLabel", note.unitLabel)
                    put("selectedText", note.selectedText)
                    put("note", note.note)
                    put("toneId", note.toneId)
                }
            )
        }
        root.put("annotations", notesArray)
        return root.toString(2)
    }

    private fun detectFormat(fileName: String, mimeType: String = ""): DocumentFormat? {
        val lowerMime = mimeType.lowercase()
        return when {
            fileName.endsWith(".cbz", ignoreCase = true) ||
                lowerMime.contains("comicbook") ||
                lowerMime.contains("x-cbz") -> DocumentFormat.CBZ
            fileName.endsWith(".epub", ignoreCase = true) || lowerMime.contains("epub") ->
                DocumentFormat.EPUB
            fileName.endsWith(".pdf", ignoreCase = true) || lowerMime.contains("pdf") ->
                DocumentFormat.PDF
            else -> null
        }
    }

    private fun inferSection(subPath: String, format: DocumentFormat): LibrarySection {
        val segments = subPath.lowercase().split('/').filter { it.isNotBlank() }
        val isMangaFolder = segments.any { seg ->
            seg.contains("manga") ||
                seg.contains("comic") ||
                seg.contains("cómic") ||
                seg.contains("manhwa") ||
                seg.contains("manhua") ||
                seg.contains("webtoon")
        }
        val isBooksFolder = segments.any { seg ->
            seg.contains("libros") ||
                seg.contains("books") ||
                seg.contains("novelas") ||
                seg.contains("novels")
        }
        return when {
            isMangaFolder -> LibrarySection.MANGA
            isBooksFolder -> LibrarySection.BOOKS
            format == DocumentFormat.CBZ -> LibrarySection.MANGA
            else -> LibrarySection.BOOKS
        }
    }
}
