import type { Diagnostic, EnrichedLine, EnrichedLyric, TimeRange } from '@root/index'

import { deepStrictEqual } from 'node:assert/strict'
import { describe, it } from 'node:test'

import {
  EnrichedLyricStatus,
  TimingLevel,
  deriveEnrichedLanguageUsages,
  makeDocumentLineBackground,
  makeDocumentLineContentText,
  makeDocumentLineContentWords,
  makeDocumentLineNormal,
  makeDocumentLyric,
  makeDocumentWordNormal,
  makeEnrichedLineBackground,
  makeEnrichedLineContentText,
  makeEnrichedLineContentWords,
  makeEnrichedLineInstrumental,
  makeEnrichedLineNormal,
  makeEnrichedLyric,
  makeEnrichedWordNormal,
  makeEnrichedWordSpace,
  makeTimeRange,
  validateDocumentLine,
  validateDocumentLineBackground,
  validateDocumentLineContent,
  validateDocumentLyric,
  validateDocumentWord,
  validateDocumentWords,
  validateEnrichedLine,
  validateEnrichedLineBackground,
  validateEnrichedLineContent,
  validateEnrichedLyric,
  validateEnrichedWord,
  validateEnrichedWords,
} from '@root/index'

const textLine = (start: number, end?: number): EnrichedLine => {
  return makeEnrichedLineNormal({ time: makeTimeRange({ start, end }), content: makeEnrichedLineContentText('x') })
}

const lineTimed = (...lines: EnrichedLine[]): EnrichedLyric => {
  return makeEnrichedLyric({ format: 'lrc', timing: TimingLevel.LINE, status: EnrichedLyricStatus.VALID, lines })
}

describe('validate', () => {
  it('checks declared timing locally while leaving sibling and parent relationships to their containers', () => {
    const time = makeTimeRange({ start: 0, end: 1000 })
    const word = makeDocumentWordNormal({ text: 'word' })
    const line = makeDocumentLineNormal({ content: makeDocumentLineContentText('line') })
    const background = makeDocumentLineBackground({ content: makeDocumentLineContentText('background') })
    const check = <W, L, B, C>(
      word: W,
      line: L,
      background: B,
      content: C,
      model: {
        word: (word: W, path: string, timing: TimingLevel) => Diagnostic[]
        words: (words: W[], time: TimeRange | undefined, path: string, timing: TimingLevel) => Diagnostic[]
        line: (line: L, path: string, timing: TimingLevel) => Diagnostic[]
        background: (background: B, path: string, timing: TimingLevel) => Diagnostic[]
        content: (content: C, time: TimeRange | undefined, path: string, timing: TimingLevel) => Diagnostic[]
      },
    ): void => {
      for (const timing of [TimingLevel.WORD, TimingLevel.UNSPECIFIED, 99 as TimingLevel]) {
        deepStrictEqual(model.word(word, '', timing), [{ path: '', code: 'line.word.time.missing' }])
        deepStrictEqual(model.words([word], time, '', timing), [{ path: '[0]', code: 'line.word.time.missing' }])
      }
      for (const timing of [TimingLevel.NONE, TimingLevel.LINE]) {
        deepStrictEqual(model.word(word, '', timing), [])
      }
      for (const timing of [TimingLevel.LINE, TimingLevel.WORD]) {
        deepStrictEqual(model.line(line, '', timing), [{ path: 'time', code: 'lyric.timing.line.time_missing' }])
        deepStrictEqual(model.background(background, '', timing), [{ path: 'time', code: 'lyric.timing.line.time_missing' }])
      }
      deepStrictEqual(model.word({ ...word, time }, '', TimingLevel.NONE), [{ path: 'time', code: 'lyric.timing.none.present' }])
      deepStrictEqual(model.line({ ...line, time }, '', TimingLevel.NONE), [{ path: 'time', code: 'lyric.timing.none.present' }])
      deepStrictEqual(model.background({ ...background, time }, '', TimingLevel.NONE), [{ path: 'time', code: 'lyric.timing.none.present' }])
      deepStrictEqual(model.content(content, time, '', TimingLevel.NONE), [{ path: 'words', code: 'lyric.timing.none.words' }])
      deepStrictEqual(model.content(content, time, '', TimingLevel.LINE), [{ path: 'words', code: 'lyric.timing.line.words' }])
      const uncovered = { ...word, time: makeTimeRange({ start: 0, end: 2000 }) }
      deepStrictEqual(model.word(uncovered, '', TimingLevel.WORD), [])
      deepStrictEqual(model.words([uncovered], time, '', TimingLevel.WORD), [{ path: '[0].time', code: 'line.word.time.uncovered' }])
    }
    check(word, line, background, makeDocumentLineContentWords([word]), {
      word: validateDocumentWord,
      words: validateDocumentWords,
      line: validateDocumentLine,
      background: validateDocumentLineBackground,
      content: validateDocumentLineContent,
    })
    const enrichedWord = makeEnrichedWordNormal({ text: 'word' })
    const enrichedLine = makeEnrichedLineNormal({ content: makeEnrichedLineContentText('line') })
    check(
      enrichedWord,
      enrichedLine,
      makeEnrichedLineBackground({ content: makeEnrichedLineContentText('background') }),
      makeEnrichedLineContentWords([enrichedWord]),
      {
        word: validateEnrichedWord,
        words: validateEnrichedWords,
        line: validateEnrichedLine,
        background: validateEnrichedLineBackground,
        content: validateEnrichedLineContent,
      },
    )
    const document = makeDocumentLyric({ timing: TimingLevel.LINE, lines: [line] })
    const enriched = makeEnrichedLyric({ status: EnrichedLyricStatus.VALID, timing: TimingLevel.LINE, lines: [enrichedLine] })
    const expected = [{ path: 'lines[0].time', code: 'lyric.timing.line.time_missing' }]
    deepStrictEqual(validateDocumentLyric(document), expected)
    deepStrictEqual(validateEnrichedLyric(enriched), expected)
  })

  it('accepts a word-level lyric', () => {
    const lines = [
      makeEnrichedLineNormal({
        time: makeTimeRange({ start: 1000, end: 2000 }),
        languages: ['en'],
        content: makeEnrichedLineContentWords([
          makeEnrichedWordNormal({ text: 'hi', language: 'en', time: makeTimeRange({ start: 1000, end: 1500 }) }),
          makeEnrichedWordSpace({ text: ' ' }),
          makeEnrichedWordNormal({ text: 'there', language: 'en', time: makeTimeRange({ start: 1500, end: 2000 }) }),
        ]),
      }),
    ]
    const lyric = makeEnrichedLyric({
      format: 'lrc',
      timing: TimingLevel.WORD,
      status: EnrichedLyricStatus.VALID,
      languageUsages: deriveEnrichedLanguageUsages(lines),
      lines,
    })
    deepStrictEqual(validateEnrichedLyric(lyric), [])
  })

  // The codes are a contract the other bindings copy verbatim, so they are asserted as the strings they are.
  it('reports an undeclared timing', () => {
    const lyric = makeDocumentLyric({
      format: 'lrc',
      lines: [
        makeDocumentLineNormal({
          time: makeTimeRange({ start: 1000 }),
          languages: ['en'],
          content: makeDocumentLineContentText('hi there'),
        }),
      ],
    })
    deepStrictEqual(validateDocumentLyric(lyric), [{ path: 'timing', code: 'lyric.timing.unspecified' }])
  })

  // An untimed lyric marks out no stretches, so it reports the line itself instead of asking it for a range it may not have.
  it('reports an instrumental line in an untimed lyric', () => {
    const lyric = makeEnrichedLyric({
      format: 'lrc',
      timing: TimingLevel.NONE,
      status: EnrichedLyricStatus.VALID,
      lines: [makeEnrichedLineInstrumental()],
    })
    deepStrictEqual(validateEnrichedLyric(lyric), [{ path: 'lines[0].type', code: 'lyric.timing.none.instrumental' }])
  })

  // A line other than the last ends where the timeline moves on, so one left open would be shown for the rest of the song.
  it('reports a line left open above', () => {
    const lyric = lineTimed(textLine(0, 1000), textLine(1000), textLine(2000, 3000))
    deepStrictEqual(validateEnrichedLyric(lyric), [{ path: 'lines[1].time.end', code: 'lyric.line.time.end.missing' }])
  })

  // Nothing in a lyric states where it stops, so the last line is the one line whose end the data cannot carry.
  it('accepts the last line left open above', () => {
    const lyric = lineTimed(textLine(0, 1000), textLine(1000, 2000), textLine(2000))
    deepStrictEqual(validateEnrichedLyric(lyric), [])
  })

  // A line carrying no range at all is already reported for that, so it is not asked for an end on top.
  it('reports a line with no range once', () => {
    const lyric = lineTimed(makeEnrichedLineNormal({ content: makeEnrichedLineContentText('x') }), textLine(1000, 2000))
    deepStrictEqual(validateEnrichedLyric(lyric), [{ path: 'lines[0].time', code: 'lyric.timing.line.time_missing' }])
  })

  // The two layers hold the same rule in two implementations, so the document one is checked against the same case.
  it('reports a line left open above in the document layer', () => {
    const lyric = makeDocumentLyric({
      format: 'lrc',
      timing: TimingLevel.LINE,
      lines: [
        makeDocumentLineNormal({ time: makeTimeRange({ start: 0 }), content: makeDocumentLineContentText('x') }),
        makeDocumentLineNormal({ time: makeTimeRange({ start: 1000, end: 2000 }), content: makeDocumentLineContentText('y') }),
      ],
    })
    deepStrictEqual(validateDocumentLyric(lyric), [{ path: 'lines[0].time.end', code: 'lyric.line.time.end.missing' }])
  })

  // Word-level timing still marks out each line, and a line carrying no range leaves its words with nothing to fall inside.
  it('reports a word-level line with no range', () => {
    const lines = [
      makeEnrichedLineNormal({
        content: makeEnrichedLineContentWords([makeEnrichedWordNormal({ text: 'x', time: makeTimeRange({ start: 1000, end: 2000 }) })]),
      }),
    ]
    const lyric = makeEnrichedLyric({ format: 'lrc', timing: TimingLevel.WORD, status: EnrichedLyricStatus.VALID, lines })
    deepStrictEqual(validateEnrichedLyric(lyric), [{ path: 'lines[0].time', code: 'lyric.timing.line.time_missing' }])
  })
})
