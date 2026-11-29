#include "../test.hpp"
#include "suite.hpp"

namespace gondola::lyrics::model::test::validation {
	namespace {
		template <typename Line>
		void annotationVariantsFor() {
			Line line;
			line.content.emplace();
			line.content->words.emplace_back();
			auto& word = line.content->words[0];
			word.annotation.emplace();
			line.annotation.emplace();
			const std::pair<std::string, std::optional<std::string>> variants[] = {
				{"JA-Latn", "HEPBURN"},
				{"ja-latn", "kunrei"},
				{"ja", "hepburn"},
				{"ja-latn", "hepburn"},
				{"ja-latn", std::nullopt},
				{"JA-LATN", ""},
			};
			for (const auto& [language, scheme] : variants) {
				word.annotation->rubies.emplace_back();
				word.annotation->rubies.back().language = language;
				word.annotation->rubies.back().scheme   = scheme;
				word.annotation->romans.emplace_back();
				word.annotation->romans.back().language = language;
				word.annotation->romans.back().scheme   = scheme;
				line.annotation->romans.emplace_back();
				auto& roman    = line.annotation->romans.back();
				roman.language = language;
				roman.scheme   = scheme;
				roman.content.emplace();
				roman.content->text = "roman";
			}
			for (std::string_view language : {"zh-Hans", "ZH-HANS"}) {
				word.annotation->translations.emplace_back();
				word.annotation->translations.back().language = language;
				word.annotation->translations.back().text     = "translation";
				line.annotation->translations.emplace_back();
				line.annotation->translations.back().language = language;
				line.annotation->translations.back().text     = "translation";
			}
			expectDiagnostics(validateWordAnnotation(*word.annotation),
				{
					{"rubies[3]", "line.word.annotation.rubies.duplicate"},
					{"rubies[5]", "line.word.annotation.rubies.duplicate"},
					{"romans[3]", "line.word.annotation.romans.duplicate"},
					{"romans[5]", "line.word.annotation.romans.duplicate"},
					{"translations[1]", "line.word.annotation.translations.language.duplicate"},
				});
			expectDiagnostics(validateLineAnnotation(*line.annotation),
				{
					{"romans[3]", "line.annotation.romans.duplicate"},
					{"romans[5]", "line.annotation.romans.duplicate"},
					{"translations[1]", "line.annotation.translations.language.duplicate"},
				});
		}

		void annotationVariants() {
			annotationVariantsFor<document::Line>();
			annotationVariantsFor<enriched::Line>();
		}
	} // namespace

	int annotationTests() {
		return runCases({
			{"annotation variants compare language and scheme together", annotationVariants},
		});
	}
} // namespace gondola::lyrics::model::test::validation
