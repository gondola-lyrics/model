#include "../test.hpp"
#include "suite.hpp"
#include "utils.hpp"

namespace gondola::lyrics::model::test::codec {
	namespace {
		void roundTripsBothLayers() {
			auto document   = document::makeLyric("lrc", "source", common::TimingLevel::kWord);
			auto line       = document::makeLineNormal("lead", common::makeTimeRange(1000, 2000));
			auto word       = document::makeWordNormal(common::makeTimeRange(1000, 1500), "en", "hi", std::nullopt, false);
			word.annotation = document::makeWordAnnotation({},
				{document::makeWordAnnotationRoman(std::nullopt, "en-Latn", "source", {common::makeTextToken(std::nullopt, "hi", {{"source", "kept"}})})});
			line.content   = document::makeLineContentWords({word, document::makeWordSpace(" "), document::makeWordNormal(common::makeTimeRange(1500), "en", "there")});
			document.lines = {line};
			document.meta  = common::makeMeta({common::makeUnknownEntry("k", "first"), common::makeUnknownEntry("k", "second")}, -250, 0);
			document.extra = {{"format", "preserved"}};
			const auto documentBytes = document::encode(document);
			expect(documentBytes.has_value(), "Document sample must encode");
			expectEqual(document::decode(*documentBytes), std::optional{document}, "Document codec must preserve the nested sample");

			auto enriched            = enriched::makeLyric(enriched::LyricStatus::kValid, "lrc", "source", common::TimingLevel::kWord);
			auto enrichedLine        = enriched::makeLineNormal("lead", common::makeTimeRange(1000, 2000));
			enrichedLine.languages   = {"en"};
			enrichedLine.content     = enriched::makeLineContentWords({
				enriched::makeWordNormal(common::makeTimeRange(1000, 1500), "en", "hi", std::nullopt, enriched::makeWordEmphasis(false, false)),
				enriched::makeWordSpace(" "),
				enriched::makeWordNormal(common::makeTimeRange(1500), "en", "there"),
			});
			enriched.lines           = {enrichedLine};
			enriched.language_usages = enriched::deriveLanguageUsages(enriched.lines);
			enriched.meta            = document.meta;
			enriched.extra           = document.extra;
			const auto enrichedBytes = enriched::encode(enriched);
			expect(enrichedBytes.has_value(), "Enriched sample must encode");
			expectEqual(enriched::decode(*enrichedBytes), std::optional{enriched}, "Enriched codec must preserve the nested sample");
		}

		template <typename Lyric, typename MakeLine, typename MakeBackground, typename Decode>
		void preservesAlignmentFor(MakeLine makeLine, MakeBackground makeBackground, Decode decode) {
			using Alignment = common::Alignment;
			using Line      = typename decltype(Lyric{}.lines)::value_type;
			typename decltype(Line{}.content)::value_type content;
			content.text    = "voice";
			const auto time = common::makeTimeRange(1000, 2000);

			const std::pair<std::optional<Alignment>, std::optional<Alignment>> cases[] = {
				{std::nullopt, Alignment::kUnspecified},
				{Alignment::kUnspecified, std::nullopt},
				{Alignment::kLeft, Alignment::kRight},
				{Alignment::kCenter, Alignment::kLeft},
				{Alignment::kRight, static_cast<Alignment>(99)},
				{static_cast<Alignment>(99), Alignment::kCenter},
			};
			for (const auto& [alignment, backgroundAlignment] : cases) {
				auto       lyric      = lyricWithTiming<Lyric>(common::TimingLevel::kLine);
				const auto background = makeBackground({}, time, {}, {}, content, {}, backgroundAlignment, {});
				lyric.lines           = {makeLine({}, time, {}, {}, {}, {background}, content, {}, alignment, {})};
				const auto bytes      = encode(canonicalizeLyric(lyric));
				expect(bytes.has_value(), "Aligned lines must encode");
				const auto restored = decode(*bytes);
				expect(restored && restored->lines.size() == 1 && restored->lines[0].backgrounds.size() == 1, "Aligned lines and backgrounds must survive");
				expectEqual(restored->lines[0].alignment, alignment, "Line alignment must retain its source value and presence");
				expectEqual(restored->lines[0].backgrounds[0].alignment, backgroundAlignment, "Background alignment must remain independent");
			}

			// Explicit zero alignment keeps these otherwise-default messages present.
			const auto bytes   = fromHex(std::is_same_v<Lyric, document::Lyric> ? "3a063a0238005000" : "42063a0238005000");
			const auto decoded = decode(bytes);
			expect(decoded.has_value(), "Explicit zero alignment fixture must decode");
			const auto canonical = canonicalizeLyric(*decoded);
			expect(canonical.lines.size() == 1 && canonical.lines[0].backgrounds.size() == 1, "Explicit zero must prevent default-message removal");
			expectEqual(canonical.lines[0].alignment, std::optional{Alignment::kUnspecified}, "Line alignment tag must retain explicit zero");
			expectEqual(canonical.lines[0].backgrounds[0].alignment, std::optional{Alignment::kUnspecified}, "Background alignment tag must retain explicit zero");
			expectEqual(encode(canonical), std::optional{bytes}, "Alignment must use the declared line and background field numbers");
		}

		void preservesAlignment() {
			preservesAlignmentFor<document::Lyric>(document::makeLineNormal, document::makeLineBackground, document::decode);
			preservesAlignmentFor<enriched::Lyric>(enriched::makeLineNormal, enriched::makeLineBackground, enriched::decode);
		}

		template <typename Lyric, typename MakeLine, typename MakeBackground, typename MakeInstrumental, typename Decode>
		void preservesLineExtraFor(MakeLine makeLine, MakeBackground makeBackground, MakeInstrumental makeInstrumental, Decode decode) {
			using Line = typename decltype(Lyric{}.lines)::value_type;
			typename decltype(Line{}.content)::value_type content;
			content.text    = "voice";
			const auto time = common::makeTimeRange(1000, 2000);

			const std::map<std::string, std::string> extra[] = {
				{{"Source", "lead"}, {"source", ""}},
				{{"Source", "background"}, {"source", ""}},
				{{"Source", "instrumental"}, {"source", ""}},
			};
			auto       lyric      = lyricWithTiming<Lyric>(common::TimingLevel::kLine);
			const auto background = makeBackground({}, time, {}, {}, content, {}, {}, extra[1]);
			lyric.lines           = {
				makeLine({}, time, {}, {}, {}, {background}, content, {}, {}, extra[0]),
				makeInstrumental({}, common::makeTimeRange(2000, 3000), {}, extra[2]),
			};
			const auto bytes = encode(canonicalizeLyric(lyric));
			expect(bytes.has_value(), "Lines with extra must encode");
			const auto restored = decode(*bytes);
			expect(restored && restored->lines.size() == 2 && restored->lines[0].backgrounds.size() == 1, "Lines with extra must survive");
			expectEqual(restored->lines[0].extra, extra[0], "Lead extra must preserve case-sensitive keys and empty values");
			expectEqual(restored->lines[0].backgrounds[0].extra, extra[1], "Background extra must remain independent of the lead");
			expectEqual(restored->lines[1].extra, extra[2], "Instrumental extra must survive construction, normalization and encoding");
		}

		void preservesLineExtra() {
			preservesLineExtraFor<document::Lyric>(document::makeLineNormal, document::makeLineBackground, document::makeLineInstrumental, document::decode);
			preservesLineExtraFor<enriched::Lyric>(enriched::makeLineNormal, enriched::makeLineBackground, enriched::makeLineInstrumental, enriched::decode);
		}
	} // namespace

	int roundtripTests() {
		return runCases({
			{"round trips both model layers", roundTripsBothLayers},
			{"preserves independent optional line and background alignment", preservesAlignment},
			{"preserves independent extra on sung and instrumental lines", preservesLineExtra},
		});
	}
} // namespace gondola::lyrics::model::test::codec
