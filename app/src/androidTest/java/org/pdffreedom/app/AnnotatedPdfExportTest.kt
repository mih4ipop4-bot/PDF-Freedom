package org.pdffreedom.app

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.geometry.Offset
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class AnnotatedPdfExportTest {
    @Test
    fun exportWritesAllAnnotationTypesAndLeavesSourceUnchanged() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)

        val source = File(context.cacheDir, "annotation-source.pdf")
        val destination = File(context.cacheDir, "annotation-export.pdf")
        PDDocument().use { document ->
            document.addPage(PDPage())
            document.save(source)
        }

        try {
            exportAnnotatedPdf(
                context = context,
                sourceUri = Uri.fromFile(source),
                destinationUri = Uri.fromFile(destination),
                notes = mapOf(0 to "Notiță de verificare"),
                drawings = mapOf(
                    0 to listOf(
                        DrawingStroke(
                            points = listOf(Offset(0.1f, 0.2f), Offset(0.7f, 0.8f)),
                            colorArgb = 0xFF1565C0.toInt(),
                            widthDp = 3f
                        )
                    )
                ),
                highlights = mapOf(0 to listOf(PageHighlight(0.1f, 0.1f, 0.5f, 0.2f))),
                stamps = mapOf(0 to listOf("Approved")),
                textBoxes = mapOf(0 to listOf(PageTextBox("Casetă text cu diacritice: ș ț ă", 0.2f, 0.3f))),
                signatures = mapOf(
                    0 to listOf(
                        PageSignature("Semnătură tipărită", 0.1f, 0.7f),
                        PageSignature(
                            "",
                            0.55f,
                            0.7f,
                            listOf(Offset(0.1f, 0.2f), Offset(0.5f, 0.5f), Offset(-1f, -1f), Offset(0.7f, 0.8f))
                        )
                    )
                )
            )

            assertTrue("Exported PDF should exist and be non-empty", destination.exists() && destination.length() > 0)

            source.inputStream().use { input -> PDDocument.load(input).use { original ->
                assertTrue("Source PDF must remain unchanged", original.getPage(0).annotations.isEmpty())
            } }

            destination.inputStream().use { input -> PDDocument.load(input).use { exported ->
                val page = exported.getPage(0)
                val subtypes = page.annotations.map { it.subtype }.toSet()
                assertTrue("Sticky note annotation missing", "Text" in subtypes)
                assertTrue("Highlight annotation missing", "Square" in subtypes)
                assertTrue("Rubber stamp annotation missing", "Stamp" in subtypes)

                val imageCount = page.resources.xObjectNames.count { name ->
                    page.resources.getXObject(name) is PDImageXObject
                }
                assertTrue("Expected text-box and both signature images; found $imageCount", imageCount >= 3)
            } }
        } finally {
            source.delete()
            destination.delete()
        }
    }
}
