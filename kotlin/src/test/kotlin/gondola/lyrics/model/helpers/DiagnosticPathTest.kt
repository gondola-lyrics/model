package gondola.lyrics.model.helpers

import gondola.lyrics.model.common.Diagnostic
import gondola.lyrics.model.common.DiagnosticCode
import gondola.lyrics.model.common.Meta
import gondola.lyrics.model.common.TimeRange
import gondola.lyrics.model.common.TimingLevel
import gondola.lyrics.model.common.makeTimeRange
import gondola.lyrics.model.common.resolveDiagnosticPath
import gondola.lyrics.model.document.makeDocumentLineContentText
import gondola.lyrics.model.document.makeDocumentWordNormal
import gondola.lyrics.model.document.validateDocumentLineContent
import gondola.lyrics.model.document.validateDocumentWords
import gondola.lyrics.model.enriched.Line
import gondola.lyrics.model.enriched.LineContent
import gondola.lyrics.model.enriched.Lyric
import gondola.lyrics.model.enriched.Word
import gondola.lyrics.model.enriched.WordType
import gondola.lyrics.model.enriched.makeEnrichedLineContentText
import gondola.lyrics.model.enriched.makeEnrichedWordNormal
import gondola.lyrics.model.enriched.validateEnrichedLineContent
import gondola.lyrics.model.enriched.validateEnrichedWords
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class DiagnosticPathTest {
    @Test
    fun resolvesLocalContentAndArrayDiagnosticsAgainstTheirActualInputs() {
        val documentContent = makeDocumentLineContentText("")
        val enrichedContent = makeEnrichedLineContentText("")
        for ((content, diagnostics) in listOf(
            documentContent to validateDocumentLineContent(documentContent, null),
            enrichedContent to validateEnrichedLineContent(enrichedContent, null),
        )) {
            assertEquals(listOf(Diagnostic("text", DiagnosticCode.LineContentTextEmpty)), diagnostics)
            assertEquals("", resolveDiagnosticPath(content, diagnostics.single().path))
        }
        val documentWords = listOf(makeDocumentWordNormal(text = "Hello"))
        val enrichedWords = listOf(makeEnrichedWordNormal(text = "Hello"))
        for ((words, diagnostics) in listOf(
            documentWords to validateDocumentWords(documentWords, null),
            enrichedWords to validateEnrichedWords(enrichedWords, null),
        )) {
            assertEquals(listOf(Diagnostic("[0]", DiagnosticCode.LineWordTimeMissing)), diagnostics)
            assertSame(words.single(), resolveDiagnosticPath(words, diagnostics.single().path))
        }
        val root = mapOf("lines" to listOf(mapOf("content" to documentContent)))
        val nested = validateDocumentLineContent(documentContent, null, "lines[0].content")
        assertEquals("lines[0].content.text", nested.single().path)
        assertEquals("", resolveDiagnosticPath(root, nested.single().path))
        val absent = validateDocumentLineContent(null, null, "lines[0].content")
        assertEquals(listOf(Diagnostic("lines[0].content", DiagnosticCode.LineContentMissing)), absent)
    }

    @Test
    fun resolvesOnlyFieldPathsAndAnOptionalRootArrayIndex() {
        val words = listOf(makeEnrichedWordNormal(text = "Hello", time = makeTimeRange(start = 1, end = 2)))
        assertSame(words, resolveDiagnosticPath(words, ""))
        assertSame(words.single(), resolveDiagnosticPath(words, "[0]"))
        assertEquals(1L, resolveDiagnosticPath(words, "[0].time.start"))
        for (path in listOf("[1]", "[-1]", "[0.5]", "[0][0]", "[0].time()", "[0].", ".[0]", "[999999999999999999999]", "[0]\n", "[0].time\n")) {
            assertNull(resolveDiagnosticPath(words, path), path)
        }
        assertNull(resolveDiagnosticPath(mapOf("words" to words), "words.[0]"))
        assertNull(resolveDiagnosticPath(words, "[0].missing"))
    }

    @Test
    fun resolvesNativeDiagnosticPathsWithPresenceAndNumericValues() {
        val lyric = Lyric(
            timing = TimingLevel(99),
            meta = Meta(duration = 4294967295L),
            extra = mapOf("\$private" to "kept"),
            lines = listOf(
                Line(time = TimeRange(end = 0), content = LineContent(words = listOf(Word(type = WordType(-1), language = "")))),
            ),
        )

        assertEquals(99, resolveDiagnosticPath(lyric, "timing"))
        assertEquals(4294967295L, resolveDiagnosticPath(lyric, "meta.duration"))
        assertEquals(0L, resolveDiagnosticPath(lyric, "lines[0].time.end"))
        assertEquals(-1, resolveDiagnosticPath(lyric, "lines[0].content.words[0].type"))
        assertEquals("", resolveDiagnosticPath(lyric, "lines[0].content.words[0].language"))
        assertEquals("kept", resolveDiagnosticPath(lyric, "extra.\$private"))
        assertNull(resolveDiagnosticPath(lyric, "lines[0].content.words[0].time"))
        assertNull(resolveDiagnosticPath(lyric, "lines[1].time"))
        assertNull(resolveDiagnosticPath(lyric, "lines[0].missing"))
    }
}
