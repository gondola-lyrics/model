#pragma once

#include "../test.hpp"

namespace gondola::lyrics::model::test::codec {
	inline std::string fromHex(std::string_view hex) {
		expect(hex.size() % 2 == 0, "Hex fixture has an incomplete byte");
		const auto nibble = [](char digit) {
			const auto value = std::string_view("0123456789abcdef").find(digit);
			expect(value != std::string_view::npos, "Hex fixture contains an invalid digit");
			return value;
		};
		std::string bytes;
		bytes.reserve(hex.size() / 2);
		for (std::size_t index = 0; index < hex.size(); index += 2) {
			bytes.push_back(static_cast<char>((nibble(hex[index]) << 4) | nibble(hex[index + 1])));
		}
		return bytes;
	}
} // namespace gondola::lyrics::model::test::codec
