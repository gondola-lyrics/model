import type { EnrichedLyric } from '@root/index'

import { deepStrictEqual } from 'node:assert/strict'
import { describe, it } from 'node:test'

import {
  EnrichedLyricStatus,
  TimingLevel,
  decodeEnrichedLyric,
  encodeEnrichedLyric,
  makeEnrichedLanguageUsage,
  makeEnrichedLineContentText,
  makeEnrichedLineContentWords,
  makeEnrichedLineNormal,
  makeEnrichedLyric,
  makeEnrichedWordNormal,
  makeTimeRange,
  validateEnrichedLyric,
} from '@root/index'

const multilingualLyric = (): EnrichedLyric => {
  return makeEnrichedLyric({
    status: EnrichedLyricStatus.VALID,
    timing: TimingLevel.NONE,
    lines: [
      makeEnrichedLineNormal({ languages: ['EN', 'JA-Latn', 'ZH-Hans'], content: makeEnrichedLineContentText('first') }),
      makeEnrichedLineNormal({ languages: ['en'], content: makeEnrichedLineContentText('second') }),
    ],
    languageUsages: [
      makeEnrichedLanguageUsage({ tag: 'EN', lineCount: 2 }),
      makeEnrichedLanguageUsage({ tag: 'JA-Latn', lineCount: 1 }),
      makeEnrichedLanguageUsage({ tag: 'zh-HANS', lineCount: 1 }),
    ],
  })
}

describe('validate', () => {
  it('reports unresolved status values after decoding', () => {
    const lyric = makeEnrichedLyric({ status: EnrichedLyricStatus.VALID, timing: TimingLevel.NONE })
    for (const status of [EnrichedLyricStatus.UNSPECIFIED, 99 as EnrichedLyricStatus, -1 as EnrichedLyricStatus]) {
      const decoded = decodeEnrichedLyric(encodeEnrichedLyric({ ...lyric, status }))
      deepStrictEqual(decoded.status, status)
      deepStrictEqual(validateEnrichedLyric(decoded), [{ path: 'status', code: 'lyric.status.unspecified' }])
      deepStrictEqual(validateEnrichedLyric({ ...decoded, lines: [makeEnrichedLineNormal()] }), [
        { path: 'status', code: 'lyric.status.unspecified' },
        { path: 'lines[0].content', code: 'line.content.missing' },
      ])
    }
  })

  it('accepts resolved statuses without relaxing content validation', () => {
    for (const status of [EnrichedLyricStatus.VALID, EnrichedLyricStatus.INVALID] as const) {
      const lyric = decodeEnrichedLyric(encodeEnrichedLyric(makeEnrichedLyric({ status, timing: TimingLevel.NONE })))
      deepStrictEqual(lyric.status, status)
      deepStrictEqual(validateEnrichedLyric(lyric), [])
      deepStrictEqual(validateEnrichedLyric({ ...lyric, lines: [makeEnrichedLineNormal()] }), [
        { path: 'lines[0].content', code: 'line.content.missing' },
      ])
    }
  })

  it('compares language usages without case and preserves the input', () => {
    const lyric = multilingualLyric()
    const original = structuredClone(lyric)
    deepStrictEqual(validateEnrichedLyric(lyric), [])
    deepStrictEqual(lyric, original)
  })

  it('keeps language usage count, order, and tag errors visible', () => {
    const lyric = multilingualLyric()
    const english = lyric.languageUsages[0]!
    const japanese = lyric.languageUsages[1]!
    const chinese = lyric.languageUsages[2]!
    const mismatch = { path: 'languageUsages', code: 'lyric.language_usages.mismatch' }
    for (const languageUsages of [
      [{ ...english, lineCount: 3 }, japanese, chinese],
      [japanese, english, chinese],
      [english, chinese, japanese],
      [english, japanese],
      [english, japanese, chinese, makeEnrichedLanguageUsage({ tag: 'fr', lineCount: 1 })],
      [{ ...english, tag: 'en-US' }, japanese, chinese],
    ]) {
      const input = { ...lyric, languageUsages }
      const original = structuredClone(input)
      deepStrictEqual(validateEnrichedLyric(input), [mismatch])
      deepStrictEqual(input, original)
    }
    deepStrictEqual(validateEnrichedLyric({ ...lyric, languageUsages: [english, japanese, chinese, { ...english, tag: 'en' }] }), [
      { path: 'languageUsages[3]', code: 'lyric.language_usages.tag.duplicate' },
      mismatch,
    ])
    for (const [tag, code] of [
      ['', 'language.usage.tag.empty'],
      ['en_US', 'language.tag.malformed'],
    ] as const) {
      deepStrictEqual(validateEnrichedLyric({ ...lyric, languageUsages: [{ ...english, tag }, japanese, chinese] }), [
        { path: 'languageUsages[0].tag', code },
        mismatch,
      ])
    }
  })

  it('reports missing language usages and an unsplit word', () => {
    const lyric = makeEnrichedLyric({
      format: 'lrc',
      timing: TimingLevel.WORD,
      status: EnrichedLyricStatus.VALID,
      lines: [
        makeEnrichedLineNormal({
          time: makeTimeRange({ start: 1000, end: 2000 }),
          languages: ['en'],
          content: makeEnrichedLineContentWords([
            makeEnrichedWordNormal({ text: 'hi there', language: 'en', time: makeTimeRange({ start: 1000, end: 2000 }) }),
          ]),
        }),
      ],
    })
    deepStrictEqual(validateEnrichedLyric(lyric), [
      { path: 'languageUsages', code: 'lyric.language_usages.mismatch' },
      { path: 'lines[0].content.words[0].text', code: 'word.text.separator' },
    ])
  })
})
