package gondola.lyrics.model.validate

import gondola.lyrics.model.common.TimingLevel
import gondola.lyrics.model.common.makeTextToken
import gondola.lyrics.model.common.makeTimeRange
import gondola.lyrics.model.common.validateTextToken
import gondola.lyrics.model.document.makeDocumentLineAnnotation
import gondola.lyrics.model.document.makeDocumentLineAnnotationRoman
import gondola.lyrics.model.document.makeDocumentLineAnnotationRomanContentText
import gondola.lyrics.model.document.makeDocumentLineAnnotationTranslation
import gondola.lyrics.model.document.makeDocumentLineBackground
import gondola.lyrics.model.document.makeDocumentLineContentText
import gondola.lyrics.model.document.makeDocumentLineContentWords
import gondola.lyrics.model.document.makeDocumentLineInstrumental
import gondola.lyrics.model.document.makeDocumentLineNormal
import gondola.lyrics.model.document.makeDocumentLyric
import gondola.lyrics.model.document.makeDocumentWordAnnotation
import gondola.lyrics.model.document.makeDocumentWordAnnotationRoman
import gondola.lyrics.model.document.makeDocumentWordAnnotationRuby
import gondola.lyrics.model.document.makeDocumentWordAnnotationTranslation
import gondola.lyrics.model.document.makeDocumentWordSpace
import gondola.lyrics.model.document.validateDocumentLine
import gondola.lyrics.model.document.validateDocumentLineAnnotation
import gondola.lyrics.model.document.validateDocumentLineAnnotationRoman
import gondola.lyrics.model.document.validateDocumentLineBackground
import gondola.lyrics.model.document.validateDocumentLyric
import gondola.lyrics.model.document.validateDocumentWord
import gondola.lyrics.model.document.validateDocumentWordAnnotation
import gondola.lyrics.model.enriched.LyricStatus
import gondola.lyrics.model.enriched.makeEnrichedLineAnnotation
import gondola.lyrics.model.enriched.makeEnrichedLineAnnotationRoman
import gondola.lyrics.model.enriched.makeEnrichedLineAnnotationRomanContentText
import gondola.lyrics.model.enriched.makeEnrichedLineAnnotationTranslation
import gondola.lyrics.model.enriched.makeEnrichedLineBackground
import gondola.lyrics.model.enriched.makeEnrichedLineContentText
import gondola.lyrics.model.enriched.makeEnrichedLineContentWords
import gondola.lyrics.model.enriched.makeEnrichedLineInstrumental
import gondola.lyrics.model.enriched.makeEnrichedLineNormal
import gondola.lyrics.model.enriched.makeEnrichedLyric
import gondola.lyrics.model.enriched.makeEnrichedWordAnnotation
import gondola.lyrics.model.enriched.makeEnrichedWordAnnotationRoman
import gondola.lyrics.model.enriched.makeEnrichedWordAnnotationRuby
import gondola.lyrics.model.enriched.makeEnrichedWordAnnotationTranslation
import gondola.lyrics.model.enriched.makeEnrichedWordSpace
import gondola.lyrics.model.enriched.validateEnrichedLine
import gondola.lyrics.model.enriched.validateEnrichedLineAnnotation
import gondola.lyrics.model.enriched.validateEnrichedLineAnnotationRoman
import gondola.lyrics.model.enriched.validateEnrichedLineBackground
import gondola.lyrics.model.enriched.validateEnrichedLyric
import gondola.lyrics.model.enriched.validateEnrichedWord
import gondola.lyrics.model.enriched.validateEnrichedWordAnnotation
import kotlin.test.Test
import kotlin.test.assertEquals

class DiagnosticsTest {
    @Test
    fun validatesAnnotationLanguagesAndRepeatedDefaultsWithoutRejectingEmptyFragments() {
        val tokens = listOf(makeTextToken(), makeTextToken(extra = mapOf("source" to "")), makeTextToken(time = makeTimeRange()))
        assertEquals(emptyList(), validateTextToken(tokens[0]))
        val document = makeDocumentWordAnnotation(
            rubies = listOf(makeDocumentWordAnnotationRuby()),
            romans = listOf(makeDocumentWordAnnotationRoman(language = "en_US", tokens = tokens)),
            translations = listOf(makeDocumentWordAnnotationTranslation()),
        )
        val enriched = makeEnrichedWordAnnotation(
            rubies = listOf(makeEnrichedWordAnnotationRuby()),
            romans = listOf(makeEnrichedWordAnnotationRoman(language = "en_US", tokens = tokens)),
            translations = listOf(makeEnrichedWordAnnotationTranslation()),
        )
        val expected = listOf(
            "romans[0].language" to "language.tag.malformed",
            "rubies[0]" to "lyric.list.entry.empty",
            "romans[0].tokens[0]" to "lyric.list.entry.empty",
            "translations[0]" to "lyric.list.entry.empty",
        )
        for (diagnostics in listOf(validateDocumentWordAnnotation(document), validateEnrichedWordAnnotation(enriched))) {
            assertEquals(expected, diagnostics.asPairs())
        }
        val documentRoman = makeDocumentLineAnnotationRoman(language = "en_US", content = makeDocumentLineAnnotationRomanContentText("hello"))
        val enrichedRoman = makeEnrichedLineAnnotationRoman(language = "en_US", content = makeEnrichedLineAnnotationRomanContentText("hello"))
        for (diagnostics in listOf(validateDocumentLineAnnotationRoman(documentRoman), validateEnrichedLineAnnotationRoman(enrichedRoman))) {
            assertEquals(listOf("language" to "language.tag.malformed"), diagnostics.asPairs())
        }
        val lineExpected = listOf("romans[0].language" to "language.tag.malformed", "translations[0]" to "lyric.list.entry.empty")
        assertEquals(
            lineExpected,
            validateDocumentLineAnnotation(
                makeDocumentLineAnnotation(romans = listOf(documentRoman), translations = listOf(makeDocumentLineAnnotationTranslation())),
            ).asPairs(),
        )
        assertEquals(
            lineExpected,
            validateEnrichedLineAnnotation(
                makeEnrichedLineAnnotation(romans = listOf(enrichedRoman), translations = listOf(makeEnrichedLineAnnotationTranslation())),
            ).asPairs(),
        )
    }

    @Test
    fun validatesBackgroundFieldsAndTimingWithoutAParent() {
        val document = makeDocumentLineBackground(languages = listOf("en_US"), agentIds = listOf(""), content = makeDocumentLineContentText("back"))
        val enriched = makeEnrichedLineBackground(languages = listOf("en_US"), agentIds = listOf(""), content = makeEnrichedLineContentText("back"))
        val expected = listOf(
            "time" to "lyric.timing.line.time_missing",
            "agentIds[0]" to "lyric.list.entry.empty",
            "languages[0]" to "language.tag.malformed",
        )
        for (diagnostics in listOf(
            validateDocumentLineBackground(document, timing = TimingLevel.TIMING_LEVEL_LINE),
            validateEnrichedLineBackground(enriched, timing = TimingLevel.TIMING_LEVEL_LINE),
        )) {
            assertEquals(expected, diagnostics.asPairs())
        }
        val time = makeTimeRange(start = 0, end = 1000)
        val documentLine = makeDocumentLineNormal(time = time, content = makeDocumentLineContentText("line"), backgrounds = listOf(document))
        val enrichedLine = makeEnrichedLineNormal(time = time, content = makeEnrichedLineContentText("line"), backgrounds = listOf(enriched))
        for (diagnostics in listOf(
            validateDocumentLine(documentLine, timing = TimingLevel.TIMING_LEVEL_LINE),
            validateEnrichedLine(enrichedLine, timing = TimingLevel.TIMING_LEVEL_LINE),
        )) {
            assertEquals(expected.map { (path, code) -> "backgrounds[0].$path" to code }, diagnostics.asPairs())
        }
    }

    @Test
    fun stopsLocalValidationInsideForbiddenFieldsWhileKeepingGlobalIdentityChecks() {
        val documentSpace = makeDocumentWordSpace(text = " ").copy(language = "en_US", annotation = makeDocumentWordAnnotation())
        val enrichedSpace = makeEnrichedWordSpace(text = " ").copy(language = "en_US", annotation = makeEnrichedWordAnnotation())
        val expected = listOf("language" to "line.word.language.unexpected", "annotation" to "line.word.annotation.unexpected")
        assertEquals(expected, validateDocumentWord(documentSpace).asPairs())
        assertEquals(expected, validateEnrichedWord(enrichedSpace).asPairs())
        val time = makeTimeRange(start = 0, end = 1000)
        val documentLine = makeDocumentLineNormal(time = time, content = makeDocumentLineContentWords(listOf(documentSpace)))
        val enrichedLine = makeEnrichedLineNormal(time = time, content = makeEnrichedLineContentWords(listOf(enrichedSpace)))
        for (diagnostics in listOf(
            validateDocumentLine(documentLine, timing = TimingLevel.TIMING_LEVEL_WORD),
            validateEnrichedLine(enrichedLine, timing = TimingLevel.TIMING_LEVEL_WORD),
        )) {
            assertEquals(expected.map { (path, code) -> "content.words[0].$path" to code }, diagnostics.asPairs())
        }
        val documentInstrumental = makeDocumentLineInstrumental(id = "same", time = time).copy(
            backgrounds = listOf(makeDocumentLineBackground(id = "same", languages = listOf("en_US"), agentIds = listOf("ghost"))),
        )
        val enrichedInstrumental = makeEnrichedLineInstrumental(id = "same", time = time).copy(
            backgrounds = listOf(makeEnrichedLineBackground(id = "same", languages = listOf("en_US"), agentIds = listOf("ghost"))),
        )
        val global = listOf(
            "lines[0].backgrounds[0]" to "lyric.line.id.duplicate",
            "lines[0].backgrounds[0].agentIds[0]" to "lyric.line.agent.dangling",
            "lines[0].backgrounds" to "line.backgrounds.unexpected",
        )
        for (diagnostics in listOf(
            validateDocumentLyric(makeDocumentLyric(timing = TimingLevel.TIMING_LEVEL_LINE, lines = listOf(documentInstrumental))),
            validateEnrichedLyric(
                makeEnrichedLyric(
                    status = LyricStatus.LYRIC_STATUS_VALID,
                    timing = TimingLevel.TIMING_LEVEL_LINE,
                    lines = listOf(enrichedInstrumental),
                ),
            ),
        )) {
            assertEquals(global, diagnostics.asPairs())
        }
    }
}
