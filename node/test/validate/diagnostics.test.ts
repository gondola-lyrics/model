import type { Diagnostic, TimeRange } from '@root/index'

import { deepStrictEqual } from 'node:assert/strict'
import { describe, it } from 'node:test'

import {
  EnrichedLyricStatus,
  TimingLevel,
  makeDocumentLineAnnotation,
  makeDocumentLineAnnotationRoman,
  makeDocumentLineAnnotationRomanContentText,
  makeDocumentLineAnnotationTranslation,
  makeDocumentLineBackground,
  makeDocumentLineContentText,
  makeDocumentLineContentWords,
  makeDocumentLineInstrumental,
  makeDocumentLineNormal,
  makeDocumentLyric,
  makeDocumentWordAnnotation,
  makeDocumentWordAnnotationRoman,
  makeDocumentWordAnnotationRuby,
  makeDocumentWordAnnotationTranslation,
  makeDocumentWordNormal,
  makeDocumentWordSpace,
  makeEnrichedLineBackground,
  makeEnrichedLineContentText,
  makeEnrichedLineContentWords,
  makeEnrichedLineInstrumental,
  makeEnrichedLineNormal,
  makeEnrichedLyric,
  makeTextToken,
  makeEnrichedWordNormal,
  makeEnrichedWordSpace,
  makeMeta,
  makeMetaReference,
  makeTimeRange,
  resolveDiagnosticPath,
  validateDocumentLine,
  validateDocumentLineAnnotation,
  validateDocumentLineAnnotationRoman,
  validateDocumentLineBackground,
  validateDocumentLineContent,
  validateDocumentLyric,
  validateDocumentWord,
  validateDocumentWordAnnotation,
  validateDocumentWords,
  validateEnrichedLine,
  validateEnrichedLineAnnotation,
  validateEnrichedLineAnnotationRoman,
  validateEnrichedLineBackground,
  validateEnrichedLineContent,
  validateEnrichedLyric,
  validateEnrichedWord,
  validateEnrichedWordAnnotation,
  validateEnrichedWords,
  validateMeta,
  validateTextToken,
} from '@root/index'

describe('validate', () => {
  it('keeps allowed word, background, and annotation diagnostics consistent when nested', () => {
    const time = makeTimeRange({ start: 0, end: 1000 })
    const annotation = makeDocumentWordAnnotation({
      rubies: [makeDocumentWordAnnotationRuby({ language: 'en_US', tokens: [makeTextToken({ text: 'ruby' })] })],
      romans: [makeDocumentWordAnnotationRoman({ language: 'en_US', tokens: [makeTextToken({ text: 'roman' })] })],
      translations: [makeDocumentWordAnnotationTranslation({ language: 'en_US', text: 'translation' })],
    })
    const roman = makeDocumentLineAnnotationRoman({ language: 'en_US', content: makeDocumentLineAnnotationRomanContentText('roman') })
    const lineAnnotation = makeDocumentLineAnnotation({
      romans: [roman],
      translations: [makeDocumentLineAnnotationTranslation({ language: 'en_US', text: 'translation' })],
    })
    const background = makeDocumentLineBackground({
      time,
      languages: ['en_US'],
      content: makeDocumentLineContentText('background'),
      annotation: lineAnnotation,
    })
    const word = makeDocumentWordNormal({ text: 'word', language: 'en_US', time, annotation })
    const line = makeDocumentLineNormal({ time, content: makeDocumentLineContentWords([word]), backgrounds: [background] })
    const enrichedWord = makeEnrichedWordNormal({ text: 'word', language: 'en_US', time, annotation })
    const enrichedBackground = makeEnrichedLineBackground({ ...background, content: makeEnrichedLineContentText('background') })
    const enrichedLine = makeEnrichedLineNormal({ time, content: makeEnrichedLineContentWords([enrichedWord]), backgrounds: [enrichedBackground] })
    const wordExpected = [
      { path: 'language', code: 'language.tag.malformed' },
      { path: 'annotation.rubies[0].language', code: 'language.tag.malformed' },
      { path: 'annotation.romans[0].language', code: 'language.tag.malformed' },
      { path: 'annotation.translations[0].language', code: 'language.tag.malformed' },
    ]
    const backgroundExpected = [
      { path: 'languages[0]', code: 'language.tag.malformed' },
      { path: 'annotation.romans[0].language', code: 'language.tag.malformed' },
      { path: 'annotation.translations[0].language', code: 'language.tag.malformed' },
    ]
    const nestedExpected = [
      ...wordExpected.map((diagnostic) => ({ ...diagnostic, path: `content.words[0].${diagnostic.path}` })),
      ...backgroundExpected.map((diagnostic) => ({ ...diagnostic, path: `backgrounds[0].${diagnostic.path}` })),
    ]
    deepStrictEqual(validateDocumentLineAnnotationRoman(roman), [{ path: 'language', code: 'language.tag.malformed' }])
    deepStrictEqual(validateEnrichedLineAnnotationRoman(roman), [{ path: 'language', code: 'language.tag.malformed' }])
    deepStrictEqual(validateDocumentWord(word, '', TimingLevel.WORD), wordExpected)
    deepStrictEqual(validateEnrichedWord(enrichedWord, '', TimingLevel.WORD), wordExpected)
    deepStrictEqual(validateDocumentLineBackground(background, '', TimingLevel.WORD), backgroundExpected)
    deepStrictEqual(validateEnrichedLineBackground(enrichedBackground, '', TimingLevel.WORD), backgroundExpected)
    deepStrictEqual(validateDocumentLine(line, '', TimingLevel.WORD), nestedExpected)
    deepStrictEqual(validateEnrichedLine(enrichedLine, '', TimingLevel.WORD), nestedExpected)
  })

  it('reports all-default repeated entries locally without rejecting meaningful empty word tokens', () => {
    const tokens = [makeTextToken(), makeTextToken({ time: makeTimeRange({ start: 0 }) }), makeTextToken({ extra: { source: '' } })]
    const annotation = makeDocumentWordAnnotation({
      rubies: [makeDocumentWordAnnotationRuby()],
      romans: [makeDocumentWordAnnotationRoman({ tokens })],
      translations: [makeDocumentWordAnnotationTranslation()],
    })
    const expected = [
      { path: 'rubies[0]', code: 'lyric.list.entry.empty' },
      { path: 'romans[0].tokens[0]', code: 'lyric.list.entry.empty' },
      { path: 'translations[0]', code: 'lyric.list.entry.empty' },
    ]
    deepStrictEqual(validateTextToken(tokens[0]!), [])
    deepStrictEqual(validateDocumentWordAnnotation(annotation), expected)
    deepStrictEqual(validateEnrichedWordAnnotation(annotation), expected)
    const lineAnnotation = makeDocumentLineAnnotation({ translations: [makeDocumentLineAnnotationTranslation()] })
    deepStrictEqual(validateDocumentLineAnnotation(lineAnnotation), [{ path: 'translations[0]', code: 'lyric.list.entry.empty' }])
    deepStrictEqual(validateEnrichedLineAnnotation(lineAnnotation), [{ path: 'translations[0]', code: 'lyric.list.entry.empty' }])
    const reference = makeMetaReference({ platform: 'catalog', ids: [''] })
    const meta = makeMeta({ unknowns: [{ key: '', value: '' }], isrcs: [''], references: [reference] })
    deepStrictEqual(validateMeta(meta), [
      { path: 'references[0].ids[0]', code: 'lyric.list.entry.empty' },
      { path: 'unknowns[0]', code: 'lyric.list.entry.empty' },
      { path: 'isrcs[0]', code: 'lyric.list.entry.empty' },
    ])
    const time = makeTimeRange({ start: 0 })
    const word = makeDocumentWordNormal({ text: 'word', time, annotation })
    const line = makeDocumentLineNormal({ time, content: makeDocumentLineContentWords([word]), annotation: lineAnnotation })
    const document = makeDocumentLyric({ timing: TimingLevel.WORD, lines: [line] })
    const enrichedWord = makeEnrichedWordNormal({ text: 'word', time, annotation })
    const enriched = makeEnrichedLyric({
      status: EnrichedLyricStatus.VALID,
      timing: TimingLevel.WORD,
      lines: [makeEnrichedLineNormal({ time, content: makeEnrichedLineContentWords([enrichedWord]), annotation: lineAnnotation })],
    })
    const nested = [
      ...expected.map((diagnostic) => ({ ...diagnostic, path: `lines[0].content.words[0].annotation.${diagnostic.path}` })),
      { path: 'lines[0].annotation.translations[0]', code: 'lyric.list.entry.empty' },
    ]
    deepStrictEqual(validateDocumentLyric(document), nested)
    deepStrictEqual(validateEnrichedLyric(enriched), nested)
  })

  it('resolves content and array diagnostics relative to the actual input', () => {
    const content = makeDocumentLineContentText('')
    const word = makeDocumentWordNormal({ text: 'word', time: makeTimeRange({ start: -1 }) })
    const check = <C, W>(
      content: C,
      word: W,
      model: {
        content: (content: C | undefined, time: TimeRange | undefined, path?: string) => Diagnostic[]
        words: (words: W[], time: TimeRange | undefined, path?: string) => Diagnostic[]
      },
    ): void => {
      const diagnostic = model.content(content, undefined)[0]!
      deepStrictEqual(diagnostic, { path: 'text', code: 'line.content.text.empty' })
      deepStrictEqual(resolveDiagnosticPath(content, diagnostic.path), '')
      const nested = model.content(content, undefined, 'lines[0].content')[0]!
      deepStrictEqual(nested.path, 'lines[0].content.text')
      deepStrictEqual(resolveDiagnosticPath({ lines: [{ content }] }, nested.path), '')
      deepStrictEqual(model.content(undefined, undefined), [{ path: '', code: 'line.content.missing' }])
      deepStrictEqual(model.words([word], undefined), [{ path: '[0].time', code: 'time.range.start.invalid' }])
      deepStrictEqual(model.words([word], undefined, 'lines[0].content.words'), [
        { path: 'lines[0].content.words[0].time', code: 'time.range.start.invalid' },
      ])
    }
    check(content, word, { content: validateDocumentLineContent, words: validateDocumentWords })
    check(makeEnrichedLineContentText(''), makeEnrichedWordNormal({ text: 'word', time: word.time }), {
      content: validateEnrichedLineContent,
      words: validateEnrichedWords,
    })
    deepStrictEqual(resolveDiagnosticPath([word], '[0]'), word)
    deepStrictEqual(resolveDiagnosticPath([word], '[0].time.start'), -1)
    deepStrictEqual(resolveDiagnosticPath([word], ''), [word])
    deepStrictEqual(resolveDiagnosticPath([word], '[1]'), undefined)
    deepStrictEqual(resolveDiagnosticPath([{ missing: undefined }], '[0].missing'), undefined)
    for (const path of ['[-1]', '[0.5]', '[0].', '[0][0]', '[0].time.[0]', '[0].time()', '[0];text', '[0]\n', '[0].time\n']) {
      deepStrictEqual(resolveDiagnosticPath([word], path), undefined, path)
    }
  })

  it('resolves only own fields while retaining prototype-like extension keys', () => {
    const keys = ['constructor', 'toString', '__proto__', 'hasOwnProperty']
    const extra = Object.fromEntries(keys.map((key) => [key, `value:${key}`]))
    for (const key of keys) {
      deepStrictEqual(resolveDiagnosticPath({ extra: {} }, `extra.${key}`), undefined)
      deepStrictEqual(resolveDiagnosticPath({ extra }, `extra.${key}`), `value:${key}`)
    }
    deepStrictEqual(resolveDiagnosticPath(Object.create({ extra }), 'extra.constructor'), undefined)
    deepStrictEqual(resolveDiagnosticPath({ extra: Object.create(extra) }, 'extra.constructor'), undefined)
  })

  it('does not resolve inherited array entries through root or nested indexes', () => {
    const items = [, { text: 'own' }]
    Object.setPrototypeOf(items, Object.create(Array.prototype, { 0: { value: { text: 'inherited' } } }))
    for (const [root, path] of [
      [items, '[0]'],
      [{ items }, 'items[0]'],
    ] as const) {
      deepStrictEqual(resolveDiagnosticPath(root, path), undefined)
      deepStrictEqual(resolveDiagnosticPath(root, `${path}.text`), undefined)
    }
    deepStrictEqual(resolveDiagnosticPath(items, '[1].text'), 'own')
    deepStrictEqual(resolveDiagnosticPath({ items }, 'items[1].text'), 'own')
  })

  it('stops local checks at forbidden fields while retaining global line identities', () => {
    const time = makeTimeRange({ start: 0, end: 1000 })
    const space = {
      ...makeDocumentWordSpace({ text: ' ' }),
      language: 'en_US',
      annotation: makeDocumentWordAnnotation({ romans: [makeDocumentWordAnnotationRoman({ language: 'en_US' })] }),
    }
    const line = makeDocumentLineNormal({ time, content: makeDocumentLineContentWords([space]) })
    const enrichedSpace = { ...makeEnrichedWordSpace({ text: ' ' }), language: 'en_US', annotation: space.annotation }
    const enrichedLine = makeEnrichedLineNormal({ time, content: makeEnrichedLineContentWords([enrichedSpace]) })
    const expected = [
      { path: 'language', code: 'line.word.language.unexpected' },
      { path: 'annotation', code: 'line.word.annotation.unexpected' },
    ]
    deepStrictEqual(validateDocumentWord(space, '', TimingLevel.WORD), expected)
    deepStrictEqual(validateEnrichedWord(enrichedSpace, '', TimingLevel.WORD), expected)
    const nested = expected.map((diagnostic) => ({ ...diagnostic, path: `content.words[0].${diagnostic.path}` }))
    deepStrictEqual(validateDocumentLine(line, '', TimingLevel.WORD), nested)
    deepStrictEqual(validateEnrichedLine(enrichedLine, '', TimingLevel.WORD), nested)
    const instrumental = {
      ...makeDocumentLineInstrumental({ id: 'duplicate', time }),
      backgrounds: [makeDocumentLineBackground({ id: 'duplicate', time, languages: ['en_US'], content: makeDocumentLineContentWords([space]) })],
    }
    const enrichedInstrumental = {
      ...makeEnrichedLineInstrumental({ id: 'duplicate', time }),
      backgrounds: [
        makeEnrichedLineBackground({ id: 'duplicate', time, languages: ['en_US'], content: makeEnrichedLineContentWords([enrichedSpace]) }),
      ],
    }
    deepStrictEqual(validateDocumentLine(instrumental, '', TimingLevel.WORD), [{ path: 'backgrounds', code: 'line.backgrounds.unexpected' }])
    deepStrictEqual(validateEnrichedLine(enrichedInstrumental, '', TimingLevel.WORD), [{ path: 'backgrounds', code: 'line.backgrounds.unexpected' }])
    const global = [
      { path: 'lines[0].backgrounds[0]', code: 'lyric.line.id.duplicate' },
      { path: 'lines[0].backgrounds', code: 'line.backgrounds.unexpected' },
    ]
    deepStrictEqual(validateDocumentLyric(makeDocumentLyric({ timing: TimingLevel.WORD, lines: [instrumental] })), global)
    deepStrictEqual(
      validateEnrichedLyric(makeEnrichedLyric({ status: EnrichedLyricStatus.VALID, timing: TimingLevel.WORD, lines: [enrichedInstrumental] })),
      global,
    )
  })
})
