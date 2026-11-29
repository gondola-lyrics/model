package gondola.lyrics.model.validate

import gondola.lyrics.model.common.TimingLevel
import gondola.lyrics.model.common.makeTimeRange
import gondola.lyrics.model.common.resolveDiagnosticPath
import gondola.lyrics.model.enriched.LanguageUsage
import gondola.lyrics.model.enriched.Lyric
import gondola.lyrics.model.enriched.LyricStatus
import gondola.lyrics.model.enriched.decodeEnrichedLyric
import gondola.lyrics.model.enriched.encodeEnrichedLyric
import gondola.lyrics.model.enriched.makeEnrichedLineContentText
import gondola.lyrics.model.enriched.makeEnrichedLineContentWords
import gondola.lyrics.model.enriched.makeEnrichedLineNormal
import gondola.lyrics.model.enriched.makeEnrichedLyric
import gondola.lyrics.model.enriched.makeEnrichedWordNormal
import gondola.lyrics.model.enriched.validateEnrichedLanguageUsage
import gondola.lyrics.model.enriched.validateEnrichedLyric
import kotlin.test.Test
import kotlin.test.assertEquals

private fun multilingualLyric(): Lyric {
    return makeEnrichedLyric(
        status = LyricStatus.LYRIC_STATUS_VALID,
        timing = TimingLevel.TIMING_LEVEL_NONE,
        lines = listOf(
            makeEnrichedLineNormal(languages = listOf("EN", "JA-Latn", "ZH-Hans"), content = makeEnrichedLineContentText("first")),
            makeEnrichedLineNormal(languages = listOf("en"), content = makeEnrichedLineContentText("second")),
        ),
        languageUsages = listOf(
            LanguageUsage(tag = "EN", lineCount = 2),
            LanguageUsage(tag = "JA-Latn", lineCount = 1),
            LanguageUsage(tag = "zh-HANS", lineCount = 1),
        ),
    )
}

class LyricValidationTest {
    @Test
    fun reportsNativeLineCountsAlongsideTagErrors() {
        val usage = LanguageUsage(lineCount = -1)
        val diagnostics = validateEnrichedLanguageUsage(usage, "languageUsages[0]")
        assertEquals(
            listOf("languageUsages[0].tag" to "language.usage.tag.empty", "languageUsages[0].lineCount" to "language.usage.line_count.invalid"),
            diagnostics.asPairs(),
        )
        assertEquals(-1L, resolveDiagnosticPath(mapOf("languageUsages" to listOf(usage)), diagnostics.last().path))
        assertEquals(
            listOf("lineCount" to "language.usage.line_count.overflow"),
            validateEnrichedLanguageUsage(LanguageUsage(tag = "en", lineCount = 4294967296L)).asPairs(),
        )
    }

    @Test
    fun reportsUnresolvedStatusValuesAfterDecoding() {
        val lyric = makeEnrichedLyric(status = LyricStatus.LYRIC_STATUS_VALID, timing = TimingLevel.TIMING_LEVEL_NONE)
        for (status in listOf(LyricStatus.LYRIC_STATUS_UNSPECIFIED, LyricStatus(99), LyricStatus(-1))) {
            val decoded = decodeEnrichedLyric(encodeEnrichedLyric(lyric.copy(status = status)))
            assertEquals(status, decoded.status)
            assertEquals(listOf("status" to "lyric.status.unspecified"), validateEnrichedLyric(decoded).asPairs())
            assertEquals(
                listOf("status" to "lyric.status.unspecified", "lines[0].content" to "line.content.missing"),
                validateEnrichedLyric(decoded.copy(lines = listOf(makeEnrichedLineNormal()))).asPairs(),
            )
        }
    }

    @Test
    fun acceptsResolvedStatusesWithoutRelaxingContentValidation() {
        for (status in listOf(LyricStatus.LYRIC_STATUS_VALID, LyricStatus.LYRIC_STATUS_INVALID)) {
            val lyric = decodeEnrichedLyric(
                encodeEnrichedLyric(makeEnrichedLyric(status = status, timing = TimingLevel.TIMING_LEVEL_NONE)),
            )
            assertEquals(status, lyric.status)
            assertEquals(emptyList(), validateEnrichedLyric(lyric))
            assertEquals(
                listOf("lines[0].content" to "line.content.missing"),
                validateEnrichedLyric(lyric.copy(lines = listOf(makeEnrichedLineNormal()))).asPairs(),
            )
        }
    }

    @Test
    fun comparesLanguageUsagesWithoutCaseAndPreservesTheInput() {
        val lyric = multilingualLyric()
        val original = lyric.copy(
            languageUsages = lyric.languageUsages.toList(),
            lines = lyric.lines.map { it.copy(languages = it.languages.toList()) },
        )
        assertEquals(emptyList(), validateEnrichedLyric(lyric))
        assertEquals(original, lyric)
    }

    @Test
    fun keepsLanguageUsageCountOrderAndTagErrorsVisible() {
        val lyric = multilingualLyric()
        val (english, japanese, chinese) = lyric.languageUsages
        val mismatch = "languageUsages" to "lyric.language_usages.mismatch"
        for (languageUsages in listOf(
            listOf(english.copy(lineCount = 3), japanese, chinese),
            listOf(japanese, english, chinese),
            listOf(english, chinese, japanese),
            listOf(english, japanese),
            listOf(english, japanese, chinese, LanguageUsage(tag = "fr", lineCount = 1)),
            listOf(english.copy(tag = "en-US"), japanese, chinese),
        )) {
            val original = languageUsages.toList()
            assertEquals(listOf(mismatch), validateEnrichedLyric(lyric.copy(languageUsages = languageUsages)).asPairs())
            assertEquals(original, languageUsages)
        }
        assertEquals(
            listOf("languageUsages[3]" to "lyric.language_usages.tag.duplicate", mismatch),
            validateEnrichedLyric(lyric.copy(languageUsages = listOf(english, japanese, chinese, english.copy(tag = "en")))).asPairs(),
        )
        for ((tag, code) in listOf("" to "language.usage.tag.empty", "en_US" to "language.tag.malformed")) {
            assertEquals(
                listOf("languageUsages[0].tag" to code, mismatch),
                validateEnrichedLyric(lyric.copy(languageUsages = listOf(english.copy(tag = tag), japanese, chinese))).asPairs(),
            )
        }
    }

    @Test
    fun reportsMissingLanguageUsagesAndUnsplitWord() {
        val lyric = makeEnrichedLyric(
            format = "lrc",
            timing = TimingLevel.TIMING_LEVEL_WORD,
            status = LyricStatus.LYRIC_STATUS_VALID,
            lines = listOf(
                makeEnrichedLineNormal(
                    time = makeTimeRange(start = 1000, end = 2000),
                    languages = listOf("en"),
                    content = makeEnrichedLineContentWords(
                        listOf(makeEnrichedWordNormal(text = "hi there", language = "en", time = makeTimeRange(start = 1000, end = 2000))),
                    ),
                ),
            ),
        )
        assertEquals(
            listOf(
                "languageUsages" to "lyric.language_usages.mismatch",
                "lines[0].content.words[0].text" to "word.text.separator",
            ),
            validateEnrichedLyric(lyric).asPairs(),
        )
    }
}
