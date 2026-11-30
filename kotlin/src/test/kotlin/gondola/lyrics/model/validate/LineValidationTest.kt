package gondola.lyrics.model.validate

import gondola.lyrics.model.common.Alignment
import gondola.lyrics.model.common.Diagnostic
import gondola.lyrics.model.common.DiagnosticCode
import gondola.lyrics.model.common.TimingLevel
import gondola.lyrics.model.common.makeTimeRange
import gondola.lyrics.model.document.makeDocumentLineBackground
import gondola.lyrics.model.document.makeDocumentLineContentText
import gondola.lyrics.model.document.makeDocumentLineContentWords
import gondola.lyrics.model.document.makeDocumentLineInstrumental
import gondola.lyrics.model.document.makeDocumentLineNormal
import gondola.lyrics.model.document.makeDocumentWordNormal
import gondola.lyrics.model.document.validateDocumentLine
import gondola.lyrics.model.enriched.makeEnrichedLineBackground
import gondola.lyrics.model.enriched.makeEnrichedLineContentText
import gondola.lyrics.model.enriched.makeEnrichedLineContentWords
import gondola.lyrics.model.enriched.makeEnrichedLineInstrumental
import gondola.lyrics.model.enriched.makeEnrichedLineNormal
import gondola.lyrics.model.enriched.makeEnrichedWordNormal
import gondola.lyrics.model.enriched.makeEnrichedWordSpace
import gondola.lyrics.model.enriched.validateEnrichedLine
import gondola.lyrics.model.enriched.validateEnrichedWord
import kotlin.test.Test
import kotlin.test.assertEquals

class LineValidationTest {
    @Test
    fun allowsIndependentBackgroundRangesWhileKeepingTheirWordBounds() {
        val time = makeTimeRange(start = 1000, end = 2000)
        for (backgroundTime in listOf(
            makeTimeRange(start = 500, end = 750),
            makeTimeRange(start = 500, end = 2500),
            makeTimeRange(start = 3000, end = 4000),
            makeTimeRange(start = 3000),
        )) {
            for (outside in listOf(false, true)) {
                val wordTime = if (outside) backgroundTime.copy(start = backgroundTime.start - 1) else backgroundTime
                val document = makeDocumentLineNormal(
                    time = time,
                    content = makeDocumentLineContentWords(listOf(makeDocumentWordNormal(text = "lead", time = time))),
                    backgrounds = listOf(
                        makeDocumentLineBackground(
                            time = backgroundTime,
                            content = makeDocumentLineContentWords(listOf(makeDocumentWordNormal(text = "back", time = wordTime))),
                        ),
                    ),
                )
                val enriched = makeEnrichedLineNormal(
                    time = time,
                    content = makeEnrichedLineContentWords(listOf(makeEnrichedWordNormal(text = "lead", time = time))),
                    backgrounds = listOf(
                        makeEnrichedLineBackground(
                            time = backgroundTime,
                            content = makeEnrichedLineContentWords(listOf(makeEnrichedWordNormal(text = "back", time = wordTime))),
                        ),
                    ),
                )
                val expected = if (outside) {
                    listOf("line.backgrounds[0].content.words[0].time" to "line.word.time.uncovered")
                } else {
                    emptyList()
                }
                assertEquals(expected, validateDocumentLine(document, "line", TimingLevel.TIMING_LEVEL_WORD).asPairs())
                assertEquals(expected, validateEnrichedLine(enriched, "line", TimingLevel.TIMING_LEVEL_WORD).asPairs())
            }
        }
    }

    @Test
    fun validatesAlignmentOnlyWhenExplicitlySetOnInstrumentalLines() {
        val unexpected = listOf("line.alignment" to "line.alignment.unexpected")
        val cases = listOf(
            null to emptyList(),
            Alignment.ALIGNMENT_UNSPECIFIED to emptyList(),
            Alignment(99) to emptyList(),
            Alignment.ALIGNMENT_LEFT to unexpected,
            Alignment.ALIGNMENT_CENTER to unexpected,
            Alignment.ALIGNMENT_RIGHT to unexpected,
        )
        val time = makeTimeRange(start = 0, end = 1000)
        for ((alignment, expected) in cases) {
            val document = makeDocumentLineInstrumental(time = time).copy(alignment = alignment)
            val enriched = makeEnrichedLineInstrumental(time = time).copy(alignment = alignment)
            assertEquals(expected, validateDocumentLine(document, "line", TimingLevel.TIMING_LEVEL_LINE).asPairs())
            assertEquals(expected, validateEnrichedLine(enriched, "line", TimingLevel.TIMING_LEVEL_LINE).asPairs())
            val documentBackground = makeDocumentLineBackground(alignment = alignment, content = makeDocumentLineContentText("back"))
            val enrichedBackground = makeEnrichedLineBackground(alignment = alignment, content = makeEnrichedLineContentText("back"))
            assertEquals(
                emptyList(),
                validateDocumentLine(
                    makeDocumentLineNormal(
                        alignment = alignment,
                        content = makeDocumentLineContentText("lead"),
                        backgrounds = listOf(documentBackground),
                    ),
                    timing = TimingLevel.TIMING_LEVEL_NONE,
                ),
            )
            assertEquals(
                emptyList(),
                validateEnrichedLine(
                    makeEnrichedLineNormal(
                        alignment = alignment,
                        content = makeEnrichedLineContentText("lead"),
                        backgrounds = listOf(enrichedBackground),
                    ),
                    timing = TimingLevel.TIMING_LEVEL_NONE,
                ),
            )
        }
    }

    @Test
    fun rejectsEmptyLineExtensionKeysButAcceptsEmptyValues() {
        val time = makeTimeRange(start = 0, end = 1000)
        for ((extra, invalid) in listOf(mapOf("source" to "") to false, mapOf("" to "source") to true)) {
            val document = makeDocumentLineNormal(content = makeDocumentLineContentText("lead"), extra = extra)
            val enriched = makeEnrichedLineNormal(content = makeEnrichedLineContentText("lead"), extra = extra)
            val lineExpected = if (invalid) listOf("line.extra" to "line.extra.key.empty") else emptyList()
            for (diagnostics in listOf(
                validateDocumentLine(document, "line"),
                validateEnrichedLine(enriched, "line"),
                validateDocumentLine(makeDocumentLineInstrumental(time = time, extra = extra), "line"),
                validateEnrichedLine(makeEnrichedLineInstrumental(time = time, extra = extra), "line"),
            )) {
                assertEquals(lineExpected, diagnostics.asPairs())
            }
            val documentBackground = makeDocumentLineBackground(content = makeDocumentLineContentText("back"), extra = extra)
            val enrichedBackground = makeEnrichedLineBackground(content = makeEnrichedLineContentText("back"), extra = extra)
            val backgroundExpected = if (invalid) listOf("line.backgrounds[0].extra" to "line.extra.key.empty") else emptyList()
            assertEquals(
                backgroundExpected,
                validateDocumentLine(document.copy(extra = emptyMap(), backgrounds = listOf(documentBackground)), "line").asPairs(),
            )
            assertEquals(
                backgroundExpected,
                validateEnrichedLine(enriched.copy(extra = emptyMap(), backgrounds = listOf(enrichedBackground)), "line").asPairs(),
            )
        }
    }

    // Java whitespace classes differ from Unicode White_Space, so the explicit JVM character set needs its own regression check.
    @Test
    fun wordSeparatorsUseUnicodeWhiteSpace() {
        for (separator in listOf("\u0085", "\u00a0", "\u2007", "\u202f")) {
            assertEquals(emptyList(), validateEnrichedWord(makeEnrichedWordSpace(text = separator)))
            assertEquals(
                listOf(Diagnostic("text", DiagnosticCode.WordTextSeparator)),
                validateEnrichedWord(makeEnrichedWordNormal(text = "a${separator}b"), timing = TimingLevel.TIMING_LEVEL_LINE),
            )
        }
        assertEquals(emptyList(), validateEnrichedWord(makeEnrichedWordNormal(text = "a\u200bb"), timing = TimingLevel.TIMING_LEVEL_LINE))
        assertEquals(listOf(Diagnostic("text", DiagnosticCode.WordTextNotSeparator)), validateEnrichedWord(makeEnrichedWordSpace(text = "\u200b")))
    }
}
