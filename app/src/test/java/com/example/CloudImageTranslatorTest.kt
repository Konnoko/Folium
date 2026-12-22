package com.example

import com.example.data.local.UserGeminiKeyStore
import com.example.reader.CloudImageTranslator
import com.example.reader.CloudTranslationResult
import com.example.reader.NO_TEXT_SENTINEL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CloudImageTranslatorTest {

    @Test
    fun `maskApiKey hides middle characters safely`() {
        assertEquals("AIza••••9x2F", UserGeminiKeyStore.maskApiKey("AIzaSySampleKey9x2F"))
        assertEquals("••••", UserGeminiKeyStore.maskApiKey("short"))
    }

    @Test
    fun `stream preview hides sentinel prefix and shows real text`() {
        assertNull(CloudImageTranslator.sanitizeStreamPreview("[NO"))
        assertNull(CloudImageTranslator.sanitizeStreamPreview(NO_TEXT_SENTINEL))
        assertNull(CloudImageTranslator.sanitizeStreamPreview("   "))
        assertEquals("¿Y qué hay de las brujas?", CloudImageTranslator.sanitizeStreamPreview("  ¿Y qué hay de las brujas?  "))
    }

    @Test
    fun `finalizeStreamResult handles valid text, no text sentinel, and blank payload`() {
        val ok = CloudImageTranslator.finalizeStreamResult(
            rawText = "  ¿Y qué hay de las brujas?  ",
            normalizedLang = "es",
            genericErrorMessage = "error"
        )
        assertTrue(ok is CloudTranslationResult.Success)
        ok as CloudTranslationResult.Success
        assertEquals("¿Y qué hay de las brujas?", ok.translation.translatedText)
        assertEquals("es", ok.translation.targetLanguageCode)

        val none = CloudImageTranslator.finalizeStreamResult(
            rawText = NO_TEXT_SENTINEL,
            normalizedLang = "es",
            genericErrorMessage = "error"
        )
        assertTrue(none is CloudTranslationResult.NoTextDetected)

        val blank = CloudImageTranslator.finalizeStreamResult(
            rawText = "   ",
            normalizedLang = "es",
            genericErrorMessage = "empty error"
        )
        assertTrue(blank is CloudTranslationResult.Error)
        assertEquals("empty error", (blank as CloudTranslationResult.Error).message)
    }

    @Test
    fun `buildUserPromptText strictly enforces Spanish without transcribe-first ambiguity`() {
        val esPrompt = CloudImageTranslator.buildUserPromptText("es")
        assertTrue(esPrompt.contains("ESPAÑOL", ignoreCase = true))
        assertTrue(!esPrompt.contains("transcribe", ignoreCase = true))

        val enPrompt = CloudImageTranslator.buildUserPromptText("en")
        assertTrue(enPrompt.contains("English", ignoreCase = true))
    }

    @Test
    fun `saving favorite panel capture persists imagePath in Room and cleans up file on delete`() =
        kotlinx.coroutines.runBlocking {
            val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            val db = androidx.room.Room.inMemoryDatabaseBuilder(
                context,
                com.example.data.local.FolioDatabase::class.java
            ).allowMainThreadQueries().build()
            try {
                val repo = com.example.data.local.FolioRepository(
                    context = context,
                    dao = db.folioDao(),
                    preferencesRepository = com.example.data.local.PreferencesRepository(context)
                )
                val bookId = db.folioDao().insertBook(
                    com.example.data.model.BookEntity(
                        title = "Witch Hat Atelier Vol. 1",
                        author = "Kamome Shirahama",
                        format = com.example.data.model.DocumentFormat.CBZ.name,
                        librarySection = com.example.data.model.LibrarySection.MANGA.id,
                        localPath = "/tmp/witch_hat_01.cbz"
                    )
                )
                val sampleBmp = android.graphics.Bitmap.createBitmap(
                    240,
                    180,
                    android.graphics.Bitmap.Config.ARGB_8888
                )
                val savedPath = repo.savePanelCropFile(bookId, unitIndex = 3, bitmap = sampleBmp)
                sampleBmp.recycle()
                assertTrue(!savedPath.isNullOrBlank())
                val savedFile = java.io.File(savedPath!!)
                assertTrue(savedFile.exists() && savedFile.length() > 0L)

                repo.addAnnotation(
                    bookId = bookId,
                    unitIndex = 3,
                    unitLabel = "Pág. 4",
                    selectedText = "¿Un atleta siempre es atleta, incluso desde que nace?",
                    note = "Frase inicial",
                    toneId = "sage",
                    imagePath = savedPath
                )

                val stored = db.folioDao().getAnnotationsForBookOnce(bookId)
                assertEquals(1, stored.size)
                assertEquals(3, stored.first().unitIndex)
                assertEquals(savedPath, stored.first().imagePath)

                repo.deleteAnnotation(stored.first().id)
                assertTrue(db.folioDao().getAnnotationsForBookOnce(bookId).isEmpty())
                assertTrue(!savedFile.exists())
            } finally {
                db.close()
            }
        }
}
