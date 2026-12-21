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
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream

data class DiscoveredFoliumFile(
    val sourceKey: String,
    val displayName: String,
    val format: DocumentFormat,
    val suggestedSection: LibrarySection,
    val openStream: () -> InputStream?
)

data class FoliumScanResult(
    val importedCount: Int,
    val importedTitles: List<String>,
    val folderDisplayPath: String
)

class FoliumFolderManager(private val context: Context) {

    companion object {
        const val FOLDER_NAME = "Folium"
        private const val BACKUP_FILE_NAME = "folium_biblioteca.json"
        private const val README_FILE_NAME = "README_Folium.txt"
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
                    - Coloca archivos .pdf, .epub o .cbz aquí (o en Libros / Manga) para que Folium los detecte al iniciar.
                    - Place .pdf, .epub, or .cbz files here (or inside Libros / Manga) so Folium detects them on startup.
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
                return if (tail.endsWith(FOLDER_NAME, ignoreCase = true)) {
                    tail
                } else if (tail.isBlank()) {
                    FOLDER_NAME
                } else {
                    "$tail/$FOLDER_NAME"
                }
            }
        }
        return "Documents/$FOLDER_NAME"
    }

    fun ensureSafFoliumSubfolders(treeUriString: String?): Uri? {
        if (treeUriString.isNullOrBlank()) return null
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return null
        val foliumFolderUri = findOrCreateFoliumRoot(treeUri) ?: return null
        findOrCreateChildDir(treeUri, foliumFolderUri, "Libros")
        findOrCreateChildDir(treeUri, foliumFolderUri, "Manga")
        return foliumFolderUri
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

        // Also mirror backup JSON into shared Documents/Folium via MediaStore (zero storage permission)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            writeBackupToPublicDocuments(payload)
        }

        // Also write into persisted SAF Folium folder if user linked one
        if (!treeUriString.isNullOrBlank()) {
            runCatching {
                val treeUri = Uri.parse(treeUriString)
                val foliumUri = findOrCreateFoliumRoot(treeUri) ?: return@runCatching
                val existingDoc = findChildByName(treeUri, foliumUri, BACKUP_FILE_NAME)
                val targetUri = existingDoc ?: DocumentsContract.createDocument(
                    context.contentResolver,
                    foliumUri,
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

        // 1. Always scan the app-external Folium/ folder (works offline & zero permissions)
        val localRoot = ensureFoliumWorkspaceCreated()
        scanLocalDirectory(localRoot, subPath = "", out = discovered, seenKeys = seenKeys)

        // 2. Scan shared SAF Folium/ folder if linked by user
        if (!treeUriString.isNullOrBlank()) {
            runCatching {
                val treeUri = Uri.parse(treeUriString)
                val foliumDocUri = findOrCreateFoliumRoot(treeUri)
                if (foliumDocUri != null) {
                    scanSafDirectory(
                        treeUri = treeUri,
                        dirDocUri = foliumDocUri,
                        subPath = "",
                        depth = 0,
                        out = discovered,
                        seenKeys = seenKeys
                    )
                }
            }
        }

        return discovered
    }

    private fun scanLocalDirectory(
        dir: File,
        subPath: String,
        out: MutableList<DiscoveredFoliumFile>,
        seenKeys: MutableSet<String>,
        depth: Int = 0
    ) {
        if (depth > 2 || !dir.exists() || !dir.isDirectory) return
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (child.isDirectory) {
                val nextSub = if (subPath.isBlank()) child.name else "$subPath/${child.name}"
                scanLocalDirectory(child, nextSub, out, seenKeys, depth + 1)
            } else if (child.isFile) {
                val format = detectFormat(child.name) ?: continue
                val key = "local:${child.name}|${child.length()}"
                if (seenKeys.add(key)) {
                    out += DiscoveredFoliumFile(
                        sourceKey = key,
                        displayName = child.name,
                        format = format,
                        suggestedSection = inferSection(subPath, format),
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
        out: MutableList<DiscoveredFoliumFile>,
        seenKeys: MutableSet<String>
    ) {
        if (depth > 2) return
        val dirId = runCatching { DocumentsContract.getDocumentId(dirDocUri) }.getOrNull() ?: return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dirId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )

        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

            while (cursor.moveToNext()) {
                val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else continue
                val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    val nextSub = if (subPath.isBlank()) name else "$subPath/$name"
                    scanSafDirectory(treeUri, childUri, nextSub, depth + 1, out, seenKeys)
                } else {
                    val format = detectFormat(name, mime) ?: continue
                    val key = "saf:$name|$size"
                    if (seenKeys.add(key)) {
                        out += DiscoveredFoliumFile(
                            sourceKey = key,
                            displayName = name,
                            format = format,
                            suggestedSection = inferSection(subPath, format),
                            openStream = {
                                runCatching { context.contentResolver.openInputStream(childUri) }.getOrNull()
                            }
                        )
                    }
                }
            }
        }
    }

    private fun findOrCreateFoliumRoot(treeUri: Uri): Uri? {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
        val rootName = queryDisplayName(rootUri)
        if (rootName.equals(FOLDER_NAME, ignoreCase = true) ||
            rootDocId.substringAfter(':', rootDocId).trim('/').endsWith(FOLDER_NAME, ignoreCase = true)
        ) {
            return rootUri
        }
        return findOrCreateChildDir(treeUri, rootUri, FOLDER_NAME)
    }

    private fun findOrCreateChildDir(treeUri: Uri, parentUri: Uri, dirName: String): Uri? {
        val existing = findChildByName(treeUri, parentUri, dirName)
        if (existing != null) return existing
        return runCatching {
            DocumentsContract.createDocument(
                context.contentResolver,
                parentUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                dirName
            )
        }.getOrNull()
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

            // Remove our previous app-owned backup entry cleanly before rewriting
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
                    put("bookId", note.bookId)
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
        val lower = subPath.lowercase()
        return when {
            lower.contains("manga") -> LibrarySection.MANGA
            lower.contains("libros") || lower.contains("books") -> LibrarySection.BOOKS
            format == DocumentFormat.CBZ -> LibrarySection.MANGA
            else -> LibrarySection.BOOKS
        }
    }
}
