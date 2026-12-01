package org.pdffreedom.app

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Button
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PdfFreedomApp() }
    }
}

internal fun documentStorageKey(documentUri: String): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256")
        .digest(documentUri.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { byte -> "%02x".format(byte) }
}


private fun exportPdfWithCurrentPageRotated(
    context: android.content.Context,
    sourceUri: Uri,
    destinationUri: Uri,
    pageIndex: Int
) {
    com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
    val input = context.contentResolver.openInputStream(sourceUri)
        ?: throw IllegalStateException("Unable to open source PDF")
    input.use { stream ->
        com.tom_roush.pdfbox.pdmodel.PDDocument.load(stream).use { document ->
            require(pageIndex in 0 until document.numberOfPages) { "Page is out of range" }
            val page = document.getPage(pageIndex)
            page.rotation = (page.rotation + 90) % 360
            val output = context.contentResolver.openOutputStream(destinationUri, "w")
                ?: throw IllegalStateException("Unable to create destination PDF")
            output.use { document.save(it) }
        }
    }
}

private fun mergePdfDocuments(
    context: android.content.Context,
    sourceUris: List<Uri>,
    destinationUri: Uri
) {
    require(sourceUris.size >= 2) { "Select at least two PDF files" }
    com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
    com.tom_roush.pdfbox.pdmodel.PDDocument().use { merged ->
        sourceUris.forEach { uri ->
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Unable to open a selected PDF")
            input.use { stream ->
                com.tom_roush.pdfbox.pdmodel.PDDocument.load(stream).use { source ->
                    for (index in 0 until source.numberOfPages) {
                        merged.importPage(source.getPage(index))
                    }
                }
            }
        }
        require(merged.numberOfPages > 0) { "No pages were found in selected PDFs" }
        val output = context.contentResolver.openOutputStream(destinationUri, "w")
            ?: throw IllegalStateException("Unable to create destination PDF")
        output.use { merged.save(it) }
    }
}

internal fun fitImageWithinPage(
    imageWidth: Int,
    imageHeight: Int,
    pageWidth: Float,
    pageHeight: Float,
    maxPageFraction: Float
): Pair<Float, Float> {
    require(imageWidth > 0 && imageHeight > 0) { "Image dimensions must be positive" }
    require(pageWidth > 0f && pageHeight > 0f) { "Page dimensions must be positive" }
    require(maxPageFraction in 0.1f..0.8f) { "Image scale is out of range" }
    val scale = minOf(
        pageWidth * maxPageFraction / imageWidth,
        pageHeight * maxPageFraction / imageHeight
    )
    return (imageWidth * scale) to (imageHeight * scale)
}

internal fun imagePositionWithinPage(
    pageOriginX: Float,
    pageOriginY: Float,
    pageWidth: Float,
    pageHeight: Float,
    imageWidth: Float,
    imageHeight: Float,
    horizontalPosition: Float,
    verticalPosition: Float
): Pair<Float, Float> {
    require(horizontalPosition in 0f..1f && verticalPosition in 0f..1f) {
        "Image position must be between 0 and 1"
    }
    require(pageWidth >= imageWidth && pageHeight >= imageHeight) {
        "Image must fit inside the page"
    }
    return (pageOriginX + (pageWidth - imageWidth) * horizontalPosition) to
        (pageOriginY + (pageHeight - imageHeight) * verticalPosition)
}

private fun pageImageResourceNames(
    page: com.tom_roush.pdfbox.pdmodel.PDPage
): List<com.tom_roush.pdfbox.cos.COSName> {
    val resources = page.resources ?: return emptyList()
    return resources.xObjectNames.filter { name ->
        resources.getXObject(name) is com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
    }.toList()
}

internal fun checkedImageResourceIndex(imageCount: Int, selectedIndex: Int): Int {
    require(imageCount > 0) { "No replaceable images found on this page" }
    require(selectedIndex in 0 until imageCount) { "Image selection is out of range" }
    return selectedIndex
}

private fun countReplaceablePageImages(
    context: android.content.Context,
    sourcePdfUri: Uri,
    pageIndex: Int
): Int {
    com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
    val input = context.contentResolver.openInputStream(sourcePdfUri)
        ?: throw IllegalStateException("Unable to open source PDF")
    return input.use { stream ->
        com.tom_roush.pdfbox.pdmodel.PDDocument.load(stream).use { document ->
            require(pageIndex in 0 until document.numberOfPages) { "Page is out of range" }
            pageImageResourceNames(document.getPage(pageIndex)).size
        }
    }
}

private fun replaceImageOnPdfPage(
    context: android.content.Context,
    sourcePdfUri: Uri,
    replacementImageUri: Uri,
    destinationUri: Uri,
    pageIndex: Int,
    imageIndex: Int
) {
    com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
    val imageBytes = context.contentResolver.openInputStream(replacementImageUri)?.use { it.readBytes() }
        ?: throw IllegalStateException("Unable to read replacement image")
    require(imageBytes.isNotEmpty()) { "Replacement image is empty" }
    val input = context.contentResolver.openInputStream(sourcePdfUri)
        ?: throw IllegalStateException("Unable to open source PDF")
    input.use { stream ->
        com.tom_roush.pdfbox.pdmodel.PDDocument.load(stream).use { document ->
            require(pageIndex in 0 until document.numberOfPages) { "Page is out of range" }
            val page = document.getPage(pageIndex)
            val resources = page.resources
                ?: throw IllegalStateException("Page has no image resources")
            val imageNames = pageImageResourceNames(page)
            val selectedIndex = checkedImageResourceIndex(imageNames.size, imageIndex)
            val replacement = com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
                .createFromByteArray(document, imageBytes, "replacement-image")
            resources.put(imageNames[selectedIndex], replacement)
            val output = context.contentResolver.openOutputStream(destinationUri, "w")
                ?: throw IllegalStateException("Unable to create destination PDF")
            output.use { document.save(it) }
        }
    }
}

private fun insertImageIntoPdfPage(
    context: android.content.Context,
    sourcePdfUri: Uri,
    imageUri: Uri,
    destinationUri: Uri,
    pageIndex: Int,
    maxPageFraction: Float,
    horizontalPosition: Float,
    verticalPosition: Float
) {
    require(maxPageFraction in 0.1f..0.8f) { "Image scale is out of range" }
    com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
    val imageBytes = context.contentResolver.openInputStream(imageUri)?.use { it.readBytes() }
        ?: throw IllegalStateException("Unable to read selected image")
    require(imageBytes.isNotEmpty()) { "Selected image is empty" }
    val pdfInput = context.contentResolver.openInputStream(sourcePdfUri)
        ?: throw IllegalStateException("Unable to open source PDF")
    pdfInput.use { stream ->
        com.tom_roush.pdfbox.pdmodel.PDDocument.load(stream).use { document ->
            require(pageIndex in 0 until document.numberOfPages) { "Page is out of range" }
            val page = document.getPage(pageIndex)
            val image = com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
                .createFromByteArray(document, imageBytes, "inserted-image")
            val bounds = page.mediaBox
            val (width, height) = fitImageWithinPage(
                image.width, image.height, bounds.width, bounds.height, maxPageFraction
            )
            val (x, y) = imagePositionWithinPage(
                bounds.lowerLeftX, bounds.lowerLeftY, bounds.width, bounds.height,
                width, height, horizontalPosition, verticalPosition
            )
            com.tom_roush.pdfbox.pdmodel.PDPageContentStream(
                document,
                page,
                com.tom_roush.pdfbox.pdmodel.PDPageContentStream.AppendMode.APPEND,
                true,
                true
            ).use { content -> content.drawImage(image, x, y, width, height) }
            val output = context.contentResolver.openOutputStream(destinationUri, "w")
                ?: throw IllegalStateException("Unable to create destination PDF")
            output.use { document.save(it) }
        }
    }
}

internal fun splitPageRanges(pageCount: Int, pageIndex: Int): Pair<IntRange, IntRange> {
    require(pageCount >= 2) { "A PDF needs at least two pages to split" }
    require(pageIndex in 0 until pageCount - 1) { "Choose a page before the final page" }
    return (0..pageIndex) to (pageIndex + 1 until pageCount)
}

private fun splitPdfAfterPage(
    context: android.content.Context,
    sourceUri: Uri,
    firstDestinationUri: Uri,
    secondDestinationUri: Uri,
    pageIndex: Int
) {
    com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
    val input = context.contentResolver.openInputStream(sourceUri)
        ?: throw IllegalStateException("Unable to open source PDF")
    input.use { stream ->
        com.tom_roush.pdfbox.pdmodel.PDDocument.load(stream).use { source ->
            val (firstRange, secondRange) = splitPageRanges(source.numberOfPages, pageIndex)
            com.tom_roush.pdfbox.pdmodel.PDDocument().use { first ->
                com.tom_roush.pdfbox.pdmodel.PDDocument().use { second ->
                    firstRange.forEach { index -> first.importPage(source.getPage(index)) }
                    secondRange.forEach { index -> second.importPage(source.getPage(index)) }
                    val firstOutput = context.contentResolver.openOutputStream(firstDestinationUri, "w")
                        ?: throw IllegalStateException("Unable to create first PDF part")
                    firstOutput.use { first.save(it) }
                    val secondOutput = context.contentResolver.openOutputStream(secondDestinationUri, "w")
                        ?: throw IllegalStateException("Unable to create second PDF part")
                    secondOutput.use { second.save(it) }
                }
            }
        }
    }
}

private fun exportSinglePagePdf(
    context: android.content.Context,
    sourceUri: Uri,
    destinationUri: Uri,
    pageIndex: Int
) {
    com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
    val input = context.contentResolver.openInputStream(sourceUri)
        ?: throw IllegalStateException("Unable to open source PDF")
    input.use { stream ->
        com.tom_roush.pdfbox.pdmodel.PDDocument.load(stream).use { source ->
            require(pageIndex in 0 until source.numberOfPages) { "Page is out of range" }
            com.tom_roush.pdfbox.pdmodel.PDDocument().use { extracted ->
                extracted.importPage(source.getPage(pageIndex))
                val output = context.contentResolver.openOutputStream(destinationUri, "w")
                    ?: throw IllegalStateException("Unable to create destination PDF")
                output.use { extracted.save(it) }
            }
        }
    }
}

private fun exportPdfWithPageOperation(
    context: android.content.Context,
    sourceUri: Uri,
    destinationUri: Uri,
    pageIndex: Int,
    operation: String
) {
    com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
    val input = context.contentResolver.openInputStream(sourceUri)
        ?: throw IllegalStateException("Unable to open source PDF")
    input.use { stream ->
        com.tom_roush.pdfbox.pdmodel.PDDocument.load(stream).use { document ->
            require(document.numberOfPages > 1 || operation != "delete") {
                "A PDF must contain at least one page"
            }
            require(pageIndex in 0 until document.numberOfPages) { "Page is out of range" }
            val pages = document.pages
            when (operation) {
                "delete" -> document.removePage(pageIndex)
                "up" -> {
                    require(pageIndex > 0) { "Page is already first" }
                    val page = document.getPage(pageIndex)
                    val previous = document.getPage(pageIndex - 1)
                    pages.remove(page)
                    pages.insertBefore(page, previous)
                }
                "down" -> {
                    require(pageIndex < document.numberOfPages - 1) { "Page is already last" }
                    val page = document.getPage(pageIndex)
                    val next = document.getPage(pageIndex + 1)
                    pages.remove(page)
                    pages.insertAfter(page, next)
                }
                else -> throw IllegalArgumentException("Unknown page operation")
            }
            val output = context.contentResolver.openOutputStream(destinationUri, "w")
                ?: throw IllegalStateException("Unable to create destination PDF")
            output.use { document.save(it) }
        }
    }
}

private data class RenderedPage(val bitmap: Bitmap, val pageCount: Int)
private data class PdfSearchResult(val pageIndex: Int, val snippet: String)
internal data class DrawingStroke(val points: List<Offset>, val colorArgb: Int, val widthDp: Float)
internal data class PageHighlight(val left: Float, val top: Float, val right: Float, val bottom: Float)
internal data class PageTextBox(val text: String, val left: Float, val top: Float)
internal data class PageSignature(val text: String, val left: Float, val top: Float, val points: List<Offset> = emptyList())

internal fun normalizeSearchText(value: String): String {
    val decomposed = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
    return decomposed
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase(java.util.Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()
        .replace(Regex("\\s+"), " ")
}

internal fun matchingSearchSnippet(text: String, query: String, maxLength: Int = 120): String {
    require(maxLength >= 4) { "Snippet length must be at least 4 characters" }
    val matchingLine = text.lineSequence()
        .firstOrNull { matchesSearchQuery(it, query) }
        ?.trim()
        .orEmpty()
    return if (matchingLine.length > maxLength) {
        matchingLine.take(maxLength - 1) + "…"
    } else matchingLine
}

internal fun matchesSearchQuery(text: String, query: String): Boolean =
    query.isNotBlank() && normalizeSearchText(text).contains(normalizeSearchText(query))

private fun searchPdfText(
    context: android.content.Context,
    uri: Uri,
    query: String
): List<PdfSearchResult> {
    com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
    val input = context.contentResolver.openInputStream(uri)
        ?: throw IllegalStateException("Unable to open PDF")
    input.use { stream ->
        com.tom_roush.pdfbox.pdmodel.PDDocument.load(stream).use { document ->
            val stripper = com.tom_roush.pdfbox.text.PDFTextStripper()
            val results = mutableListOf<PdfSearchResult>()
            for (pageNumber in 1..document.numberOfPages) {
                stripper.startPage = pageNumber
                stripper.endPage = pageNumber
                val pageText = stripper.getText(document)
                if (matchesSearchQuery(pageText, query)) {
                    val matchingLine = pageText.lineSequence()
                        .firstOrNull { matchesSearchQuery(it, query) }
                        ?.trim()
                        .orEmpty()
                    val snippet = if (matchingLine.length > 120) {
                        matchingLine.take(117) + "…"
                    } else matchingLine
                    results.add(PdfSearchResult(pageNumber - 1, snippet))
                }
            }
            return results
        }
    }
}

private fun ocrSearchPdfText(
    context: android.content.Context,
    uri: Uri,
    query: String
): List<PdfSearchResult> {
    val recognizer = com.google.mlkit.vision.text.TextRecognition.getClient(
        com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS
    )
    val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
        ?: throw IllegalStateException("Unable to open PDF")
    try {
        descriptor.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val results = mutableListOf<PdfSearchResult>()
                for (index in 0 until renderer.pageCount) {
                    renderer.openPage(index).use { page ->
                        val scale = minOf(1f, 1600f / maxOf(page.width, page.height))
                        val bitmap = Bitmap.createBitmap(
                            (page.width * scale).toInt().coerceAtLeast(1),
                            (page.height * scale).toInt().coerceAtLeast(1),
                            Bitmap.Config.ARGB_8888
                        )
                        try {
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val image = com.google.mlkit.vision.common.InputImage.fromBitmap(bitmap, 0)
                            val recognized = com.google.android.gms.tasks.Tasks.await(recognizer.process(image))
                            val fullText = recognized.text
                            if (matchesSearchQuery(fullText, query)) {
                                results.add(PdfSearchResult(index, matchingSearchSnippet(fullText, query)))
                            }
                        } finally {
                            bitmap.recycle()
                        }
                    }
                }
                return results
            }
        }
    } finally {
        recognizer.close()
    }
}

internal fun encodeStrokes(strokes: List<DrawingStroke>): String = "v2#" +
    strokes.joinToString("|") { stroke ->
        "${stroke.colorArgb},${stroke.widthDp}:" +
            stroke.points.joinToString(";") { point -> "${point.x},${point.y}" }
    }

internal fun decodeStrokes(encoded: String): List<DrawingStroke> {
    if (encoded.isBlank()) return emptyList()
    if (!encoded.startsWith("v2#")) {
        // Migrate drawings saved by earlier versions (red, 3dp).
        return encoded.split("|").mapNotNull { stroke ->
            val points = stroke.split(";").mapNotNull { pair ->
                val values = pair.split(",")
                if (values.size != 2) null else {
                    val x = values[0].toFloatOrNull()
                    val y = values[1].toFloatOrNull()
                    if (x == null || y == null || !x.isFinite() || !y.isFinite()) null
                    else Offset(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
                }
            }
            points.takeIf { it.isNotEmpty() }?.let {
                DrawingStroke(it, 0xFFE53935.toInt(), 3f)
            }
        }
    }
    return encoded.removePrefix("v2#").split("|").mapNotNull { item ->
        val separator = item.indexOf(':')
        if (separator <= 0) return@mapNotNull null
        val style = item.substring(0, separator).split(",")
        if (style.size != 2) return@mapNotNull null
        val color = style[0].toIntOrNull() ?: return@mapNotNull null
        val parsedWidth = style[1].toFloatOrNull() ?: return@mapNotNull null
        if (!parsedWidth.isFinite()) return@mapNotNull null
        val width = parsedWidth.coerceIn(1f, 16f)
        val points = item.substring(separator + 1).split(";").mapNotNull { pair ->
            val values = pair.split(",")
            if (values.size != 2) null else {
                val x = values[0].toFloatOrNull()
                val y = values[1].toFloatOrNull()
                if (x == null || y == null || !x.isFinite() || !y.isFinite()) null
                else Offset(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
            }
        }
        points.takeIf { it.isNotEmpty() }?.let { DrawingStroke(it, color, width) }
    }
}

@Composable
private fun PdfAnnotationPreview(
    textBoxes: List<PageTextBox>,
    stamps: List<String>,
    stickyNote: String
) {
    if (textBoxes.isEmpty() && stamps.isEmpty() && stickyNote.isBlank()) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        textBoxes.forEach { textBox ->
            Box(
                Modifier
                    .offset(
                        x = maxWidth * textBox.left.coerceIn(0f, 1f),
                        y = maxHeight * textBox.top.coerceIn(0f, 1f)
                    )
                    .fillMaxWidth(0.7f)
                    .background(Color.White.copy(alpha = 0.88f), RoundedCornerShape(4.dp))
                    .border(1.dp, Color(0xFF64748B), RoundedCornerShape(4.dp))
                    .padding(6.dp)
            ) {
                Text(
                    textBox.text,
                    color = Color(0xFF172033),
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    maxLines = 12
                )
            }
        }
        stamps.forEachIndexed { index, stamp ->
            val stampLabel = when (stamp) {
                "Approved" -> "APROBAT"
                "Draft" -> "CIORNĂ"
                "Confidential" -> "CONFIDENȚIAL"
                else -> stamp.uppercase()
            }
            val stampColor = when (stamp) {
                "Approved" -> Color(0xFF16845B)
                "Draft" -> Color(0xFFB7791F)
                "Confidential" -> Color(0xFFB42335)
                else -> Color(0xFF315B8A)
            }
            Text(
                stampLabel,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = (24 + index * 8).dp, y = (-(24 + index * 8)).dp)
                    .border(2.dp, stampColor, RoundedCornerShape(5.dp))
                    .background(Color.White.copy(alpha = 0.82f), RoundedCornerShape(5.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                color = stampColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        if (stickyNote.isNotBlank()) {
            Row(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .widthIn(max = maxWidth * 0.55f)
                    .background(Color(0xFFFFF3A6).copy(alpha = 0.96f), RoundedCornerShape(8.dp))
                    .border(1.dp, Color(0xFFD8B84A), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text("📝", fontSize = 14.sp)
                Spacer(Modifier.width(5.dp))
                Text(
                    stickyNote,
                    color = Color(0xFF493B16),
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    maxLines = 5
                )
            }
        }
    }
}

@Composable
private fun PdfSignaturePreview(signatures: List<PageSignature>) {
    if (signatures.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        signatures.forEach { signature ->
            val signatureWidth = maxWidth * 0.48f
            val signatureHeight = signatureWidth / 3f
            Box(
                Modifier
                    .offset(
                        x = (maxWidth - signatureWidth) * signature.left.coerceIn(0f, 1f),
                        y = (maxHeight - signatureHeight) * signature.top.coerceIn(0f, 1f)
                    )
                    .width(signatureWidth)
                    .height(signatureHeight)
            ) {
                if (signature.points.isNotEmpty()) {
                    Canvas(Modifier.fillMaxSize()) {
                        val path = Path()
                        var hasPoint = false
                        signature.points.forEachIndexed { index, point ->
                            if (point.x == -1f && point.y == -1f) {
                                hasPoint = false
                            } else {
                                val x = 28f / 900f * size.width + point.x.coerceIn(0f, 1f) * (size.width - 56f / 900f * size.width)
                                val y = 28f / 300f * size.height + point.y.coerceIn(0f, 1f) * (size.height - 56f / 300f * size.height)
                                if (!hasPoint || index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                hasPoint = true
                            }
                        }
                        drawPath(
                            path,
                            Color(0xFF12365F),
                            style = Stroke(width = 2.2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
                        )
                    }
                }
                if (signature.text.isNotBlank()) {
                    Text(
                        signature.text,
                        modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp),
                        color = Color(0xFF12365F),
                        fontSize = 22.sp,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Cursive,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun PdfDrawingOverlay(
    strokes: List<DrawingStroke>,
    enabled: Boolean,
    selectedColorArgb: Int,
    selectedWidthDp: Float,
    straightLine: Boolean,
    onStrokesChanged: (List<DrawingStroke>) -> Unit
) {
    Canvas(Modifier.fillMaxSize().pointerInput(enabled, selectedColorArgb, selectedWidthDp, straightLine) {
        var workingStrokes = strokes
        if (enabled) {
            detectDragGestures(
                onDragStart = { start ->
                    val firstPoint = Offset(start.x / size.width, start.y / size.height)
                    workingStrokes = workingStrokes + DrawingStroke(
                        listOf(firstPoint), selectedColorArgb, selectedWidthDp
                    )
                    onStrokesChanged(workingStrokes)
                },
                onDrag = { change, _ ->
                    change.consume()
                    val point = Offset(change.position.x / size.width, change.position.y / size.height)
                    val updated = workingStrokes.toMutableList()
                    if (updated.isNotEmpty()) {
                        val last = updated.last()
                        val nextPoints = if (straightLine) {
                            listOf(last.points.first(), point)
                        } else {
                            last.points + point
                        }
                        updated[updated.lastIndex] = last.copy(points = nextPoints)
                        workingStrokes = updated
                        onStrokesChanged(updated)
                    }
                }
            )
        }
    }) {
        strokes.forEach { stroke ->
            val points = stroke.points
            val color = Color(stroke.colorArgb)
            val strokeWidthPx = stroke.widthDp.dp.toPx()
            if (points.size == 1) {
                drawCircle(color, strokeWidthPx / 2f, Offset(points[0].x * size.width, points[0].y * size.height))
            } else if (points.size > 1) {
                val path = Path()
                path.moveTo(points.first().x * size.width, points.first().y * size.height)
                points.drop(1).forEach { path.lineTo(it.x * size.width, it.y * size.height) }
                drawPath(path, color, style = Stroke(width = strokeWidthPx))
            }
        }
    }
}

internal fun encodePageSignatures(items: List<PageSignature>): String = items.joinToString("|") { item ->
    val encoded = java.util.Base64.getEncoder().encodeToString(item.text.toByteArray(Charsets.UTF_8))
    val points = item.points.joinToString(";") { point -> if (point.x == -1f && point.y == -1f) "-1:-1" else "${point.x.coerceIn(0f, 1f)}:${point.y.coerceIn(0f, 1f)}" }
    "${item.left},${item.top},${encoded},${points}"
}
internal fun decodePageSignatures(encoded: String): List<PageSignature> = encoded.split("|").mapNotNull { item ->
    val parts = item.split(",", limit = 4)
    if (parts.size < 3) null else runCatching {
        val left = parts[0].toFloat().coerceIn(0f, 1f)
        val top = parts[1].toFloat().coerceIn(0f, 1f)
        val text = String(java.util.Base64.getDecoder().decode(parts[2]), Charsets.UTF_8).trim()
        val points = parts.getOrNull(3).orEmpty().split(";").mapNotNull { pair ->
            val coordinates = pair.split(":", limit = 2)
            if (coordinates.size != 2) null else runCatching {
                val x = coordinates[0].toFloat()
                val y = coordinates[1].toFloat()
                if (!x.isFinite() || !y.isFinite()) null else if (x == -1f && y == -1f) Offset(-1f, -1f) else Offset(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
            }.getOrNull()
        }.take(2000)
        if ((text.isBlank() && points.isEmpty()) || text.length > 120) null
        else PageSignature(text, left, top, points)
    }.getOrNull()
}

internal fun encodePageTextBoxes(items: List<PageTextBox>): String = items.joinToString("|") { item ->
    val encoded = java.util.Base64.getEncoder().encodeToString(item.text.toByteArray(Charsets.UTF_8))
    "${item.left},${item.top},${encoded}"
}
internal fun decodePageTextBoxes(encoded: String): List<PageTextBox> = encoded.split("|").mapNotNull { item ->
    val parts = item.split(",", limit = 3)
    if (parts.size != 3) null else runCatching {
        val left = parts[0].toFloat().coerceIn(0f, 1f)
        val top = parts[1].toFloat().coerceIn(0f, 1f)
        val text = String(java.util.Base64.getDecoder().decode(parts[2]), Charsets.UTF_8)
        if (text.isBlank()) null else PageTextBox(text, left, top)
    }.getOrNull()
}

internal fun encodePageStamps(items: List<String>): String = items.joinToString("|")
internal fun decodePageStamps(encoded: String): List<String> = encoded.split("|").filter {
    it in setOf("Approved", "Draft", "Confidential")
}

internal fun encodeHighlights(items: List<PageHighlight>): String = items.joinToString("|") {
    "${it.left},${it.top},${it.right},${it.bottom}"
}

internal fun decodeHighlights(encoded: String): List<PageHighlight> = encoded.split("|").mapNotNull { item ->
    val values = item.split(",").map { it.toFloatOrNull() }
    if (values.size != 4 || values.any { it == null || !it.isFinite() }) {
        null
    } else {
        val x1 = values[0]!!.coerceIn(0f, 1f)
        val y1 = values[1]!!.coerceIn(0f, 1f)
        val x2 = values[2]!!.coerceIn(0f, 1f)
        val y2 = values[3]!!.coerceIn(0f, 1f)
        val left = minOf(x1, x2)
        val top = minOf(y1, y2)
        val right = maxOf(x1, x2)
        val bottom = maxOf(y1, y2)
        if (right - left < 0.001f || bottom - top < 0.001f) null
        else PageHighlight(left, top, right, bottom)
    }
}

@Composable
private fun PdfHighlightOverlay(
    highlights: List<PageHighlight>,
    enabled: Boolean,
    onHighlightsChanged: (List<PageHighlight>) -> Unit
) {
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragEnd by remember { mutableStateOf<Offset?>(null) }
    Canvas(Modifier.fillMaxSize().pointerInput(enabled) {
        if (enabled) {
            detectDragGestures(
                onDragStart = { start -> dragStart = start; dragEnd = start },
                onDrag = { change, _ -> change.consume(); dragEnd = change.position },
                onDragEnd = {
                    val start = dragStart
                    val end = dragEnd
                    if (start != null && end != null) {
                        val left = minOf(start.x, end.x) / size.width
                        val top = minOf(start.y, end.y) / size.height
                        val right = maxOf(start.x, end.x) / size.width
                        val bottom = maxOf(start.y, end.y) / size.height
                        if (right - left > 0.008f && bottom - top > 0.008f) {
                            onHighlightsChanged(highlights + PageHighlight(left, top, right, bottom))
                        }
                    }
                    dragStart = null
                    dragEnd = null
                },
                onDragCancel = { dragStart = null; dragEnd = null }
            )
        }
    }) {
        highlights.forEach { item ->
            drawRect(
                color = Color(0xFFFFEB3B).copy(alpha = 0.35f),
                topLeft = Offset(item.left * size.width, item.top * size.height),
                size = androidx.compose.ui.geometry.Size(
                    (item.right - item.left) * size.width,
                    (item.bottom - item.top) * size.height
                )
            )
        }
        val start = dragStart
        val end = dragEnd
        if (enabled && start != null && end != null) {
            drawRect(
                color = Color(0xFFFFEB3B).copy(alpha = 0.35f),
                topLeft = Offset(minOf(start.x, end.x), minOf(start.y, end.y)),
                size = androidx.compose.ui.geometry.Size(
                    kotlin.math.abs(end.x - start.x), kotlin.math.abs(end.y - start.y)
                )
            )
        }
    }
}

private fun renderSignaturePng(text: String): Triple<ByteArray, Int, Int> {
    val bitmapWidth = 1000
    val paint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(18, 54, 95)
        textSize = 76f
        typeface = android.graphics.Typeface.create("cursive", android.graphics.Typeface.ITALIC)
    }
    val bounds = android.graphics.Rect()
    if (text.isNotBlank()) paint.getTextBounds(text, 0, text.length, bounds)
    val bitmapHeight = if (text.isBlank()) 300 else (bounds.height() + 70).coerceIn(120, 240)
    val bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    if (text.isNotBlank()) canvas.drawText(text, 20f, bitmapHeight - 38f, paint)
    val output = java.io.ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
    bitmap.recycle()
    return Triple(output.toByteArray(), bitmapWidth, bitmapHeight)
}

private fun renderTextBoxPng(text: String): Triple<ByteArray, Int, Int> {
    val bitmapWidth = 900
    val textPaint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        textSize = 30f
    }
    val layout = android.text.StaticLayout.Builder.obtain(
        text,
        0,
        text.length,
        textPaint,
        bitmapWidth - 48
    ).setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL)
        .setIncludePad(true)
        .build()
    val bitmapHeight = (layout.height + 48).coerceIn(100, 900)
    val bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val backgroundPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = android.graphics.Paint.Style.FILL
    }
    val borderPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.DKGRAY
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 4f
    }
    canvas.drawRect(2f, 2f, bitmapWidth - 2f, bitmapHeight - 2f, backgroundPaint)
    canvas.drawRect(2f, 2f, bitmapWidth - 2f, bitmapHeight - 2f, borderPaint)
    canvas.save()
    canvas.translate(24f, 24f)
    layout.draw(canvas)
    canvas.restore()
    val output = java.io.ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
    bitmap.recycle()
    return Triple(output.toByteArray(), bitmapWidth, bitmapHeight)
}

internal fun exportAnnotatedPdf(
    context: android.content.Context,
    sourceUri: Uri,
    destinationUri: Uri,
    notes: Map<Int, String>,
    drawings: Map<Int, List<DrawingStroke>>,
    highlights: Map<Int, List<PageHighlight>>,
    stamps: Map<Int, List<String>>,
    textBoxes: Map<Int, List<PageTextBox>>,
    signatures: Map<Int, List<PageSignature>>
) {
    com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
    val input = context.contentResolver.openInputStream(sourceUri)
        ?: throw IllegalStateException("Unable to open source PDF")
    val document = input.use { com.tom_roush.pdfbox.pdmodel.PDDocument.load(it) }
    try {
        for (pageIndex in 0 until document.numberOfPages) {
            val page = document.getPage(pageIndex)
            val box = page.mediaBox
            highlights[pageIndex].orEmpty().forEach { highlight ->
                val rectangle = com.tom_roush.pdfbox.pdmodel.common.PDRectangle(
                    box.lowerLeftX + highlight.left * box.width,
                    box.lowerLeftY + (1f - highlight.bottom) * box.height,
                    (highlight.right - highlight.left) * box.width,
                    (highlight.bottom - highlight.top) * box.height
                )
                val annotation = com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationSquareCircle("Square")
                annotation.setRectangle(rectangle)
                val yellow = com.tom_roush.pdfbox.pdmodel.graphics.color.PDColor(
                    floatArrayOf(1f, 0.92f, 0.15f),
                    com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceRGB.INSTANCE
                )
                annotation.setColor(yellow)
                annotation.setInteriorColor(yellow)
                annotation.setConstantOpacity(0.35f)
                page.annotations.add(annotation)
            }
            signatures[pageIndex].orEmpty().forEach { signature ->
                val rendered = renderSignaturePng(signature.text)
                if (signature.points.isNotEmpty()) {
                    val signatureBitmap = Bitmap.createBitmap(rendered.second, rendered.third, Bitmap.Config.ARGB_8888)
                    val signatureCanvas = android.graphics.Canvas(signatureBitmap)
                    val signaturePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.rgb(18, 54, 95)
                        style = android.graphics.Paint.Style.STROKE
                        strokeWidth = 12f
                        strokeCap = android.graphics.Paint.Cap.ROUND
                        strokeJoin = android.graphics.Paint.Join.ROUND
                    }
                    val signaturePath = android.graphics.Path()
                    signature.points.forEachIndexed { index, point ->
                        if (point.x == -1f && point.y == -1f) return@forEachIndexed
                        val x = 28f + point.x.coerceIn(0f, 1f) * (rendered.second - 56f)
                        val y = 28f + point.y.coerceIn(0f, 1f) * (rendered.third - 56f)
                        if (index == 0 || signature.points.getOrNull(index - 1) == Offset(-1f, -1f)) signaturePath.moveTo(x, y) else signaturePath.lineTo(x, y)
                    }
                    signatureCanvas.drawPath(signaturePath, signaturePaint)
                    val output = java.io.ByteArrayOutputStream()
                    signatureBitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                    signatureBitmap.recycle()
                    val image = com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject.createFromByteArray(
                        document, output.toByteArray(), "drawn-signature"
                    )
                    val imageWidth = box.width * 0.48f
                    val imageHeight = imageWidth * rendered.third / rendered.second.toFloat()
                    val left = box.lowerLeftX + signature.left.coerceIn(0f, 1f) * (box.width - imageWidth).coerceAtLeast(0f)
                    val bottom = box.lowerLeftY + (1f - signature.top.coerceIn(0f, 1f)) * (box.height - imageHeight).coerceAtLeast(0f)
                    com.tom_roush.pdfbox.pdmodel.PDPageContentStream(
                        document, page, com.tom_roush.pdfbox.pdmodel.PDPageContentStream.AppendMode.APPEND, true, true
                    ).use { stream -> stream.drawImage(image, left, bottom, imageWidth, imageHeight) }
                } else {
                val image = com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject.createFromByteArray(
                    document,
                    rendered.first,
                    "pdf-signature"
                )
                val scale = minOf(
                    (box.width * 0.48f) / rendered.second.toFloat(),
                    (box.height * 0.16f) / rendered.third.toFloat()
                )
                val imageWidth = rendered.second * scale
                val imageHeight = rendered.third * scale
                val left = box.lowerLeftX + signature.left.coerceIn(0f, 1f) * (box.width - imageWidth).coerceAtLeast(0f)
                val bottom = box.lowerLeftY + (1f - signature.top.coerceIn(0f, 1f)) * (box.height - imageHeight).coerceAtLeast(0f)
                com.tom_roush.pdfbox.pdmodel.PDPageContentStream(
                    document,
                    page,
                    com.tom_roush.pdfbox.pdmodel.PDPageContentStream.AppendMode.APPEND,
                    true,
                    true
                ).use { stream -> stream.drawImage(image, left, bottom, imageWidth, imageHeight) }
                }
            }
            textBoxes[pageIndex].orEmpty().forEach { textBox ->
                val rendered = renderTextBoxPng(textBox.text)
                val image = com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject.createFromByteArray(
                    document,
                    rendered.first,
                    "pdf-text-box"
                )
                val scale = minOf(
                    (box.width * 0.7f) / rendered.second.toFloat(),
                    (box.height * 0.6f) / rendered.third.toFloat()
                )
                val boxWidth = rendered.second * scale
                val boxHeight = rendered.third * scale
                val left = box.lowerLeftX + textBox.left.coerceIn(0f, 1f) * (box.width - boxWidth).coerceAtLeast(0f)
                val bottom = box.lowerLeftY + (1f - textBox.top.coerceIn(0f, 1f)) * (box.height - boxHeight).coerceAtLeast(0f)
                com.tom_roush.pdfbox.pdmodel.PDPageContentStream(
                    document,
                    page,
                    com.tom_roush.pdfbox.pdmodel.PDPageContentStream.AppendMode.APPEND,
                    true,
                    true
                ).use { stream ->
                    stream.drawImage(image, left, bottom, boxWidth, boxHeight)
                }
            }
            stamps[pageIndex].orEmpty().forEachIndexed { stampIndex, stampName ->
                val stamp = com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationRubberStamp()
                stamp.setName(stampName)
                val width = box.width.coerceAtMost(150f)
                val height = box.height.coerceAtMost(48f)
                val offset = stampIndex * 8f
                stamp.setRectangle(
                    com.tom_roush.pdfbox.pdmodel.common.PDRectangle(
                        box.lowerLeftX + 24f + offset,
                        box.lowerLeftY + 24f + offset,
                        width,
                        height
                    )
                )
                page.annotations.add(stamp)
            }
            val strokes = drawings[pageIndex].orEmpty()
            if (strokes.isNotEmpty()) {
                com.tom_roush.pdfbox.pdmodel.PDPageContentStream(
                    document,
                    page,
                    com.tom_roush.pdfbox.pdmodel.PDPageContentStream.AppendMode.APPEND,
                    true,
                    true
                ).use { stream ->
                    strokes.forEach { stroke ->
                        val argb = stroke.colorArgb
                        val red = (argb shr 16) and 0xFF
                        val green = (argb shr 8) and 0xFF
                        val blue = argb and 0xFF
                        stream.setStrokingColor(red, green, blue)
                        stream.setLineWidth(stroke.widthDp.coerceIn(1f, 16f))
                        val points = stroke.points
                        if (points.size == 1) {
                            val point = points.first()
                            val x = box.lowerLeftX + point.x * box.width
                            val y = box.lowerLeftY + (1f - point.y) * box.height
                            val radius = stroke.widthDp.coerceIn(1f, 16f) / 2f
                            stream.moveTo(x - radius, y)
                            stream.lineTo(x + radius, y)
                        } else if (points.size > 1) {
                            val first = points.first()
                            stream.moveTo(
                                box.lowerLeftX + first.x * box.width,
                                box.lowerLeftY + (1f - first.y) * box.height
                            )
                            points.drop(1).forEach { point ->
                                stream.lineTo(
                                    box.lowerLeftX + point.x * box.width,
                                    box.lowerLeftY + (1f - point.y) * box.height
                                )
                            }
                        }
                        stream.stroke()
                    }
                }
            }
            val note = notes[pageIndex]?.trim().orEmpty()
            if (note.isNotEmpty()) {
                val annotation = com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText()
                annotation.contents = note
                annotation.rectangle = com.tom_roush.pdfbox.pdmodel.common.PDRectangle(
                    24f, 24f, 24f, 24f
                )
                annotation.setOpen(false)
                page.annotations.add(annotation)
            }
        }
        val output = context.contentResolver.openOutputStream(destinationUri, "w")
            ?: throw IllegalStateException("Unable to create destination PDF")
        output.use { document.save(it) }
    } finally {
        document.close()
    }
}

private fun renderPdfPage(context: android.content.Context, uri: Uri, pageIndex: Int): RenderedPage {
    val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
        ?: throw IllegalStateException("Unable to open PDF")
    descriptor.use { pfd ->
        PdfRenderer(pfd).use { renderer ->
            require(renderer.pageCount > 0) { "PDF has no pages" }
            require(pageIndex in 0 until renderer.pageCount) { "Page is out of range" }
            renderer.openPage(pageIndex).use { page ->
                val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                return RenderedPage(bitmap, renderer.pageCount)
            }
        }
    }
}

@Composable
private fun PdfPageThumbnail(
    uri: Uri,
    pageIndex: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val thumbnail by produceState<Bitmap?>(initialValue = null, uri, pageIndex) {
        value = withContext(Dispatchers.IO) {
            runCatching { renderPdfPage(context, uri, pageIndex).bitmap }.getOrNull()
        }
    }

    Card(
        modifier = Modifier.width(68.dp).height(104.dp).clickable(onClick = onClick),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            Modifier.fillMaxSize().padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail!!.asImageBitmap(),
                    contentDescription = "Page " + (pageIndex + 1) + " thumbnail",
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentScale = ContentScale.Fit
                )
            } else {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("…", style = MaterialTheme.typography.bodySmall)
                }
            }
            Text(
                (pageIndex + 1).toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PdfFreedomApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var english by remember { mutableStateOf(false) }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var currentPage by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<PdfSearchResult>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var pageNote by remember { mutableStateOf("") }
    var stickyNoteDialogVisible by remember { mutableStateOf(false) }
    var textBoxDialogVisible by remember { mutableStateOf(false) }
    var textBoxDraft by remember { mutableStateOf("") }
    var pageTextBoxes by remember { mutableStateOf<List<PageTextBox>>(emptyList()) }
    var signatureDialogVisible by remember { mutableStateOf(false) }
    var signatureDraft by remember { mutableStateOf("") }
    var signatureDrawing by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var pageSignatures by remember { mutableStateOf<List<PageSignature>>(emptyList()) }
    var drawingEnabled by remember { mutableStateOf(false) }
    var drawingStraightLine by remember { mutableStateOf(false) }
    var pageStrokes by remember { mutableStateOf<List<DrawingStroke>>(emptyList()) }
    var pageHighlights by remember { mutableStateOf<List<PageHighlight>>(emptyList()) }
    var pageStamps by remember { mutableStateOf<List<String>>(emptyList()) }
    var highlightingEnabled by remember { mutableStateOf(false) }
    var drawingColor by remember { mutableIntStateOf(0xFFE53935.toInt()) }
    var drawingWidth by remember { mutableFloatStateOf(3f) }
    var exportStatus by remember { mutableStateOf<String?>(null) }
    var bookView by remember { mutableStateOf(false) }
    var fullScreenReader by remember { mutableStateOf(false) }
    var fullScreenMenuExpanded by remember { mutableStateOf(false) }
    var pendingPageOperation by remember { mutableStateOf("delete") }
    var extractPagePending by remember { mutableStateOf(false) }
    var mergeSourceUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var splitSourceUri by remember { mutableStateOf<Uri?>(null) }
    var splitFirstDestinationUri by remember { mutableStateOf<Uri?>(null) }
    var splitAfterPageIndex by remember { mutableIntStateOf(0) }
    var pendingImageUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImagePdfUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImagePageIndex by remember { mutableIntStateOf(0) }
    var imageSettingsVisible by remember { mutableStateOf(false) }
    var imageScalePercent by remember { mutableFloatStateOf(40f) }
    var imageHorizontalPosition by remember { mutableFloatStateOf(0.5f) }
    var imageVerticalPosition by remember { mutableFloatStateOf(0.5f) }
    var replaceImageSourceUri by remember { mutableStateOf<Uri?>(null) }
    var replaceImageSelectedUri by remember { mutableStateOf<Uri?>(null) }
    var replaceImagePageIndex by remember { mutableIntStateOf(0) }
    var replaceImageCount by remember { mutableIntStateOf(0) }
    var replaceImageIndex by remember { mutableIntStateOf(0) }
    var replaceImageDialogVisible by remember { mutableStateOf(false) }
    var turnDirection by remember { mutableIntStateOf(1) }
    val bookmarks = remember { mutableStateListOf<Int>() }
    val preferences = remember { context.getSharedPreferences("pdf_freedom_reader", android.content.Context.MODE_PRIVATE) }

    fun bookmarkKey(uri: Uri): String = "bookmarks_" + documentStorageKey(uri.toString())

    fun restoreBookmarks(uri: Uri) {
        bookmarks.clear()
        preferences.getStringSet(bookmarkKey(uri), emptySet())
            ?.mapNotNull { it.toIntOrNull() }
            ?.filter { it >= 0 }
            ?.sorted()
            ?.let { bookmarks.addAll(it) }
    }

    fun persistBookmarks(uri: Uri) {
        preferences.edit()
            .putStringSet(bookmarkKey(uri), bookmarks.map { it.toString() }.toSet())
            .apply()
    }

    fun loadPage(uri: Uri, pageIndex: Int) {
        turnDirection = if (pageIndex >= currentPage) 1 else -1
        loading = true
        errorMessage = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { renderPdfPage(context, uri, pageIndex) }
            }
            result.onSuccess { rendered ->
                selectedUri = uri
                preview = rendered.bitmap
                pageCount = rendered.pageCount
                currentPage = pageIndex
                zoom = 1f
                preferences.edit()
                    .putString("last_opened_uri", uri.toString())
                    .putInt("last_opened_page", pageIndex)
                    .apply()
            }.onFailure {
                errorMessage = if (english) "Could not render this PDF page." else "Nu s-a putut reda această pagină PDF."
            }
            loading = false
        }
    }

    fun jumpToBookmark(forward: Boolean) {
        val target = if (forward) bookmarks.sorted().firstOrNull { it > currentPage }
        else bookmarks.sortedDescending().firstOrNull { it < currentPage }
        if (target != null) selectedUri?.let { loadPage(it, target) }
    }

    val rotatePagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { destinationUri: Uri? ->
        val sourceUri = selectedUri
        if (destinationUri != null && sourceUri != null) {
            exportStatus = if (english) "Saving rotated page copy…" else "Se salvează copia cu pagina rotită…"
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching { exportPdfWithCurrentPageRotated(context, sourceUri, destinationUri, currentPage) }
                }
                exportStatus = if (result.isSuccess) {
                    if (english) "Rotated-page PDF copy saved." else "Copia PDF cu pagina rotită a fost salvată."
                } else {
                    if (english) "Could not rotate page. The original PDF was not changed." else "Nu s-a putut roti pagina. PDF-ul original nu a fost modificat."
                }
            }
        }
    }

    val pageOperationPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { destinationUri: Uri? ->
        val sourceUri = selectedUri
        val operation = pendingPageOperation
        if (destinationUri != null && sourceUri != null) {
            val operationLabel = when (operation) {
                "delete" -> if (english) "deleted-page" else "pagina-stearsa"
                "up" -> if (english) "page-moved-up" else "pagina-mutata-sus"
                else -> if (english) "page-moved-down" else "pagina-mutata-jos"
            }
            exportStatus = if (english) "Saving reordered PDF copy…" else "Se salvează copia PDF reorganizată…"
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        exportPdfWithPageOperation(context, sourceUri, destinationUri, currentPage, operation)
                    }
                }
                exportStatus = if (result.isSuccess) {
                    if (english) "Updated PDF copy saved." else "Copia PDF actualizată a fost salvată."
                } else {
                    if (english) "Page operation failed. The original PDF was not changed." else "Operația asupra paginii a eșuat. PDF-ul original nu a fost modificat."
                }
            }
        }
    }

    val replaceImageSavePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { destinationUri: Uri? ->
        val pdfUri = replaceImageSourceUri
        val imageUri = replaceImageSelectedUri
        val pageIndex = replaceImagePageIndex
        val imageIndex = replaceImageIndex
        if (destinationUri != null && pdfUri != null && imageUri != null) {
            exportStatus = if (english) "Replacing image…" else "Se înlocuiește imaginea…"
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        replaceImageOnPdfPage(context, pdfUri, imageUri, destinationUri, pageIndex, imageIndex)
                    }
                }
                exportStatus = if (result.isSuccess) {
                    if (english) "PDF copy with replaced image saved." else "Copia PDF cu imaginea înlocuită a fost salvată."
                } else {
                    if (english) "Image replacement failed." else "Înlocuirea imaginii a eșuat."
                }
                replaceImageSourceUri = null
                replaceImageSelectedUri = null
            }
        } else {
            replaceImageSourceUri = null
            replaceImageSelectedUri = null
        }
    }

    val replaceImagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { imageUri: Uri? ->
        val pdfUri = selectedUri
        if (imageUri != null && pdfUri != null) {
            replaceImageSourceUri = pdfUri
            replaceImageSelectedUri = imageUri
            replaceImagePageIndex = currentPage
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching { countReplaceablePageImages(context, pdfUri, currentPage) }
                }
                result.onSuccess { count ->
                    replaceImageCount = count
                    replaceImageIndex = 0
                    if (count > 0) {
                        replaceImageDialogVisible = true
                    } else {
                        exportStatus = if (english) "No directly embedded images found on this page." else "Nu există imagini încorporate direct pe această pagină."
                        replaceImageSourceUri = null
                        replaceImageSelectedUri = null
                    }
                }.onFailure {
                    exportStatus = if (english) "Could not inspect page images." else "Nu s-au putut identifica imaginile paginii."
                    replaceImageSourceUri = null
                    replaceImageSelectedUri = null
                }
            }
        }
    }

    val insertImageSavePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { destinationUri: Uri? ->
        val pdfUri = pendingImagePdfUri
        val imageUri = pendingImageUri
        val pageIndex = pendingImagePageIndex
        if (destinationUri != null && pdfUri != null && imageUri != null) {
            exportStatus = if (english) "Adding image to PDF…" else "Se adaugă imaginea în PDF…"
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        insertImageIntoPdfPage(context, pdfUri, imageUri, destinationUri, pageIndex, imageScalePercent / 100f, imageHorizontalPosition, imageVerticalPosition)
                    }
                }
                exportStatus = if (result.isSuccess) {
                    if (english) "PDF copy with inserted image saved." else "Copia PDF cu imaginea inserată a fost salvată."
                } else {
                    if (english) "Could not insert image into PDF." else "Nu s-a putut insera imaginea în PDF."
                }
                pendingImageUri = null
                pendingImagePdfUri = null
            }
        } else {
            pendingImageUri = null
            pendingImagePdfUri = null
        }
    }

    val insertImagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { imageUri: Uri? ->
        val pdfUri = selectedUri
        if (imageUri != null && pdfUri != null) {
            pendingImageUri = imageUri
            pendingImagePdfUri = pdfUri
            pendingImagePageIndex = currentPage
            imageScalePercent = 40f
            imageHorizontalPosition = 0.5f
            imageVerticalPosition = 0.5f
            imageSettingsVisible = true
        }
    }

    val splitSecondPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { secondDestination: Uri? ->
        val sourceUri = splitSourceUri
        val firstDestination = splitFirstDestinationUri
        val pageIndex = splitAfterPageIndex
        if (secondDestination != null && sourceUri != null && firstDestination != null) {
            exportStatus = if (english) "Splitting PDF…" else "Se împarte PDF-ul…"
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        splitPdfAfterPage(context, sourceUri, firstDestination, secondDestination, pageIndex)
                    }
                }
                exportStatus = if (result.isSuccess) {
                    if (english) "Both PDF parts were saved." else "Ambele părți PDF au fost salvate."
                } else {
                    if (english) "PDF split failed." else "Împărțirea PDF-ului a eșuat."
                }
                splitSourceUri = null
                splitFirstDestinationUri = null
            }
        } else {
            splitSourceUri = null
            splitFirstDestinationUri = null
        }
    }

    val splitFirstPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { firstDestination: Uri? ->
        if (firstDestination != null && splitSourceUri != null) {
            splitFirstDestinationUri = firstDestination
            val name = splitSourceUri?.lastPathSegment?.substringAfterLast('/') ?: "document.pdf"
            val base = name.removeSuffix(".pdf").removeSuffix(".PDF")
            splitSecondPicker.launch("${base}_part_2.pdf")
        } else {
            splitSourceUri = null
            splitFirstDestinationUri = null
        }
    }

    val mergeSavePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { destinationUri: Uri? ->
        val sources = mergeSourceUris
        if (destinationUri != null && sources.size >= 2) {
            exportStatus = if (english) "Merging PDF files…" else "Se îmbină fișierele PDF…"
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching { mergePdfDocuments(context, sources, destinationUri) }
                }
                exportStatus = if (result.isSuccess) {
                    if (english) "Merged PDF saved." else "PDF-ul îmbinat a fost salvat."
                } else {
                    if (english) "Could not merge the selected PDFs." else "Nu s-au putut îmbina PDF-urile selectate."
                }
                mergeSourceUris = emptyList()
            }
        } else {
            mergeSourceUris = emptyList()
        }
    }

    val mergeOpenPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.size >= 2) {
            mergeSourceUris = uris
            mergeSavePicker.launch("merged_document.pdf")
        } else {
            exportStatus = if (english) "Select at least two PDF files." else "Selectează cel puțin două fișiere PDF."
        }
    }

    val extractPagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { destinationUri: Uri? ->
        val sourceUri = selectedUri
        if (destinationUri != null && sourceUri != null && extractPagePending) {
            exportStatus = if (english) "Extracting page…" else "Se extrage pagina…"
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching { exportSinglePagePdf(context, sourceUri, destinationUri, currentPage) }
                }
                exportStatus = if (result.isSuccess) {
                    if (english) "Page extracted to a new PDF." else "Pagina a fost extrasă într-un PDF nou."
                } else {
                    if (english) "Page extraction failed." else "Extragerea paginii a eșuat."
                }
                extractPagePending = false
            }
        } else {
            extractPagePending = false
        }
    }

    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { destinationUri: Uri? ->
        val sourceUri = selectedUri
        if (destinationUri != null && sourceUri != null) {
            preferences.edit().putString(
                "note_${documentStorageKey(sourceUri.toString())}_${currentPage}", pageNote.trim()
            ).apply()
            exportStatus = if (english) "Preparing annotated copy…" else "Se pregătește copia adnotată…"
            scope.launch {
                val notes = (0 until pageCount).mapNotNull { index ->
                    val note = if (index == currentPage) pageNote.trim() else preferences.getString(
                        "note_${documentStorageKey(sourceUri.toString())}_${index}", ""
                    ).orEmpty()
                    if (note.isNotBlank()) index to note else null
                }.toMap()
                val drawings = (0 until pageCount).mapNotNull { index ->
                    val encoded = preferences.getString(
                        "draw_${documentStorageKey(sourceUri.toString())}_${index}", ""
                    ).orEmpty()
                    val strokes = if (index == currentPage) pageStrokes else decodeStrokes(encoded)
                    if (strokes.isNotEmpty()) index to strokes else null
                }.toMap()
                val highlights = (0 until pageCount).mapNotNull { index ->
                    val encoded = preferences.getString(
                        "highlight_${documentStorageKey(sourceUri.toString())}_${index}", ""
                    ).orEmpty()
                    val items = if (index == currentPage) pageHighlights else decodeHighlights(encoded)
                    if (items.isNotEmpty()) index to items else null
                }.toMap()
                val stamps = (0 until pageCount).mapNotNull { index ->
                    val encoded = preferences.getString("stamp_${documentStorageKey(sourceUri.toString())}_${index}", "").orEmpty()
                    val items = if (index == currentPage) pageStamps else decodePageStamps(encoded)
                    if (items.isNotEmpty()) index to items else null
                }.toMap()
                val textBoxes = (0 until pageCount).mapNotNull { index ->
                    val encoded = preferences.getString("textbox_${documentStorageKey(sourceUri.toString())}_${index}", "").orEmpty()
                    val items = if (index == currentPage) pageTextBoxes else decodePageTextBoxes(encoded)
                    if (items.isNotEmpty()) index to items else null
                }.toMap()
                val signatures = (0 until pageCount).mapNotNull { index ->
                    val encoded = preferences.getString("signature_${documentStorageKey(sourceUri.toString())}_${index}", "").orEmpty()
                    val items = if (index == currentPage) pageSignatures else decodePageSignatures(encoded)
                    if (items.isNotEmpty()) index to items else null
                }.toMap()
                val result = withContext(Dispatchers.IO) {
                    runCatching { exportAnnotatedPdf(context, sourceUri, destinationUri, notes, drawings, highlights, stamps, textBoxes, signatures) }
                }
                exportStatus = if (result.isSuccess) {
                    if (english) "Annotated PDF copy saved." else "Copia PDF cu adnotări salvată."
                } else {
                    if (english) "Export failed. Check the destination and try again." else "Exportul a eșuat. Verifică destinația și încearcă din nou."
                }
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            restoreBookmarks(uri)
            fullScreenReader = true
            loadPage(uri, 0)
        }
    }

    LaunchedEffect(Unit) {
        val savedUri = preferences.getString("last_opened_uri", null)?.let(Uri::parse)
        if (savedUri != null) {
            val hasPermission = runCatching {
                context.contentResolver.persistedUriPermissions.any {
                    it.uri == savedUri && it.isReadPermission
                }
            }.getOrDefault(false)
            if (hasPermission) {
                restoreBookmarks(savedUri)
                val savedPage = preferences.getInt("last_opened_page", 0).coerceAtLeast(0)
                fullScreenReader = true
                loadPage(savedUri, savedPage)
            }
        }
    }

    LaunchedEffect(selectedUri, currentPage) {
        val uri = selectedUri
        pageNote = if (uri == null) "" else preferences.getString(
            "note_${documentStorageKey(uri.toString())}_${currentPage}",
            ""
        ).orEmpty()
    }

    LaunchedEffect(selectedUri, currentPage) {
        val uri = selectedUri
        pageStrokes = if (uri == null) emptyList() else decodeStrokes(
            preferences.getString("draw_${documentStorageKey(uri.toString())}_${currentPage}", "").orEmpty()
        )
        pageHighlights = if (uri == null) emptyList() else decodeHighlights(
            preferences.getString("highlight_${documentStorageKey(uri.toString())}_${currentPage}", "").orEmpty()
        )
        pageStamps = if (uri == null) emptyList() else decodePageStamps(
            preferences.getString("stamp_${documentStorageKey(uri.toString())}_${currentPage}", "").orEmpty()
        )
        pageTextBoxes = if (uri == null) emptyList() else decodePageTextBoxes(
            preferences.getString("textbox_${documentStorageKey(uri.toString())}_${currentPage}", "").orEmpty()
        )
        pageSignatures = if (uri == null) emptyList() else decodePageSignatures(
            preferences.getString("signature_${documentStorageKey(uri.toString())}_${currentPage}", "").orEmpty()
        )
        drawingEnabled = false
        highlightingEnabled = false
    }

    val zoomState = rememberTransformableState { zoomChange, _, _ ->
        zoom = (zoom * zoomChange).coerceIn(1f, 5f)
    }

    MaterialTheme(
        colorScheme = androidx.compose.material3.lightColorScheme(
            primary = Color(0xFF087F8C),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD4F5F7),
            onPrimaryContainer = Color(0xFF073A40),
            secondary = Color(0xFF48B8C2),
            background = Color(0xFFF0F4F4),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFE7F0F0),
            onSurface = Color(0xFF102F33),
            onSurfaceVariant = Color(0xFF60777A)
        )
    ) {
        Scaffold(
            containerColor = Color(0xFFF0F4F4),
            topBar = {
            TopAppBar(
            colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                containerColor = Color(0xFFBDEFF1)
            ),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(Icons.Default.Description, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("PDF Freedom", fontWeight = FontWeight.Bold)
                }
            }, actions = {
                if (preview != null) {
                    OutlinedButton(
                        onClick = { fullScreenReader = true },
                        modifier = Modifier.padding(end = 6.dp),
                        shape = RoundedCornerShape(24.dp)
                    ) { Text("⛶") }
                }
                OutlinedButton(onClick = { english = !english }, modifier = Modifier.padding(end = 8.dp)) {
                    androidx.compose.material3.Icon(Icons.Default.Language, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(if (english) "EN" else "RO")
                }
            }
            )
        }) { padding ->
            Column(
                Modifier.fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFBDEFF1), Color(0xFFEAF4F2), Color(0xFFF0F2F2))
                        )
                    )
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (preview == null) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (english) "My Documents" else "Documentele mele",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color(0xFF10264A),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (english) "Your PDFs, all in one place" else "Fișierele tale PDF, într-un singur loc",
                                color = Color(0xFF66758A),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        OutlinedButton(
                            onClick = { english = !english },
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            androidx.compose.material3.Icon(Icons.Default.Language, contentDescription = null)
                            Spacer(Modifier.width(5.dp))
                            Text(if (english) "EN" else "RO")
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        @Composable
                        fun QuickAction(modifier: Modifier, label: String, symbol: String, color: Color, enabled: Boolean = true, action: () -> Unit) {
                            Card(
                                modifier.height(104.dp).clickable(enabled = enabled, onClick = action),
                                shape = RoundedCornerShape(20.dp),
                                colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color.White),
                                elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 3.dp)
                            ) {
                                Column(
                                    Modifier.fillMaxSize().padding(9.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        Modifier.size(42.dp).background(color.copy(alpha = 0.13f), RoundedCornerShape(13.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(symbol, color = color, fontWeight = FontWeight.Bold, fontSize = 21.sp)
                                    }
                                    Spacer(Modifier.height(7.dp))
                                    Text(label, color = Color(0xFF192A43), fontWeight = FontWeight.SemiBold, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                        QuickAction(Modifier.weight(1f), if (english) "Open PDF" else "Deschide", "↗", Color(0xFF1677E8)) {
                            picker.launch(arrayOf("application/pdf"))
                        }
                        QuickAction(Modifier.weight(1f), if (english) "Merge" else "Îmbină", "▢", Color(0xFFEF766B)) {
                            mergeOpenPicker.launch(arrayOf("application/pdf"))
                        }
                        QuickAction(Modifier.weight(1f), if (english) "Sign" else "Semnează", "✎", Color(0xFF1677E8), enabled = selectedUri != null) {
                            signatureDialogVisible = true
                        }
                        QuickAction(Modifier.weight(1f), if (english) "Tools" else "Unelte", "⚒", Color(0xFFEF766B)) {
                            exportStatus = if (english) "Open a PDF to access editing tools." else "Deschide un PDF pentru a folosi instrumentele de editare."
                        }
                    }

                    Text(
                        if (english) "Recent files" else "Fișiere recente",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFF17243A),
                        fontWeight = FontWeight.Bold
                    )
                    val recentUriText = preferences.getString("last_opened_uri", null)
                    if (recentUriText != null) {
                        val recentUri = Uri.parse(recentUriText)
                        Card(
                            Modifier.fillMaxWidth().clickable {
                                val lastPage = preferences.getInt("last_opened_page", 0).coerceAtLeast(0)
                                runCatching { loadPage(recentUri, lastPage) }.onFailure {
                                    errorMessage = if (english) "Could not reopen this file. Select it again." else "Fișierul nu poate fi redeschis. Selectează-l din nou."
                                }
                            },
                            shape = RoundedCornerShape(18.dp),
                            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color.White),
                            elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(15.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(44.dp).background(Color(0xFFE7F1FF), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("PDF", color = Color(0xFF1677E8), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(recentUri.lastPathSegment?.substringAfterLast('/') ?: "PDF document", color = Color(0xFF17243A), fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(if (english) "Tap to continue reading" else "Atinge pentru a continua lectura", color = Color(0xFF758196), style = MaterialTheme.typography.bodySmall)
                                }
                                Text("›", color = Color(0xFF6D7C91), fontSize = 25.sp)
                            }
                        }
                    } else {
                        Text(
                            if (english) "Your recently opened PDFs will appear here." else "PDF-urile deschise recent vor apărea aici.",
                            color = Color(0xFF758196)
                        )
                    }
                    Button(
                        onClick = { picker.launch(arrayOf("application/pdf")) },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color(0xFF1677E8))
                    ) {
                        androidx.compose.material3.Icon(Icons.Default.FolderOpen, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (english) "Browse files" else "Răsfoiește fișierele")
                    }
                } else {
                    Text(
                        if (english) "Reading your document" else "Citești documentul",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color(0xFF10264A),
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = { fullScreenReader = true },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color(0xFF1677E8))
                    ) {
                        Text(if (english) "Continue in full screen" else "Continuă pe tot ecranul")
                    }
                }

                if (preview != null) {
                    Text(if (english) "View mode" else "Mod de vizualizare", fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (bookView) {
                            OutlinedButton(onClick = { bookView = false }, modifier = Modifier.weight(1f)) {
                                Text(if (english) "Standard" else "Clasic")
                            }
                            Button(onClick = { bookView = true }, modifier = Modifier.weight(1f)) {
                                Text(if (english) "Book" else "Carte")
                            }
                        } else {
                            Button(onClick = { bookView = false }, modifier = Modifier.weight(1f)) {
                                Text(if (english) "Standard" else "Clasic")
                            }
                            OutlinedButton(onClick = { bookView = true }, modifier = Modifier.weight(1f)) {
                                Text(if (english) "Book" else "Carte")
                            }
                        }
                    }
                }

                errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (loading) Text(if (english) "Loading page…" else "Se încarcă pagina…")

                preview?.let { bitmap ->
                    Card(
                        Modifier.fillMaxWidth().height(430.dp),
                        shape = RoundedCornerShape(28.dp),
                        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color.White),
                        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 5.dp)
                    ) {
                        Box(
                            Modifier.fillMaxSize().clipToBounds()
                                .transformable(state = zoomState)
                                .pointerInput(bookView, currentPage, pageCount, loading, zoom, selectedUri) {
                                    if (bookView && zoom <= 1.01f) {
                                        var dragDistance = 0f
                                        detectHorizontalDragGestures(
                                            onHorizontalDrag = { change, amount ->
                                                dragDistance += amount
                                                change.consume()
                                            },
                                            onDragEnd = {
                                                if (kotlin.math.abs(dragDistance) > 72f && !loading) {
                                                    val nextPage = if (dragDistance < 0f) currentPage + 1 else currentPage - 1
                                                    if (nextPage in 0 until pageCount) {
                                                        selectedUri?.let { loadPage(it, nextPage) }
                                                    }
                                                }
                                                dragDistance = 0f
                                            },
                                            onDragCancel = { dragDistance = 0f }
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (bookView) {
                                AnimatedContent(
                                    targetState = bitmap,
                                    transitionSpec = {
                                        val direction = if (turnDirection > 0) 1 else -1
                                        (slideInHorizontally { fullWidth -> direction * fullWidth } + fadeIn()) togetherWith
                                            (slideOutHorizontally { fullWidth -> -direction * fullWidth } + fadeOut())
                                    },
                                    label = "book-page-turn"
                                ) { pageBitmap ->
                                    Image(
                                        pageBitmap.asImageBitmap(),
                                        contentDescription = if (english) "PDF book page" else "Pagină din cartea PDF",
                                        modifier = Modifier.fillMaxSize().graphicsLayer {
                                            scaleX = zoom
                                            scaleY = zoom
                                            cameraDistance = 24 * density
                                        }
                                    )
                                }
                            } else {
                                Image(
                                    bitmap.asImageBitmap(),
                                    contentDescription = if (english) "PDF page ${currentPage + 1}" else "Pagina PDF ${currentPage + 1}",
                                    modifier = Modifier.fillMaxSize().graphicsLayer {
                                        scaleX = zoom
                                        scaleY = zoom
                                    }
                                )
                            }
                            if (highlightingEnabled || pageHighlights.isNotEmpty()) {
                                PdfHighlightOverlay(
                                    highlights = pageHighlights,
                                    enabled = highlightingEnabled,
                                    onHighlightsChanged = { updated ->
                                        pageHighlights = updated
                                        selectedUri?.let { uri ->
                                            preferences.edit().putString(
                                                "highlight_${documentStorageKey(uri.toString())}_${currentPage}",
                                                encodeHighlights(updated)
                                            ).apply()
                                        }
                                    }
                                )
                            }
                            if (drawingEnabled || pageStrokes.isNotEmpty()) {
                                PdfDrawingOverlay(
                                    strokes = pageStrokes,
                                    enabled = drawingEnabled,
                                    selectedColorArgb = drawingColor,
                                    selectedWidthDp = drawingWidth,
                                    straightLine = drawingStraightLine,
                                    onStrokesChanged = { updated ->
                                        pageStrokes = updated
                                        selectedUri?.let { uri ->
                                            preferences.edit().putString(
                                                "draw_${documentStorageKey(uri.toString())}_${currentPage}",
                                                encodeStrokes(updated)
                                            ).apply()
                                        }
                                    }
                                )
                            }
                            PdfAnnotationPreview(pageTextBoxes, pageStamps, pageNote)
                            PdfSignaturePreview(pageSignatures)
                        }
                    }
                    OutlinedButton(
                        onClick = { fullScreenReader = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Text(if (english) "Open full screen reader" else "Deschide cititorul pe tot ecranul")
                    }

                    if (bookView) {
                        Text(
                            if (english) "Swipe left/right to turn pages" else "Glisează stânga/dreapta pentru a întoarce pagina",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { selectedUri?.let { loadPage(it, currentPage - 1) } },
                            enabled = currentPage > 0 && !loading
                        ) { Text(if (english) "Previous" else "Înapoi") }
                        Text(
                            if (english) "Page ${currentPage + 1} of $pageCount"
                            else "Pagina ${currentPage + 1} din $pageCount",
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedButton(
                            onClick = { selectedUri?.let { loadPage(it, currentPage + 1) } },
                            enabled = currentPage < pageCount - 1 && !loading
                        ) { Text(if (english) "Next" else "Înainte") }
                    }

                    Text(
                        if (english) "Find in document" else "Caută în document",
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = searchText,
                        onValueChange = { searchText = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(if (english) "Search text" else "Text de căutat") }
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                val uri = selectedUri
                                val query = searchText.trim()
                                if (uri != null && query.isNotEmpty() && !searching) {
                                    searching = true
                                    searchResults = emptyList()
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            runCatching {
                                                val embeddedTextResults = searchPdfText(context, uri, query)
                                                if (embeddedTextResults.isNotEmpty()) embeddedTextResults
                                                else ocrSearchPdfText(context, uri, query)
                                            }
                                        }
                                        result.onSuccess {
                                            searchResults = it
                                            errorMessage = if (it.isEmpty()) {
                                                if (english) "No matches found, including scanned-page OCR."
                                                else "Nu am găsit potriviri, nici în paginile scanate."
                                            } else null
                                        }.onFailure {
                                            errorMessage = if (english) "Search/OCR failed. Try another PDF."
                                            else "Căutarea/OCR a eșuat. Încearcă alt fișier PDF."
                                        }
                                        searching = false
                                    }
                                }
                            },
                            enabled = searchText.isNotBlank() && !searching && !loading
                        ) {
                            Text(if (searching) {
                                if (english) "Searching…" else "Se caută…"
                            } else {
                                if (english) "Search" else "Caută"
                            })
                        }
                        OutlinedButton(
                            onClick = { searchResults = emptyList(); searchText = "" },
                            enabled = searchText.isNotEmpty() || searchResults.isNotEmpty()
                        ) { Text(if (english) "Clear" else "Șterge") }
                        Text(
                            if (english) "${searchResults.size} pages found" else "${searchResults.size} pagini găsite",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (searchResults.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            searchResults.take(8).forEach { result ->
                                OutlinedButton(
                                    onClick = {
                                        selectedUri?.let { loadPage(it, result.pageIndex) }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !loading
                                ) {
                                    Text(
                                        if (english) "Page ${result.pageIndex + 1}: ${result.snippet}"
                                        else "Pagina ${result.pageIndex + 1}: ${result.snippet}",
                                        maxLines = 2
                                    )
                                }
                            }
                            if (searchResults.size > 8) {
                                Text(
                                    if (english) "Showing first 8 matches." else "Sunt afișate primele 8 rezultate.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    Text(
                        if (english) "Pages" else "Pagini",
                        fontWeight = FontWeight.SemiBold
                    )
                    selectedUri?.let { uri ->
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items((0 until pageCount).toList(), key = { it }) { pageIndex ->
                                PdfPageThumbnail(
                                    uri = uri,
                                    pageIndex = pageIndex,
                                    selected = pageIndex == currentPage,
                                    onClick = { if (!loading && pageIndex != currentPage) loadPage(uri, pageIndex) }
                                )
                            }
                        }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(26.dp),
                        colors = androidx.compose.material3.CardDefaults.cardColors(
                            containerColor = Color.White.copy(alpha = 0.94f)
                        ),
                        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 3.dp)
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                if (english) "Quick edit tools" else "Instrumente rapide",
                                color = Color(0xFF073A40),
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        drawingEnabled = !drawingEnabled
                                        if (drawingEnabled) highlightingEnabled = false
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = if (drawingEnabled) Color(0xFF087F8C) else Color(0xFFE7F3F3),
                                        contentColor = if (drawingEnabled) Color.White else Color(0xFF16484D)
                                    )
                                ) { Text(if (drawingEnabled) (if (english) "Drawing on" else "Desen activ") else (if (english) "Draw" else "Desenează")) }
                                Button(
                                    onClick = {
                                        highlightingEnabled = !highlightingEnabled
                                        if (highlightingEnabled) drawingEnabled = false
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = if (highlightingEnabled) Color(0xFF087F8C) else Color(0xFFE7F3F3),
                                        contentColor = if (highlightingEnabled) Color.White else Color(0xFF16484D)
                                    )
                                ) { Text(if (highlightingEnabled) (if (english) "Marking on" else "Marcaj activ") else (if (english) "Highlight" else "Evidențiază")) }
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        pageStrokes = pageStrokes.dropLast(1)
                                        selectedUri?.let { uri ->
                                            preferences.edit().putString(
                                                "draw_${documentStorageKey(uri.toString())}_${currentPage}",
                                                encodeStrokes(pageStrokes)
                                            ).apply()
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = pageStrokes.isNotEmpty(),
                                    shape = RoundedCornerShape(18.dp)
                                ) { Text(if (english) "Undo stroke" else "Anulează linia") }
                                OutlinedButton(
                                    onClick = {
                                        val uri = selectedUri ?: return@OutlinedButton
                                        val fileName = "${uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "document"}_annotated.pdf"
                                        exportPicker.launch(fileName)
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = selectedUri != null && !loading && !searching,
                                    shape = RoundedCornerShape(18.dp)
                                ) { Text(if (english) "Export PDF" else "Exportă PDF") }
                            }
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isBookmarked = currentPage in bookmarks
                        OutlinedButton(
                            onClick = {
                                selectedUri?.let { uri ->
                                    if (isBookmarked) bookmarks.remove(currentPage)
                                    else bookmarks.add(currentPage)
                                    persistBookmarks(uri)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                if (isBookmarked) {
                                    if (english) "★ Bookmarked" else "★ Salvată"
                                } else {
                                    if (english) "☆ Bookmark page" else "☆ Salvează pagina"
                                }
                            )
                        }
                        OutlinedButton(
                            onClick = { jumpToBookmark(false) },
                            enabled = bookmarks.any { it < currentPage } && !loading
                        ) { Text(if (english) "Prev mark" else "Semn −") }
                        OutlinedButton(
                            onClick = { jumpToBookmark(true) },
                            enabled = bookmarks.any { it > currentPage } && !loading
                        ) { Text(if (english) "Next mark" else "Semn +") }
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                highlightingEnabled = !highlightingEnabled
                                if (highlightingEnabled) drawingEnabled = false
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (highlightingEnabled) {
                            if (english) "Stop highlight" else "Oprește evidențierea"
                        } else {
                            if (english) "Highlight area" else "Evidențiază zonă"
                        }) }
                        OutlinedButton(
                            onClick = {
                                pageHighlights = pageHighlights.dropLast(1)
                                selectedUri?.let { uri ->
                                    preferences.edit().putString(
                                        "highlight_${documentStorageKey(uri.toString())}_${currentPage}",
                                        encodeHighlights(pageHighlights)
                                    ).apply()
                                }
                            },
                            enabled = pageHighlights.isNotEmpty()
                        ) { Text(if (english) "Undo highlight" else "Anulează marcaj") }
                        OutlinedButton(
                            onClick = {
                                pageHighlights = emptyList()
                                selectedUri?.let { uri ->
                                    preferences.edit().remove(
                                        "highlight_${documentStorageKey(uri.toString())}_${currentPage}"
                                    ).apply()
                                }
                            },
                            enabled = pageHighlights.isNotEmpty()
                        ) { Text(if (english) "Clear highlights" else "Șterge marcajele") }
                        OutlinedButton(onClick = {
                            drawingEnabled = !drawingEnabled
                            if (drawingEnabled) highlightingEnabled = false
                        }, modifier = Modifier.weight(1f)) {
                            Text(if (drawingEnabled) {
                                if (english) "Stop drawing" else "Oprește desenul"
                            } else {
                                if (english) "Draw on page" else "Desenează pe pagină"
                            })
                        }
                        OutlinedButton(
                            onClick = {
                                pageStrokes = pageStrokes.dropLast(1)
                                selectedUri?.let { uri ->
                                    val key = "draw_${documentStorageKey(uri.toString())}_${currentPage}"
                                    preferences.edit().putString(key, encodeStrokes(pageStrokes)).apply()
                                }
                            },
                            enabled = pageStrokes.isNotEmpty()
                        ) { Text(if (english) "Undo" else "Anulează") }
                        OutlinedButton(
                            onClick = {
                                pageStrokes = emptyList()
                                selectedUri?.let { uri ->
                                    preferences.edit().remove("draw_${documentStorageKey(uri.toString())}_${currentPage}").apply()
                                }
                            },
                            enabled = pageStrokes.isNotEmpty()
                        ) { Text(if (english) "Clear all" else "Șterge tot") }
                    }
                    Text(if (english) "Pen color" else "Culoare creion", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            0xFFE53935.toInt() to "Red",
                            0xFF1565C0.toInt() to "Blue",
                            0xFF2E7D32.toInt() to "Green",
                            0xFF212121.toInt() to "Black"
                        ).forEach { (argb, label) ->
                            OutlinedButton(
                                onClick = { drawingColor = argb },
                                enabled = drawingColor != argb
                            ) { Text(if (english) label else when (label) {
                                "Red" -> "Roșu"
                                "Blue" -> "Albastru"
                                "Green" -> "Verde"
                                else -> "Negru"
                            }) }
                        }
                    }
                    Text(if (english) "Pen thickness" else "Grosime creion", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2f, 4f, 7f).forEach { width ->
                            OutlinedButton(
                                onClick = { drawingWidth = width },
                                enabled = drawingWidth != width
                            ) { Text("${width.toInt()} dp") }
                        }
                    }
                    if (highlightingEnabled) {
                        Text(
                            if (english) "Drag over an area of the page to add a translucent yellow highlight."
                            else "Trage peste o zonă a paginii pentru a adăuga o evidențiere galbenă transparentă.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (drawingEnabled) {
                        Text(
                            if (english) "Draw with your finger or stylus. New strokes use the selected color and thickness."
                            else "Desenează cu degetul sau stylus-ul. Liniile noi folosesc culoarea și grosimea selectate.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        if (english) "Page note" else "Notiță pentru pagină",
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = pageNote,
                        onValueChange = { pageNote = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        label = { Text(if (english) "Write a note for this page" else "Scrie o notiță pentru această pagină") }
                    )
                    OutlinedButton(
                        onClick = {
                            selectedUri?.let { uri ->
                                preferences.edit()
                                    .putString("note_${documentStorageKey(uri.toString())}_${currentPage}", pageNote.trim())
                                    .apply()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = selectedUri != null && !loading
                    ) {
                        Text(if (english) "Save page note" else "Salvează notița")
                    }
                    OutlinedButton(
                        onClick = {
                            val uri = selectedUri ?: return@OutlinedButton
                            val fileName = "${uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "document"}_annotated.pdf"
                            exportPicker.launch(fileName)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = selectedUri != null && !loading && !searching
                    ) {
                        Text(if (english) "Export annotated PDF copy" else "Exportă o copie PDF adnotată")
                    }
                    exportStatus?.let { status ->
                        Text(status, style = MaterialTheme.typography.bodySmall)
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { zoom = 1f }) {
                            Text(if (english) "Reset zoom" else "Resetează zoom")
                        }
                        Spacer(Modifier.width(12.dp))
                        Text("${(zoom * 100).toInt()}%")
                        Spacer(Modifier.width(12.dp))
                        Text(
                            if (english) "${bookmarks.size} bookmarks" else "${bookmarks.size} semne",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } ?: run {
                    Card(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            androidx.compose.material3.Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(36.dp))
                            Text(
                                if (english) "Open a PDF to start reading." else "Deschide un PDF pentru a începe lectura.",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                if (english) "Choose Standard or Book mode, then bookmark pages as you read."
                                else "Alege modul Clasic sau Carte și salvează paginile importante cu semne de carte."
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    if (replaceImageDialogVisible) {
        Dialog(
            onDismissRequest = {
                replaceImageDialogVisible = false
                replaceImageSourceUri = null
                replaceImageSelectedUri = null
            }
        ) {
            Card(shape = RoundedCornerShape(24.dp)) {
                Column(
                    Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(if (english) "Choose image to replace" else "Alege imaginea de înlocuit", style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (english) "Found ${replaceImageCount} directly embedded images. Select image ${replaceImageIndex + 1}."
                        else "Au fost găsite ${replaceImageCount} imagini încorporate direct. Selectează imaginea ${replaceImageIndex + 1}."
                    )
                    if (replaceImageCount > 1) {
                        androidx.compose.material3.Slider(
                            value = replaceImageIndex.toFloat(),
                            onValueChange = { replaceImageIndex = it.toInt() },
                            valueRange = 0f..(replaceImageCount - 1).toFloat(),
                            steps = (replaceImageCount - 2).coerceAtLeast(0)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        androidx.compose.material3.TextButton(
                            onClick = {
                                replaceImageDialogVisible = false
                                replaceImageSourceUri = null
                                replaceImageSelectedUri = null
                            }
                        ) { Text(if (english) "Cancel" else "Anulează") }
                        Spacer(Modifier.weight(1f))
                        Button(
                            onClick = {
                                val name = replaceImageSourceUri?.lastPathSegment?.substringAfterLast('/') ?: "document.pdf"
                                val base = name.removeSuffix(".pdf").removeSuffix(".PDF")
                                replaceImageDialogVisible = false
                                replaceImageSavePicker.launch("${base}_image_replaced.pdf")
                            }
                        ) { Text(if (english) "Save copy" else "Salvează copia") }
                    }
                }
            }
        }
    }

    if (imageSettingsVisible) {
        Dialog(
            onDismissRequest = {
                imageSettingsVisible = false
                pendingImageUri = null
                pendingImagePdfUri = null
            }
        ) {
            Card(shape = RoundedCornerShape(24.dp)) {
                Column(
                    Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(if (english) "Image size" else "Dimensiune imagine", style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (english) "Maximum image size: ${imageScalePercent.toInt()}% of the page. The image keeps its proportions."
                        else "Dimensiune maximă: ${imageScalePercent.toInt()}% din pagină. Imaginea își păstrează proporțiile."
                    )
                    androidx.compose.material3.Slider(
                        value = imageScalePercent,
                        onValueChange = { imageScalePercent = it },
                        valueRange = 10f..80f,
                        steps = 13
                    )
                    Text(if (english) "Horizontal position" else "Poziție orizontală")
                    androidx.compose.material3.Slider(
                        value = imageHorizontalPosition,
                        onValueChange = { imageHorizontalPosition = it },
                        valueRange = 0f..1f
                    )
                    Text(if (english) "Vertical position (bottom to top)" else "Poziție verticală (jos–sus)")
                    androidx.compose.material3.Slider(
                        value = imageVerticalPosition,
                        onValueChange = { imageVerticalPosition = it },
                        valueRange = 0f..1f
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        androidx.compose.material3.TextButton(
                            onClick = {
                                imageSettingsVisible = false
                                pendingImageUri = null
                                pendingImagePdfUri = null
                            }
                        ) { Text(if (english) "Cancel" else "Anulează") }
                        Spacer(Modifier.weight(1f))
                        Button(
                            onClick = {
                                val name = pendingImagePdfUri?.lastPathSegment?.substringAfterLast('/') ?: "document.pdf"
                                val base = name.removeSuffix(".pdf").removeSuffix(".PDF")
                                imageSettingsVisible = false
                                insertImageSavePicker.launch("${base}_with_image.pdf")
                            }
                        ) { Text(if (english) "Continue" else "Continuă") }
                    }
                }
            }
        }
    }

    if (fullScreenReader && preview != null) {
        Dialog(
            onDismissRequest = { fullScreenReader = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                Modifier.fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF087F91), Color(0xFF42D5D5), Color(0xFFB7F4EE), Color(0xFF087C9C))
                        )
                    )
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Floating glass-style document header.
                Row(
                    Modifier.fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.22f), RoundedCornerShape(30.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.58f), RoundedCornerShape(30.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    androidx.compose.material3.Icon(
                        Icons.Default.Description,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            selectedUri?.lastPathSegment?.substringAfterLast('/') ?: "PDF Freedom",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            if (english) "Page ${currentPage + 1} / $pageCount" else "Pagina ${currentPage + 1} / $pageCount",
                            color = Color.White.copy(alpha = 0.88f),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Box {
                        androidx.compose.material3.IconButton(
                            onClick = { fullScreenMenuExpanded = true },
                            modifier = Modifier
                                .size(46.dp)
                                .background(Color.White.copy(alpha = 0.20f), RoundedCornerShape(50))
                                .border(1.dp, Color.White.copy(alpha = 0.72f), RoundedCornerShape(50))
                        ) {
                            androidx.compose.material3.Icon(
                                Icons.Default.Menu,
                                contentDescription = if (english) "Open reader menu" else "Deschide meniul cititorului",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        androidx.compose.material3.DropdownMenu(
                            expanded = fullScreenMenuExpanded,
                            onDismissRequest = { fullScreenMenuExpanded = false }
                        ) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (drawingEnabled) (if (english) "Stop drawing" else "Oprește desenul") else (if (english) "Draw on PDF" else "Desenează în PDF")) },
                                onClick = {
                                    drawingEnabled = !drawingEnabled
                                    if (drawingEnabled) {
                                        highlightingEnabled = false
                                        drawingStraightLine = false
                                    }
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Underline text (draw a straight line)" else "Subliniază textul (linie dreaptă)") },
                                onClick = {
                                    drawingEnabled = true
                                    highlightingEnabled = false
                                    drawingStraightLine = true
                                    drawingColor = 0xFF1565C0.toInt()
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Strike through text (draw a straight line)" else "Taie textul cu o linie") },
                                onClick = {
                                    drawingEnabled = true
                                    highlightingEnabled = false
                                    drawingStraightLine = true
                                    drawingColor = 0xFFD32F2F.toInt()
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (highlightingEnabled) (if (english) "Stop highlighting" else "Oprește evidențierea") else (if (english) "Highlight PDF" else "Evidențiază PDF-ul")) },
                                onClick = {
                                    highlightingEnabled = !highlightingEnabled
                                    if (highlightingEnabled) drawingEnabled = false
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Add APPROVED stamp" else "Adaugă ștampila APROBAT") },
                                enabled = !loading,
                                onClick = {
                                    pageStamps = pageStamps + "Approved"
                                    selectedUri?.let { uri ->
                                        preferences.edit().putString("stamp_${documentStorageKey(uri.toString())}_${currentPage}", encodePageStamps(pageStamps)).apply()
                                    }
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Add DRAFT stamp" else "Adaugă ștampila CIORNĂ") },
                                enabled = !loading,
                                onClick = {
                                    pageStamps = pageStamps + "Draft"
                                    selectedUri?.let { uri ->
                                        preferences.edit().putString("stamp_${documentStorageKey(uri.toString())}_${currentPage}", encodePageStamps(pageStamps)).apply()
                                    }
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Add CONFIDENTIAL stamp" else "Adaugă ștampila CONFIDENȚIAL") },
                                enabled = !loading,
                                onClick = {
                                    pageStamps = pageStamps + "Confidential"
                                    selectedUri?.let { uri ->
                                        preferences.edit().putString("stamp_${documentStorageKey(uri.toString())}_${currentPage}", encodePageStamps(pageStamps)).apply()
                                    }
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Add typed signature" else "Adaugă semnătură text") },
                                enabled = !loading,
                                onClick = {
                                    signatureDraft = ""
                                    signatureDrawing = emptyList()
                                    signatureDialogVisible = true
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Add text box" else "Adaugă casetă text") },
                                enabled = !loading,
                                onClick = {
                                    textBoxDraft = ""
                                    textBoxDialogVisible = true
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Add / edit sticky note" else "Adaugă / editează notița lipicioasă") },
                                enabled = !loading,
                                onClick = {
                                    stickyNoteDialogVisible = true
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Rotate current page 90° and save copy" else "Rotește pagina 90° și salvează copia") },
                                onClick = {
                                    val name = selectedUri?.lastPathSegment?.substringAfterLast('/') ?: "document.pdf"
                                    val base = name.removeSuffix(".pdf").removeSuffix(".PDF")
                                    rotatePagePicker.launch("${base}_rotated_page_${currentPage + 1}.pdf")
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Merge PDF files" else "Îmbină fișiere PDF") },
                                enabled = !loading,
                                onClick = {
                                    mergeOpenPicker.launch(arrayOf("application/pdf"))
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Replace an image on current page" else "Înlocuiește o imagine de pe pagina curentă") },
                                enabled = !loading,
                                onClick = {
                                    replaceImagePicker.launch(arrayOf("image/*"))
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Insert image on current page" else "Inserează imagine pe pagina curentă") },
                                enabled = !loading,
                                onClick = {
                                    insertImagePicker.launch(arrayOf("image/*"))
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Split PDF after current page" else "Împarte PDF după pagina curentă") },
                                enabled = pageCount > 1 && currentPage < pageCount - 1 && !loading,
                                onClick = {
                                    splitSourceUri = selectedUri
                                    splitAfterPageIndex = currentPage
                                    val name = selectedUri?.lastPathSegment?.substringAfterLast('/') ?: "document.pdf"
                                    val base = name.removeSuffix(".pdf").removeSuffix(".PDF")
                                    splitFirstPicker.launch("${base}_part_1.pdf")
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Extract current page to new PDF" else "Extrage pagina curentă în PDF nou") },
                                enabled = !loading,
                                onClick = {
                                    extractPagePending = true
                                    val name = selectedUri?.lastPathSegment?.substringAfterLast('/') ?: "document.pdf"
                                    val base = name.removeSuffix(".pdf").removeSuffix(".PDF")
                                    extractPagePicker.launch("${base}_page_${currentPage + 1}.pdf")
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Delete current page and save copy" else "Șterge pagina curentă și salvează copia") },
                                enabled = pageCount > 1 && !loading,
                                onClick = {
                                    pendingPageOperation = "delete"
                                    val name = selectedUri?.lastPathSegment?.substringAfterLast('/') ?: "document.pdf"
                                    val base = name.removeSuffix(".pdf").removeSuffix(".PDF")
                                    pageOperationPicker.launch("${base}_without_page_${currentPage + 1}.pdf")
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Move current page earlier" else "Mută pagina curentă mai sus") },
                                enabled = currentPage > 0 && !loading,
                                onClick = {
                                    pendingPageOperation = "up"
                                    val name = selectedUri?.lastPathSegment?.substringAfterLast('/') ?: "document.pdf"
                                    val base = name.removeSuffix(".pdf").removeSuffix(".PDF")
                                    pageOperationPicker.launch("${base}_page_${currentPage + 1}_moved_up.pdf")
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Move current page later" else "Mută pagina curentă mai jos") },
                                enabled = currentPage < pageCount - 1 && !loading,
                                onClick = {
                                    pendingPageOperation = "down"
                                    val name = selectedUri?.lastPathSegment?.substringAfterLast('/') ?: "document.pdf"
                                    val base = name.removeSuffix(".pdf").removeSuffix(".PDF")
                                    pageOperationPicker.launch("${base}_page_${currentPage + 1}_moved_down.pdf")
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Undo last annotation" else "Anulează ultima adnotare") },
                                onClick = {
                                    if (drawingEnabled || pageStrokes.isNotEmpty()) {
                                        pageStrokes = pageStrokes.dropLast(1)
                                        selectedUri?.let { uri ->
                                            preferences.edit().putString(
                                                "draw_${documentStorageKey(uri.toString())}_${currentPage}",
                                                encodeStrokes(pageStrokes)
                                            ).apply()
                                        }
                                    } else if (pageHighlights.isNotEmpty()) {
                                        pageHighlights = pageHighlights.dropLast(1)
                                        selectedUri?.let { uri ->
                                            preferences.edit().putString(
                                                "highlight_${documentStorageKey(uri.toString())}_${currentPage}",
                                                encodeHighlights(pageHighlights)
                                            ).apply()
                                        }
                                    }
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Export annotated PDF" else "Exportă PDF cu adnotări") },
                                onClick = {
                                    val name = selectedUri?.lastPathSegment?.substringAfterLast('/') ?: "PDF"
                                    exportPicker.launch(if (name.endsWith(".pdf", true)) "annotated_$name" else "annotated.pdf")
                                    fullScreenMenuExpanded = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (english) "Close reader" else "Închide cititorul") },
                                onClick = {
                                    fullScreenMenuExpanded = false
                                    fullScreenReader = false
                                }
                            )
                        }
                    }
                }

                Box(
                    Modifier.weight(1f).fillMaxWidth()
                        .background(Color(0xFF063E58).copy(alpha = 0.22f), RoundedCornerShape(22.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
                        .padding(5.dp)
                        .clipToBounds()
                        .pointerInput(currentPage, pageCount, loading, zoom, drawingEnabled, highlightingEnabled) {
                            var accumulatedHorizontalPan = 0f
                            var pageTurnTriggered = false
                            detectTransformGestures { _, pan, zoomChange, _ ->
                                if (zoomChange != 1f) {
                                    zoom = (zoom * zoomChange).coerceIn(1f, 5f)
                                }
                                // A one-finger horizontal pan turns pages at 100% zoom;
                                // multi-touch pinch continues to control zoom.
                                if (zoom <= 1.01f && !drawingEnabled && !highlightingEnabled &&
                                    kotlin.math.abs(zoomChange - 1f) < 0.015f && !pageTurnTriggered
                                ) {
                                    accumulatedHorizontalPan += pan.x
                                    val threshold = maxOf(42.dp.toPx(), size.width * 0.09f)
                                    if (kotlin.math.abs(accumulatedHorizontalPan) >= threshold && !loading) {
                                        val nextPage = if (accumulatedHorizontalPan < 0f) currentPage + 1 else currentPage - 1
                                        if (nextPage in 0 until pageCount) {
                                            pageTurnTriggered = true
                                            selectedUri?.let { loadPage(it, nextPage) }
                                        }
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    preview?.let { pageBitmap ->
                        Image(
                            bitmap = pageBitmap.asImageBitmap(),
                            contentDescription = if (english) "Full screen PDF page" else "Pagină PDF pe tot ecranul",
                            modifier = Modifier.fillMaxSize().graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                            },
                            contentScale = ContentScale.Fit
                        )
                    }
                    if (highlightingEnabled || pageHighlights.isNotEmpty()) {
                        PdfHighlightOverlay(
                            highlights = pageHighlights,
                            enabled = highlightingEnabled,
                            onHighlightsChanged = { updated ->
                                pageHighlights = updated
                                selectedUri?.let { uri ->
                                    preferences.edit().putString(
                                        "highlight_${documentStorageKey(uri.toString())}_${currentPage}",
                                        encodeHighlights(updated)
                                    ).apply()
                                }
                            }
                        )
                    }
                    if (drawingEnabled || pageStrokes.isNotEmpty()) {
                        PdfDrawingOverlay(
                            strokes = pageStrokes,
                            enabled = drawingEnabled,
                            selectedColorArgb = drawingColor,
                            selectedWidthDp = drawingWidth,
                            straightLine = drawingStraightLine,
                            onStrokesChanged = { updated ->
                                pageStrokes = updated
                                selectedUri?.let { uri ->
                                    preferences.edit().putString(
                                        "draw_${documentStorageKey(uri.toString())}_${currentPage}",
                                        encodeStrokes(updated)
                                    ).apply()
                                }
                            }
                        )
                    }
                    PdfSignaturePreview(pageSignatures)
                }

                // Editing actions stay reachable without leaving the page.
                Row(
                    Modifier.fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.24f), RoundedCornerShape(28.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.62f), RoundedCornerShape(28.dp))
                        .padding(horizontal = 5.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            drawingEnabled = !drawingEnabled
                            if (drawingEnabled) highlightingEnabled = false
                        }
                    ) {
                        Text(if (drawingEnabled) (if (english) "Drawing ON" else "Desen ON") else (if (english) "Draw" else "Desen"), color = Color(0xFF064B60), fontWeight = FontWeight.SemiBold)
                    }
                    androidx.compose.material3.TextButton(
                        onClick = {
                            highlightingEnabled = !highlightingEnabled
                            if (highlightingEnabled) drawingEnabled = false
                        }
                    ) {
                        Text(if (highlightingEnabled) (if (english) "Mark ON" else "Marcaj ON") else (if (english) "Highlight" else "Evidențiază"), color = Color(0xFF064B60), fontWeight = FontWeight.SemiBold)
                    }
                    androidx.compose.material3.TextButton(
                        onClick = {
                            if (drawingEnabled || pageStrokes.isNotEmpty()) {
                                pageStrokes = pageStrokes.dropLast(1)
                                selectedUri?.let { uri ->
                                    preferences.edit().putString(
                                        "draw_${documentStorageKey(uri.toString())}_${currentPage}",
                                        encodeStrokes(pageStrokes)
                                    ).apply()
                                }
                            } else if (pageHighlights.isNotEmpty()) {
                                pageHighlights = pageHighlights.dropLast(1)
                                selectedUri?.let { uri ->
                                    preferences.edit().putString(
                                        "highlight_${documentStorageKey(uri.toString())}_${currentPage}",
                                        encodeHighlights(pageHighlights)
                                    ).apply()
                                }
                            }
                        }
                    ) { Text(if (english) "Undo" else "Anulează", color = Color(0xFF064B60), fontWeight = FontWeight.SemiBold) }
                    androidx.compose.material3.TextButton(
                        onClick = {
                            val name = selectedUri?.lastPathSegment?.substringAfterLast('/') ?: "PDF"
                            exportPicker.launch(if (name.endsWith(".pdf", true)) "annotated_$name" else "annotated.pdf")
                        }
                    ) { Text(if (english) "Export" else "Exportă", color = Color(0xFF064B60), fontWeight = FontWeight.SemiBold) }
                }

                Row(
                    Modifier.align(Alignment.CenterHorizontally)
                        .background(Color.White.copy(alpha = 0.27f), RoundedCornerShape(32.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.62f), RoundedCornerShape(32.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    androidx.compose.material3.FilledTonalIconButton(
                        onClick = { zoom = (zoom - 0.25f).coerceAtLeast(1f) },
                        enabled = zoom > 1f
                    ) { Text("−", color = Color(0xFF064B60)) }
                    Text("${(zoom * 100).toInt()}%", color = Color.White, fontWeight = FontWeight.Bold)
                    androidx.compose.material3.FilledTonalIconButton(
                        onClick = { zoom = (zoom + 0.25f).coerceAtMost(5f) },
                        enabled = zoom < 5f
                    ) { Text("+", color = Color(0xFF064B60)) }
                    androidx.compose.material3.TextButton(onClick = { zoom = 1f }) {
                        Text(if (english) "Fit" else "Potrivește", color = Color.White)
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { selectedUri?.let { if (currentPage > 0) loadPage(it, currentPage - 1) } },
                        enabled = currentPage > 0 && !loading,
                        shape = RoundedCornerShape(22.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.65f))
                    ) { Text(if (english) "‹ Previous" else "‹ Înapoi", color = Color.White) }
                    Text("${currentPage + 1} / $pageCount", color = Color.White, fontWeight = FontWeight.SemiBold)
                    OutlinedButton(
                        onClick = { selectedUri?.let { if (currentPage < pageCount - 1) loadPage(it, currentPage + 1) } },
                        enabled = currentPage < pageCount - 1 && !loading,
                        shape = RoundedCornerShape(22.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.65f))
                    ) { Text(if (english) "Next ›" else "Înainte ›", color = Color.White) }
                }
            }
        }
    }

    if (signatureDialogVisible) {
        Dialog(onDismissRequest = { signatureDialogVisible = false }) {
            Card(shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(if (english) "Draw or type a signature" else "Desenează sau scrie semnătura", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        value = signatureDraft,
                        onValueChange = { signatureDraft = it.take(120) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(if (english) "Optional typed signature" else "Semnătură text (opțional)") }
                    )
                    Text(if (english) "Draw with your finger or stylus:" else "Desenează cu degetul sau stylusul:", style = MaterialTheme.typography.bodySmall)
                    Canvas(
                        Modifier.fillMaxWidth().height(150.dp)
                            .background(Color(0xFFF8FAFC), RoundedCornerShape(12.dp))
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        signatureDrawing = signatureDrawing + (if (signatureDrawing.isEmpty()) emptyList() else listOf(Offset(-1f, -1f))) + Offset(
                                            (start.x / size.width).coerceIn(0f, 1f),
                                            (start.y / size.height).coerceIn(0f, 1f)
                                        )
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        signatureDrawing = signatureDrawing + Offset(
                                            (change.position.x / size.width).coerceIn(0f, 1f),
                                            (change.position.y / size.height).coerceIn(0f, 1f)
                                        )
                                    }
                                )
                            }
                    ) {
                        if (signatureDrawing.isNotEmpty()) {
                            val path = Path()
                            signatureDrawing.forEachIndexed { index, point ->
                                if (point.x == -1f && point.y == -1f) return@forEachIndexed
                                val x = point.x * size.width
                                val y = point.y * size.height
                                if (index == 0 || signatureDrawing.getOrNull(index - 1) == Offset(-1f, -1f)) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(path, Color(0xFF12365F), style = Stroke(width = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        androidx.compose.material3.TextButton(onClick = { signatureDrawing = emptyList() }) {
                            Text(if (english) "Clear drawing" else "Șterge desenul")
                        }
                        androidx.compose.material3.TextButton(onClick = { signatureDialogVisible = false }) {
                            Text(if (english) "Cancel" else "Anulează")
                        }
                        androidx.compose.material3.TextButton(
                            enabled = (signatureDraft.isNotBlank() || signatureDrawing.size > 1) && selectedUri != null,
                            onClick = {
                                val next = pageSignatures + PageSignature(
                                    signatureDraft.trim(),
                                    0.12f,
                                    (0.72f - pageSignatures.size * 0.1f).coerceAtLeast(0.12f),
                                    signatureDrawing
                                )
                                pageSignatures = next
                                selectedUri?.let { uri ->
                                    preferences.edit().putString(
                                        "signature_${documentStorageKey(uri.toString())}_${currentPage}",
                                        encodePageSignatures(next)
                                    ).apply()
                                }
                                exportStatus = if (english) "Signature added. Export the annotated PDF to apply it." else "Semnătura a fost adăugată. Exportă PDF-ul adnotat pentru aplicare."
                                signatureDialogVisible = false
                            }
                        ) { Text(if (english) "Add signature" else "Adaugă") }
                    }
                }
            }
        }
    }

    if (textBoxDialogVisible) {
        Dialog(onDismissRequest = { textBoxDialogVisible = false }) {
            Card(shape = RoundedCornerShape(24.dp)) {
                Column(
                    Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(if (english) "Text box for page ${currentPage + 1}" else "Casetă text pentru pagina ${currentPage + 1}", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        value = textBoxDraft,
                        onValueChange = { textBoxDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 7,
                        label = { Text(if (english) "Text to place on the page" else "Text de plasat pe pagină") }
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        androidx.compose.material3.TextButton(onClick = { textBoxDialogVisible = false }) {
                            Text(if (english) "Cancel" else "Anulează")
                        }
                        androidx.compose.material3.TextButton(
                            enabled = textBoxDraft.isNotBlank() && selectedUri != null,
                            onClick = {
                                val next = pageTextBoxes + PageTextBox(
                                    textBoxDraft.trim(),
                                    left = 0.08f,
                                    top = (0.08f + pageTextBoxes.size * 0.09f).coerceAtMost(0.85f)
                                )
                                pageTextBoxes = next
                                exportStatus = if (english) "Text box added. Export the annotated PDF to apply it." else "Caseta text a fost adăugată. Exportă PDF-ul adnotat pentru aplicare."
                                selectedUri?.let { uri ->
                                    preferences.edit().putString(
                                        "textbox_${documentStorageKey(uri.toString())}_${currentPage}",
                                        encodePageTextBoxes(next)
                                    ).apply()
                                }
                                textBoxDialogVisible = false
                            }
                        ) { Text(if (english) "Add text box" else "Adaugă") }
                    }
                }
            }
        }
    }

    if (stickyNoteDialogVisible) {
        Dialog(onDismissRequest = { stickyNoteDialogVisible = false }) {
            Card(shape = RoundedCornerShape(24.dp)) {
                Column(
                    Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        if (english) "Sticky note for page ${currentPage + 1}" else "Notiță lipicioasă pentru pagina ${currentPage + 1}",
                        style = MaterialTheme.typography.titleLarge
                    )
                    OutlinedTextField(
                        value = pageNote,
                        onValueChange = { pageNote = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 7,
                        label = { Text(if (english) "Note text" else "Textul notiței") }
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        androidx.compose.material3.TextButton(
                            onClick = { stickyNoteDialogVisible = false }
                        ) { Text(if (english) "Cancel" else "Anulează") }
                        androidx.compose.material3.TextButton(
                            onClick = {
                                selectedUri?.let { uri ->
                                    preferences.edit().putString(
                                        "note_${documentStorageKey(uri.toString())}_${currentPage}",
                                        pageNote.trim()
                                    ).apply()
                                }
                                stickyNoteDialogVisible = false
                            },
                            enabled = selectedUri != null
                        ) { Text(if (english) "Save note" else "Salvează notița") }
                    }
                }
            }
        }
    }

}
