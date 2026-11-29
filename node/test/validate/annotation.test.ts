import { deepStrictEqual } from 'node:assert/strict'
import { describe, it } from 'node:test'

import {
  EnrichedLyricStatus,
  TimingLevel,
  canonicalizeEnrichedLyric,
  makeDocumentLineAnnotation,
  makeDocumentLineAnnotationRoman,
  makeDocumentLineAnnotationRomanContentText,
  makeDocumentLineAnnotationTranslation,
  makeDocumentWordAnnotation,
  makeDocumentWordAnnotationRoman,
  makeDocumentWordAnnotationRuby,
  makeDocumentWordAnnotationTranslation,
  makeEnrichedLineAnnotation,
  makeEnrichedLineAnnotationRoman,
  makeEnrichedLineAnnotationRomanContentText,
  makeEnrichedLineAnnotationTranslation,
  makeEnrichedLineContentWords,
  makeEnrichedLineNormal,
  makeEnrichedLyric,
  makeEnrichedWordAnnotation,
  makeEnrichedWordAnnotationRoman,
  makeEnrichedWordAnnotationRuby,
  makeTextToken,
  makeEnrichedWordAnnotationTranslation,
  makeEnrichedWordEmphasis,
  makeEnrichedWordNormal,
  makeTimeRange,
  validateDocumentLineAnnotation,
  validateDocumentWordAnnotation,
  validateEnrichedLine,
  validateEnrichedLineAnnotation,
  validateEnrichedLyric,
  validateEnrichedWord,
  validateEnrichedWordAnnotation,
} from '@root/index'

describe('validate', () => {
  it('requires an emphasis decision when its origin is set', () => {
    for (const derived of [false, true]) {
      const line = makeEnrichedLineNormal({
        time: makeTimeRange({ start: 1000, end: 5000 }),
        content: makeEnrichedLineContentWords([
          makeEnrichedWordNormal({
            text: 'ah',
            time: makeTimeRange({ start: 1000, end: 5000 }),
            emphasis: makeEnrichedWordEmphasis({ derived }),
          }),
        ]),
      })
      const lyric = canonicalizeEnrichedLyric(makeEnrichedLyric({ timing: TimingLevel.WORD, status: EnrichedLyricStatus.VALID, lines: [line] }))
      deepStrictEqual(validateEnrichedLyric(lyric), [{ path: 'lines[0].content.words[0].emphasis.value', code: 'line.word.emphasis.value.missing' }])
      for (const value of [false, true]) {
        const word = makeEnrichedWordNormal({ text: 'ah', emphasis: makeEnrichedWordEmphasis({ value, derived }) })
        deepStrictEqual(validateEnrichedWord(word, '', TimingLevel.LINE), [])
      }
    }
    deepStrictEqual(validateEnrichedWord(makeEnrichedWordNormal({ text: 'ah', emphasis: makeEnrichedWordEmphasis() }), '', TimingLevel.LINE), [])
    deepStrictEqual(
      validateEnrichedWord(makeEnrichedWordNormal({ text: 'ah', emphasis: makeEnrichedWordEmphasis({ value: false }) }), '', TimingLevel.LINE),
      [],
    )
  })

  it('keys roman and ruby annotations by language and scheme', () => {
    for (const model of [
      {
        makeWordAnnotation: makeDocumentWordAnnotation,
        makeWordAnnotationRuby: makeDocumentWordAnnotationRuby,
        makeWordAnnotationRoman: makeDocumentWordAnnotationRoman,
        makeWordAnnotationTranslation: makeDocumentWordAnnotationTranslation,
        makeLineAnnotation: makeDocumentLineAnnotation,
        makeLineAnnotationRoman: makeDocumentLineAnnotationRoman,
        makeLineAnnotationRomanContentText: makeDocumentLineAnnotationRomanContentText,
        makeLineAnnotationTranslation: makeDocumentLineAnnotationTranslation,
        validateWordAnnotation: validateDocumentWordAnnotation,
        validateLineAnnotation: validateDocumentLineAnnotation,
      },
      {
        makeWordAnnotation: makeEnrichedWordAnnotation,
        makeWordAnnotationRuby: makeEnrichedWordAnnotationRuby,
        makeWordAnnotationRoman: makeEnrichedWordAnnotationRoman,
        makeWordAnnotationTranslation: makeEnrichedWordAnnotationTranslation,
        makeLineAnnotation: makeEnrichedLineAnnotation,
        makeLineAnnotationRoman: makeEnrichedLineAnnotationRoman,
        makeLineAnnotationRomanContentText: makeEnrichedLineAnnotationRomanContentText,
        makeLineAnnotationTranslation: makeEnrichedLineAnnotationTranslation,
        validateWordAnnotation: validateEnrichedWordAnnotation,
        validateLineAnnotation: validateEnrichedLineAnnotation,
      },
    ]) {
      const identities = [
        { language: 'JA-Latn', scheme: 'HEPBURN' },
        { language: 'ja-latn', scheme: 'kunrei' },
        { language: 'ja', scheme: 'hepburn' },
        { language: 'ja-latn', scheme: 'hepburn' },
        { language: 'ja-latn' },
        { language: 'JA-LATN', scheme: '' },
      ]
      const word = model.makeWordAnnotation({
        rubies: identities.map((identity) => model.makeWordAnnotationRuby(identity)),
        romans: identities.map((identity) => model.makeWordAnnotationRoman(identity)),
        translations: ['zh-Hans', 'ZH-HANS'].map((language) => model.makeWordAnnotationTranslation({ language, text: 'translation' })),
      })
      const line = model.makeLineAnnotation({
        romans: identities.map((identity) => {
          return model.makeLineAnnotationRoman({ ...identity, content: model.makeLineAnnotationRomanContentText('roman') })
        }),
        translations: ['zh-Hans', 'ZH-HANS'].map((language) => model.makeLineAnnotationTranslation({ language, text: 'translation' })),
      })
      deepStrictEqual(model.validateWordAnnotation(word), [
        { path: 'rubies[3]', code: 'line.word.annotation.rubies.duplicate' },
        { path: 'rubies[5]', code: 'line.word.annotation.rubies.duplicate' },
        { path: 'romans[3]', code: 'line.word.annotation.romans.duplicate' },
        { path: 'romans[5]', code: 'line.word.annotation.romans.duplicate' },
        { path: 'translations[1]', code: 'line.word.annotation.translations.language.duplicate' },
      ])
      deepStrictEqual(model.validateLineAnnotation(line), [
        { path: 'romans[3]', code: 'line.annotation.romans.duplicate' },
        { path: 'romans[5]', code: 'line.annotation.romans.duplicate' },
        { path: 'translations[1]', code: 'line.annotation.translations.language.duplicate' },
      ])
    }
  })

  it('validates annotation languages independently of scheme identifiers', () => {
    for (const language of ['ja-latn', 'ja_Latn']) {
      const identity = { language, scheme: 'custom_romanization' }
      const line = makeEnrichedLineNormal({
        time: makeTimeRange({ start: 0, end: 1000 }),
        content: makeEnrichedLineContentWords([
          makeEnrichedWordNormal({
            text: 'x',
            time: makeTimeRange({ start: 0, end: 1000 }),
            annotation: makeEnrichedWordAnnotation({
              rubies: [makeEnrichedWordAnnotationRuby({ ...identity, tokens: [makeTextToken({ text: 'shi' })] })],
              romans: [makeEnrichedWordAnnotationRoman({ ...identity, tokens: [makeTextToken({ text: 'shi' })] })],
            }),
          }),
        ]),
        annotation: makeEnrichedLineAnnotation({
          romans: [
            makeEnrichedLineAnnotationRoman({
              language,
              scheme: 'independent_romanization',
              content: makeEnrichedLineAnnotationRomanContentText('shi'),
            }),
          ],
        }),
      })
      const diagnostics = validateEnrichedLine(line, '', TimingLevel.WORD)
      deepStrictEqual(
        diagnostics.map((diagnostic) => [diagnostic.path, diagnostic.code]).sort(),
        language === 'ja-latn'
          ? []
          : [
              ['annotation.romans[0].language', 'language.tag.malformed'],
              ['content.words[0].annotation.romans[0].language', 'language.tag.malformed'],
              ['content.words[0].annotation.rubies[0].language', 'language.tag.malformed'],
            ],
      )
    }
  })
})
