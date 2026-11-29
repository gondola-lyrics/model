package gondola.lyrics.model.validate

import gondola.lyrics.model.common.AgentType
import gondola.lyrics.model.common.CreditRole
import gondola.lyrics.model.common.Meta
import gondola.lyrics.model.common.TimingLevel
import gondola.lyrics.model.common.UnknownEntry
import gondola.lyrics.model.common.canonicalizeMetaCredit
import gondola.lyrics.model.common.makeAgent
import gondola.lyrics.model.common.makeMeta
import gondola.lyrics.model.common.makeMetaCredit
import gondola.lyrics.model.common.makeMetaReference
import gondola.lyrics.model.common.makeText
import gondola.lyrics.model.common.makeTimeRange
import gondola.lyrics.model.common.resolveDiagnosticPath
import gondola.lyrics.model.common.validateMeta
import gondola.lyrics.model.common.validateMetaCredit
import gondola.lyrics.model.common.validateMetaReference
import gondola.lyrics.model.common.validateText
import gondola.lyrics.model.document.makeDocumentLineAnnotation
import gondola.lyrics.model.document.makeDocumentLineAnnotationRoman
import gondola.lyrics.model.document.makeDocumentLineAnnotationRomanContentText
import gondola.lyrics.model.document.makeDocumentLineBackground
import gondola.lyrics.model.document.makeDocumentLineContentText
import gondola.lyrics.model.document.makeDocumentLineInstrumental
import gondola.lyrics.model.document.makeDocumentLineNormal
import gondola.lyrics.model.document.makeDocumentLyric
import gondola.lyrics.model.document.validateDocumentLine
import gondola.lyrics.model.document.validateDocumentLineAnnotation
import gondola.lyrics.model.document.validateDocumentLyric
import gondola.lyrics.model.enriched.LyricStatus
import gondola.lyrics.model.enriched.makeEnrichedLineAnnotation
import gondola.lyrics.model.enriched.makeEnrichedLineAnnotationRoman
import gondola.lyrics.model.enriched.makeEnrichedLineAnnotationRomanContentText
import gondola.lyrics.model.enriched.makeEnrichedLineBackground
import gondola.lyrics.model.enriched.makeEnrichedLineContentText
import gondola.lyrics.model.enriched.makeEnrichedLineInstrumental
import gondola.lyrics.model.enriched.makeEnrichedLineNormal
import gondola.lyrics.model.enriched.makeEnrichedLyric
import gondola.lyrics.model.enriched.validateEnrichedLine
import gondola.lyrics.model.enriched.validateEnrichedLineAnnotation
import gondola.lyrics.model.enriched.validateEnrichedLyric
import kotlin.test.Test
import kotlin.test.assertEquals

class MetadataValidationTest {
    @Test
    fun keepsNonAsciiPlatformAndSchemeKeysDistinctWhileDetectingAsciiDuplicates() {
        val meta = makeMeta(
            references = listOf(
                makeMetaReference(platform = "\u00c4-CATALOG", ids = listOf("first")),
                makeMetaReference(platform = "\u00e4-catalog", ids = listOf("second")),
                makeMetaReference(platform = "\u00c4-catalog", ids = listOf("third")),
            ),
        )
        assertEquals(
            listOf("references[2]" to "meta.references.platform.duplicate"),
            validateMeta(meta).asPairs(),
        )
        val document = makeDocumentLineAnnotation(
            romans = listOf("\u00c4-TEST", "\u00e4-test", "\u00c4-test").map { scheme ->
                makeDocumentLineAnnotationRoman(language = "ja-Latn", scheme = scheme, content = makeDocumentLineAnnotationRomanContentText("roman"))
            },
        )
        val enriched = makeEnrichedLineAnnotation(
            romans = listOf("\u00c4-TEST", "\u00e4-test", "\u00c4-test").map { scheme ->
                makeEnrichedLineAnnotationRoman(language = "ja-Latn", scheme = scheme, content = makeEnrichedLineAnnotationRomanContentText("roman"))
            },
        )
        for (diagnostics in listOf(validateDocumentLineAnnotation(document), validateEnrichedLineAnnotation(enriched))) {
            assertEquals(listOf("romans[2]" to "line.annotation.romans.duplicate"), diagnostics.asPairs())
        }
    }

    @Test
    fun validatesLocalMetadataRulesWithTheSameDiagnosticsInsideLyrics() {
        val text = makeText(language = "en_US", text = "Song")
        val reference = makeMetaReference(platform = "catalog", ids = listOf(""))
        assertEquals(listOf("language" to "language.tag.malformed"), validateText(text).asPairs())
        assertEquals(listOf("ids[0]" to "lyric.list.entry.empty"), validateMetaReference(reference).asPairs())
        val meta = makeMeta(titles = listOf(text), references = listOf(reference))
        val local = listOf(
            "titles[0].language" to "language.tag.malformed",
            "references[0].ids[0]" to "lyric.list.entry.empty",
        )
        assertEquals(local, validateMeta(meta).asPairs())
        for (diagnostics in listOf(
            validateDocumentLyric(makeDocumentLyric(timing = TimingLevel.TIMING_LEVEL_NONE, meta = meta)),
            validateEnrichedLyric(makeEnrichedLyric(status = LyricStatus.LYRIC_STATUS_VALID, timing = TimingLevel.TIMING_LEVEL_NONE, meta = meta)),
        )) {
            assertEquals(local.map { (path, code) -> "meta.$path" to code }, diagnostics.asPairs())
        }
        assertEquals("en_US", text.language)
        assertEquals(listOf(""), reference.ids)
        assertEquals(
            listOf("language" to "language.tag.malformed", "unknowns[0]" to "lyric.list.entry.empty", "isrcs[0]" to "lyric.list.entry.empty"),
            validateMeta(makeMeta(language = "en_US", unknowns = listOf(UnknownEntry()), isrcs = listOf(""))).asPairs(),
        )
    }

    @Test
    fun acceptsNewCreditRolesWithOptionalSourceLabelsAndPreservesTheirMeaning() {
        for (role in listOf(CreditRole.CREDIT_ROLE_SONGWRITER, CreditRole.CREDIT_ROLE_RECORDING_ENGINEER)) {
            for (raw in listOf(null, "Source Role")) {
                val credit = makeMetaCredit(role = role, raw = raw, names = listOf(makeText(text = "Contributor")))
                assertEquals(emptyList(), validateMetaCredit(credit))
                assertEquals(credit, canonicalizeMetaCredit(credit))
            }
        }
    }

    @Test
    fun locatesAgentReferenceDiagnosticsThroughRenamedFieldsInBothLayers() {
        val time = makeTimeRange(start = 1000, end = 2000)
        val agents = listOf(makeAgent(id = "known", type = AgentType.AGENT_TYPE_PERSON))
        val agentIds = listOf("known", "missing")
        val document = makeDocumentLyric(
            timing = TimingLevel.TIMING_LEVEL_LINE,
            agents = agents,
            lines = listOf(
                makeDocumentLineNormal(
                    time = time,
                    agentIds = agentIds,
                    content = makeDocumentLineContentText("line"),
                    backgrounds = listOf(
                        makeDocumentLineBackground(
                            time = time,
                            agentIds = listOf("background-missing"),
                            content = makeDocumentLineContentText("background"),
                        ),
                    ),
                ),
            ),
        )
        val enriched = makeEnrichedLyric(
            status = LyricStatus.LYRIC_STATUS_VALID,
            timing = TimingLevel.TIMING_LEVEL_LINE,
            agents = agents,
            lines = listOf(
                makeEnrichedLineNormal(
                    time = time,
                    agentIds = agentIds,
                    content = makeEnrichedLineContentText("line"),
                    backgrounds = listOf(
                        makeEnrichedLineBackground(
                            time = time,
                            agentIds = listOf("background-missing"),
                            content = makeEnrichedLineContentText("background"),
                        ),
                    ),
                ),
            ),
        )
        for ((lyric, diagnostics) in listOf(document to validateDocumentLyric(document), enriched to validateEnrichedLyric(enriched))) {
            assertEquals(
                listOf(
                    "lines[0].agentIds[1]" to "lyric.line.agent.dangling",
                    "lines[0].backgrounds[0].agentIds[0]" to "lyric.line.agent.dangling",
                ),
                diagnostics.asPairs(),
            )
            assertEquals(listOf("missing", "background-missing"), diagnostics.map { resolveDiagnosticPath(lyric, it.path) })
        }
        val documentInstrumental = makeDocumentLineInstrumental(time = time).copy(agentIds = listOf("missing"))
        val enrichedInstrumental = makeEnrichedLineInstrumental(time = time).copy(agentIds = listOf("missing"))
        for ((line, diagnostics) in listOf(
            documentInstrumental to validateDocumentLine(documentInstrumental, "", TimingLevel.TIMING_LEVEL_LINE),
            enrichedInstrumental to validateEnrichedLine(enrichedInstrumental, "", TimingLevel.TIMING_LEVEL_LINE),
        )) {
            assertEquals(listOf("agentIds" to "line.agent_ids.unexpected"), diagnostics.asPairs())
            assertEquals(listOf("missing"), resolveDiagnosticPath(line, diagnostics.single().path))
        }
    }

    @Test
    fun reportsNativeDurationBoundsOutsideSchemaDomain() {
        assertEquals(listOf("duration" to "meta.duration.invalid"), validateMeta(Meta(duration = -1)).asPairs())
        assertEquals(listOf("duration" to "meta.duration.overflow"), validateMeta(Meta(duration = Long.MAX_VALUE)).asPairs())
    }
}
