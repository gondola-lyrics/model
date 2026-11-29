package gondola.lyrics.model.validate

import gondola.lyrics.model.common.Diagnostic
import gondola.lyrics.model.common.DiagnosticCode
import gondola.lyrics.model.common.TimeRange
import gondola.lyrics.model.common.TimingLevel
import gondola.lyrics.model.common.getTimeRangeDuration
import gondola.lyrics.model.common.makeTimeRange
import gondola.lyrics.model.common.validateTimeRange
import gondola.lyrics.model.document.makeDocumentLineContentText
import gondola.lyrics.model.document.makeDocumentLineContentWords
import gondola.lyrics.model.document.makeDocumentLineNormal
import gondola.lyrics.model.document.makeDocumentLyric
import gondola.lyrics.model.document.makeDocumentWordNormal
import gondola.lyrics.model.document.validateDocumentLineContent
import gondola.lyrics.model.document.validateDocumentLyric
import gondola.lyrics.model.document.validateDocumentWord
import gondola.lyrics.model.document.validateDocumentWords
import gondola.lyrics.model.enriched.Line
import gondola.lyrics.model.enriched.Lyric
import gondola.lyrics.model.enriched.LyricStatus
import gondola.lyrics.model.enriched.deriveEnrichedLanguageUsages
import gondola.lyrics.model.enriched.makeEnrichedLineContentText
import gondola.lyrics.model.enriched.makeEnrichedLineContentWords
import gondola.lyrics.model.enriched.makeEnrichedLineInstrumental
import gondola.lyrics.model.enriched.makeEnrichedLineNormal
import gondola.lyrics.model.enriched.makeEnrichedLyric
import gondola.lyrics.model.enriched.makeEnrichedWordNormal
import gondola.lyrics.model.enriched.makeEnrichedWordSpace
import gondola.lyrics.model.enriched.validateEnrichedLineContent
import gondola.lyrics.model.enriched.validateEnrichedLyric
import gondola.lyrics.model.enriched.validateEnrichedWord
import gondola.lyrics.model.enriched.validateEnrichedWords
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

private fun textLine(start: Long, end: Long? = null): Line {
    return makeEnrichedLineNormal(time = makeTimeRange(start = start, end = end), content = makeEnrichedLineContentText("x"))
}

private fun lineTimed(vararg lines: Line): Lyric {
    return makeEnrichedLyric(format = "lrc", timing = TimingLevel.TIMING_LEVEL_LINE, status = LyricStatus.LYRIC_STATUS_VALID, lines = lines.toList())
}

class TimingValidationTest {
    @Test
    fun validatesWordTimingLocallyAndPreservesUnspecifiedTimingDefaults() {
        val documentWord = makeDocumentWordNormal(text = "Hello")
        val enrichedWord = makeEnrichedWordNormal(text = "Hello")
        for (timing in listOf(TimingLevel.TIMING_LEVEL_WORD, TimingLevel.TIMING_LEVEL_UNSPECIFIED, TimingLevel(99))) {
            for (diagnostics in listOf(validateDocumentWord(documentWord, timing = timing), validateEnrichedWord(enrichedWord, timing = timing))) {
                assertEquals(listOf("" to "line.word.time.missing"), diagnostics.asPairs())
            }
            for (diagnostics in listOf(
                validateDocumentWords(listOf(documentWord), null, timing = timing),
                validateEnrichedWords(listOf(enrichedWord), null, timing = timing),
            )) {
                assertEquals(listOf("[0]" to "line.word.time.missing"), diagnostics.asPairs())
            }
        }
        for (timing in listOf(TimingLevel.TIMING_LEVEL_NONE, TimingLevel.TIMING_LEVEL_LINE)) {
            assertEquals(emptyList(), validateDocumentWord(documentWord, timing = timing))
            assertEquals(emptyList(), validateEnrichedWord(enrichedWord, timing = timing))
        }
        val time = makeTimeRange(start = 0, end = 1000)
        for (diagnostics in listOf(
            validateDocumentWord(documentWord.copy(time = time), timing = TimingLevel.TIMING_LEVEL_NONE),
            validateEnrichedWord(enrichedWord.copy(time = time), timing = TimingLevel.TIMING_LEVEL_NONE),
        )) {
            assertEquals(listOf("time" to "lyric.timing.none.present"), diagnostics.asPairs())
        }
        for (timing in listOf(TimingLevel.TIMING_LEVEL_NONE, TimingLevel.TIMING_LEVEL_LINE)) {
            val expected = if (timing == TimingLevel.TIMING_LEVEL_NONE) "lyric.timing.none.words" else "lyric.timing.line.words"
            assertEquals(
                listOf("words" to expected),
                validateDocumentLineContent(makeDocumentLineContentWords(listOf(documentWord)), null, timing = timing).asPairs(),
            )
            assertEquals(
                listOf("words" to expected),
                validateEnrichedLineContent(makeEnrichedLineContentWords(listOf(enrichedWord)), null, timing = timing).asPairs(),
            )
        }
    }

    @Test
    fun reportsNativeTimeBoundsOutsideSchemaDomain() {
        assertEquals(
            listOf("time" to "time.range.start.invalid", "time" to "time.range.end.invalid"),
            validateTimeRange(TimeRange(start = -1, end = -2), "time").asPairs(),
        )
        assertEquals(
            listOf("time" to "time.range.start.overflow", "time" to "time.range.end.overflow"),
            validateTimeRange(TimeRange(start = 2147483648L, end = Long.MAX_VALUE), "time").asPairs(),
        )
    }

    @Test
    fun acceptsWordLevelLyric() {
        val lines = listOf(
            makeEnrichedLineNormal(
                time = makeTimeRange(start = 1000, end = 2000),
                languages = listOf("en"),
                content = makeEnrichedLineContentWords(
                    listOf(
                        makeEnrichedWordNormal(text = "hi", language = "en", time = makeTimeRange(start = 1000, end = 1500)),
                        makeEnrichedWordSpace(text = " "),
                        makeEnrichedWordNormal(text = "there", language = "en", time = makeTimeRange(start = 1500, end = 2000)),
                    ),
                ),
            ),
        )
        val lyric = makeEnrichedLyric(
            format = "lrc",
            timing = TimingLevel.TIMING_LEVEL_WORD,
            status = LyricStatus.LYRIC_STATUS_VALID,
            languageUsages = deriveEnrichedLanguageUsages(lines),
            lines = lines,
        )
        assertEquals(emptyList(), validateEnrichedLyric(lyric))
    }

    // The codes are a contract the other bindings copy verbatim, so they are asserted as the strings they are.
    @Test
    fun reportsUndeclaredTiming() {
        val lyric = makeDocumentLyric(
            format = "lrc",
            lines = listOf(
                makeDocumentLineNormal(
                    time = makeTimeRange(start = 1000),
                    languages = listOf("en"),
                    content = makeDocumentLineContentText("hi there"),
                ),
            ),
        )
        assertEquals(listOf("timing" to "lyric.timing.unspecified"), validateDocumentLyric(lyric).asPairs())
    }

    // An untimed lyric marks out no stretches, so it reports the line itself instead of asking it for a range it may not have.
    @Test
    fun reportsInstrumentalLineInUntimedLyric() {
        val lyric = makeEnrichedLyric(
            format = "lrc",
            timing = TimingLevel.TIMING_LEVEL_NONE,
            status = LyricStatus.LYRIC_STATUS_VALID,
            lines = listOf(makeEnrichedLineInstrumental()),
        )
        assertEquals(listOf("lines[0].type" to "lyric.timing.none.instrumental"), validateEnrichedLyric(lyric).asPairs())
    }

    // A line other than the last ends where the timeline moves on, so one left open would be shown for the rest of the song.
    @Test
    fun reportsLineLeftOpenAbove() {
        val lyric = lineTimed(textLine(0, 1000), textLine(1000), textLine(2000, 3000))
        assertEquals(listOf("lines[1].time.end" to "lyric.line.time.end.missing"), validateEnrichedLyric(lyric).asPairs())
    }

    // Nothing in a lyric states where it stops, so the last line is the one line whose end the data cannot carry.
    @Test
    fun acceptsLastLineLeftOpenAbove() {
        val lyric = lineTimed(textLine(0, 1000), textLine(1000, 2000), textLine(2000))
        assertEquals(emptyList(), validateEnrichedLyric(lyric))
    }

    // A line carrying no range at all is already reported for that, so it is not asked for an end on top.
    @Test
    fun reportsLineWithNoRangeOnce() {
        val lyric = lineTimed(makeEnrichedLineNormal(content = makeEnrichedLineContentText("x")), textLine(1000, 2000))
        assertEquals(listOf("lines[0].time" to "lyric.timing.line.time_missing"), validateEnrichedLyric(lyric).asPairs())
    }

    @Test
    fun reportsLineLeftOpenAboveInDocumentLayer() {
        val lyric = makeDocumentLyric(
            format = "lrc",
            timing = TimingLevel.TIMING_LEVEL_LINE,
            lines = listOf(
                makeDocumentLineNormal(time = makeTimeRange(start = 0), content = makeDocumentLineContentText("x")),
                makeDocumentLineNormal(time = makeTimeRange(start = 1000, end = 2000), content = makeDocumentLineContentText("y")),
            ),
        )
        assertEquals(listOf("lines[0].time.end" to "lyric.line.time.end.missing"), validateDocumentLyric(lyric).asPairs())
    }

    // Word-level timing still marks out each line, and a line carrying no range leaves its words with nothing to fall inside.
    @Test
    fun reportsWordLevelLineWithNoRange() {
        val lines = listOf(
            makeEnrichedLineNormal(
                content = makeEnrichedLineContentWords(listOf(makeEnrichedWordNormal(text = "x", time = makeTimeRange(start = 1000, end = 2000)))),
            ),
        )
        val lyric = makeEnrichedLyric(format = "lrc", timing = TimingLevel.TIMING_LEVEL_WORD, status = LyricStatus.LYRIC_STATUS_VALID, lines = lines)
        assertEquals(listOf("lines[0].time" to "lyric.timing.line.time_missing"), validateEnrichedLyric(lyric).asPairs())
    }

    // The wire range is wider than the schema's time range, so construction and validation enforce different bounds.
    @Test
    fun preservesUnsignedBoundsWithoutTruncation() {
        val overflow = makeTimeRange(start = 4294967295L, end = 0)
        assertEquals(listOf(Diagnostic("time", DiagnosticCode.TimeRangeStartOverflow)), validateTimeRange(overflow, "time"))
        assertEquals(-4294967295L, getTimeRangeDuration(overflow))
        assertFailsWith<IllegalArgumentException> { makeTimeRange(start = -1) }
        assertFailsWith<IllegalArgumentException> { makeTimeRange(end = 4294967296L) }
    }
}
