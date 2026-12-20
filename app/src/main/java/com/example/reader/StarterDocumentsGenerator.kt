package com.example.reader

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object StarterDocumentsGenerator {

    fun createStarterEpub(targetFile: File) {
        if (targetFile.exists()) return
        targetFile.parentFile?.mkdirs()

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

            zip.putNextEntry(ZipEntry("OEBPS/content.opf"))
            zip.write(
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <package version="2.0" xmlns="http://www.idpf.org/2007/opf" unique-identifier="BookId">
                  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                    <dc:title>Essays on Quiet Reading</dc:title>
                    <dc:creator>Clara Vance</dc:creator>
                    <dc:language>en</dc:language>
                  </metadata>
                  <manifest>
                    <item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>
                    <item id="ch1" href="chapter1.xhtml" media-type="application/xhtml+xml"/>
                    <item id="ch2" href="chapter2.xhtml" media-type="application/xhtml+xml"/>
                    <item id="ch3" href="chapter3.xhtml" media-type="application/xhtml+xml"/>
                  </manifest>
                  <spine toc="ncx">
                    <itemref idref="ch1"/>
                    <itemref idref="ch2"/>
                    <itemref idref="ch3"/>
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
                      <navLabel><text>I. The Architecture of Attention</text></navLabel>
                      <content src="chapter1.xhtml"/>
                    </navPoint>
                    <navPoint id="n2" playOrder="2">
                      <navLabel><text>II. Paper, Ink, and Matte Surfaces</text></navLabel>
                      <content src="chapter2.xhtml"/>
                    </navPoint>
                    <navPoint id="n3" playOrder="3">
                      <navLabel><text>III. Marginalia &amp; Translation</text></navLabel>
                      <content src="chapter3.xhtml"/>
                    </navPoint>
                  </navMap>
                </ncx>
                """.trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("OEBPS/chapter1.xhtml"))
            zip.write(
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <html xmlns="http://www.w3.org/1999/xhtml">
                <head><title>I. The Architecture of Attention</title></head>
                <body>
                  <h1>I. The Architecture of Attention</h1>
                  <p>Deep reading requires an environment stripped of visual noise. When typography breathes and margins remain generous, the eye settles naturally into sustained comprehension.</p>
                  <blockquote>Simplicity is not the absence of detail; it is the deliberate removal of everything that competes with thought.</blockquote>
                  <p>Toca cualquier palabra de este párrafo o selecciona una frase entera para probar la traducción instantánea con DeepL o Google Traductor, o guarda tu primera anotación.</p>
                </body>
                </html>
                """.trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("OEBPS/chapter2.xhtml"))
            zip.write(
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <html xmlns="http://www.w3.org/1999/xhtml">
                <head><title>II. Paper, Ink, and Matte Surfaces</title></head>
                <body>
                  <h1>II. Paper, Ink, and Matte Surfaces</h1>
                  <p>Matte surfaces absorb glare rather than reflecting it. In low light, obsidian charcoal paired with warm ivory typography preserves contrast without fatiguing the retina.</p>
                  <p>Every deliberate pause between lines creates cognitive space. A well-crafted page feels less like a glowing screen and more like quiet stone paper.</p>
                </body>
                </html>
                """.trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("OEBPS/chapter3.xhtml"))
            zip.write(
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <html xmlns="http://www.w3.org/1999/xhtml">
                <head><title>III. Marginalia &amp; Translation</title></head>
                <body>
                  <h1>III. Marginalia &amp; Translation</h1>
                  <p>Annotations transform passive reading into an active dialogue across time. Recording a brief reflection beside an unfamiliar phrase anchors its meaning in memory.</p>
                  <p>Whenever you encounter an elusive idiom in another language, sending the entire sentence directly to DeepL or Google Translate keeps your reading momentum unbroken.</p>
                </body>
                </html>
                """.trimIndent().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()
        }
    }

    fun createStarterPdf(targetFile: File) {
        if (targetFile.exists()) return
        targetFile.parentFile?.mkdirs()

        val document = PdfDocument()
        val pages = listOf(
            "Cuaderno de Tipografía y Lectura" to listOf(
                "1. Principios de Diseño Mate",
                "Un entorno de lectura minimalista reduce la carga cognitiva eliminando adornos innecesarios, sombras intensas y colores saturados.",
                "Typography is the craft of endowing human language with a durable visual form. Subtle ink contrast and balanced line lengths invite prolonged concentration.",
                "Prueba a activar el modo oscuro desde la barra superior para invertir suavemente la lámina del PDF y leer con comodidad nocturna."
            ),
            "2. Anotaciones y Traducción Contextual" to listOf(
                "2. El Arte de la Anotación",
                "Subrayar una idea clave o redactar una nota breve al margen convierte cualquier documento técnico en una referencia viva.",
                "When reading foreign-language papers, context matters more than isolated vocabulary. Translating an entire sentence preserves nuance, tense, and idiomatic rhythm.",
                "Abre la Vista Texto en la barra del lector PDF para seleccionar cualquier palabra o frase entera y enviarla a DeepL o Google Traductor."
            )
        )

        val pageWidth = 595
        val pageHeight = 842
        val margin = 52

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#141414")
            textSize = 20f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#242424")
            textSize = 13.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#666666")
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        pages.forEachIndexed { index, (heading, paragraphs) ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            var y = 68f
            val contentWidth = pageWidth - margin * 2

            val titleLayout = StaticLayout.Builder
                .obtain(heading, 0, heading.length, titlePaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1.2f)
                .build()
            canvas.save()
            canvas.translate(margin.toFloat(), y)
            titleLayout.draw(canvas)
            canvas.restore()
            y += titleLayout.height + 24f

            canvas.drawLine(margin.toFloat(), y, (pageWidth - margin).toFloat(), y, footerPaint)
            y += 28f

            paragraphs.forEach { para ->
                val layout = StaticLayout.Builder
                    .obtain(para, 0, para.length, bodyPaint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(6f, 1.35f)
                    .build()
                canvas.save()
                canvas.translate(margin.toFloat(), y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + 20f
            }

            canvas.drawText(
                "Folio Guía de Lectura — Página ${index + 1} de ${pages.size}",
                margin.toFloat(),
                (pageHeight - 40).toFloat(),
                footerPaint
            )
            document.finishPage(page)
        }

        FileOutputStream(targetFile).use { out ->
            document.writeTo(out)
        }
        document.close()
    }
}
