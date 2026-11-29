#include "../test.hpp"
#include "suite.hpp"

namespace gondola::lyrics::model::test::validation {
	namespace {
		template <typename Lyric>
		void metadataDiagnosticsFor() {
			auto         lyric = lyricWithTiming<Lyric>(common::TimingLevel::kNone);
			common::Meta meta;
			meta.titles     = {common::makeText("en_US", "Song")};
			meta.references = {common::makeMetaReference("catalog", {""})};
			expectDiagnostics(common::validateMeta(meta),
				{
					{"titles[0].language", "language.tag.malformed"},
					{"references[0].ids[0]", "lyric.list.entry.empty"},
				});
			lyric.meta = meta;
			expectDiagnostics(validateLyric(lyric),
				{
					{"meta.titles[0].language", "language.tag.malformed"},
					{"meta.references[0].ids[0]", "lyric.list.entry.empty"},
				});
		}

		void metadataDiagnostics() {
			metadataDiagnosticsFor<document::Lyric>();
			metadataDiagnosticsFor<enriched::Lyric>();
		}

		void nonAsciiPlatformDuplicates() {
			common::Meta meta;
			meta.references = {
				common::makeMetaReference(u8"\u00c4-CATALOG", {"first"}),
				common::makeMetaReference(u8"\u00e4-catalog", {"second"}),
				common::makeMetaReference(u8"\u00c4-catalog", {"third"}),
			};
			expectDiagnostics(common::validateMeta(meta), {{"references[2]", "meta.references.platform.duplicate"}});
		}
	} // namespace

	int metadataTests() {
		return runCases({
			{"metadata diagnostics preserve nested paths and order", metadataDiagnostics},
			{"platform duplicates ignore only ASCII case", nonAsciiPlatformDuplicates},
		});
	}
} // namespace gondola::lyrics::model::test::validation
