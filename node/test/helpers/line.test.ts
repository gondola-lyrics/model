import type { TimeRange } from '@root/index'

import { deepStrictEqual } from 'node:assert/strict'
import { describe, it } from 'node:test'

import {
  AgentType,
  deriveDocumentLineRomanViews,
  resolveEnrichedLineLanguages,
  deriveEnrichedLineRomanViews,
  getDocumentLineTime,
  getEnrichedLineTime,
  makeAgent,
  makeDocumentLineBackground,
  makeDocumentLineContentWords,
  makeDocumentLineNormal,
  makeDocumentWordAnnotation,
  makeDocumentWordAnnotationRoman,
  makeDocumentWordNormal,
  makeDocumentWordSpace,
  makeEnrichedLineBackground,
  makeEnrichedLineContentWords,
  makeEnrichedLineNormal,
  makeEnrichedWordAnnotation,
  makeEnrichedWordAnnotationRoman,
  makeTextToken,
  makeEnrichedWordNormal,
  makeEnrichedWordSpace,
  makeText,
  resolveLineAgents,
} from '@root/index'

describe('line time', () => {
  it('aggregates only declared line and background ranges without changing their values or order', () => {
    const cases: [TimeRange | undefined, (TimeRange | undefined)[], TimeRange | undefined][] = [
      [undefined, [undefined], undefined],
      [{ start: 100, end: 200 }, [], { start: 100, end: 200 }],
      [{ start: 200, end: 300 }, [{ start: 400, end: 500 }, undefined, { start: 100, end: 150 }], { start: 100, end: 500 }],
      [undefined, [undefined, { start: 200, end: 300 }], { start: 200, end: 300 }],
      [{ start: 200 }, [{ start: 400, end: 500 }], { start: 200, end: undefined }],
      [{ start: 200, end: 300 }, [{ start: 100 }], { start: 100, end: undefined }],
      [{ start: -10, end: -5 }, [], { start: -10, end: -5 }],
    ]
    for (const [time, backgrounds, expected] of cases) {
      const word = { text: 'vocal', time: { start: 0, end: 10000 } }
      const document = makeDocumentLineNormal({
        time,
        content: makeDocumentLineContentWords([makeDocumentWordNormal(word)]),
        backgrounds: backgrounds.map((time) => makeDocumentLineBackground({ time })),
      })
      const enriched = makeEnrichedLineNormal({
        time,
        content: makeEnrichedLineContentWords([makeEnrichedWordNormal(word)]),
        backgrounds: backgrounds.map((time) => makeEnrichedLineBackground({ time })),
      })
      const snapshot = structuredClone([document, enriched])
      for (const result of [getDocumentLineTime(document), getEnrichedLineTime(enriched)]) {
        deepStrictEqual(result, expected)
        if (result) {
          result.start = 9999
          result.end = 9999
        }
      }
      deepStrictEqual([document, enriched], snapshot)
    }
  })
})

describe('derive line languages', () => {
  // Returning the line's own array let a caller mutate the line through the result.
  it('returns a copy, lowercased and without repeats', () => {
    const line = makeEnrichedLineNormal({ languages: ['JA-JP', 'ja-jp', 'EN'] })
    const languages = resolveEnrichedLineLanguages(line)

    deepStrictEqual(languages, ['ja-jp', 'en'])
    languages.push('de')
    deepStrictEqual(line.languages, ['JA-JP', 'ja-jp', 'EN'])
  })

  it('falls back to the tags of the words', () => {
    const line = makeEnrichedLineNormal({
      content: makeEnrichedLineContentWords([
        makeEnrichedWordNormal({ text: 'hi', language: 'EN' }),
        makeEnrichedWordSpace({ text: ' ' }),
        makeEnrichedWordNormal({ text: 'there', language: 'en' }),
      ]),
    })
    deepStrictEqual(resolveEnrichedLineLanguages(line), ['en'])
  })
})

describe('derive line roman views', () => {
  it('preserves schemes and spacing for document annotations', () => {
    const first = makeDocumentWordAnnotation({
      romans: [
        makeDocumentWordAnnotationRoman({ language: 'JA-Latn', scheme: 'HEPBURN', tokens: [makeTextToken({ text: 'shi' })] }),
        makeDocumentWordAnnotationRoman({ language: 'ja-latn', scheme: 'kunrei', tokens: [makeTextToken({ text: 'si' })] }),
        makeDocumentWordAnnotationRoman({ language: 'ja-latn', tokens: [makeTextToken({ text: 'default' })] }),
      ],
    })
    const last = makeDocumentWordAnnotation({
      romans: [
        makeDocumentWordAnnotationRoman({ language: 'ja-latn', scheme: 'KUNREI', tokens: [makeTextToken({ text: 'ti' })] }),
        makeDocumentWordAnnotationRoman({ language: 'JA-LATN', scheme: 'hepburn', tokens: [makeTextToken({ text: 'chi' })] }),
        makeDocumentWordAnnotationRoman({ language: 'ja-latn', scheme: '', tokens: [makeTextToken({ text: 'text' })] }),
      ],
    })
    const words = [
      makeDocumentWordSpace({ text: ' ' }),
      makeDocumentWordNormal({ text: 'x', annotation: first }),
      makeDocumentWordSpace({ text: '  ' }),
      makeDocumentWordNormal({ text: 'omitted' }),
      makeDocumentWordNormal({ text: 'y', annotation: last }),
      makeDocumentWordSpace({ text: ' ' }),
    ]
    deepStrictEqual(deriveDocumentLineRomanViews(makeDocumentLineContentWords(words)), [
      { language: 'ja-latn', scheme: 'hepburn', text: 'shi chi' },
      { language: 'ja-latn', scheme: 'kunrei', text: 'si ti' },
      { language: 'ja-latn', scheme: undefined, text: 'default text' },
    ])
    deepStrictEqual(first.romans[0]?.scheme, 'HEPBURN')
  })

  it('preserves schemes and spacing for enriched annotations', () => {
    const first = makeEnrichedWordAnnotation({
      romans: [
        makeEnrichedWordAnnotationRoman({ language: 'JA-Latn', scheme: 'HEPBURN', tokens: [makeTextToken({ text: 'shi' })] }),
        makeEnrichedWordAnnotationRoman({ language: 'ja-latn', scheme: 'kunrei', tokens: [makeTextToken({ text: 'si' })] }),
        makeEnrichedWordAnnotationRoman({ language: 'ja-latn', tokens: [makeTextToken({ text: 'default' })] }),
      ],
    })
    const last = makeEnrichedWordAnnotation({
      romans: [
        makeEnrichedWordAnnotationRoman({ language: 'ja-latn', scheme: 'KUNREI', tokens: [makeTextToken({ text: 'ti' })] }),
        makeEnrichedWordAnnotationRoman({ language: 'JA-LATN', scheme: 'hepburn', tokens: [makeTextToken({ text: 'chi' })] }),
        makeEnrichedWordAnnotationRoman({ language: 'ja-latn', scheme: '', tokens: [makeTextToken({ text: 'text' })] }),
      ],
    })
    const words = [
      makeEnrichedWordSpace({ text: ' ' }),
      makeEnrichedWordNormal({ text: 'x', annotation: first }),
      makeEnrichedWordSpace({ text: '  ' }),
      makeEnrichedWordNormal({ text: 'omitted' }),
      makeEnrichedWordNormal({ text: 'y', annotation: last }),
      makeEnrichedWordSpace({ text: ' ' }),
    ]
    deepStrictEqual(deriveEnrichedLineRomanViews(makeEnrichedLineContentWords(words)), [
      { language: 'ja-latn', scheme: 'hepburn', text: 'shi chi' },
      { language: 'ja-latn', scheme: 'kunrei', text: 'si ti' },
      { language: 'ja-latn', scheme: undefined, text: 'default text' },
    ])
    deepStrictEqual(first.romans[0]?.scheme, 'HEPBURN')
  })
})

describe('resolve line agents', () => {
  // Resolving has to agree with what validate reports about a duplicate and an empty id, or the two tell different stories.
  it('keeps the first agent claiming an id', () => {
    const agents = [
      makeAgent({ id: 'a', type: AgentType.PERSON, names: [makeText({ text: 'first' })] }),
      makeAgent({ id: 'a', type: AgentType.PERSON, names: [makeText({ text: 'second' })] }),
    ]
    const resolved = resolveLineAgents({ agentIds: ['a'] }, agents)
    deepStrictEqual(
      resolved.map((agent) => agent.names[0]?.text),
      ['first'],
    )
  })

  it('resolves neither an empty id nor one naming no agent', () => {
    const agents = [makeAgent({ id: '', type: AgentType.PERSON }), makeAgent({ id: 'a', type: AgentType.PERSON })]
    deepStrictEqual(resolveLineAgents({ agentIds: ['', 'ghost'] }, agents), [])
  })
})
