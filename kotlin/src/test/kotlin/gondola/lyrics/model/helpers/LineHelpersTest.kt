package gondola.lyrics.model.helpers

import gondola.lyrics.model.common.AgentType
import gondola.lyrics.model.common.LineRomanView
import gondola.lyrics.model.common.TimeRange
import gondola.lyrics.model.common.makeAgent
import gondola.lyrics.model.common.makeText
import gondola.lyrics.model.common.makeTextToken
import gondola.lyrics.model.common.makeTimeRange
import gondola.lyrics.model.document.getDocumentLineTime
import gondola.lyrics.model.document.makeDocumentLineBackground
import gondola.lyrics.model.document.makeDocumentLineNormal
import gondola.lyrics.model.enriched.WordType
import gondola.lyrics.model.enriched.deriveEnrichedLineRomanViews
import gondola.lyrics.model.enriched.getEnrichedLineTime
import gondola.lyrics.model.enriched.makeEnrichedLineBackground
import gondola.lyrics.model.enriched.makeEnrichedLineContentWords
import gondola.lyrics.model.enriched.makeEnrichedLineNormal
import gondola.lyrics.model.enriched.makeEnrichedWordAnnotation
import gondola.lyrics.model.enriched.makeEnrichedWordAnnotationRoman
import gondola.lyrics.model.enriched.makeEnrichedWordNormal
import gondola.lyrics.model.enriched.makeEnrichedWordSpace
import gondola.lyrics.model.enriched.resolveEnrichedLineAgents
import gondola.lyrics.model.enriched.resolveEnrichedLineLanguages
import kotlin.test.Test
import kotlin.test.assertEquals

class LineHelpersTest {
    @Test
    fun combinesIndependentLineRangesWithoutFillingUnknownEnds() {
        val cases = listOf(
            Triple(
                makeTimeRange(start = 1000, end = 2000),
                listOf(null, makeTimeRange(start = 3000, end = 4000), makeTimeRange(start = 500, end = 750)),
                makeTimeRange(start = 500, end = 4000),
            ),
            Triple(makeTimeRange(start = 0, end = 5000), listOf(makeTimeRange(start = 1000, end = 2000)), makeTimeRange(start = 0, end = 5000)),
            Triple(makeTimeRange(start = 0, end = 0), emptyList(), makeTimeRange(start = 0, end = 0)),
            Triple(null, listOf(null, makeTimeRange(start = 500, end = 750)), makeTimeRange(start = 500, end = 750)),
            Triple<TimeRange?, List<TimeRange?>, TimeRange?>(null, listOf(null), null),
            Triple(makeTimeRange(start = 1000), listOf(makeTimeRange(start = 500, end = 750)), makeTimeRange(start = 500)),
            Triple(
                makeTimeRange(start = 1000, end = 2000),
                listOf(makeTimeRange(start = 3000), makeTimeRange(start = 500, end = 750)),
                makeTimeRange(start = 500),
            ),
            Triple(null, listOf(makeTimeRange(), makeTimeRange(start = 2000, end = 3000)), makeTimeRange()),
        )
        for ((time, backgrounds, expected) in cases) {
            val document = makeDocumentLineNormal(time = time, backgrounds = backgrounds.map { makeDocumentLineBackground(time = it) })
            val enriched = makeEnrichedLineNormal(time = time, backgrounds = backgrounds.map { makeEnrichedLineBackground(time = it) })
            assertEquals(expected, getDocumentLineTime(document))
            assertEquals(expected, getEnrichedLineTime(enriched))
            assertEquals(backgrounds, document.backgrounds.map { it.time })
            assertEquals(backgrounds, enriched.backgrounds.map { it.time })
        }
        val content = makeEnrichedLineContentWords(listOf(makeEnrichedWordNormal(text = "word", time = makeTimeRange(start = 100, end = 200))))
        assertEquals(null, getEnrichedLineTime(makeEnrichedLineNormal(content = content)))
    }

    @Test
    fun derivesRomanViewsSeparatelyBySchemeInFirstAppearanceOrder() {
        val first = makeEnrichedWordAnnotation(
            romans = listOf(
                makeEnrichedWordAnnotationRoman(
                    language = "JA-Latn",
                    scheme = "HEPBURN",
                    tokens = listOf(makeTextToken(text = "shi")),
                ),
                makeEnrichedWordAnnotationRoman(
                    language = "ja-latn",
                    scheme = "kunrei",
                    tokens = listOf(makeTextToken(text = "si")),
                ),
                makeEnrichedWordAnnotationRoman(language = "ja-latn", tokens = listOf(makeTextToken(text = "default"))),
            ),
        )
        val last = makeEnrichedWordAnnotation(
            romans = listOf(
                makeEnrichedWordAnnotationRoman(
                    language = "ja-latn",
                    scheme = "KUNREI",
                    tokens = listOf(makeTextToken(text = "ti")),
                ),
                makeEnrichedWordAnnotationRoman(
                    language = "JA-LATN",
                    scheme = "hepburn",
                    tokens = listOf(makeTextToken(text = "chi")),
                ),
                makeEnrichedWordAnnotationRoman(language = "ja-latn", scheme = "", tokens = listOf(makeTextToken(text = "text"))),
            ),
        )
        val words = listOf(
            makeEnrichedWordSpace(text = " "),
            makeEnrichedWordNormal(text = "x", annotation = first),
            makeEnrichedWordSpace(text = "  "),
            makeEnrichedWordNormal(text = "omitted"),
            makeEnrichedWordNormal(text = "y", annotation = last),
            makeEnrichedWordSpace(text = " "),
        )
        val expected = listOf(
            LineRomanView(
                language = "ja-latn",
                scheme = "hepburn",
                text = "shi chi",
            ),
            LineRomanView(language = "ja-latn", scheme = "kunrei", text = "si ti"),
            LineRomanView(language = "ja-latn", text = "default text"),
        )
        assertEquals(expected, deriveEnrichedLineRomanViews(makeEnrichedLineContentWords(words)))
        val stored = gondola.lyrics.model.document.makeDocumentLineContentWords(
            words.map { word ->
                val annotation = word.annotation?.let { source ->
                    gondola.lyrics.model.document.makeDocumentWordAnnotation(
                        romans = source.romans.map { roman ->
                            gondola.lyrics.model.document.makeDocumentWordAnnotationRoman(
                                language = roman.language,
                                scheme = roman.scheme,
                                tokens = roman.tokens,
                            )
                        },
                    )
                }
                if (word.type == WordType.WORD_TYPE_SPACE) {
                    gondola.lyrics.model.document.makeDocumentWordSpace(text = word.text)
                } else {
                    gondola.lyrics.model.document.makeDocumentWordNormal(text = word.text, annotation = annotation)
                }
            },
        )
        assertEquals(
            expected,
            gondola.lyrics.model.document.deriveDocumentLineRomanViews(stored),
        )
        assertEquals("HEPBURN", first.romans[0].scheme)
    }

    @Test
    fun derivesLowercasedLineLanguagesWithoutRepeats() {
        val line = makeEnrichedLineNormal(languages = listOf("JA-JP", "ja-jp", "EN"))
        val languages = resolveEnrichedLineLanguages(line)

        assertEquals(listOf("ja-jp", "en"), languages)
        assertEquals(listOf("JA-JP", "ja-jp", "EN"), line.languages)
    }

    @Test
    fun fallsBackToWordLanguages() {
        val line = makeEnrichedLineNormal(
            content = makeEnrichedLineContentWords(
                listOf(
                    makeEnrichedWordNormal(text = "hi", language = "EN"),
                    makeEnrichedWordSpace(text = " "),
                    makeEnrichedWordNormal(text = "there", language = "en"),
                ),
            ),
        )
        assertEquals(listOf("en"), resolveEnrichedLineLanguages(line))
    }

    // Resolving has to agree with what validate reports about a duplicate and an empty id, or the two tell different stories.
    @Test
    fun keepsFirstAgentClaimingId() {
        val agents = listOf(
            makeAgent(id = "a", type = AgentType.AGENT_TYPE_PERSON, names = listOf(makeText(text = "first"))),
            makeAgent(id = "a", type = AgentType.AGENT_TYPE_PERSON, names = listOf(makeText(text = "second"))),
        )
        val resolved = resolveEnrichedLineAgents(makeEnrichedLineNormal(agentIds = listOf("a")), agents)
        assertEquals(listOf("first"), resolved.map { it.names[0].text })
    }

    @Test
    fun resolvesNeitherEmptyNorUnknownAgentId() {
        val agents = listOf(makeAgent(id = "", type = AgentType.AGENT_TYPE_PERSON), makeAgent(id = "a", type = AgentType.AGENT_TYPE_PERSON))
        assertEquals(emptyList(), resolveEnrichedLineAgents(makeEnrichedLineNormal(agentIds = listOf("", "ghost")), agents))
    }
}
