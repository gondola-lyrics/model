import { deepStrictEqual } from 'node:assert/strict'
import { describe, it } from 'node:test'

import {
  AgentType,
  CreditRole,
  EnrichedLyricStatus,
  TimingLevel,
  canonicalizeMetaCredit,
  makeAgent,
  makeDocumentLineAnnotation,
  makeDocumentLineAnnotationRoman,
  makeDocumentLineAnnotationRomanContentText,
  makeDocumentLineBackground,
  makeDocumentLineContentText,
  makeDocumentLineInstrumental,
  makeDocumentLineNormal,
  makeDocumentLyric,
  makeEnrichedLineAnnotation,
  makeEnrichedLineAnnotationRoman,
  makeEnrichedLineAnnotationRomanContentText,
  makeEnrichedLineBackground,
  makeEnrichedLineContentText,
  makeEnrichedLineInstrumental,
  makeEnrichedLineNormal,
  makeEnrichedLyric,
  makeMetaCredit,
  makeMeta,
  makeMetaReference,
  makeText,
  makeTimeRange,
  resolveDiagnosticPath,
  validateDocumentLine,
  validateDocumentLineAnnotation,
  validateDocumentLyric,
  validateEnrichedLine,
  validateEnrichedLineAnnotation,
  validateEnrichedLyric,
  validateAgent,
  validateMeta,
  validateMetaCredit,
  validateMetaReference,
  validateText,
} from '@root/index'

describe('validate', () => {
  it('keeps non-ASCII platform and scheme keys distinct while detecting ASCII duplicates', () => {
    const meta = makeMeta({
      references: [
        makeMetaReference({ platform: '\u00c4-CATALOG', ids: ['first'] }),
        makeMetaReference({ platform: '\u00e4-catalog', ids: ['second'] }),
        makeMetaReference({ platform: '\u00c4-catalog', ids: ['third'] }),
      ],
    })
    deepStrictEqual(
      validateMeta(meta).map(({ path, code }) => [path, code]),
      [['references[2]', 'meta.references.platform.duplicate']],
    )
    const document = makeDocumentLineAnnotation({
      romans: ['\u00c4-TEST', '\u00e4-test', '\u00c4-test'].map((scheme) => {
        return makeDocumentLineAnnotationRoman({ language: 'ja-Latn', scheme, content: makeDocumentLineAnnotationRomanContentText('roman') })
      }),
    })
    const enriched = makeEnrichedLineAnnotation({
      romans: ['\u00c4-TEST', '\u00e4-test', '\u00c4-test'].map((scheme) => {
        return makeEnrichedLineAnnotationRoman({ language: 'ja-Latn', scheme, content: makeEnrichedLineAnnotationRomanContentText('roman') })
      }),
    })
    for (const diagnostics of [validateDocumentLineAnnotation(document), validateEnrichedLineAnnotation(enriched)]) {
      deepStrictEqual(
        diagnostics.map(({ path, code }) => [path, code]),
        [['romans[2]', 'line.annotation.romans.duplicate']],
      )
    }
  })

  it('reports text languages and empty reference ids locally and once under either lyric', () => {
    const text = makeText({ text: 'Song', language: 'en_US' })
    const reference = makeMetaReference({ platform: 'catalog', ids: [''] })
    const agent = makeAgent({ id: 'singer', type: AgentType.PERSON, names: [text] })
    const credit = makeMetaCredit({ role: CreditRole.PERFORMER, names: [text] })
    const meta = makeMeta({ language: 'en_US', titles: [text], references: [reference], credits: [credit] })
    const snapshot = structuredClone({ text, reference, agent, meta })
    deepStrictEqual(validateText(text), [{ path: 'language', code: 'language.tag.malformed' }])
    deepStrictEqual(validateMetaReference(reference), [{ path: 'ids[0]', code: 'lyric.list.entry.empty' }])
    deepStrictEqual(validateAgent(agent), [{ path: 'names[0].language', code: 'language.tag.malformed' }])
    deepStrictEqual(validateMetaCredit(credit), [{ path: 'names[0].language', code: 'language.tag.malformed' }])
    const expected = [{ path: 'agents[0].names[0].language', code: 'language.tag.malformed' }, ...validateMeta(meta, 'meta')]
    deepStrictEqual(validateMeta(meta), [
      { path: 'language', code: 'language.tag.malformed' },
      { path: 'titles[0].language', code: 'language.tag.malformed' },
      { path: 'credits[0].names[0].language', code: 'language.tag.malformed' },
      { path: 'references[0].ids[0]', code: 'lyric.list.entry.empty' },
    ])
    const document = makeDocumentLyric({ timing: TimingLevel.NONE, meta, agents: [agent] })
    const enriched = makeEnrichedLyric({ status: EnrichedLyricStatus.VALID, timing: TimingLevel.NONE, meta, agents: [agent] })
    deepStrictEqual(validateDocumentLyric(document), expected)
    deepStrictEqual(validateEnrichedLyric(enriched), expected)
    deepStrictEqual({ text, reference, agent, meta }, snapshot)
  })

  it('accepts new credit roles with optional source labels and preserves their meaning', () => {
    for (const role of [CreditRole.SONGWRITER, CreditRole.RECORDING_ENGINEER]) {
      for (const raw of [undefined, 'Source Role']) {
        const credit = makeMetaCredit({ role, raw, names: [makeText({ text: 'Contributor' })] })
        deepStrictEqual(validateMetaCredit(credit), [])
        const canonical = canonicalizeMetaCredit(credit)
        deepStrictEqual({ role: canonical.role, raw: canonical.raw }, { role, raw })
      }
    }
  })

  it('locates agent reference diagnostics through renamed fields in both layers', () => {
    const time = makeTimeRange({ start: 1000, end: 2000 })
    const agents = [makeAgent({ id: 'known', type: AgentType.PERSON })]
    const agentIds = ['known', 'missing']
    const document = makeDocumentLyric({
      timing: TimingLevel.LINE,
      agents,
      lines: [
        makeDocumentLineNormal({
          time,
          agentIds,
          content: makeDocumentLineContentText('line'),
          backgrounds: [makeDocumentLineBackground({ time, agentIds: ['background-missing'], content: makeDocumentLineContentText('background') })],
        }),
      ],
    })
    const enriched = makeEnrichedLyric({
      status: EnrichedLyricStatus.VALID,
      timing: TimingLevel.LINE,
      agents,
      lines: [
        makeEnrichedLineNormal({
          time,
          agentIds,
          content: makeEnrichedLineContentText('line'),
          backgrounds: [makeEnrichedLineBackground({ time, agentIds: ['background-missing'], content: makeEnrichedLineContentText('background') })],
        }),
      ],
    })
    for (const model of [
      { lyric: document, diagnostics: validateDocumentLyric(document) },
      { lyric: enriched, diagnostics: validateEnrichedLyric(enriched) },
    ]) {
      deepStrictEqual(model.diagnostics, [
        { path: 'lines[0].agentIds[1]', code: 'lyric.line.agent.dangling' },
        { path: 'lines[0].backgrounds[0].agentIds[0]', code: 'lyric.line.agent.dangling' },
      ])
      deepStrictEqual(
        model.diagnostics.map((diagnostic) => resolveDiagnosticPath(model.lyric, diagnostic.path)),
        ['missing', 'background-missing'],
      )
    }
    const documentInstrumental = { ...makeDocumentLineInstrumental({ time }), agentIds: ['missing'] }
    const enrichedInstrumental = { ...makeEnrichedLineInstrumental({ time }), agentIds: ['missing'] }
    for (const model of [
      { line: documentInstrumental, diagnostics: validateDocumentLine(documentInstrumental, 'line', TimingLevel.LINE) },
      { line: enrichedInstrumental, diagnostics: validateEnrichedLine(enrichedInstrumental, 'line', TimingLevel.LINE) },
    ]) {
      deepStrictEqual(model.diagnostics, [{ path: 'line.agentIds', code: 'line.agent_ids.unexpected' }])
      deepStrictEqual(resolveDiagnosticPath({ line: model.line }, model.diagnostics[0]!.path), ['missing'])
    }
  })
})
