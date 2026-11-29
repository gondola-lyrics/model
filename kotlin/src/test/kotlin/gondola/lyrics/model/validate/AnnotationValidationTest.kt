package gondola.lyrics.model.validate

import gondola.lyrics.model.common.TimingLevel
import gondola.lyrics.model.common.makeTextToken
import gondola.lyrics.model.common.makeTimeRange
import gondola.lyrics.model.enriched.LyricStatus
import gondola.lyrics.model.enriched.canonicalizeEnrichedLyric
import gondola.lyrics.model.enriched.makeEnrichedLineAnnotation
import gondola.lyrics.model.enriched.makeEnrichedLineAnnotationRoman
import gondola.lyrics.model.enriched.makeEnrichedLineAnnotationRomanContentText
import gondola.lyrics.model.enriched.makeEnrichedLineAnnotationTranslation
import gondola.lyrics.model.enriched.makeEnrichedLineContentWords
import gondola.lyrics.model.enriched.makeEnrichedLineNormal
import gondola.lyrics.model.enriched.makeEnrichedLyric
import gondola.lyrics.model.enriched.makeEnrichedWordAnnotation
import gondola.lyrics.model.enriched.makeEnrichedWordAnnotationRoman
import gondola.lyrics.model.enriched.makeEnrichedWordAnnotationRuby
import gondola.lyrics.model.enriched.makeEnrichedWordAnnotationTranslation
import gondola.lyrics.model.enriched.makeEnrichedWordEmphasis
import gondola.lyrics.model.enriched.makeEnrichedWordNormal
import gondola.lyrics.model.enriched.validateEnrichedLine
import gondola.lyrics.model.enriched.validateEnrichedLineAnnotation
import gondola.lyrics.model.enriched.validateEnrichedLyric
import gondola.lyrics.model.enriched.validateEnrichedWord
import gondola.lyrics.model.enriched.validateEnrichedWordAnnotation
import kotlin.test.Test
import kotlin.test.assertEquals

class AnnotationValidationTest {
    @Test
    fun requiresEmphasisDecisionWhenOriginIsSet() {
        for (derived in listOf(false, true)) {
            val line = makeEnrichedLineNormal(
                time = makeTimeRange(start = 1000, end = 5000),
                content = makeEnrichedLineContentWords(
                    listOf(
                        makeEnrichedWordNormal(
                            text = "ah",
                            time = makeTimeRange(start = 1000, end = 5000),
                            emphasis = makeEnrichedWordEmphasis(derived = derived),
                        ),
                    ),
                ),
            )
            val lyric = canonicalizeEnrichedLyric(
                makeEnrichedLyric(timing = TimingLevel.TIMING_LEVEL_WORD, status = LyricStatus.LYRIC_STATUS_VALID, lines = listOf(line)),
            )
            assertEquals(
                listOf("lines[0].content.words[0].emphasis.value" to "line.word.emphasis.value.missing"),
                validateEnrichedLyric(lyric).asPairs(),
            )
            for (value in listOf(false, true)) {
                assertEquals(
                    emptyList(),
                    validateEnrichedWord(
                        makeEnrichedWordNormal(text = "ah", emphasis = makeEnrichedWordEmphasis(value = value, derived = derived)),
                        timing = TimingLevel.TIMING_LEVEL_LINE,
                    ),
                )
            }
        }
        assertEquals(
            emptyList(),
            validateEnrichedWord(makeEnrichedWordNormal(text = "ah", emphasis = makeEnrichedWordEmphasis()), timing = TimingLevel.TIMING_LEVEL_LINE),
        )
        assertEquals(
            emptyList(),
            validateEnrichedWord(
                makeEnrichedWordNormal(text = "ah", emphasis = makeEnrichedWordEmphasis(value = false)),
                timing = TimingLevel.TIMING_LEVEL_LINE,
            ),
        )
    }

    @Test
    fun keysRomanAndRubyAnnotationsByLanguageAndScheme() {
        val identities = listOf(
            "JA-Latn" to "HEPBURN",
            "ja-latn" to "kunrei",
            "ja" to "hepburn",
            "ja-latn" to "hepburn",
            "ja-latn" to null,
            "JA-LATN" to "",
        )
        val word = makeEnrichedWordAnnotation(
            rubies = identities.map { (language, scheme) -> makeEnrichedWordAnnotationRuby(language = language, scheme = scheme) },
            romans = identities.map { (language, scheme) -> makeEnrichedWordAnnotationRoman(language = language, scheme = scheme) },
            translations = listOf("zh-Hans", "ZH-HANS").map { makeEnrichedWordAnnotationTranslation(language = it, text = "translation") },
        )
        val line = makeEnrichedLineAnnotation(
            romans = identities.map { (language, scheme) ->
                makeEnrichedLineAnnotationRoman(language = language, scheme = scheme, content = makeEnrichedLineAnnotationRomanContentText("roman"))
            },
            translations = listOf("zh-Hans", "ZH-HANS").map { makeEnrichedLineAnnotationTranslation(language = it, text = "translation") },
        )
        val expectedWord = listOf(
            "rubies[3]" to "line.word.annotation.rubies.duplicate",
            "rubies[5]" to "line.word.annotation.rubies.duplicate",
            "romans[3]" to "line.word.annotation.romans.duplicate",
            "romans[5]" to "line.word.annotation.romans.duplicate",
            "translations[1]" to "line.word.annotation.translations.language.duplicate",
        )
        val expectedLine = listOf(
            "romans[3]" to "line.annotation.romans.duplicate",
            "romans[5]" to "line.annotation.romans.duplicate",
            "translations[1]" to "line.annotation.translations.language.duplicate",
        )
        assertEquals(expectedWord, validateEnrichedWordAnnotation(word).asPairs())
        assertEquals(expectedLine, validateEnrichedLineAnnotation(line).asPairs())

        val documentWord = gondola.lyrics.model.document.makeDocumentWordAnnotation(
            rubies = identities.map { (language, scheme) ->
                gondola.lyrics.model.document.makeDocumentWordAnnotationRuby(language = language, scheme = scheme)
            },
            romans = identities.map { (language, scheme) ->
                gondola.lyrics.model.document.makeDocumentWordAnnotationRoman(language = language, scheme = scheme)
            },
            translations = listOf("zh-Hans", "ZH-HANS").map {
                gondola.lyrics.model.document.makeDocumentWordAnnotationTranslation(language = it, text = "translation")
            },
        )
        val documentLine = gondola.lyrics.model.document.makeDocumentLineAnnotation(
            romans = identities.map { (language, scheme) ->
                gondola.lyrics.model.document.makeDocumentLineAnnotationRoman(
                    language = language,
                    scheme = scheme,
                    content = gondola.lyrics.model.document.makeDocumentLineAnnotationRomanContentText("roman"),
                )
            },
            translations = listOf("zh-Hans", "ZH-HANS").map {
                gondola.lyrics.model.document.makeDocumentLineAnnotationTranslation(language = it, text = "translation")
            },
        )
        assertEquals(expectedWord, gondola.lyrics.model.document.validateDocumentWordAnnotation(documentWord).asPairs())
        assertEquals(expectedLine, gondola.lyrics.model.document.validateDocumentLineAnnotation(documentLine).asPairs())
    }

    @Test
    fun validatesAnnotationLanguagesIndependentlyOfSchemes() {
        for (language in listOf("ja-latn", "ja_Latn")) {
            val scheme = "custom_romanization"
            val line = makeEnrichedLineNormal(
                time = makeTimeRange(start = 0, end = 1000),
                content = makeEnrichedLineContentWords(
                    listOf(
                        makeEnrichedWordNormal(
                            text = "x",
                            time = makeTimeRange(start = 0, end = 1000),
                            annotation = makeEnrichedWordAnnotation(
                                rubies = listOf(
                                    makeEnrichedWordAnnotationRuby(
                                        language = language,
                                        scheme = scheme,
                                        tokens = listOf(makeTextToken(text = "shi")),
                                    ),
                                ),
                                romans = listOf(
                                    makeEnrichedWordAnnotationRoman(
                                        language = language,
                                        scheme = scheme,
                                        tokens = listOf(makeTextToken(text = "shi")),
                                    ),
                                ),
                            ),
                        ),
                    ),
                ),
                annotation = makeEnrichedLineAnnotation(
                    romans = listOf(
                        makeEnrichedLineAnnotationRoman(
                            language = language,
                            scheme = "independent_romanization",
                            content = makeEnrichedLineAnnotationRomanContentText("shi"),
                        ),
                    ),
                ),
            )
            val expected = if (language == "ja-latn") {
                emptyList()
            } else {
                listOf(
                    "annotation.romans[0].language" to "language.tag.malformed",
                    "content.words[0].annotation.romans[0].language" to "language.tag.malformed",
                    "content.words[0].annotation.rubies[0].language" to "language.tag.malformed",
                )
            }
            assertEquals(expected, validateEnrichedLine(line, timing = TimingLevel.TIMING_LEVEL_WORD).asPairs().sortedBy { it.first })
        }
    }
}
