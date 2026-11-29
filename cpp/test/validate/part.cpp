#include "../test.hpp"
#include "suite.hpp"

namespace gondola::lyrics::model::test::validation {
	namespace {
		template <typename Lyric>
		Lyric lyricWithParts(const std::vector<std::optional<common::Part>>& parts, bool interludesAreInstrumental = false) {
			using Line = typename decltype(Lyric{}.lines)::value_type;
			auto lyric = lyricWithTiming<Lyric>(common::TimingLevel::kLine);
			for (std::size_t index = 0; index < parts.size(); ++index) {
				auto line = textLine<Line>(std::to_string(index),
					common::makeTimeRange(static_cast<std::int64_t>(index * 1000), static_cast<std::int64_t>((index + 1) * 1000)));
				line.part = parts[index];
				if (interludesAreInstrumental && line.part && line.part->type == common::PartType::kInterlude) {
					line.type = decltype(line.type)::kInstrumental;
					line.content.reset();
				}
				lyric.lines.push_back(std::move(line));
			}
			return lyric;
		}

		template <typename Lyric>
		void partIdentityFor() {
			const auto chorus        = common::makePart(common::PartType::kChorus, "Chorus", "chorus");
			auto       differentType = chorus;
			differentType.type       = common::PartType::kVerse;
			auto differentRaw        = chorus;
			differentRaw.raw         = "Chorus";
			expectDiagnostics(validateLyric(lyricWithParts<Lyric>({chorus, differentType, differentRaw})),
				{
					{"lines[1].part", "lyric.part.mismatch"},
					{"lines[2].part", "lyric.part.mismatch"},
				});
			expectDiagnostics(validateLyric(lyricWithParts<Lyric>({chorus, std::nullopt, chorus, chorus})),
				{
					{"lines[2].part.id", "lyric.part.id.reused"},
				});
			auto lowerCaseId = chorus;
			lowerCaseId.id   = "chorus";
			expectDiagnostics(validateLyric(lyricWithParts<Lyric>({chorus, chorus, lowerCaseId})), {});
			const auto interlude = common::makePart(common::PartType::kInterlude);
			const auto verse     = common::makePart(common::PartType::kVerse);
			expectDiagnostics(validateLyric(lyricWithParts<Lyric>({interlude, verse, interlude}, true)),
				{
					{"lines[2].part.type", "lyric.part.interlude.trailing"},
				});
			auto lyric = lyricWithParts<Lyric>({interlude, verse});
			expectDiagnostics(validateLine(lyric.lines[0], "line", common::TimingLevel::kLine),
				{
					{"line.part.type", "line.part.interlude.not_instrumental"},
				});
		}

		void partIdentity() {
			partIdentityFor<document::Lyric>();
			partIdentityFor<enriched::Lyric>();
		}
	} // namespace

	int partTests() {
		return runCases({
			{"part identity remains exact and contiguous", partIdentity},
		});
	}
} // namespace gondola::lyrics::model::test::validation
