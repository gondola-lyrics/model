import type { DocumentLineContent } from '@root/index'

import { create, createFileRegistry, fromBinary, toBinary } from '@bufbuild/protobuf'
import { FileDescriptorSetSchema } from '@bufbuild/protobuf/wkt'
import { deepStrictEqual } from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { describe, it } from 'node:test'

import {
  decodeDocumentLineContent,
  decodeEnrichedWordEmphasis,
  encodeDocumentLineContent,
  encodeEnrichedWordEmphasis,
} from '@root/generated/codec.gen'
import { createDocumentLineContent, createEnrichedWordEmphasis } from '@root/generated/detail.gen'
import {
  Alignment,
  DocumentWordType,
  EnrichedLyricStatus,
  TimingLevel,
  canonicalizeDocumentLyric,
  canonicalizeEnrichedLyric,
  decodeDocumentLyric,
  decodeEnrichedLyric,
  encodeDocumentLyric,
  encodeEnrichedLyric,
  makeDocumentLineBackground,
  makeDocumentLineContentText,
  makeDocumentLineInstrumental,
  makeDocumentLineNormal,
  makeDocumentLyric,
  makeEnrichedLineBackground,
  makeEnrichedLineContentText,
  makeEnrichedLineInstrumental,
  makeEnrichedLineNormal,
  makeEnrichedLyric,
  makeEnrichedWordEmphasis,
  makeTimeRange,
} from '@root/index'
import { read, write } from '@root/utils/wire'

import { cases, fromHex } from './fixtures'

/**
 * The same bytes every language's tests decode, covering presence: an explicit zero end, an empty language, a false and a true emphasis, an undeclared word type and an empty text.
 */
const STANDARD_SAMPLE = '0a090801120210002201610a0d0801120208051a0022016130000a07086322016130011200'

// The official library reads the schema from the descriptors buf builds, so it needs no generated code of its own.
const registry = createFileRegistry(fromBinary(FileDescriptorSetSchema, execFileSync('buf', ['build', '../proto', '-o', '-'])))

const official = (name: string) => {
  const schema = registry.getMessage(name)
  if (schema === undefined) {
    throw new Error(`missing ${name}`)
  }
  return schema
}

describe('protobuf', () => {
  it('preserves optional emphasis fields with the official codec', () => {
    const schema = official('lyric.enriched.WordEmphasis')
    const values = [undefined, false, true]
    for (const value of values) {
      for (const derived of values) {
        const emphasis = makeEnrichedWordEmphasis({ value, derived })
        const bytes = toBinary(schema, create(schema, emphasis))
        deepStrictEqual(write(encodeEnrichedWordEmphasis, emphasis), bytes)
        deepStrictEqual(read(createEnrichedWordEmphasis, decodeEnrichedWordEmphasis, bytes), emphasis)
      }
    }
  })

  it('preserves independent optional line alignments through canonicalization and the official codec', () => {
    const alignments: [Alignment | undefined, Alignment | undefined][] = [
      [undefined, Alignment.UNSPECIFIED],
      [Alignment.UNSPECIFIED, undefined],
      [Alignment.LEFT, Alignment.RIGHT],
      [Alignment.CENTER, Alignment.LEFT],
      [Alignment.RIGHT, Alignment.CENTER],
      [99 as Alignment, 99 as Alignment],
    ]
    for (const [alignment, backgroundAlignment] of alignments) {
      const document = canonicalizeDocumentLyric(
        makeDocumentLyric({
          timing: TimingLevel.NONE,
          lines: [
            makeDocumentLineNormal({
              alignment,
              content: makeDocumentLineContentText('main'),
              backgrounds: [makeDocumentLineBackground({ alignment: backgroundAlignment, content: makeDocumentLineContentText('background') })],
            }),
          ],
        }),
      )
      const enriched = canonicalizeEnrichedLyric(
        makeEnrichedLyric({
          timing: TimingLevel.NONE,
          status: EnrichedLyricStatus.VALID,
          lines: [
            makeEnrichedLineNormal({
              alignment,
              content: makeEnrichedLineContentText('main'),
              backgrounds: [makeEnrichedLineBackground({ alignment: backgroundAlignment, content: makeEnrichedLineContentText('background') })],
            }),
          ],
        }),
      )
      for (const { name, encode, decode, lyric } of [
        { name: 'lyric.document.Lyric', encode: encodeDocumentLyric, decode: decodeDocumentLyric, lyric: document },
        { name: 'lyric.enriched.Lyric', encode: encodeEnrichedLyric, decode: decodeEnrichedLyric, lyric: enriched },
      ]) {
        const schema = official(name)
        const bytes = encode(lyric as never)
        deepStrictEqual(bytes, toBinary(schema, create(schema, lyric as never)))
        const line = decode(bytes).lines[0]!
        const background = line.backgrounds[0]!
        deepStrictEqual([line.alignment, background.alignment], [alignment, backgroundAlignment])
        deepStrictEqual(
          [Object.hasOwn(line, 'alignment'), Object.hasOwn(background, 'alignment')],
          [alignment !== undefined, backgroundAlignment !== undefined],
        )
      }
    }
  })

  it('copies line extensions during canonicalization and preserves them with the official codec', () => {
    const time = makeTimeRange({ start: 0, end: 1000 })
    const content = { words: [], text: 'vocal' }
    const expected = [{ Case: 'upper', case: '' }, { source: 'background' }, { cue: '' }] as const
    const document = makeDocumentLyric({
      timing: TimingLevel.LINE,
      lines: [
        makeDocumentLineNormal({
          time,
          content,
          extra: { ...expected[0] },
          backgrounds: [makeDocumentLineBackground({ time, content, extra: { ...expected[1] } })],
        }),
        makeDocumentLineInstrumental({ time, extra: { ...expected[2] } }),
      ],
    })
    const enriched = makeEnrichedLyric({
      timing: TimingLevel.LINE,
      status: EnrichedLyricStatus.VALID,
      lines: [
        makeEnrichedLineNormal({
          time,
          content,
          extra: { ...expected[0] },
          backgrounds: [makeEnrichedLineBackground({ time, content, extra: { ...expected[1] } })],
        }),
        makeEnrichedLineInstrumental({ time, extra: { ...expected[2] } }),
      ],
    })
    for (const [name, input, canonicalize, encode, decode] of [
      ['lyric.document.Lyric', document, canonicalizeDocumentLyric, encodeDocumentLyric, decodeDocumentLyric],
      ['lyric.enriched.Lyric', enriched, canonicalizeEnrichedLyric, encodeEnrichedLyric, decodeEnrichedLyric],
    ] as const) {
      const canonical = canonicalize(input as never)
      for (const extra of [input.lines[0]!.extra, input.lines[0]!.backgrounds[0]!.extra, input.lines[1]!.extra]) {
        extra.changed = 'input'
      }
      const schema = official(name)
      const bytes = encode(canonical as never)
      deepStrictEqual(bytes, toBinary(schema, create(schema, canonical as never)))
      const decoded = decode(bytes)
      deepStrictEqual([decoded.lines[0]!.extra, decoded.lines[0]!.backgrounds[0]!.extra, decoded.lines[1]!.extra], expected)
    }
  })

  for (const { name, encode, decode, build } of cases) {
    it(`writes the bytes the official library writes for ${name}`, () => {
      const schema = official(name)
      const value = build() as never
      deepStrictEqual(encode(value), toBinary(schema, create(schema, value)))
    })

    it(`reads what the official library writes for ${name}`, () => {
      const schema = official(name)
      const value = build() as never
      deepStrictEqual(decode(toBinary(schema, create(schema, value))), value)
    })
  }

  it('keeps presence in the standard sample', () => {
    const bytes = fromHex(STANDARD_SAMPLE)
    const expected: DocumentLineContent = {
      words: [
        { type: DocumentWordType.NORMAL, time: { start: 0, end: 0 }, text: 'a' },
        { type: DocumentWordType.NORMAL, time: { start: 5 }, language: '', text: 'a', emphasis: false },
        { type: 99 as DocumentWordType, text: 'a', emphasis: true },
      ],
      text: '',
    }
    const schema = official('lyric.document.LineContent')

    deepStrictEqual(read(createDocumentLineContent, decodeDocumentLineContent, bytes), expected)
    deepStrictEqual(write(encodeDocumentLineContent, expected), bytes)
    deepStrictEqual(toBinary(schema, create(schema, expected as never)), bytes)
  })
})
