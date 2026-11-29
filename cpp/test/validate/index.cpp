#include "../test.hpp"
#include "suite.hpp"

namespace gondola::lyrics::model::test {
	int validateTests() {
		int failures = 0;
		failures += validation::metadataTests();
		failures += validation::lineTests();
		failures += validation::annotationTests();
		failures += validation::partTests();
		failures += validation::enrichedTests();
		return failures;
	}
} // namespace gondola::lyrics::model::test
