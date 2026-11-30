import type { Diagnostic, LineRomanView } from '@root/common'
import type { MakeInit } from '@root/utils'
import type { TextToken, TimeRange } from '@root/generated/common/index.gen'
import type {
  Line,
  LineAnnotation,
  LineAnnotationRoman,
  LineAnnotationRomanContent,
  LineAnnotationTranslation,
  LineBackground,
  LineContent,
  Word,
  WordAnnotationRoman,
} from '@root/generated/document/index.gen'

import { DiagnosticCode, canonicalizeTextToken, validatePart, validateTextToken, validateTimeRange } from '@root/common'
import { validateLanguageTag, validateLanguageTags } from '@root/common/tag'
import { Alignment, PartType, TimingLevel } from '@root/generated/common/index.gen'
import {
  fieldsCommonPart,
  fieldsCommonTextToken,
  fieldsDocumentLineAnnotation,
  fieldsDocumentLineAnnotationRoman,
  fieldsDocumentLineAnnotationRomanContent,
  fieldsDocumentLineAnnotationTranslation,
  fieldsDocumentLineBackground,
  fieldsDocumentLineContent,
  fieldsDocumentWord,
  createDocumentLine,
  createDocumentLineAnnotation,
  createDocumentLineAnnotationRoman,
  createDocumentLineAnnotationRomanContent,
  createDocumentLineAnnotationTranslation,
  createDocumentLineBackground,
  createDocumentLineContent,
} from '@root/generated/detail.gen'
import { LineType, WordType } from '@root/generated/document/index.gen'
import {
  byStartTime,
  canonicalizeField,
  canonicalizeList,
  childPath,
  copyScalarMessage,
  unsetIfDefault,
  findDefaultEntries,
  findDuplicateIndices,
  findUnorderedStartTimeIndices,
  getAnnotationVariantKey,
  isTimeRangeOrdered,
  isTimeRangeUncovered,
  isUnresolved,
  lowerNonEmptyTag,
  lowercaseAscii,
  assignDefinedFields,
} from '@root/utils'

import {
  canonicalizeDocumentWord,
  getDocumentWordAnnotationItemText,
  collectDocumentWordLanguages,
  getDocumentWordsText,
  validateDocumentWords,
} from './word'

/**
 * Checks that exactly one non-empty content form is present and validates its words.
 *
 * NONE and LINE require whole-line text; an unresolved line kind may omit content when required is false.
 * Paths are relative to this content unless its location is supplied.
 */
export const validateDocumentLineContent = (
  content: LineContent | undefined,
  time: TimeRange | undefined,
  path = '',
  timing = TimingLevel.UNSPECIFIED,
  required = true,
): Diagnostic[] => {
  const diagnostics: Diagnostic[] = []
  const hasWords = content !== undefined && content.words.length > 0
  const hasText = content?.text !== undefined
  if (required && !hasWords && !hasText) {
    diagnostics.push({ path, code: DiagnosticCode.LineContentMissing })
  } else if (hasWords && hasText) {
    diagnostics.push({ path, code: DiagnosticCode.LineContentAmbiguous })
  }
  // Empty text still counts as present for exclusivity.
  if (content?.text === '') {
    diagnostics.push({ path: childPath(path, 'text'), code: DiagnosticCode.LineContentTextEmpty })
  }
  if (hasWords && timing === TimingLevel.NONE) {
    diagnostics.push({ path: childPath(path, 'words'), code: DiagnosticCode.LyricTimingNoneWords })
  } else if (hasWords && timing === TimingLevel.LINE) {
    diagnostics.push({ path: childPath(path, 'words'), code: DiagnosticCode.LyricTimingLineWords })
  }
  diagnostics.push(...validateDocumentWords(content?.words ?? [], time, childPath(path, 'words'), timing))
  return diagnostics
}

/**
 * Returns plain text when present, otherwise joins the content's words.
 */
export const getDocumentLineContentText = (content: LineContent | undefined): string => {
  return content?.text ?? getDocumentWordsText(content?.words ?? [])
}

/**
 * Returns a new range spanning the line and its backgrounds without changing their stored ranges or order.
 *
 * Missing ranges are ignored; no ranges yields undefined, and any unknown end leaves the result open.
 * Bounds are aggregated without validation or inference from words and annotations.
 */
export const getDocumentLineTime = (line: Line): TimeRange | undefined => {
  let time: TimeRange | undefined
  for (const item of [line, ...line.backgrounds]) {
    const range = item.time
    if (range === undefined) {
      continue
    }
    if (time === undefined) {
      time = { ...range }
      continue
    }
    time.start = Math.min(time.start, range.start)
    time.end = time.end === undefined || range.end === undefined ? undefined : Math.max(time.end, range.end)
  }
  return time
}

/**
 * Checks for a non-empty words list without inferring the lyric's timing level.
 */
export const hasDocumentLineWords = (line: { content?: LineContent | undefined }): boolean => {
  return (line.content?.words.length ?? 0) > 0
}

/**
 * Returns distinct lowercase line languages, using normal-word languages when the line declares none.
 */
export const resolveDocumentLineLanguages = (line: { languages: string[]; content?: LineContent | undefined }): string[] => {
  if (line.languages.length === 0) {
    return collectDocumentWordLanguages(line.content?.words ?? [])
  }
  return [...new Set(line.languages.map((tag) => lowerNonEmptyTag(tag)).filter((tag) => tag !== undefined))]
}

/**
 * Creates annotations explicitly attached to a whole line.
 */
export const makeDocumentLineAnnotation = (init?: MakeInit<LineAnnotation>): LineAnnotation => {
  return assignDefinedFields(createDocumentLineAnnotation(), init)
}

/**
 * Creates roman content from source fragments without adding whole-line text.
 */
export const makeDocumentLineAnnotationRomanContentTokens = (tokens: TextToken[]): LineAnnotationRomanContent => {
  return assignDefinedFields(createDocumentLineAnnotationRomanContent(), { tokens })
}

/**
 * Creates whole-line roman text without fragment timing.
 */
export const makeDocumentLineAnnotationRomanContentText = (text: string): LineAnnotationRomanContent => {
  return assignDefinedFields(createDocumentLineAnnotationRomanContent(), { text })
}

/**
 * Checks exclusive content, non-empty text, a token timing anchor, and containment in a declared annotation range.
 *
 * Explicit token times are independent of the original line when the annotation has no declared range.
 */
export const validateDocumentLineAnnotationRomanContent = (
  content: LineAnnotationRomanContent | undefined,
  path = '',
  time?: TimeRange,
): Diagnostic[] => {
  const diagnostics: Diagnostic[] = []
  const tokens = content?.tokens ?? []
  const hasTokens = tokens.length > 0
  const hasText = content?.text !== undefined
  if (!hasTokens && !hasText) {
    diagnostics.push({ path, code: DiagnosticCode.LineAnnotationRomanContentMissing })
  } else if (hasTokens && hasText) {
    diagnostics.push({ path, code: DiagnosticCode.LineAnnotationRomanContentAmbiguous })
  }
  if (content?.text === '') {
    diagnostics.push({ path: childPath(path, 'text'), code: DiagnosticCode.LineAnnotationRomanContentTextEmpty })
  }
  if (hasTokens && !tokens.some((token) => token.time !== undefined)) {
    diagnostics.push({ path: childPath(path, 'tokens'), code: DiagnosticCode.LineAnnotationRomanContentTokensTimeMissing })
  }
  tokens.forEach((token, i) => {
    const tokenPath = childPath(path, `tokens[${i}]`)
    if (token.text === '') {
      diagnostics.push({ path: childPath(tokenPath, 'text'), code: DiagnosticCode.LineAnnotationRomanTokenTextEmpty })
    }
    diagnostics.push(...validateTextToken(token, tokenPath))
    if (isTimeRangeUncovered(token.time, time)) {
      diagnostics.push({ path: childPath(tokenPath, 'time'), code: DiagnosticCode.LineAnnotationRomanTimeUncovered })
    }
  })
  return diagnostics
}

/**
 * Checks the language and required roman content, permitting a declared range only for fragments.
 *
 * Paths are relative to this romanization unless its location is supplied.
 */
export const validateDocumentLineAnnotationRoman = (roman: LineAnnotationRoman, path = ''): Diagnostic[] => {
  const hasText = roman.content?.text !== undefined
  const diagnostics = validateDocumentLineAnnotationRomanContent(roman.content, childPath(path, 'content'), hasText ? undefined : roman.time)
  diagnostics.push(...validateLanguageTag(roman.language, childPath(path, 'language')))
  if (roman.time !== undefined) {
    if (hasText) {
      diagnostics.push({ path: childPath(path, 'time'), code: DiagnosticCode.LineAnnotationRomanTimeUnexpected })
    } else {
      diagnostics.push(...validateTimeRange(roman.time, childPath(path, 'time')))
    }
  }
  return diagnostics
}

/**
 * Checks romanizations and translations, including their languages, list entries, and variant uniqueness.
 *
 * Paths are relative to this annotation unless its location is supplied.
 */
export const validateDocumentLineAnnotation = (annotation: LineAnnotation, path = ''): Diagnostic[] => {
  const diagnostics: Diagnostic[] = []
  findDuplicateIndices(annotation.romans, getAnnotationVariantKey).forEach((i) => {
    diagnostics.push({ path: childPath(path, `romans[${i}]`), code: DiagnosticCode.LineAnnotationRomansDuplicate })
  })
  findDuplicateIndices(annotation.translations, (item) => lowerNonEmptyTag(item.language) ?? '').forEach((i) => {
    diagnostics.push({ path: childPath(path, `translations[${i}]`), code: DiagnosticCode.LineAnnotationTranslationsLanguageDuplicate })
  })
  annotation.romans.forEach((roman, i) => {
    diagnostics.push(...validateDocumentLineAnnotationRoman(roman, childPath(path, `romans[${i}]`)))
  })
  annotation.translations.forEach((translation, i) => {
    diagnostics.push(...validateLanguageTag(translation.language, childPath(path, `translations[${i}].language`)))
  })
  findDefaultEntries(
    fieldsDocumentLineAnnotation,
    annotation,
    diagnostics.map((diagnostic) => diagnostic.path),
    path,
  ).forEach((entryPath) => {
    diagnostics.push({ path: entryPath, code: DiagnosticCode.LyricListEntryEmpty })
  })
  return diagnostics
}

const validateRomanPlacement = (annotation: LineAnnotation, content: LineContent | undefined, path: string): Diagnostic[] => {
  const wordKeys = new Set<string>()
  for (const word of content?.words ?? []) {
    if (word.type === WordType.SPACE) {
      continue
    }
    for (const roman of word.annotation?.romans ?? []) {
      wordKeys.add(getAnnotationVariantKey(roman))
    }
  }
  const diagnostics: Diagnostic[] = []
  annotation.romans.forEach((roman, i) => {
    if (wordKeys.has(getAnnotationVariantKey(roman))) {
      diagnostics.push({ path: childPath(path, `romans[${i}]`), code: DiagnosticCode.LineAnnotationRomansConflict })
    }
  })
  return diagnostics
}

/**
 * Creates a whole-line romanization without normalizing its language or scheme.
 */
export const makeDocumentLineAnnotationRoman = (init?: MakeInit<LineAnnotationRoman>): LineAnnotationRoman => {
  return assignDefinedFields(createDocumentLineAnnotationRoman(), init)
}

/**
 * Creates a translation of a whole line.
 */
export const makeDocumentLineAnnotationTranslation = (init?: MakeInit<LineAnnotationTranslation>): LineAnnotationTranslation => {
  return assignDefinedFields(createDocumentLineAnnotationTranslation(), init)
}

/**
 * Copies roman content, preserving fragment order, whitespace, and explicit timing.
 */
export const canonicalizeDocumentLineAnnotationRomanContent = (content: LineAnnotationRomanContent): LineAnnotationRomanContent => {
  return {
    ...content,
    tokens: canonicalizeList(fieldsCommonTextToken, content.tokens, canonicalizeTextToken),
  }
}

/**
 * Lowercases language and scheme and copies roman content and timing without inferring missing boundaries.
 */
export const canonicalizeDocumentLineAnnotationRoman = (roman: LineAnnotationRoman): LineAnnotationRoman => {
  return {
    ...roman,
    language: lowerNonEmptyTag(roman.language),
    scheme: lowerNonEmptyTag(roman.scheme),
    time: copyScalarMessage(roman.time),
    content: canonicalizeField(fieldsDocumentLineAnnotationRomanContent, roman.content, canonicalizeDocumentLineAnnotationRomanContent),
  }
}

/**
 * Returns whole-line text or joins source fragments without adding separators.
 */
export const getDocumentLineAnnotationRomanText = (roman: LineAnnotationRoman): string => {
  return roman.content?.text ?? (roman.content?.tokens ?? []).map((token) => token.text).join('')
}

/**
 * Whole-line text follows its owning line or background, ignoring any forbidden annotation time.
 * Fragment content uses the annotation's declared time when present, otherwise the owner's time.
 */
export const resolveDocumentLineAnnotationRomanTime = (roman: LineAnnotationRoman, line: { time?: TimeRange | undefined }): TimeRange | undefined => {
  return roman.content?.text !== undefined ? line.time : (roman.time ?? line.time)
}

/**
 * Uses the entire explicit token time, otherwise the romanization's effective time for its content form.
 */
export const resolveDocumentLineAnnotationRomanTokenTime = (
  token: TextToken,
  roman: LineAnnotationRoman,
  line: { time?: TimeRange | undefined },
): TimeRange | undefined => {
  return token.time ?? resolveDocumentLineAnnotationRomanTime(roman, line)
}

/**
 * Lowercases the translation's language tag.
 */
export const canonicalizeDocumentLineAnnotationTranslation = (translation: LineAnnotationTranslation): LineAnnotationTranslation => {
  return { ...translation, language: lowerNonEmptyTag(translation.language) }
}

/**
 * Canonicalizes line annotations and drops all-default entries.
 */
export const canonicalizeDocumentLineAnnotation = (annotation: LineAnnotation): LineAnnotation => {
  return {
    ...annotation,
    romans: canonicalizeList(fieldsDocumentLineAnnotationRoman, annotation.romans, canonicalizeDocumentLineAnnotationRoman),
    translations: canonicalizeList(fieldsDocumentLineAnnotationTranslation, annotation.translations, canonicalizeDocumentLineAnnotationTranslation),
  }
}

/**
 * Aggregates word romanizations into display views by language and scheme in first-appearance order.
 *
 * Words without a matching romanization are skipped; separators collapse to one U+0020.
 * Source timing and token boundaries remain on the original annotations.
 */
export const deriveDocumentLineRomanViews = (content: LineContent | undefined): LineRomanView[] => {
  const words = content?.words ?? []
  const variants = new Map<string, WordAnnotationRoman>()
  for (const word of words) {
    for (const roman of word.annotation?.romans ?? []) {
      variants.set(getAnnotationVariantKey(roman), roman)
    }
  }
  const views: LineRomanView[] = []
  for (const [key, variant] of variants) {
    let joined = ''
    let spaced = false
    for (const word of words) {
      if (word.type === WordType.SPACE) {
        spaced = true
        continue
      }
      const roman = word.annotation?.romans.find((item) => getAnnotationVariantKey(item) === key)
      const text = roman ? getDocumentWordAnnotationItemText(roman) : ''
      if (text !== '') {
        joined += joined !== '' && spaced ? ` ${text}` : text
        spaced = false
      }
    }
    if (joined !== '') {
      views.push({
        language: lowerNonEmptyTag(variant.language),
        scheme: lowerNonEmptyTag(variant.scheme),
        text: joined,
      })
    }
  }
  return views
}

/**
 * Creates content from ordered words.
 */
export const makeDocumentLineContentWords = (words: Word[]): LineContent => {
  return assignDefinedFields(createDocumentLineContent(), { words })
}

/**
 * Creates content from whole-line text.
 */
export const makeDocumentLineContentText = (text: string): LineContent => {
  return assignDefinedFields(createDocumentLineContent(), { text })
}

/**
 * Canonicalizes words and preserves plain text.
 */
export const canonicalizeDocumentLineContent = (content: LineContent): LineContent => {
  return { ...content, words: canonicalizeList(fieldsDocumentWord, content.words, canonicalizeDocumentWord) }
}

/**
 * Creates a normal line with a fixed LINE_TYPE_NORMAL discriminator.
 */
export const makeDocumentLineNormal = (init?: Omit<MakeInit<Line>, 'type'>): Line => {
  return assignDefinedFields(createDocumentLine(), {
    id: init?.id,
    type: LineType.NORMAL,
    time: init?.time,
    part: init?.part,
    agentIds: init?.agentIds,
    languages: init?.languages,
    backgrounds: init?.backgrounds,
    content: init?.content,
    annotation: init?.annotation,
    alignment: init?.alignment,
    extra: init?.extra,
  })
}

/**
 * Creates an instrumental line with only id, time, part, and extension attributes.
 *
 * A present part identifies a source declaration; an absent part identifies a derived interval.
 */
export const makeDocumentLineInstrumental = (init?: Pick<MakeInit<Line>, 'id' | 'time' | 'part' | 'extra'>): Line => {
  return assignDefinedFields(createDocumentLine(), {
    id: init?.id,
    time: init?.time,
    part: init?.part,
    type: LineType.INSTRUMENTAL,
    extra: init?.extra,
  })
}

/**
 * Creates background vocals attached to a normal line.
 */
export const makeDocumentLineBackground = (init?: MakeInit<LineBackground>): LineBackground => {
  return assignDefinedFields(createDocumentLineBackground(), init)
}

/**
 * Checks the line kind, permitted fields, timing, annotations, backgrounds, and extension keys.
 *
 * Unresolved kinds may omit content; supplied timing determines the line's own requirements.
 * Paths are relative to this line unless its location is supplied.
 */
export const validateDocumentLine = (line: Line, path = '', timing = TimingLevel.UNSPECIFIED): Diagnostic[] => {
  const diagnostics: Diagnostic[] = []
  const instrumental = line.type === LineType.INSTRUMENTAL

  if (isUnresolved(LineType, line.type)) {
    diagnostics.push({ path: childPath(path, 'type'), code: DiagnosticCode.LineTypeUnspecified })
  }
  if (instrumental && timing === TimingLevel.NONE) {
    diagnostics.push({ path: childPath(path, 'type'), code: DiagnosticCode.LyricTimingNoneInstrumental })
  }
  // An instrumental line is the stretch its range marks out, so it is nothing without a range, and nothing with one that never ends or one that ends where it starts.
  // NONE forbids instrumental lines without requiring a range on top.
  const needsRange = instrumental && timing !== TimingLevel.NONE
  if (line.time) {
    if (timing === TimingLevel.NONE) {
      diagnostics.push({ path: childPath(path, 'time'), code: DiagnosticCode.LyricTimingNonePresent })
    }
    diagnostics.push(...validateTimeRange(line.time, childPath(path, 'time')))
    if (needsRange && line.time.end === undefined) {
      diagnostics.push({ path: childPath(path, 'time.end'), code: DiagnosticCode.LineTimeEndMissing })
    }
    // Only a range running the right way makes its bounds worth comparing, so a range already reported for its own numbers is left alone here.
    if (needsRange && isTimeRangeOrdered(line.time) && line.time.end === line.time.start) {
      diagnostics.push({ path: childPath(path, 'time'), code: DiagnosticCode.LineTimeEmpty })
    }
  } else if (needsRange) {
    diagnostics.push({ path: childPath(path, 'time'), code: DiagnosticCode.LineTimeMissing })
  }
  if (line.type === LineType.NORMAL && (timing === TimingLevel.LINE || timing === TimingLevel.WORD) && line.time === undefined) {
    diagnostics.push({ path: childPath(path, 'time'), code: DiagnosticCode.LyricTimingLineTimeMissing })
  }
  if (line.part) {
    diagnostics.push(...validatePart(line.part, childPath(path, 'part')))
    if (line.part.type === PartType.INTERLUDE && line.type === LineType.NORMAL) {
      diagnostics.push({ path: childPath(path, 'part.type'), code: DiagnosticCode.LinePartInterludeNotInstrumental })
    }
  }
  // An instrumental line carries no singing, so every field describing one is not allowed, and a forbidden field is never descended into.
  if (instrumental && line.agentIds.length > 0) {
    diagnostics.push({ path: childPath(path, 'agentIds'), code: DiagnosticCode.LineAgentIdsUnexpected })
  }
  if (!instrumental) {
    line.agentIds.forEach((id, i) => {
      if (id === '') {
        diagnostics.push({ path: childPath(path, `agentIds[${i}]`), code: DiagnosticCode.LyricListEntryEmpty })
      }
    })
  }
  if (instrumental && line.languages.length > 0) {
    diagnostics.push({ path: childPath(path, 'languages'), code: DiagnosticCode.LineLanguagesUnexpected })
  } else if (!instrumental) {
    diagnostics.push(...validateLanguageTags(line.languages, childPath(path, 'languages')))
    findDuplicateIndices(line.languages, (tag) => lowerNonEmptyTag(tag) ?? '').forEach((i) => {
      diagnostics.push({ path: childPath(path, `languages[${i}]`), code: DiagnosticCode.LineLanguagesDuplicate })
    })
  }
  // Content belongs to a sung line, so an instrumental one may carry none, while an unresolved kind is asked for none and forbidden none.
  if (instrumental) {
    if (line.content) {
      diagnostics.push({ path: childPath(path, 'content'), code: DiagnosticCode.LineContentUnexpected })
    }
  } else {
    diagnostics.push(...validateDocumentLineContent(line.content, line.time, childPath(path, 'content'), timing, line.type === LineType.NORMAL))
  }
  if (instrumental && line.annotation !== undefined) {
    diagnostics.push({ path: childPath(path, 'annotation'), code: DiagnosticCode.LineAnnotationUnexpected })
  } else if (line.annotation) {
    diagnostics.push(...validateDocumentLineAnnotation(line.annotation, childPath(path, 'annotation')))
    diagnostics.push(...validateRomanPlacement(line.annotation, line.content, childPath(path, 'annotation')))
  }
  if (instrumental && line.backgrounds.length > 0) {
    diagnostics.push({ path: childPath(path, 'backgrounds'), code: DiagnosticCode.LineBackgroundsUnexpected })
  } else {
    // The schema declares the list ordered, so an entry starting before the one it follows is out of place.
    findUnorderedStartTimeIndices(line.backgrounds, (background) => background.time).forEach((i) => {
      diagnostics.push({ path: childPath(path, `backgrounds[${i}]`), code: DiagnosticCode.LineBackgroundsUnordered })
    })
    line.backgrounds.forEach((background, i) => {
      const backgroundPath = childPath(path, `backgrounds[${i}]`)
      diagnostics.push(...validateDocumentLineBackground(background, backgroundPath, timing))
    })
  }
  if (instrumental && line.alignment !== undefined && !isUnresolved(Alignment, line.alignment)) {
    diagnostics.push({ path: childPath(path, 'alignment'), code: DiagnosticCode.LineAlignmentUnexpected })
  }
  if (Object.hasOwn(line.extra, '')) {
    diagnostics.push({ path: childPath(path, 'extra'), code: DiagnosticCode.LineExtraKeyEmpty })
  }
  return diagnostics
}

/**
 * Checks background content, timing, languages, annotations, and extension keys.
 *
 * Background order and agent references are checked by the enclosing line and lyric.
 * Paths are relative to this background unless its location is supplied.
 */
export const validateDocumentLineBackground = (background: LineBackground, path = '', timing = TimingLevel.UNSPECIFIED): Diagnostic[] => {
  const diagnostics: Diagnostic[] = []
  if (background.time) {
    if (timing === TimingLevel.NONE) {
      diagnostics.push({ path: childPath(path, 'time'), code: DiagnosticCode.LyricTimingNonePresent })
    }
    diagnostics.push(...validateTimeRange(background.time, childPath(path, 'time')))
  } else if (timing === TimingLevel.LINE || timing === TimingLevel.WORD) {
    diagnostics.push({ path: childPath(path, 'time'), code: DiagnosticCode.LyricTimingLineTimeMissing })
  }
  background.agentIds.forEach((id, i) => {
    if (id === '') {
      diagnostics.push({ path: childPath(path, `agentIds[${i}]`), code: DiagnosticCode.LyricListEntryEmpty })
    }
  })
  diagnostics.push(...validateLanguageTags(background.languages, childPath(path, 'languages')))
  findDuplicateIndices(background.languages, (tag) => lowerNonEmptyTag(tag) ?? '').forEach((i) => {
    diagnostics.push({ path: childPath(path, `languages[${i}]`), code: DiagnosticCode.LineLanguagesDuplicate })
  })
  diagnostics.push(...validateDocumentLineContent(background.content, background.time, childPath(path, 'content'), timing))
  if (background.annotation) {
    diagnostics.push(...validateDocumentLineAnnotation(background.annotation, childPath(path, 'annotation')))
    diagnostics.push(...validateRomanPlacement(background.annotation, background.content, childPath(path, 'annotation')))
  }
  if (Object.hasOwn(background.extra, '')) {
    diagnostics.push({ path: childPath(path, 'extra'), code: DiagnosticCode.LineExtraKeyEmpty })
  }
  return diagnostics
}

/**
 * Returns a copy with backgrounds stably ordered by start time.
 */
export const orderDocumentLineBackgrounds = (line: Line): Line => {
  return { ...line, backgrounds: [...line.backgrounds].sort(byStartTime((background) => background.time)) }
}

/**
 * Normalizes languages and annotations, removes empty references, canonicalizes content, and copies extension attributes unchanged.
 */
export const canonicalizeDocumentLineBackground = (background: LineBackground): LineBackground => {
  return {
    ...background,
    time: copyScalarMessage(background.time),
    agentIds: background.agentIds.filter((id) => id !== ''),
    languages: [...new Set(background.languages.map((tag) => lowercaseAscii(tag)).filter((tag) => tag !== ''))],
    content: canonicalizeField(fieldsDocumentLineContent, background.content, canonicalizeDocumentLineContent),
    annotation: canonicalizeField(fieldsDocumentLineAnnotation, background.annotation, canonicalizeDocumentLineAnnotation),
    extra: { ...background.extra },
  }
}

/**
 * Canonicalizes line fields and orders backgrounds, dropping all-default submessages and copying extension attributes unchanged.
 */
export const canonicalizeDocumentLine = (line: Line): Line => {
  return {
    ...line,
    time: copyScalarMessage(line.time),
    part: unsetIfDefault(fieldsCommonPart, copyScalarMessage(line.part)),
    agentIds: line.agentIds.filter((id) => id !== ''),
    languages: [...new Set(line.languages.map((tag) => lowercaseAscii(tag)).filter((tag) => tag !== ''))],
    backgrounds: canonicalizeList(fieldsDocumentLineBackground, line.backgrounds, canonicalizeDocumentLineBackground).sort(
      byStartTime((background) => background.time),
    ),
    content: canonicalizeField(fieldsDocumentLineContent, line.content, canonicalizeDocumentLineContent),
    annotation: canonicalizeField(fieldsDocumentLineAnnotation, line.annotation, canonicalizeDocumentLineAnnotation),
    extra: { ...line.extra },
  }
}
