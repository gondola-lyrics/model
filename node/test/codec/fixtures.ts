import type { DocumentLyric, EnrichedLyric } from '@root/index'

import {
  AgentType,
  CreditRole,
  EnrichedLyricStatus,
  PartType,
  TimingLevel,
  decodeDocumentLyric,
  decodeEnrichedLyric,
  encodeDocumentLyric,
  encodeEnrichedLyric,
  makeAgent,
  makeDocumentLineBackground,
  makeDocumentLineContentText,
  makeDocumentLineContentWords,
  makeDocumentLineInstrumental,
  makeDocumentLineNormal,
  makeDocumentLyric,
  makeDocumentWordNormal,
  makeDocumentWordSpace,
  makeEnrichedLanguageUsage,
  makeEnrichedLineAnnotation,
  makeEnrichedLineAnnotationRoman,
  makeEnrichedLineAnnotationRomanContentText,
  makeEnrichedLineAnnotationRomanContentTokens,
  makeEnrichedLineAnnotationTranslation,
  makeEnrichedLineBackground,
  makeEnrichedLineContentText,
  makeEnrichedLineContentWords,
  makeEnrichedLineInstrumental,
  makeEnrichedLineNormal,
  makeEnrichedLyric,
  makeEnrichedWordAnnotation,
  makeEnrichedWordAnnotationRoman,
  makeEnrichedWordAnnotationRuby,
  makeTextToken,
  makeEnrichedWordAnnotationTranslation,
  makeEnrichedWordEmphasis,
  makeEnrichedWordNormal,
  makeEnrichedWordSpace,
  makeMeta,
  makeMetaCredit,
  makeMetaReference,
  makePart,
  makeText,
  makeTimeRange,
  makeUnknownEntry,
} from '@root/index'

/**
 * Accepts hexadecimal fixture text used by the wire compatibility checks.
 */
export const fromHex = (hex: string): Uint8Array => {
  return Uint8Array.from(Buffer.from(hex, 'hex'))
}

const annotation = () => {
  return makeEnrichedWordAnnotation({
    rubies: [
      makeEnrichedWordAnnotationRuby({ language: 'zh-latn', scheme: 'pinyin', tokens: [makeTextToken({ text: 'han', extra: extra() })] }),
      makeEnrichedWordAnnotationRuby({
        language: 'ja',
        time: makeTimeRange({}),
        tokens: [makeTextToken({ text: '\u3042', extra: { Case: '', case: 'lower' } })],
      }),
    ],
    romans: [
      makeEnrichedWordAnnotationRoman({
        language: 'ja-latn',
        scheme: 'hepburn',
        tokens: [makeTextToken({ time: makeTimeRange({ start: 1, end: 0 }), text: 'a', extra: extra() })],
      }),
    ],
    translations: [makeEnrichedWordAnnotationTranslation({ language: '', text: '😀' })],
  })
}

const meta = () => {
  return makeMeta({
    unknowns: [makeUnknownEntry({ key: 'k', value: 'v' }), makeUnknownEntry({ key: 'k', value: '' })],
    offset: -1500,
    duration: 2 ** 32 - 1,
    language: 'EN',
    titles: [makeText({ text: 't' })],
    artists: [makeText({ language: '', text: 'a' })],
    albums: [makeText()],
    authors: [makeText({ text: 'b' })],
    isrcs: ['USRC17607839', ''],
    credits: [
      makeMetaCredit({ role: 99 as CreditRole, raw: '', names: [makeText({ text: 'c' })] }),
      makeMetaCredit({ role: CreditRole.SONGWRITER, raw: 'Songwriter', names: [makeText({ text: 'writer' })] }),
      makeMetaCredit({ role: CreditRole.RECORDING_ENGINEER, raw: 'Recording Engineer', names: [makeText({ text: 'engineer' })] }),
    ],
    references: [makeMetaReference({ platform: 'x', ids: ['1', '2'] })],
  })
}

const lineAnnotation = () => {
  return makeEnrichedLineAnnotation({
    romans: [
      makeEnrichedLineAnnotationRoman({
        language: 'ja-latn',
        scheme: 'hepburn',
        time: makeTimeRange({ start: 0, end: 0 }),
        content: makeEnrichedLineAnnotationRomanContentText('r'),
      }),
      makeEnrichedLineAnnotationRoman({
        language: 'zh-latn',
        scheme: 'pinyin',
        time: makeTimeRange({ start: 0 }),
        content: makeEnrichedLineAnnotationRomanContentTokens([
          makeTextToken({ time: makeTimeRange({ start: 0, end: 1 }), text: 'ni', extra: extra() }),
          makeTextToken({ text: '  ', extra: { Case: '', case: 'lower' } }),
          makeTextToken({ time: makeTimeRange({ start: 3 }), text: 'hao', extra: { 'source:id': 'token-3', text: '', time: 'metadata' } }),
        ]),
      }),
      makeEnrichedLineAnnotationRoman({ content: makeEnrichedLineAnnotationRomanContentText('') }),
    ],
    translations: [makeEnrichedLineAnnotationTranslation({ language: 'zh', text: '译' })],
  })
}

const extra = () => {
  const entries: Record<string, string> = {
    b: '2',
    a: '',
    $typeName: 'kept',
    ['\u043a\u043b\u044e\u0447']: '\u0437\u043d\u0430\u0447\u0435\u043d\u0438\u0435',
  }
  Object.defineProperty(entries, '__proto__', { value: 'kept', enumerable: true, writable: true, configurable: true })
  return entries
}

const enrichedLyric = (): EnrichedLyric => {
  return makeEnrichedLyric({
    format: 'ttml',
    profile: 'amll',
    status: EnrichedLyricStatus.VALID,
    timing: 99 as TimingLevel,
    meta: meta(),
    extra: extra(),
    languageUsages: [makeEnrichedLanguageUsage({ tag: 'en', lineCount: 3 })],
    agents: [makeAgent({ id: 'a', type: -1 as AgentType, raw: 'x', names: [makeText({ text: 'n' })] })],
    lines: [
      makeEnrichedLineInstrumental({
        time: makeTimeRange({ start: 0, end: 1 }),
        part: makePart({ type: PartType.INTERLUDE, id: 'Interlude-A', raw: 'interlude' }),
      }),
      makeEnrichedLineNormal({
        id: 'l',
        time: makeTimeRange({ start: 0, end: 0 }),
        part: makePart({ type: PartType.CHORUS, id: 'Chorus-A', raw: '' }),
        agentIds: ['a'],
        languages: ['en', ''],
        content: makeEnrichedLineContentWords([
          makeEnrichedWordNormal({
            text: 'x',
            language: '',
            time: makeTimeRange({ start: 5 }),
            annotation: annotation(),
            emphasis: makeEnrichedWordEmphasis(),
          }),
          makeEnrichedWordSpace({ text: ' ' }),
        ]),
        annotation: lineAnnotation(),
        backgrounds: [
          makeEnrichedLineBackground({
            id: 'b',
            time: makeTimeRange({ start: 1 }),
            agentIds: ['a'],
            languages: ['ja'],
            content: makeEnrichedLineContentText(''),
            annotation: makeEnrichedLineAnnotation(),
          }),
        ],
      }),
      makeEnrichedLineInstrumental(),
    ],
  })
}

const documentLyric = (): DocumentLyric => {
  return makeDocumentLyric({
    format: 'ttml',
    profile: 'itunes',
    timing: TimingLevel.WORD,
    meta: meta(),
    extra: extra(),
    agents: [makeAgent({ id: 'a', type: AgentType.GROUP, names: [makeText({ text: 'n' })] })],
    lines: [
      makeDocumentLineInstrumental({
        time: makeTimeRange({ start: 0, end: 1 }),
        part: makePart({ type: PartType.INTERLUDE, id: 'Interlude-A', raw: 'interlude' }),
      }),
      makeDocumentLineNormal({
        id: 'l',
        time: makeTimeRange({ start: 0 }),
        part: makePart({ type: PartType.OTHER, id: 'Section-B', raw: 'x' }),
        agentIds: ['a'],
        languages: ['en'],
        content: makeDocumentLineContentWords([
          makeDocumentWordNormal({
            text: 'x',
            language: 'en',
            time: makeTimeRange({ start: 5, end: 6 }),
            annotation: annotation(),
            emphasis: false,
          }),
          makeDocumentWordNormal({ text: 'y', emphasis: true }),
          makeDocumentWordSpace({ text: ' ' }),
        ]),
        annotation: lineAnnotation(),
        backgrounds: [makeDocumentLineBackground({ agentIds: ['a'], content: makeDocumentLineContentText('bg') })],
      }),
    ],
  })
}

export const cases = [
  { name: 'lyric.enriched.Lyric', encode: encodeEnrichedLyric, decode: decodeEnrichedLyric, build: enrichedLyric },
  { name: 'lyric.document.Lyric', encode: encodeDocumentLyric, decode: decodeDocumentLyric, build: documentLyric },
] as const
