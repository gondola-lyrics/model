#pragma once

#include <string>
#include <string_view>

namespace gondola::lyrics::model::common {
	/**
	 * Identifies a semantic violation through the shared string returned by toString().
	 */
	enum class DiagnosticCode {
		kAgentIdEmpty,
		kAgentNamesLanguageDuplicate,
		kAgentRawMissing,
		kAgentTypeUnspecified,
		kLanguageTagMalformed,
		kLyricListEntryEmpty,
		kMetaAlbumsLanguageDuplicate,
		kMetaCreditRawMissing,
		kMetaCreditRoleUnspecified,
		kMetaDurationOverflow,
		kMetaIsrcsMalformed,
		kMetaReferenceIdsEmpty,
		kMetaReferencePlatformEmpty,
		kMetaReferencesPlatformDuplicate,
		kMetaTitlesLanguageDuplicate,
		kPartRawMissing,
		kPartTypeUnspecified,
		kTextTextEmpty,
		kTextTokenExtraKeyEmpty,
		kTimeRangeEndBeforeStart,
		kTimeRangeEndOverflow,
		kTimeRangeStartOverflow,
		kLanguageUsageTagEmpty,
		kLineAgentIdsUnexpected,
		kLineAlignmentUnexpected,
		kLineAnnotationRomanContentAmbiguous,
		kLineAnnotationRomanContentMissing,
		kLineAnnotationRomanContentTextEmpty,
		kLineAnnotationRomanContentTokensTimeMissing,
		kLineAnnotationRomansConflict,
		kLineAnnotationRomansDuplicate,
		kLineAnnotationRomanTimeUncovered,
		kLineAnnotationRomanTimeUnexpected,
		kLineAnnotationRomanTokenTextEmpty,
		kLineAnnotationTranslationsLanguageDuplicate,
		kLineAnnotationUnexpected,
		/**
		 * Deprecated: background time ranges are independent of the parent line's range.
		 */
		kLineBackgroundsTimeUncovered,
		kLineBackgroundsUnexpected,
		kLineBackgroundsUnordered,
		kLineContentAmbiguous,
		kLineContentMissing,
		kLineContentTextEmpty,
		kLineContentUnexpected,
		kLineExtraKeyEmpty,
		kLineLanguagesDuplicate,
		kLineLanguagesUnexpected,
		kLinePartInterludeNotInstrumental,
		kLineTimeEmpty,
		kLineTimeEndMissing,
		kLineTimeMissing,
		kLineTypeUnspecified,
		kLineWordAnnotationRomansDuplicate,
		kLineWordAnnotationRubiesDuplicate,
		kLineWordAnnotationTimeUncovered,
		kLineWordAnnotationTranslationsLanguageDuplicate,
		kLineWordAnnotationUnexpected,
		kLineWordEmphasisUnexpected,
		kLineWordEmphasisValueMissing,
		kLineWordLanguageUnexpected,
		kLineWordTimeMissing,
		kLineWordTimeUncovered,
		kLineWordTimeUnexpected,
		kLyricAgentIdDuplicate,
		kLyricLanguageUsagesMismatch,
		kLyricLanguageUsagesTagDuplicate,
		kLyricLineAgentDangling,
		kLyricLineIdDuplicate,
		kLyricLinesUnordered,
		kLyricLineTimeEndMissing,
		kLyricPartIdReused,
		kLyricPartInterludeTrailing,
		kLyricPartMismatch,
		kLyricStatusUnspecified,
		kLyricTimingLineTimeMissing,
		kLyricTimingLineWords,
		kLyricTimingNoneInstrumental,
		kLyricTimingNonePresent,
		kLyricTimingNoneWords,
		kLyricTimingUnspecified,
		kLyricTimingWordMissing,
		kLyricVersionMalformed,
		kWordTextEmpty,
		kWordTextNotSeparator,
		kWordTextSeparator,
		kWordTypeUnspecified,
	};

	/**
	 * Identifies a model violation relative to the input or the caller's path prefix.
	 *
	 * Paths use dot-separated fields and zero-based bracket indices; an empty path identifies the input itself.
	 * Field names follow the shared camelCase convention, such as agentIds and languageUsages, rather than C++ member spelling.
	 */
	struct Diagnostic {
		std::string    path;
		DiagnosticCode code;
	};

	/**
	 * Returns the diagnostic identifier shared by the bindings.
	 *
	 * The view refers to static storage; an unrecognized enum value returns an empty view.
	 */
	[[nodiscard]] std::string_view toString(DiagnosticCode code) noexcept;
} // namespace gondola::lyrics::model::common
