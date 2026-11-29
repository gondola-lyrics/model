package gondola.lyrics.model.codec

import gondola.lyrics.model.common.makeMeta
import gondola.lyrics.model.common.makeTimeRange
import gondola.lyrics.model.document.canonicalizeDocumentLyric
import gondola.lyrics.model.document.decodeDocumentLyric
import gondola.lyrics.model.document.encodeDocumentLyric
import gondola.lyrics.model.document.makeDocumentLineBackground
import gondola.lyrics.model.document.makeDocumentLineContentText
import gondola.lyrics.model.document.makeDocumentLineInstrumental
import gondola.lyrics.model.document.makeDocumentLineNormal
import gondola.lyrics.model.document.makeDocumentLyric
import gondola.lyrics.model.enriched.LyricStatus
import gondola.lyrics.model.enriched.canonicalizeEnrichedLyric
import gondola.lyrics.model.enriched.decodeEnrichedLyric
import gondola.lyrics.model.enriched.encodeEnrichedLyric
import gondola.lyrics.model.enriched.makeEnrichedLineBackground
import gondola.lyrics.model.enriched.makeEnrichedLineContentText
import gondola.lyrics.model.enriched.makeEnrichedLineInstrumental
import gondola.lyrics.model.enriched.makeEnrichedLineNormal
import gondola.lyrics.model.enriched.makeEnrichedLyric
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RoundTripTest {
    @Test
    fun roundTripsEnrichedLyric() {
        val lyric = buildLyric()
        assertEquals(lyric, decodeEnrichedLyric(encodeEnrichedLyric(lyric)))
    }

    @Test
    fun roundTripsDocumentLyric() {
        val lyric = buildDocumentLyric()
        assertEquals(lyric, decodeDocumentLyric(encodeDocumentLyric(lyric)))
    }

    @Test
    fun preservesIndependentLineExtrasWithoutSharingSourceMaps() {
        val lineExtra = linkedMapOf("Case" to "", "case" to "lead")
        val backgroundExtra = mutableMapOf("source" to "background")
        val instrumentalExtra = mutableMapOf("source" to "instrumental")
        val time = makeTimeRange(start = 0, end = 1000)
        val document = canonicalizeDocumentLyric(
            makeDocumentLyric(
                lines = listOf(
                    makeDocumentLineNormal(
                        content = makeDocumentLineContentText("lead"),
                        extra = lineExtra,
                        backgrounds = listOf(makeDocumentLineBackground(content = makeDocumentLineContentText("back"), extra = backgroundExtra)),
                    ),
                    makeDocumentLineInstrumental(time = time, extra = instrumentalExtra),
                ),
            ),
        )
        val enriched = canonicalizeEnrichedLyric(
            makeEnrichedLyric(
                status = LyricStatus.LYRIC_STATUS_VALID,
                lines = listOf(
                    makeEnrichedLineNormal(
                        content = makeEnrichedLineContentText("lead"),
                        extra = lineExtra,
                        backgrounds = listOf(makeEnrichedLineBackground(content = makeEnrichedLineContentText("back"), extra = backgroundExtra)),
                    ),
                    makeEnrichedLineInstrumental(time = time, extra = instrumentalExtra),
                ),
            ),
        )
        lineExtra["Case"] = "changed"
        backgroundExtra["source"] = "changed"
        instrumentalExtra["source"] = "changed"
        val documentLines = decodeDocumentLyric(encodeDocumentLyric(document)).lines
        val enrichedLines = decodeEnrichedLyric(encodeEnrichedLyric(enriched)).lines
        val expected = listOf(mapOf("source" to "instrumental"), mapOf("Case" to "", "case" to "lead"))
        assertEquals(expected, documentLines.map { it.extra })
        assertEquals(expected, enrichedLines.map { it.extra })
        assertEquals(mapOf("source" to "background"), documentLines.last().backgrounds.single().extra)
        assertEquals(mapOf("source" to "background"), enrichedLines.last().backgrounds.single().extra)
    }

    @Test
    fun dropsSubmessageThatIsEmptyForReal() {
        val canonical = canonicalizeEnrichedLyric(buildLyric().copy(meta = makeMeta()))
        assertNull(canonical.meta)
    }
}
