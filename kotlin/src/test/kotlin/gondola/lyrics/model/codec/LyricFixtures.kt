package gondola.lyrics.model.codec

import gondola.lyrics.model.common.CreditRole
import gondola.lyrics.model.common.Meta
import gondola.lyrics.model.common.MetaCredit
import gondola.lyrics.model.common.Part
import gondola.lyrics.model.common.PartType
import gondola.lyrics.model.common.Text
import gondola.lyrics.model.common.TextToken
import gondola.lyrics.model.common.TimeRange
import gondola.lyrics.model.common.TimingLevel
import gondola.lyrics.model.common.UnknownEntry
import gondola.lyrics.model.common.makeTimeRange
import gondola.lyrics.model.document.makeDocumentLineContentText
import gondola.lyrics.model.document.makeDocumentLineInstrumental
import gondola.lyrics.model.document.makeDocumentLineNormal
import gondola.lyrics.model.document.makeDocumentLyric
import gondola.lyrics.model.enriched.LanguageUsage
import gondola.lyrics.model.enriched.Line
import gondola.lyrics.model.enriched.LineAnnotation
import gondola.lyrics.model.enriched.LineAnnotationRoman
import gondola.lyrics.model.enriched.LineContent
import gondola.lyrics.model.enriched.Lyric
import gondola.lyrics.model.enriched.LyricStatus
import gondola.lyrics.model.enriched.Word
import gondola.lyrics.model.enriched.WordAnnotation
import gondola.lyrics.model.enriched.WordAnnotationRoman
import gondola.lyrics.model.enriched.WordAnnotationRuby
import gondola.lyrics.model.enriched.WordEmphasis
import gondola.lyrics.model.enriched.WordType
import gondola.lyrics.model.enriched.deriveEnrichedLanguageUsages
import gondola.lyrics.model.enriched.makeEnrichedLineContentWords
import gondola.lyrics.model.enriched.makeEnrichedLineInstrumental
import gondola.lyrics.model.enriched.makeEnrichedLineNormal
import gondola.lyrics.model.enriched.makeEnrichedLyric
import gondola.lyrics.model.enriched.makeEnrichedWordNormal
import gondola.lyrics.model.enriched.makeEnrichedWordSpace
import gondola.lyrics.model.document.Line as DocumentLine
import gondola.lyrics.model.document.LineContent as DocumentLineContent
import gondola.lyrics.model.document.Lyric as DocumentLyric
import gondola.lyrics.model.document.Word as DocumentWord

/**
 * Exercises instrumental ranges and word separators in round-trip, mutation, and concurrency tests.
 */
internal fun buildLyric(): Lyric {
    val lines = listOf(
        makeEnrichedLineInstrumental(time = makeTimeRange(start = 0, end = 1000)),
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
    return makeEnrichedLyric(
        format = "lrc",
        timing = TimingLevel.TIMING_LEVEL_WORD,
        status = LyricStatus.LYRIC_STATUS_VALID,
        languageUsages = deriveEnrichedLanguageUsages(lines),
        lines = lines,
    )
}

/**
 * Supplies the document model independently of the enriched fixture for codec round trips.
 */
internal fun buildDocumentLyric(): DocumentLyric {
    return makeDocumentLyric(
        format = "lrc",
        timing = TimingLevel.TIMING_LEVEL_LINE,
        lines = listOf(
            makeDocumentLineNormal(
                time = makeTimeRange(start = 1000, end = 2000),
                languages = listOf("en"),
                content = makeDocumentLineContentText("hi there"),
            ),
        ),
    )
}

/**
 * Includes unknown enums, explicit defaults, and extension keys to expose field mapping errors.
 */
internal fun buildProtobufLyrics(): Pair<Lyric, DocumentLyric> {
    val tokenExtra = linkedMapOf("Case" to "", "case" to "lower", "__proto__" to "kept", "time" to "metadata", "text" to "metadata")
    val wordAnnotation = WordAnnotation(
        rubies = listOf(
            WordAnnotationRuby(language = "zh-latn", scheme = "pinyin", tokens = listOf(TextToken(text = "han", extra = tokenExtra))),
        ),
        romans = listOf(
            WordAnnotationRoman(language = "ja-latn", scheme = "hepburn", tokens = listOf(TextToken(text = "shi", extra = tokenExtra))),
        ),
    )
    val lineAnnotation = LineAnnotation(
        romans = listOf(
            LineAnnotationRoman(
                language = "ja-latn",
                scheme = "hepburn",
                time = TimeRange(start = 0, end = 0),
                content = gondola.lyrics.model.enriched.LineAnnotationRomanContent(text = "shi"),
            ),
            LineAnnotationRoman(
                language = "zh-latn",
                scheme = "pinyin",
                time = TimeRange(start = 0),
                content = gondola.lyrics.model.enriched.LineAnnotationRomanContent(
                    tokens = listOf(
                        TextToken(time = TimeRange(start = 0, end = 1), text = "ni", extra = tokenExtra),
                        TextToken(text = "  ", extra = tokenExtra),
                        TextToken(time = TimeRange(start = 3), text = "hao", extra = tokenExtra),
                    ),
                ),
            ),
            LineAnnotationRoman(content = gondola.lyrics.model.enriched.LineAnnotationRomanContent(text = "")),
        ),
    )
    val part = Part(type = PartType.PART_TYPE_CHORUS, id = "Chorus-A", raw = "chorus")
    val meta = Meta(
        offset = -1500,
        duration = 4294967295L,
        language = "",
        unknowns = listOf(UnknownEntry(key = "k", value = "v"), UnknownEntry(key = "k")),
        titles = listOf(Text(text = "\uD83D\uDE00")),
        credits = listOf(
            MetaCredit(role = CreditRole.CREDIT_ROLE_SONGWRITER, raw = "Songwriter", names = listOf(Text(text = "writer"))),
            MetaCredit(role = CreditRole.CREDIT_ROLE_RECORDING_ENGINEER, raw = "Recording Engineer", names = listOf(Text(text = "engineer"))),
        ),
    )
    val native = Lyric(
        version = "1.1.0",
        format = "ttml",
        profile = "amll",
        status = LyricStatus.LYRIC_STATUS_VALID,
        timing = TimingLevel(-1),
        meta = meta,
        extra = mapOf("\$private" to "kept"),
        languageUsages = listOf(LanguageUsage(tag = "en", lineCount = 3)),
        lines = listOf(
            makeEnrichedLineInstrumental(
                time = TimeRange(end = 1),
                part = Part(type = PartType.PART_TYPE_INTERLUDE, id = "Interlude-A", raw = "interlude"),
            ),
            Line(
                part = part,
                agentIds = listOf("lead", "guest"),
                content = LineContent(
                    words = listOf(Word(type = WordType(99), language = "", text = "x", emphasis = WordEmphasis(), annotation = wordAnnotation)),
                ),
                annotation = lineAnnotation,
                backgrounds = listOf(gondola.lyrics.model.enriched.makeEnrichedLineBackground(agentIds = listOf("guest", "lead"))),
            ),
        ),
    )
    val documentWordAnnotation = gondola.lyrics.model.document.WordAnnotation(
        rubies = listOf(
            gondola.lyrics.model.document.WordAnnotationRuby(
                language = "zh-latn",
                scheme = "pinyin",
                tokens = wordAnnotation.rubies.single().tokens,
            ),
        ),
        romans = listOf(
            gondola.lyrics.model.document.WordAnnotationRoman(
                language = "ja-latn",
                scheme = "hepburn",
                tokens = wordAnnotation.romans.single().tokens,
            ),
        ),
    )
    val documentLineAnnotation = gondola.lyrics.model.document.LineAnnotation(
        romans = lineAnnotation.romans.map { roman ->
            gondola.lyrics.model.document.LineAnnotationRoman(
                language = roman.language,
                scheme = roman.scheme,
                time = roman.time,
                content = roman.content?.let { content ->
                    gondola.lyrics.model.document.LineAnnotationRomanContent(
                        text = content.text,
                        tokens = content.tokens,
                    )
                },
            )
        },
    )
    val stored = DocumentLyric(
        version = "1.1.0",
        format = "ttml",
        profile = "amll",
        timing = TimingLevel(-1),
        meta = meta,
        extra = mapOf("\$private" to "kept"),
        lines = listOf(
            makeDocumentLineInstrumental(
                time = TimeRange(end = 1),
                part = Part(type = PartType.PART_TYPE_INTERLUDE, id = "Interlude-A", raw = "interlude"),
            ),
            DocumentLine(
                part = part,
                agentIds = listOf("lead", "guest"),
                content = DocumentLineContent(
                    words = listOf(
                        DocumentWord(
                            type = gondola.lyrics.model.document.WordType(99),
                            language = "",
                            text = "x",
                            emphasis = false,
                            annotation = documentWordAnnotation,
                        ),
                    ),
                ),
                annotation = documentLineAnnotation,
                backgrounds = listOf(gondola.lyrics.model.document.makeDocumentLineBackground(agentIds = listOf("guest", "lead"))),
            ),
        ),
    )
    return native to stored
}
