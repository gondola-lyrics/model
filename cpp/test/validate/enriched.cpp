#include "../test.hpp"
#include "suite.hpp"

namespace gondola::lyrics::model::test::validation {
	namespace {
		void languageUsageDiagnostics() {
			auto lyric               = lyricWithTiming<enriched::Lyric>(common::TimingLevel::kNone);
			lyric.lines              = {textLine<enriched::Line>("first"), textLine<enriched::Line>("second")};
			lyric.lines[0].languages = {"EN", "ja"};
			lyric.lines[1].languages = {"en"};
			lyric.language_usages    = enriched::deriveLanguageUsages(lyric.lines);
			expectEqual(lyric.language_usages, std::vector<enriched::LanguageUsage>{{"en", 2}, {"ja", 1}}, "Language usage counts each tag once per normal line");
			expectDiagnostics(enriched::validateLyric(lyric), {});
			lyric.language_usages.pop_back();
			expectDiagnostics(enriched::validateLyric(lyric), {{"languageUsages", "lyric.language_usages.mismatch"}});
			lyric.language_usages = {{"en", 2}, {"ja", 1}, {"EN", 2}};
			expectDiagnostics(enriched::validateLyric(lyric),
				{
					{"languageUsages[2]", "lyric.language_usages.tag.duplicate"},
					{"languageUsages", "lyric.language_usages.mismatch"},
				});
			lyric.language_usages = {{"en_US", 2}, {"ja", 1}};
			expectDiagnostics(enriched::validateLyric(lyric),
				{
					{"languageUsages[0].tag", "language.tag.malformed"},
					{"languageUsages", "lyric.language_usages.mismatch"},
				});
		}

		void emphasisAndStatusDiagnostics() {
			for (bool derived : {false, true}) {
				const auto word = enriched::makeWordNormal(std::nullopt, std::nullopt, "ah", std::nullopt, enriched::makeWordEmphasis(std::nullopt, derived));
				expectDiagnostics(enriched::validateWord(word, "word", common::TimingLevel::kLine),
					{
						{"word.emphasis.value", "line.word.emphasis.value.missing"},
					});
			}
			const auto unresolved = static_cast<enriched::LyricStatus>(99);
			expectThrows<std::invalid_argument>([&] { (void)enriched::makeLyric(unresolved); }, "Constructors must reject unresolved parse status");
			auto lyric   = lyricWithTiming<enriched::Lyric>(common::TimingLevel::kNone);
			lyric.status = unresolved;
			expectDiagnostics(enriched::validateLyric(lyric), {{"status", "lyric.status.unspecified"}});
		}
	} // namespace

	int enrichedTests() {
		return runCases({
			{"language usage errors precede aggregate mismatch", languageUsageDiagnostics},
			{"emphasis origin needs a decision and status must be resolved", emphasisAndStatusDiagnostics},
		});
	}
} // namespace gondola::lyrics::model::test::validation
