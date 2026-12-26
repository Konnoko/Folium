package com.example.reader

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import com.example.data.model.AppLanguage
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object StarterDocumentsGenerator {

    fun starterTitle(language: AppLanguage): String = when (language) {
        AppLanguage.ES -> "Guía interactiva de Folium"
        AppLanguage.EN -> "Folium Interactive Guide"
    }

    fun starterAnnotationQuote(language: AppLanguage): String = when (language) {
        AppLanguage.ES -> "arrastra el agarrador izquierdo hacia arriba o el agarrador derecho hacia abajo"
        AppLanguage.EN -> "drag the upward left handle or the downward right handle"
    }

    fun starterAnnotationNote(language: AppLanguage): String = when (language) {
        AppLanguage.ES -> "Ejemplo de nota: toca cualquier anotación para editarla o saltar a su capítulo."
        AppLanguage.EN -> "Sample note: tap any annotation to edit it or jump straight to its chapter."
    }

    fun createFoliumShowcaseEpub(targetFile: File, language: AppLanguage) {
        targetFile.parentFile?.mkdirs()

        val isEn = language == AppLanguage.EN
        val bookTitle = starterTitle(language)
        val langCode = if (isEn) "en" else "es"

        val ch1Title = if (isEn) "1. Selection, Handles & Tap Zone" else "1. Selección, agarradores y zona táctil"
        val ch2Title = if (isEn) "2. DeepL & Google Translate" else "2. Traducción con DeepL y Google"
        val ch3Title = if (isEn) "3. Notes, Tones & Reading Themes" else "3. Notas, tonos y temas mate"
        val ch4Title = if (isEn) "4. Covers, Favorites & Manga" else "4. Carátulas, favoritos y Manga"

        val ch1Body = if (isEn) {
            """
            <h1>$ch1Title</h1>
            <p>Welcome to Folium. Tap any single word such as serenity or perspective to highlight it instantly without interrupting your flow.</p>
            <p>Double-tap any line in this paragraph to select the full sentence. Then drag the upward left handle or the downward right handle to adjust the exact range without covering the text.</p>
            <blockquote>Move and resize each edge tap zone independently (even partially off the edge), pick Rectangle, Rounded, or Pill shapes, and adjust their transparency from 0% to 100%.</blockquote>
            <p>On the bottom selection bar, switch between Word and Sentence, check the live word count, and fine-tune both edges with Start (+ / −) and End (− / +).</p>
            <p>How Start and End work: Start + adds the previous word on the left, while Start − removes the first selected word. End − removes the last selected word, while End + adds the next word on the right. If a button looks dimmed, you have reached the paragraph edge or only one word remains.</p>
            """.trimIndent()
        } else {
            """
            <h1>$ch1Title</h1>
            <p>Bienvenido a Folium. Toca una sola palabra como serenidad o perspectiva para seleccionarla al instante sin perder el hilo de la lectura.</p>
            <p>Haz doble toque sobre cualquier línea de este párrafo para seleccionar la frase completa. Después, arrastra el agarrador izquierdo hacia arriba o el agarrador derecho hacia abajo para ajustar el fragmento sin tapar el texto.</p>
            <blockquote>Mueve y redimensiona cada zona táctil por separado (incluso parcialmente fuera del borde), elige su forma (Rectángulo, Redondeado o Cápsula) y ajusta su transparencia entre 0% y 100%.</blockquote>
            <p>En la barra inferior de selección puedes alternar entre Palabra y Frase entera, ver el contador de palabras y ajustar ambos bordes con Inicio (+ / −) y Fin (− / +).</p>
            <p>Cómo funcionan Inicio y Fin: Inicio + añade la palabra anterior a la izquierda e Inicio − quita la primera palabra seleccionada. Fin − quita la última palabra seleccionada y Fin + añade la palabra siguiente a la derecha. Si un botón se ve atenuado, ya llegaste al borde del párrafo o queda una sola palabra.</p>
            """.trimIndent()
        }

        val ch2Body = if (isEn) {
            """
            <h1>$ch2Title</h1>
            <p>Try selecting any foreign word or full sentence below to send it straight to DeepL or Google Translate with natural, non-literal context.</p>
            <p>Ejemplo en español: Leer sin prisas convierte fragmentos dispersos en comprensión duradera, incluso cuando un modismo desconocido te hace detenerte a mitad de frase.</p>
            <p>Exemple en français : La sérénité d'une page sobre et bien composée invite l'esprit à s'attarder sur chaque nuance entre les lignes.</p>
            <blockquote>Leseprobe auf Deutsch: Ruhiges Lesen auf mattem Papier schont die Augen und bewahrt die Konzentration über lange Kapitel hinweg.</blockquote>
            <p>Save translations on the sentence: when DeepL or Google Translate opens, copy the translation and return to Folium. A quick banner will offer to save it on your highlighted sentence so you can tap that highlight later and read the translation instantly without opening the translator again.</p>
            <p>If you prefer opening one translator directly without asking each time, set your default choice in Settings → Translator on selection.</p>
            """.trimIndent()
        } else {
            """
            <h1>$ch2Title</h1>
            <p>Prueba a seleccionar palabras o frases completas en otro idioma en los párrafos siguientes para enviarlas directamente a DeepL o Google Traductor manteniendo el contexto natural.</p>
            <p>Example in English: Reading with unhurried attention turns scattered fragments into lasting insight, even when an unfamiliar idiom makes you pause mid-sentence.</p>
            <p>Second practice sentence: Serendipity often arrives when you slow down enough to notice quiet details tucked between the margins of a well-worn page.</p>
            <blockquote>Exemple en français : Prendre le temps de comprendre une phrase entière préserve toujours sa nuance et son rythme d'origine.</blockquote>
            <p>Guarda la traducción en la frase: al abrir DeepL o Google Traductor, copia la traducción y vuelve a Folium. Aparecerá un aviso rápido para guardarla sobre la oración remarcada; después, al tocar esa zona volverás a ver la traducción al instante sin abrir el traductor otra vez.</p>
            <p>Si prefieres abrir siempre tu traductor favorito sin preguntar cada vez, configúralo en Ajustes → Traductor al seleccionar.</p>
            """.trimIndent()
        }

        val ch3Body = if (isEn) {
            """
            <h1>$ch3Title</h1>
            <p>Select any passage in this chapter and tap Highlight or Annotate. Choose from six matte highlight tones — Graphite, Sand, Sage, Clay, Sky, or Lavender — or pick any custom color, and optionally write your own note or translation.</p>
            <p>In the main library, tap the Notes filter to browse every saved quote in a clean vertical feed with the book title underneath. Tapping any note takes you straight to that exact page or chapter.</p>
            <blockquote>Comfortable reading at any hour: switch between White, Black, and AMOLED reading themes from the top bar or Reading settings.</blockquote>
            <p>Open Reading settings at the top right to resize text (A- / A+), tune line spacing, pick your default translator, add the book to favorites, and adjust reading gestures at the bottom.</p>
            """.trimIndent()
        } else {
            """
            <h1>$ch3Title</h1>
            <p>Selecciona cualquier fragmento de este capítulo y pulsa Remarcar o Anotar. Elige entre seis tonos de subrayado mate — Grafito, Arena, Salvia, Arcilla, Cielo o Lavanda — o escoge cualquier color personalizado, y añade opcionalmente tu nota o traducción.</p>
            <p>En la biblioteca principal, abre la pestaña Notas para ver todas tus citas en vertical junto al título del libro debajo; al tocar una nota irás directo a esa página o capítulo exacto.</p>
            <blockquote>Lectura cómoda a cualquier hora: alterna entre los temas de lectura Blanco, Negro y AMOLED desde el icono superior o desde los ajustes de lectura.</blockquote>
            <p>Abre los ajustes de lectura arriba a la derecha para ajustar el tamaño de letra (A- / A+), el interlineado, tu traductor predeterminado, añadir el libro a favoritos y configurar los gestos al final.</p>
            """.trimIndent()
        }

        val ch4Body = if (isEn) {
            """
            <h1>$ch4Title</h1>
            <p>In the main library, every document shows its real cover thumbnail in both List and Grid layouts. Tap Books to smoothly reveal the All, PDF, and EPUB filters, or open each book menu to move any file between Books and Manga or delete it.</p>
            <p>In Settings → Folium folder, Folium creates its workspace folder and automatically checks for new files at startup (which you can toggle off or trigger manually anytime).</p>
            <blockquote>Personalize your reading space in Settings: switch between English and Español, pick List or Grid layout, and switch between Light, Dark, and Auto themes.</blockquote>
            """.trimIndent()
        } else {
            """
            <h1>$ch4Title</h1>
            <p>En la biblioteca principal, cada documento muestra su carátula en Lista o Cuadrícula. Pulsa Libros para desplegar con suavidad las opciones Todos, PDF y EPUB, o abre el menú de cada tarjeta para mover cualquier archivo entre Libros y Manga o eliminarlo.</p>
            <p>En Ajustes → Carpeta Folium, Folium crea su carpeta de biblioteca y detecta archivos nuevos automáticamente al iniciar la aplicación (con opción para desactivarlo o escanear al momento).</p>
            <blockquote>Personaliza tu espacio de lectura en Ajustes: cambia entre Español e English, alterna entre vista Lista o Cuadrícula y elige entre los temas Claro, Oscuro o Auto.</blockquote>
            """.trimIndent()
        }

        val coverBytes = renderMinimalistCoverPng(isEn)

        ZipOutputStream(FileOutputStream(targetFile)).use { zip ->
            // mimetype must be first
            zip.putNextEntry(ZipEntry("mimetype"))
            zip.write("application/epub+zip".toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("META-INF/container.xml"))
            zip.write(
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                  <rootfiles>
                    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
                  </rootfiles>
                </container>
                """.trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("OEBPS/cover.png"))
            zip.write(coverBytes)
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("OEBPS/content.opf"))
            zip.write(
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <package version="2.0" xmlns="http://www.idpf.org/2007/opf" unique-identifier="BookId">
                  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                    <dc:title>$bookTitle</dc:title>
                    <dc:creator>Folium</dc:creator>
                    <dc:language>$langCode</dc:language>
                    <meta name="cover" content="cover-img"/>
                  </metadata>
                  <manifest>
                    <item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>
                    <item id="cover-img" href="cover.png" media-type="image/png" properties="cover-image"/>
                    <item id="ch1" href="chapter1.xhtml" media-type="application/xhtml+xml"/>
                    <item id="ch2" href="chapter2.xhtml" media-type="application/xhtml+xml"/>
                    <item id="ch3" href="chapter3.xhtml" media-type="application/xhtml+xml"/>
                    <item id="ch4" href="chapter4.xhtml" media-type="application/xhtml+xml"/>
                  </manifest>
                  <spine toc="ncx">
                    <itemref idref="ch1"/>
                    <itemref idref="ch2"/>
                    <itemref idref="ch3"/>
                    <itemref idref="ch4"/>
                  </spine>
                </package>
                """.trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("OEBPS/toc.ncx"))
            zip.write(
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1">
                  <navMap>
                    <navPoint id="n1" playOrder="1">
                      <navLabel><text>$ch1Title</text></navLabel>
                      <content src="chapter1.xhtml"/>
                    </navPoint>
                    <navPoint id="n2" playOrder="2">
                      <navLabel><text>$ch2Title</text></navLabel>
                      <content src="chapter2.xhtml"/>
                    </navPoint>
                    <navPoint id="n3" playOrder="3">
                      <navLabel><text>$ch3Title</text></navLabel>
                      <content src="chapter3.xhtml"/>
                    </navPoint>
                    <navPoint id="n4" playOrder="4">
                      <navLabel><text>$ch4Title</text></navLabel>
                      <content src="chapter4.xhtml"/>
                    </navPoint>
                  </navMap>
                </ncx>
                """.trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            listOf(
                "OEBPS/chapter1.xhtml" to (ch1Title to ch1Body),
                "OEBPS/chapter2.xhtml" to (ch2Title to ch2Body),
                "OEBPS/chapter3.xhtml" to (ch3Title to ch3Body),
                "OEBPS/chapter4.xhtml" to (ch4Title to ch4Body)
            ).forEach { (entryName, pair) ->
                val (title, body) = pair
                zip.putNextEntry(ZipEntry(entryName))
                zip.write(
                    """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <html xmlns="http://www.w3.org/1999/xhtml">
                    <head><title>$title</title></head>
                    <body>
                    $body
                    </body>
                    </html>
                    """.trimIndent().toByteArray(Charsets.UTF_8)
                )
                zip.closeEntry()
            }
        }
    }

    private fun renderMinimalistCoverPng(isEn: Boolean): ByteArray {
        val width = 420
        val height = 600
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Matte sage paper cover backdrop
        canvas.drawColor(Color.parseColor("#DFE6D8"))

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B3BEA8")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRect(22f, 22f, width - 22f, height - 22f, borderPaint)

        // Spine rule
        val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A251B")
            style = Paint.Style.STROKE
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        // Minimalist fine botanical branch mark
        val cx = width / 2f
        val baseY = 250f
        canvas.drawLine(cx, baseY + 56f, cx, baseY - 20f, inkPaint)

        val leftLeaf = Path().apply {
            moveTo(cx, baseY + 14f)
            quadTo(cx - 56f, baseY + 10f, cx - 64f, baseY - 44f)
            quadTo(cx - 10f, baseY - 38f, cx, baseY + 14f)
        }
        val rightLeaf = Path().apply {
            moveTo(cx, baseY + 6f)
            quadTo(cx + 56f, baseY + 2f, cx + 64f, baseY - 52f)
            quadTo(cx + 10f, baseY - 46f, cx, baseY + 6f)
        }
        canvas.drawPath(leftLeaf, inkPaint)
        canvas.drawPath(rightLeaf, inkPaint)
        canvas.drawLine(cx - 10f, baseY - 4f, cx - 44f, baseY - 30f, inkPaint)
        canvas.drawLine(cx + 10f, baseY - 12f, cx + 44f, baseY - 38f, inkPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A251B")
            textAlign = Paint.Align.CENTER
            textSize = 46f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        canvas.drawText("Folium", cx, 396f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475748")
            textAlign = Paint.Align.CENTER
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(
            if (isEn) "Interactive Guide" else "Guía interactiva",
            cx,
            436f,
            subPaint
        )

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        bitmap.recycle()
        return out.toByteArray()
    }
}
