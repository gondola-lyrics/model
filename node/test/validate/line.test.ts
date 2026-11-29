import { deepStrictEqual } from 'node:assert/strict'
import { describe, it } from 'node:test'

import {
  Alignment,
  TimingLevel,
  makeDocumentLineBackground,
  makeDocumentLineContentText,
  makeDocumentLineInstrumental,
  makeDocumentLineNormal,
  makeEnrichedLineBackground,
  makeEnrichedLineContentText,
  makeEnrichedLineInstrumental,
  makeEnrichedLineNormal,
  makeTimeRange,
  validateDocumentLine,
  validateEnrichedLine,
} from '@root/index'

describe('validate', () => {
  it('allows line alignment on vocals and treats absent or unresolved instrumental alignment alike', () => {
    const time = makeTimeRange({ start: 0, end: 1000 })
    const unexpected = [{ path: 'line.alignment', code: 'line.alignment.unexpected' }]
    const alignments: [Alignment | undefined, { path: string; code: string }[]][] = [
      [undefined, []],
      [Alignment.UNSPECIFIED, []],
      [99 as Alignment, []],
      [Alignment.LEFT, unexpected],
      [Alignment.CENTER, unexpected],
      [Alignment.RIGHT, unexpected],
    ]
    for (const [alignment, expected] of alignments) {
      const documentInstrumental = { ...makeDocumentLineInstrumental({ time }), alignment }
      const enrichedInstrumental = { ...makeEnrichedLineInstrumental({ time }), alignment }
      deepStrictEqual(validateDocumentLine(documentInstrumental, 'line', TimingLevel.LINE), expected)
      deepStrictEqual(validateEnrichedLine(enrichedInstrumental, 'line', TimingLevel.LINE), expected)

      const document = makeDocumentLineNormal({
        alignment,
        content: makeDocumentLineContentText('main'),
        backgrounds: [makeDocumentLineBackground({ alignment, content: makeDocumentLineContentText('background') })],
      })
      const enriched = makeEnrichedLineNormal({
        alignment,
        content: makeEnrichedLineContentText('main'),
        backgrounds: [makeEnrichedLineBackground({ alignment, content: makeEnrichedLineContentText('background') })],
      })
      deepStrictEqual(validateDocumentLine(document, 'line', TimingLevel.NONE), [])
      deepStrictEqual(validateEnrichedLine(enriched, 'line', TimingLevel.NONE), [])
    }
  })

  it('allows empty extension values and locates empty keys on all line kinds', () => {
    const time = makeTimeRange({ start: 0, end: 1000 })
    const content = { words: [], text: 'vocal' }
    const cases: [Record<string, string>, string[]][] = [
      [{ source: '' }, []],
      [{ '': '' }, ['line.backgrounds[0].extra', 'line.extra', 'instrumental.extra']],
    ]
    for (const [extra, paths] of cases) {
      const source = { time, content, extra }
      const document = makeDocumentLineNormal({ ...source, backgrounds: [makeDocumentLineBackground(source)] })
      const enriched = makeEnrichedLineNormal({ ...source, backgrounds: [makeEnrichedLineBackground(source)] })
      const expected = paths.map((path) => ({ path, code: 'line.extra.key.empty' }))
      for (const diagnostics of [
        [
          ...validateDocumentLine(document, 'line', TimingLevel.LINE),
          ...validateDocumentLine(makeDocumentLineInstrumental({ time, extra }), 'instrumental', TimingLevel.LINE),
        ],
        [
          ...validateEnrichedLine(enriched, 'line', TimingLevel.LINE),
          ...validateEnrichedLine(makeEnrichedLineInstrumental({ time, extra }), 'instrumental', TimingLevel.LINE),
        ],
      ]) {
        deepStrictEqual(diagnostics, expected)
      }
    }
  })
})
