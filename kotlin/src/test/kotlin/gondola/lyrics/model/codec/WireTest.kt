package gondola.lyrics.model.codec

import gondola.lyrics.model.common.Meta
import gondola.lyrics.model.common.TimeRange
import gondola.lyrics.model.common.UnknownEntry
import gondola.lyrics.model.document.decodeDocumentLyric
import gondola.lyrics.model.document.encodeDocumentLyric
import gondola.lyrics.model.enriched.Lyric
import gondola.lyrics.model.enriched.canonicalizeEnrichedLyric
import gondola.lyrics.model.enriched.decodeEnrichedLyric
import gondola.lyrics.model.enriched.encodeEnrichedLyric
import gondola.lyrics.model.utils.decodeDocumentLineContent
import gondola.lyrics.model.utils.encodeDocumentLineContent
import gondola.lyrics.model.utils.read
import gondola.lyrics.model.utils.write
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import gondola.lyrics.model.document.LineContent as DocumentLineContent
import gondola.lyrics.model.document.Lyric as DocumentLyric
import gondola.lyrics.model.document.Word as DocumentWord

private fun fromHex(hex: String): ByteArray {
    return ByteArray(hex.length / 2) { index ->
        hex.substring(index * 2, index * 2 + 2).toInt(16).toByte()
    }
}

private fun <T> checkMutations(value: T, encodeValue: (T) -> ByteArray, decodeValue: (ByteArray) -> T) {
    val random = Random(0x2545f491)
    val valid = encodeValue(value)
    repeat(1000) {
        val bytes = valid.copyOf()
        repeat(random.nextInt(1, 4)) { bytes[random.nextInt(bytes.size)] = random.nextInt(256).toByte() }
        val decoded = try {
            decodeValue(bytes)
        } catch (_: IllegalArgumentException) {
            return@repeat
        }
        assertEquals(decoded, decodeValue(encodeValue(decoded)))
    }
}

class WireTest {
    @Test
    fun preservesPresenceInStandardSample() {
        val bytes = fromHex("0a090801120210002201610a0d0801120208051a0022016130000a07086322016130011200")
        val expected = DocumentLineContent(
            words = listOf(
                DocumentWord(type = gondola.lyrics.model.document.WordType.WORD_TYPE_NORMAL, time = TimeRange(end = 0), text = "a"),
                DocumentWord(
                    type = gondola.lyrics.model.document.WordType.WORD_TYPE_NORMAL,
                    time = TimeRange(start = 5),
                    language = "",
                    text = "a",
                    emphasis = false,
                ),
                DocumentWord(type = gondola.lyrics.model.document.WordType(99), text = "a", emphasis = true),
            ),
            text = "",
        )
        assertEquals(expected, read(::decodeDocumentLineContent, bytes))
        assertContentEquals(bytes, write(::encodeDocumentLineContent, expected))
    }

    @Test
    fun dropsUnknownFieldsWithoutDroppingBusinessMetadata() {
        val lyric = buildLyric().copy(
            meta = Meta(unknowns = listOf(UnknownEntry(key = "k", value = "first"), UnknownEntry(key = "k", value = "second"))),
        )
        val bytes = encodeEnrichedLyric(lyric)
        val decoded = decodeEnrichedLyric(bytes + fromHex("a00601"))
        assertEquals(lyric, decoded)
        assertContentEquals(bytes, encodeEnrichedLyric(decoded))
        val emptyMeta = decodeEnrichedLyric(fromHex("3203a00601"))
        assertEquals(Meta(), emptyMeta.meta)
        assertNull(canonicalizeEnrichedLyric(emptyMeta).meta)
    }

    // These rejection boundaries follow the Go implementation, including cases the official Java reader accepts.
    @Test
    fun rejectsMalformedWireData() {
        val malformed = mapOf(
            "missing field value" to "0a",
            "length beyond input" to "0a05",
            "length beyond nested range" to "32020a7f",
            "zero field number" to "00",
            "invalid wire type" to "0f",
            "tag beyond 32 bits" to "8880808010",
            "varint beyond 64 bits" to "08ffffffffffffffffff02",
            "unterminated varint" to "08ffffffffffffffffffff",
            "invalid UTF-8" to "1201ff",
            "overlong UTF-8" to "1202c080",
            "UTF-8 surrogate" to "1203eda080",
            "UTF-8 beyond Unicode" to "1204f4908080",
            "stray end group" to "0c",
            "mismatched end group" to "a306ac06",
            "unterminated group" to "a306",
            "excessive group depth" to "a306".repeat(10002) + "a406".repeat(10002),
        )
        for ((reason, hex) in malformed) {
            assertFailsWith<IllegalArgumentException>(reason) { decodeEnrichedLyric(fromHex(hex)) }
        }
    }

    @Test
    fun followsWireMergeAndSkippingRules() {
        val accepted = mapOf(
            "known field with wrong wire type" to ("1001" to ""),
            "unknown length-delimited field" to ("a2060161" to ""),
            "unknown group" to ("a3060801a406" to ""),
            "maximum group depth" to ("a306".repeat(10001) + "a406".repeat(10001) to ""),
            "padded tag" to ("9280808080000161" to "120161"),
            "last scalar wins" to ("120161120162" to "120162"),
            "merge singular message" to ("3202100232021807" to "320410021807"),
            "missing map value" to ("52030a0161" to "52050a01611200"),
            "missing map key" to ("5203120161" to "52050a00120161"),
            "last map value wins" to ("52060a016112016252060a0161120163" to "52060a0161120163"),
            "negative enum" to ("28ffffffffffffffffff01" to "28ffffffffffffffffff01"),
            "padded zero" to ("2880808080808080808000" to ""),
            "uint32 low bits" to ("320618ffffffff7f" to "320618ffffffff0f"),
            "leading BOM" to ("1203efbbbf" to "1203efbbbf"),
        )
        for ((reason, pair) in accepted) {
            assertContentEquals(fromHex(pair.second), encodeEnrichedLyric(decodeEnrichedLyric(fromHex(pair.first))), reason)
        }
        assertEquals(true, read(::decodeDocumentLineContent, fromHex("0a03308001")).words[0].emphasis)
    }

    @Test
    fun mergesRepeatedMessageChunksAndAppendsTheirLists() {
        val count = 2048
        val bytes = fromHex("32021002" + "32050a030a016b".repeat(count) + "32021807")
        val lyric = decodeEnrichedLyric(bytes)
        val meta = assertNotNull(lyric.meta)
        assertEquals(1, meta.offset)
        assertEquals(7L, meta.duration)
        assertEquals(List(count) { UnknownEntry(key = "k") }, meta.unknowns)
        assertEquals(lyric, decodeEnrichedLyric(encodeEnrichedLyric(lyric)))
    }

    @Test
    fun rejectsUnencodableStringsAndNumbers() {
        for (text in listOf("\uD800", "\uDC00", "x\uD800y")) {
            assertFailsWith<IllegalArgumentException> { encodeEnrichedLyric(Lyric(format = text)) }
            assertFailsWith<IllegalArgumentException> { encodeDocumentLyric(DocumentLyric(format = text)) }
        }
        for (duration in listOf(-1L, 4294967296L, Long.MAX_VALUE)) {
            assertFailsWith<IllegalArgumentException> { encodeEnrichedLyric(Lyric(meta = Meta(duration = duration))) }
            assertFailsWith<IllegalArgumentException> { encodeDocumentLyric(DocumentLyric(meta = Meta(duration = duration))) }
        }
    }

    @Test
    fun roundTripsEveryAcceptedMutation() {
        checkMutations(buildLyric(), ::encodeEnrichedLyric, ::decodeEnrichedLyric)
        checkMutations(buildDocumentLyric(), ::encodeDocumentLyric, ::decodeDocumentLyric)
    }
}
