package gondola.lyrics.model.codec

import gondola.lyrics.model.codec.ProtobufSupport.official
import gondola.lyrics.model.common.Alignment
import gondola.lyrics.model.document.canonicalizeDocumentLine
import gondola.lyrics.model.document.decodeDocumentLyric
import gondola.lyrics.model.document.encodeDocumentLyric
import gondola.lyrics.model.document.makeDocumentLineBackground
import gondola.lyrics.model.document.makeDocumentLineContentText
import gondola.lyrics.model.document.makeDocumentLineNormal
import gondola.lyrics.model.enriched.canonicalizeEnrichedLine
import gondola.lyrics.model.enriched.decodeEnrichedLyric
import gondola.lyrics.model.enriched.encodeEnrichedLyric
import gondola.lyrics.model.enriched.makeEnrichedLineBackground
import gondola.lyrics.model.enriched.makeEnrichedLineContentText
import gondola.lyrics.model.enriched.makeEnrichedLineNormal
import gondola.lyrics.model.enriched.makeEnrichedWordEmphasis
import gondola.lyrics.model.utils.decodeDocumentLine
import gondola.lyrics.model.utils.decodeEnrichedLine
import gondola.lyrics.model.utils.decodeEnrichedWordEmphasis
import gondola.lyrics.model.utils.encodeDocumentLine
import gondola.lyrics.model.utils.encodeEnrichedLine
import gondola.lyrics.model.utils.encodeEnrichedWordEmphasis
import gondola.lyrics.model.utils.read
import gondola.lyrics.model.utils.write
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class ProtobufTest {
    @Test
    fun preservesOptionalEmphasisFieldsWithOfficialCodec() {
        val values = listOf(null, false, true)
        for (value in values) {
            for (derived in values) {
                val emphasis = makeEnrichedWordEmphasis(value = value, derived = derived)
                val fields = listOfNotNull(value?.let { "value" to it }, derived?.let { "derived" to it })
                val bytes = official("lyric.enriched.WordEmphasis", *fields.toTypedArray()).toByteArray()
                assertContentEquals(bytes, write(::encodeEnrichedWordEmphasis, emphasis))
                assertEquals(emphasis, read(::decodeEnrichedWordEmphasis, bytes))
            }
        }
    }

    @Test
    fun preservesIndependentOptionalAlignmentsWithOfficialCodec() {
        val cases = listOf(
            null to Alignment.ALIGNMENT_UNSPECIFIED,
            Alignment.ALIGNMENT_UNSPECIFIED to null,
            Alignment.ALIGNMENT_LEFT to Alignment.ALIGNMENT_RIGHT,
            Alignment.ALIGNMENT_CENTER to Alignment.ALIGNMENT_LEFT,
            Alignment.ALIGNMENT_RIGHT to Alignment.ALIGNMENT_CENTER,
            Alignment(99) to Alignment(99),
        )
        for ((alignment, backgroundAlignment) in cases) {
            val document = canonicalizeDocumentLine(
                makeDocumentLineNormal(
                    alignment = alignment,
                    content = makeDocumentLineContentText("lead"),
                    backgrounds = listOf(makeDocumentLineBackground(alignment = backgroundAlignment, content = makeDocumentLineContentText("back"))),
                ),
            )
            val enriched = canonicalizeEnrichedLine(
                makeEnrichedLineNormal(
                    alignment = alignment,
                    content = makeEnrichedLineContentText("lead"),
                    backgrounds = listOf(makeEnrichedLineBackground(alignment = backgroundAlignment, content = makeEnrichedLineContentText("back"))),
                ),
            )
            for ((layer, bytes) in listOf("document" to write(::encodeDocumentLine, document), "enriched" to write(::encodeEnrichedLine, enriched))) {
                val background = official(
                    "lyric.$layer.LineBackground",
                    "content" to official("lyric.$layer.LineContent", "text" to "back"),
                    *listOfNotNull(backgroundAlignment?.let { "alignment" to it.value }).toTypedArray(),
                )
                val expected = official(
                    "lyric.$layer.Line",
                    "type" to 1,
                    "content" to official("lyric.$layer.LineContent", "text" to "lead"),
                    "backgrounds" to listOf(background),
                    *listOfNotNull(alignment?.let { "alignment" to it.value }).toTypedArray(),
                ).toByteArray()
                assertContentEquals(expected, bytes, layer)
                val actual = if (layer == "document") {
                    val decoded = read(::decodeDocumentLine, expected)
                    decoded.alignment to decoded.backgrounds.single().alignment
                } else {
                    val decoded = read(::decodeEnrichedLine, expected)
                    decoded.alignment to decoded.backgrounds.single().alignment
                }
                assertEquals(alignment to backgroundAlignment, actual, layer)
            }
        }
    }

    @Test
    fun matchesOfficialCodecForBothLayers() {
        val (native, stored) = buildProtobufLyrics()
        for (layer in listOf("enriched", "document")) {
            val bytes = buildOfficialLyric(layer).toByteArray()
            if (layer == "enriched") {
                assertContentEquals(bytes, encodeEnrichedLyric(native))
                assertEquals(native, decodeEnrichedLyric(bytes))
            } else {
                assertContentEquals(bytes, encodeDocumentLyric(stored))
                assertEquals(stored, decodeDocumentLyric(bytes))
            }
        }
    }
}
