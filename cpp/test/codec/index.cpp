#include "../test.hpp"
#include "suite.hpp"

namespace gondola::lyrics::model::test {
	int codecTests() {
		int failures = 0;
		failures += codec::roundtripTests();
		failures += codec::wireTests();
		return failures;
	}
} // namespace gondola::lyrics::model::test
