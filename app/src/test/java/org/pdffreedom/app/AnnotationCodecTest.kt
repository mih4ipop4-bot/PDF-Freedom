package org.pdffreedom.app

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnnotationCodecTest {
    @Test
    fun ocrSnippetFindsRomanianLineWithoutDiacriticsInQuery() {
        assertEquals(
            "Știință și învățământ în România",
            matchingSearchSnippet("Prima linie\nȘtiință și învățământ în România\nUltima linie", "stiinta invatamant")
        )
    }

    @Test
    fun ocrSnippetTruncatesLongLinesAndRejectsBlankQueries() {
        val longLine = "ș".repeat(150)
        assertEquals(120, matchingSearchSnippet(longLine, "s", 120).length)
        assertEquals("", matchingSearchSnippet("Text recognizat", ""))
    }

    @Test
    fun searchMatchesRomanianTextWithOrWithoutDiacritics() {
        assertTrue(matchesSearchQuery("Știință și învățământ", "stiinta si invatamant"))
        assertTrue(matchesSearchQuery("Țară, măreț și cățel", "tara maret si catel"))
        assertTrue(matchesSearchQuery("PDF LIBERTATE", "pdf libertate"))
    }

    @Test
    fun searchDoesNotMatchBlankOrDifferentQueries() {
        assertTrue(!matchesSearchQuery("Document PDF", ""))
        assertTrue(!matchesSearchQuery("Document PDF", "imagine"))
    }

    @Test
    fun replacementImageSelectionUsesZeroBasedPageResourceIndex() {
        assertEquals(0, checkedImageResourceIndex(3, 0))
        assertEquals(2, checkedImageResourceIndex(3, 2))
    }

    @Test
    fun replacementImageSelectionRejectsMissingImagesAndInvalidIndices() {
        assertTrue(runCatching { checkedImageResourceIndex(0, 0) }.isFailure)
        assertTrue(runCatching { checkedImageResourceIndex(2, -1) }.isFailure)
        assertTrue(runCatching { checkedImageResourceIndex(2, 2) }.isFailure)
    }

    @Test
    fun imagePlacementMovesWithinPageBounds() {
        assertEquals(
            Pair(10f, 20f),
            imagePositionWithinPage(10f, 20f, 600f, 800f, 100f, 200f, 0f, 0f)
        )
        assertEquals(
            Pair(510f, 620f),
            imagePositionWithinPage(10f, 20f, 600f, 800f, 100f, 200f, 1f, 1f)
        )
        assertEquals(
            Pair(260f, 320f),
            imagePositionWithinPage(10f, 20f, 600f, 800f, 100f, 200f, 0.5f, 0.5f)
        )
    }

    @Test
    fun imagePlacementRejectsOutOfRangeCoordinates() {
        assertTrue(runCatching {
            imagePositionWithinPage(0f, 0f, 600f, 800f, 100f, 100f, 1.1f, 0.5f)
        }.isFailure)
        assertTrue(runCatching {
            imagePositionWithinPage(0f, 0f, 600f, 800f, 700f, 100f, 0.5f, 0.5f)
        }.isFailure)
    }

    @Test
    fun insertedImageFitsInsidePageAndPreservesAspectRatio() {
        val (width, height) = fitImageWithinPage(
            imageWidth = 1600,
            imageHeight = 900,
            pageWidth = 600f,
            pageHeight = 800f,
            maxPageFraction = 0.4f
        )

        assertEquals(240f, width, 0.001f)
        assertEquals(135f, height, 0.001f)
        assertEquals(16f / 9f, width / height, 0.001f)
    }

    @Test
    fun imageFitRejectsInvalidDimensionsAndScale() {
        assertTrue(runCatching { fitImageWithinPage(0, 100, 600f, 800f, 0.4f) }.isFailure)
        assertTrue(runCatching { fitImageWithinPage(100, 100, 0f, 800f, 0.4f) }.isFailure)
        assertTrue(runCatching { fitImageWithinPage(100, 100, 600f, 800f, 0.9f) }.isFailure)
    }

    @Test
    fun splitPageRangesKeepEveryPageInExactlyOneOrderedPart() {
        val (first, second) = splitPageRanges(pageCount = 5, pageIndex = 1)

        assertEquals(0..1, first)
        assertEquals(2..4, second)
        assertEquals(5, first.count() + second.count())
        assertEquals(first.last + 1, second.first)
    }

    @Test
    fun splitPageRangesSupportSplitAfterFirstAndPenultimatePages() {
        assertEquals(Pair(0..0, 1..3), splitPageRanges(pageCount = 4, pageIndex = 0))
        assertEquals(Pair(0..2, 3..3), splitPageRanges(pageCount = 4, pageIndex = 2))
    }

    @Test
    fun splitPageRangesRejectSinglePageAndFinalPageSplits() {
        assertTrue(runCatching { splitPageRanges(pageCount = 1, pageIndex = 0) }.isFailure)
        assertTrue(runCatching { splitPageRanges(pageCount = 4, pageIndex = 3) }.isFailure)
        assertTrue(runCatching { splitPageRanges(pageCount = 4, pageIndex = -1) }.isFailure)
    }

    @Test
    fun documentStorageKeysAreStableAndAvoidCommonHashCollisions() {
        val first = "content://provider/document/Aa"
        val second = "content://provider/document/BB"

        assertEquals(documentStorageKey(first), documentStorageKey(first))
        assertTrue(documentStorageKey(first) != documentStorageKey(second))
    }

    @Test
    fun drawingStrokesRoundTripWithStyleAndPoints() {
        val original = listOf(
            DrawingStroke(
                points = listOf(Offset(0.1f, 0.2f), Offset(0.7f, 0.8f)),
                colorArgb = 0xFF1565C0.toInt(),
                widthDp = 4f
            )
        )

        val decoded = decodeStrokes(encodeStrokes(original))

        assertEquals(original, decoded)
    }

    @Test
    fun legacyDrawingFormatMigratesToDefaultRedPen() {
        val decoded = decodeStrokes("0.1,0.2;0.3,0.4")

        assertEquals(1, decoded.size)
        assertEquals(0xFFE53935.toInt(), decoded.single().colorArgb)
        assertEquals(3f, decoded.single().widthDp, 0f)
        assertEquals(listOf(Offset(0.1f, 0.2f), Offset(0.3f, 0.4f)), decoded.single().points)
    }

    @Test
    fun drawingDecoderClampsOutOfRangeCoordinatesAndDropsInvalidPoints() {
        val decoded = decodeStrokes("v2#-16777216,4.0:1.5,-0.2;NaN,0.5;0.4,0.6")

        assertEquals(1, decoded.size)
        assertEquals(listOf(Offset(1f, 0f), Offset(0.4f, 0.6f)), decoded.single().points)
    }

    @Test
    fun drawingDecoderDropsNonFinitePenWidths() {
        assertTrue(decodeStrokes("v2#-16777216,NaN:0.1,0.2").isEmpty())
    }

    @Test
    fun highlightsRoundTripAndClampCoordinates() {
        val original = listOf(PageHighlight(0.1f, 0.2f, 0.8f, 0.9f))

        assertEquals(original, decodeHighlights(encodeHighlights(original)))
        assertEquals(
            listOf(PageHighlight(0f, 0.2f, 1f, 0.9f)),
            decodeHighlights("-0.4,0.2,1.4,0.9")
        )
        assertEquals(
            listOf(PageHighlight(0.1f, 0.2f, 0.8f, 0.9f)),
            decodeHighlights("0.8,0.9,0.1,0.2")
        )
    }

    @Test
    fun malformedAndZeroAreaHighlightsAreIgnored() {
        assertTrue(
            decodeHighlights("bad,0.2,0.3,0.4|0.1,NaN,0.5,0.6|0.2,0.2,0.2,0.8").isEmpty()
        )
    }
    @Test
    fun pageStampCodecKeepsSupportedStandardStampNamesOnly() {
        val stamps = listOf("Approved", "Draft", "Confidential")

        assertEquals(stamps, decodePageStamps(encodePageStamps(stamps)))
        assertEquals(listOf("Approved"), decodePageStamps("Approved|Unknown|"))
    }
    @Test
    fun pageTextBoxesRoundTripUnicodeAndCoordinates() {
        val original = listOf(
            PageTextBox("Știință, PDF | notiță\nlinie nouă", 0.12f, 0.34f),
            PageTextBox("Text box", 0.5f, 0.6f)
        )

        assertEquals(original, decodePageTextBoxes(encodePageTextBoxes(original)))
    }

    @Test
    fun pageTextBoxDecoderClampsCoordinatesAndIgnoresMalformedEntries() {
        val encoded = encodePageTextBoxes(listOf(PageTextBox("Out of bounds", -1f, 2f)))
        val decoded = decodePageTextBoxes(encoded)

        assertEquals(listOf(PageTextBox("Out of bounds", 0f, 1f)), decoded)
        assertTrue(decodePageTextBoxes("broken|0.1,NaN,not-base64").isEmpty())
    }
    @Test
    fun pageSignaturesRoundTripUnicodeAndCoordinates() {
        val original = listOf(
            PageSignature("Ștefan Popescu", 0.12f, 0.72f),
            PageSignature("Ana | Ionescu", 0.4f, 0.6f)
        )

        assertEquals(original, decodePageSignatures(encodePageSignatures(original)))
    }

    @Test
    fun pageSignatureDecoderRejectsBlankOversizedAndMalformedValues() {
        val valid = encodePageSignatures(listOf(PageSignature("Semnătură", -1f, 2f)))
        assertEquals(listOf(PageSignature("Semnătură", 0f, 1f)), decodePageSignatures(valid))
        assertTrue(decodePageSignatures(encodePageSignatures(listOf(PageSignature(" ", 0.1f, 0.2f)))).isEmpty())
        assertTrue(decodePageSignatures("broken|0.1,0.2,not-base64").isEmpty())
        assertTrue(decodePageSignatures(encodePageSignatures(listOf(PageSignature("x".repeat(121), 0.1f, 0.2f)))).isEmpty())
    }
    @Test
    fun drawnSignatureRoundTripsMultipleStrokesAndClampsCoordinates() {
        val original = listOf(
            PageSignature(
                "",
                0.12f,
                0.72f,
                listOf(
                    Offset(0.1f, 0.2f),
                    Offset(0.3f, 0.4f),
                    Offset(-1f, -1f),
                    Offset(0.7f, 0.8f)
                )
            )
        )
        assertEquals(original, decodePageSignatures(encodePageSignatures(original)))

        val outOfBounds = encodePageSignatures(
            listOf(PageSignature("", 0.2f, 0.3f, listOf(Offset(-4f, 2f))))
        )
        assertEquals(
            listOf(PageSignature("", 0.2f, 0.3f, listOf(Offset(0f, 1f)))),
            decodePageSignatures(outOfBounds)
        )
    }

    @Test
    fun drawnSignatureDecoderRejectsEmptyAndMalformedPaths() {
        assertTrue(decodePageSignatures(encodePageSignatures(listOf(PageSignature("", 0.1f, 0.2f)))).isEmpty())
        assertTrue(decodePageSignatures("0.1,0.2,,bad:NaN").isEmpty())
    }
}
