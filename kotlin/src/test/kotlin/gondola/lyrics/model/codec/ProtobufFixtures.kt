package gondola.lyrics.model.codec

import com.google.protobuf.DynamicMessage
import gondola.lyrics.model.codec.ProtobufSupport.official

/**
 * Keeps expected protobuf values independent of the native fixture and codecs under test.
 */
internal fun buildOfficialLyric(layer: String): DynamicMessage {
    val officialMeta = official(
        "lyric.common.Meta",
        "offset" to -1500,
        "duration" to 4294967295L,
        "language" to "",
        "unknowns" to
            listOf(official("lyric.common.UnknownEntry", "key" to "k", "value" to "v"), official("lyric.common.UnknownEntry", "key" to "k")),
        "titles" to listOf(official("lyric.common.Text", "text" to "\uD83D\uDE00")),
        "credits" to listOf(
            official(
                "lyric.common.MetaCredit",
                "role" to 3,
                "raw" to "Songwriter",
                "names" to listOf(official("lyric.common.Text", "text" to "writer")),
            ),
            official(
                "lyric.common.MetaCredit",
                "role" to 10,
                "raw" to "Recording Engineer",
                "names" to listOf(official("lyric.common.Text", "text" to "engineer")),
            ),
        ),
    )
    val officialPart = official("lyric.common.Part", "type" to 5, "id" to "Chorus-A", "raw" to "chorus")
    val officialTokenExtra = listOf(
        official("lyric.common.TextToken.ExtraEntry", "key" to "Case", "value" to ""),
        official("lyric.common.TextToken.ExtraEntry", "key" to "case", "value" to "lower"),
        official("lyric.common.TextToken.ExtraEntry", "key" to "__proto__", "value" to "kept"),
        official("lyric.common.TextToken.ExtraEntry", "key" to "time", "value" to "metadata"),
        official("lyric.common.TextToken.ExtraEntry", "key" to "text", "value" to "metadata"),
    )
    val officialWordAnnotation = official(
        "lyric.$layer.WordAnnotation",
        "rubies" to listOf(
            official(
                "lyric.$layer.WordAnnotationRuby",
                "language" to "zh-latn",
                "scheme" to "pinyin",
                "tokens" to listOf(official("lyric.common.TextToken", "text" to "han", "extra" to officialTokenExtra)),
            ),
        ),
        "romans" to listOf(
            official(
                "lyric.$layer.WordAnnotationRoman",
                "language" to "ja-latn",
                "scheme" to "hepburn",
                "tokens" to listOf(official("lyric.common.TextToken", "text" to "shi", "extra" to officialTokenExtra)),
            ),
        ),
    )
    val officialLineAnnotation = official(
        "lyric.$layer.LineAnnotation",
        "romans" to listOf(
            official(
                "lyric.$layer.LineAnnotationRoman",
                "language" to "ja-latn",
                "scheme" to "hepburn",
                "time" to official("lyric.common.TimeRange", "start" to 0L, "end" to 0L),
                "content" to official("lyric.$layer.LineAnnotationRomanContent", "text" to "shi"),
            ),
            official(
                "lyric.$layer.LineAnnotationRoman",
                "language" to "zh-latn",
                "scheme" to "pinyin",
                "time" to official("lyric.common.TimeRange", "start" to 0L),
                "content" to official(
                    "lyric.$layer.LineAnnotationRomanContent",
                    "tokens" to listOf(
                        official(
                            "lyric.common.TextToken",
                            "time" to official("lyric.common.TimeRange", "start" to 0L, "end" to 1L),
                            "text" to "ni",
                            "extra" to officialTokenExtra,
                        ),
                        official("lyric.common.TextToken", "text" to "  ", "extra" to officialTokenExtra),
                        official(
                            "lyric.common.TextToken",
                            "time" to official("lyric.common.TimeRange", "start" to 3L),
                            "text" to "hao",
                            "extra" to officialTokenExtra,
                        ),
                    ),
                ),
            ),
            official(
                "lyric.$layer.LineAnnotationRoman",
                "content" to official("lyric.$layer.LineAnnotationRomanContent", "text" to ""),
            ),
        ),
    )
    val emphasis = if (layer == "enriched") official("lyric.enriched.WordEmphasis") else false
    val values = listOf(
        "version" to "1.1.0",
        "format" to "ttml",
        "profile" to "amll",
        "timing" to -1,
        "meta" to officialMeta,
        "extra" to listOf(official("lyric.$layer.Lyric.ExtraEntry", "key" to "\$private", "value" to "kept")),
        "lines" to listOf(
            official(
                "lyric.$layer.Line",
                "type" to 2,
                "time" to official("lyric.common.TimeRange", "end" to 1L),
                "part" to official("lyric.common.Part", "type" to 9, "id" to "Interlude-A", "raw" to "interlude"),
            ),
            official(
                "lyric.$layer.Line",
                "part" to officialPart,
                "agent_ids" to listOf("lead", "guest"),
                "content" to official(
                    "lyric.$layer.LineContent",
                    "words" to listOf(
                        official(
                            "lyric.$layer.Word",
                            "type" to 99,
                            "language" to "",
                            "text" to "x",
                            "emphasis" to emphasis,
                            "annotation" to officialWordAnnotation,
                        ),
                    ),
                ),
                "annotation" to officialLineAnnotation,
                "backgrounds" to listOf(official("lyric.$layer.LineBackground", "agent_ids" to listOf("guest", "lead"))),
            ),
        ),
    ) + if (layer == "enriched") {
        listOf("status" to 2, "language_usages" to listOf(official("lyric.enriched.LanguageUsage", "tag" to "en", "line_count" to 3L)))
    } else {
        emptyList()
    }
    return official("lyric.$layer.Lyric", *values.toTypedArray())
}
