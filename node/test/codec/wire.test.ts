import { deepStrictEqual, ok, throws } from 'node:assert/strict'
import { describe, it } from 'node:test'

import { decodeDocumentLineContent } from '@root/generated/codec.gen'
import { createDocumentLineContent } from '@root/generated/detail.gen'
import { EnrichedLyricStatus, decodeEnrichedLyric, encodeEnrichedLyric, makeEnrichedLineNormal, makeEnrichedLyric, makeTimeRange } from '@root/index'
import { read } from '@root/utils/wire'

import { cases, fromHex } from './fixtures'

describe('protobuf', () => {
  // Expected results follow the official Go library.
  it('rejects malformed bytes', () => {
    const malformed = {
      'a tag with nothing behind it': '0a',
      'a length past the end': '0a05',
      'a length past the end of the nested range': '32020a7f',
      'field number 0': '00',
      'wire type 7': '0f',
      'a tag past 32 bits': '8880808010',
      'a varint past 64 bits': '08ffffffffffffffffff02',
      'malformed UTF-8': '1201ff',
      'a stray end group': '0c',
      'a mismatched end group': 'a306ac06',
      'an unterminated group': 'a306',
      'groups nested past the limit': 'a306'.repeat(10002) + 'a406'.repeat(10002),
    }
    for (const [why, hex] of Object.entries(malformed)) {
      throws(() => decodeEnrichedLyric(fromHex(hex)), why)
    }
  })

  // The second column is what the first re-encodes to, so what was kept and what was dropped both show.
  it('follows the wire rules on bytes no encoder here would write', () => {
    const accepted = {
      'skips a known number with the wrong wire type': ['1001', ''],
      'skips a length-delimited field the schema does not define': ['a2060161', ''],
      'skips a group the schema does not define': ['a3060801a406', ''],
      'accepts groups nested up to the limit': ['a306'.repeat(10001) + 'a406'.repeat(10001), ''],
      'reads a tag padded past five bytes': ['9280808080000161', '120161'],
      'lets a later scalar win': ['120161120162', '120162'],
      'merges a repeated submessage': ['3202100232021807', '320410021807'],
      'reads a missing map value as empty': ['52030a0161', '52050a01611200'],
      'reads a missing map key as empty': ['5203120161', '52050a00120161'],
      'lets a later map entry win': ['52060a0161120162' + '52060a0161120163', '52060a0161120163'],
      'keeps a negative enum': ['28ffffffffffffffffff01', '28ffffffffffffffffff01'],
      'reads an overlong zero as the default': ['2880808080808080808000', ''],
      'keeps the low 32 bits of a uint32': ['320618ffffffff7f', '320618ffffffff0f'],
      'keeps a leading BOM': ['1203efbbbf', '1203efbbbf'],
    }
    for (const [why, [input, output]] of Object.entries(accepted)) {
      deepStrictEqual(Buffer.from(encodeEnrichedLyric(decodeEnrichedLyric(fromHex(input!)))).toString('hex'), output, why)
    }
    deepStrictEqual(
      read(createDocumentLineContent, decodeDocumentLineContent, fromHex('0a03308001')).words[0]?.emphasis,
      true,
      'any set bit makes a bool true',
    )
  })

  it('rejects a number outside the field range', () => {
    const lyric = makeEnrichedLyric({
      format: '',
      status: EnrichedLyricStatus.VALID,
      lines: [makeEnrichedLineNormal({ time: makeTimeRange({ start: -1 }) })],
    })
    throws(() => encodeEnrichedLyric(lyric))
  })

  // Whatever decode accepts has to survive encoding unchanged, or a lyric read from foreign bytes could not be saved again.
  it('round trips whatever it accepts from mutated bytes', () => {
    let state = 0x2545f491
    const random = (bound: number): number => {
      state ^= state << 13
      state ^= state >>> 17
      state ^= state << 5
      return (state >>> 0) % bound
    }
    for (const { encode, decode, build } of cases) {
      const valid = encode(build() as never)
      for (let n = 0; n < 2000; n++) {
        const bytes = valid.slice()
        for (let k = random(3); k >= 0; k--) {
          bytes[random(bytes.length)] = random(256)
        }
        let decoded
        try {
          decoded = decode(bytes)
        } catch (error) {
          // Only the reader's own errors and the decoder's verdict on UTF-8 reject the bytes, so any other error is a crash.
          ok(
            error instanceof Error && (error.constructor === Error || (error as NodeJS.ErrnoException).code === 'ERR_ENCODING_INVALID_ENCODED_DATA'),
            String(error),
          )
          continue
        }
        deepStrictEqual(decode(encode(decoded as never)), decoded)
      }
    }
  })
})
