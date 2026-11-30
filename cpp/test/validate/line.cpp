#include "../test.hpp"
#include "suite.hpp"

namespace gondola::lyrics::model::test::validation {
	namespace {
		template <typename Lyric>
		void lineTimingFor() {
			using Line  = typename decltype(Lyric{}.lines)::value_type;
			auto lyric  = lyricWithTiming<Lyric>(common::TimingLevel::kLine);
			lyric.lines = {
				textLine<Line>("first", common::makeTimeRange(0, 1000)),
				textLine<Line>("middle", common::makeTimeRange(1000)),
				textLine<Line>("last", common::makeTimeRange(2000, 3000)),
			};
			expectDiagnostics(validateLyric(lyric), {{"lines[1].time.end", "lyric.line.time.end.missing"}});
			lyric.lines[1].time->end = 2000;
			lyric.lines[2].time->end.reset();
			expectDiagnostics(validateLyric(lyric), {});
			lyric.lines[0].time.reset();
			expectDiagnostics(validateLyric(lyric), {{"lines[0].time", "lyric.timing.line.time_missing"}});
			lyric.lines         = {Line{}};
			lyric.lines[0].type = decltype(lyric.lines[0].type)::kInstrumental;
			lyric.timing        = common::TimingLevel::kNone;
			expectDiagnostics(validateLyric(lyric), {{"lines[0].type", "lyric.timing.none.instrumental"}});
		}

		void lineTiming() {
			lineTimingFor<document::Lyric>();
			lineTimingFor<enriched::Lyric>();
		}

		template <typename Lyric>
		void forbiddenFieldsFor() {
			using Line = typename decltype(Lyric{}.lines)::value_type;
			auto lyric = lyricWithTiming<Lyric>(common::TimingLevel::kLine);
			Line line;
			line.id   = "same";
			line.type = decltype(line.type)::kInstrumental;
			line.time = common::makeTimeRange(0, 1000);
			line.backgrounds.emplace_back();
			auto& background     = line.backgrounds[0];
			background.id        = "same";
			background.agent_ids = {"ghost"};
			background.languages = {"en_US"};
			lyric.lines          = {line};
			expectDiagnostics(validateLyric(lyric),
				{
					{"lines[0].backgrounds[0]", "lyric.line.id.duplicate"},
					{"lines[0].backgrounds[0].agentIds[0]", "lyric.line.agent.dangling"},
					{"lines[0].backgrounds", "line.backgrounds.unexpected"},
				});
			using Content = typename decltype(line.content)::value_type;
			using Word    = typename decltype(Content{}.words)::value_type;
			Word word;
			word.type     = decltype(word.type)::kSpace;
			word.text     = " ";
			word.language = "en_US";
			word.annotation.emplace();
			expectDiagnostics(validateWord(word),
				{
					{"language", "line.word.language.unexpected"},
					{"annotation", "line.word.annotation.unexpected"},
				});
		}

		void forbiddenFields() {
			forbiddenFieldsFor<document::Lyric>();
			forbiddenFieldsFor<enriched::Lyric>();
		}

		template <typename Line>
		void alignmentDiagnosticsFor() {
			using Alignment = common::Alignment;
			const auto time = common::makeTimeRange(1000, 2000);
			auto       line = textLine<Line>("lead", time);
			line.backgrounds.emplace_back();
			line.backgrounds[0].time    = time;
			line.backgrounds[0].content = line.content;
			Line instrumental;
			instrumental.type = decltype(instrumental.type)::kInstrumental;
			instrumental.time = time;

			const std::pair<std::optional<Alignment>, bool> cases[] = {
				{std::nullopt, false},
				{Alignment::kUnspecified, false},
				{static_cast<Alignment>(99), false},
				{Alignment::kLeft, true},
				{Alignment::kCenter, true},
				{Alignment::kRight, true},
			};
			for (const auto& [alignment, forbidden] : cases) {
				line.alignment                = alignment;
				line.backgrounds[0].alignment = alignment;
				expectDiagnostics(validateLine(line, "line", common::TimingLevel::kLine), {});
				instrumental.alignment = alignment;
				const auto diagnostics = validateLine(instrumental, "line", common::TimingLevel::kLine);
				if (forbidden) {
					expectDiagnostics(diagnostics, {{"line.alignment", "line.alignment.unexpected"}});
				} else {
					expectDiagnostics(diagnostics, {});
				}
			}
		}

		void alignmentDiagnostics() {
			alignmentDiagnosticsFor<document::Line>();
			alignmentDiagnosticsFor<enriched::Line>();
		}

		template <typename Line>
		void lineExtraDiagnosticsFor() {
			const auto time = common::makeTimeRange(1000, 2000);
			auto       line = textLine<Line>("lead", time);
			line.extra      = {{"source", ""}};
			line.backgrounds.emplace_back();
			line.backgrounds[0].time    = time;
			line.backgrounds[0].content = line.content;
			line.backgrounds[0].extra   = line.extra;
			expectDiagnostics(validateLine(line, "line", common::TimingLevel::kLine), {});
			line.extra[""]                = "source";
			line.backgrounds[0].extra[""] = "";
			expectDiagnostics(validateLine(line, "line", common::TimingLevel::kLine),
				{
					{"line.extra", "line.extra.key.empty"},
					{"line.backgrounds[0].extra", "line.extra.key.empty"},
				});

			Line instrumental;
			instrumental.type  = decltype(instrumental.type)::kInstrumental;
			instrumental.time  = time;
			instrumental.extra = {{"source", ""}};
			expectDiagnostics(validateLine(instrumental, "line", common::TimingLevel::kLine), {});
			instrumental.extra[""] = "";
			expectDiagnostics(validateLine(instrumental, "line", common::TimingLevel::kLine), {{"line.extra", "line.extra.key.empty"}});
		}

		void lineExtraDiagnostics() {
			lineExtraDiagnosticsFor<document::Line>();
			lineExtraDiagnosticsFor<enriched::Line>();
		}

		template <typename Lyric>
		void referencePathsFor() {
			using Line     = typename decltype(Lyric{}.lines)::value_type;
			auto lyric     = lyricWithTiming<Lyric>(common::TimingLevel::kLine);
			lyric.agents   = {common::makeAgent("known", common::AgentType::kPerson)};
			auto line      = textLine<Line>("lead", common::makeTimeRange(1000, 2000));
			line.agent_ids = {"known", "missing"};
			line.backgrounds.emplace_back();
			auto& background     = line.backgrounds[0];
			background.id        = "background";
			background.time      = line.time;
			background.agent_ids = {"background-missing"};
			background.content.emplace();
			background.content->text = "background";
			lyric.lines              = {line};
			expectDiagnostics(validateLyric(lyric),
				{
					{"lines[0].agentIds[1]", "lyric.line.agent.dangling"},
					{"lines[0].backgrounds[0].agentIds[0]", "lyric.line.agent.dangling"},
				});
			lyric.lines[0].backgrounds[0].time->end = 2500;
			expectDiagnostics(validateLine(lyric.lines[0], "line", common::TimingLevel::kLine), {});
			lyric.lines[0].backgrounds[0].time->end = 500;
			expectDiagnostics(validateLine(lyric.lines[0], "line", common::TimingLevel::kLine),
				{
					{"line.backgrounds[0].time", "time.range.end.before_start"},
				});
		}

		void referencePaths() {
			referencePathsFor<document::Lyric>();
			referencePathsFor<enriched::Lyric>();
		}

		template <typename Line>
		void independentBackgroundTimeFor() {
			auto line                               = textLine<Line>("lead", common::makeTimeRange(1000, 2000));
			line.backgrounds.emplace_back().content = line.content;
			auto& background                        = line.backgrounds[0];
			for (const auto& time : {common::TimeRange{500, 800},
				     common::TimeRange{500, 1500},
				     common::TimeRange{1500, 2500},
				     common::TimeRange{2500, 3000},
				     common::TimeRange{1500, std::nullopt}}) {
				background.time = time;
				expectDiagnostics(validateLine(line, "line", common::TimingLevel::kLine), {});
			}
			background.time = common::makeTimeRange(2500, 3000);
			background.content->text.reset();
			auto& word = background.content->words.emplace_back();
			word.type  = decltype(word.type)::kNormal;
			word.text  = "voice";
			word.time  = common::makeTimeRange(2500, 3000);
			expectDiagnostics(validateLine(line, "line", common::TimingLevel::kWord), {});
			word.time->end = 3500;
			expectDiagnostics(validateLine(line, "line", common::TimingLevel::kWord), {{"line.backgrounds[0].content.words[0].time", "line.word.time.uncovered"}});
		}

		void independentBackgroundTime() {
			independentBackgroundTimeFor<document::Line>();
			independentBackgroundTimeFor<enriched::Line>();
		}
	} // namespace

	int lineTests() {
		return runCases({
			{"timing diagnostics allow only the last line to remain open", lineTiming},
			{"forbidden fields stop local checks but retain global identity checks", forbiddenFields},
			{"only explicit directions are forbidden on instrumental lines", alignmentDiagnostics},
			{"line extra allows empty values and reports empty keys", lineExtraDiagnostics},
			{"agent and background timing diagnostics locate their fields", referencePaths},
			{"background timing is independent while its words remain contained", independentBackgroundTime},
		});
	}
} // namespace gondola::lyrics::model::test::validation
