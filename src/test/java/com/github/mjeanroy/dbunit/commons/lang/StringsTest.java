/*
 * The MIT License (MIT)
 *
 * Copyright (c) 2015-2026 Mickael Jeanroy
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.github.mjeanroy.dbunit.commons.lang;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StringsTest {

	@Test
	void it_should_check_if_string_is_empty() {
		assertThat(Strings.isEmpty(null)).isTrue();
		assertThat(Strings.isEmpty("")).isTrue();
		assertThat(Strings.isEmpty("foo")).isFalse();
	}

	@Test
	void it_should_check_if_string_is_not_empty() {
		assertThat(Strings.isNotEmpty("foo")).isTrue();
		assertThat(Strings.isNotEmpty("")).isFalse();
		assertThat(Strings.isNotEmpty(null)).isFalse();
	}

	@Test
	void it_should_check_if_string_is_blank() {
		assertThat(Strings.isBlank(null)).isTrue();
		assertThat(Strings.isBlank("")).isTrue();
		assertThat(Strings.isBlank("   ")).isTrue();
		assertThat(Strings.isBlank("  foobar  ")).isFalse();
	}

	@Test
	void it_should_trim_to_null() {
		assertThat(Strings.trimToNull(null)).isNull();
		assertThat(Strings.trimToNull("")).isNull();
		assertThat(Strings.trimToNull("  ")).isNull();
		assertThat(Strings.trimToNull("foo")).isEqualTo("foo");
		assertThat(Strings.trimToNull("  foo  ")).isEqualTo("foo");
	}

	@Test
	void it_should_lower_case() {
		assertThat(Strings.toLower(null)).isNull();
		assertThat(Strings.toLower("")).isEqualTo("");
		assertThat(Strings.toLower("foo123")).isEqualTo("foo123");
		assertThat(Strings.toLower("FOO123")).isEqualTo("foo123");
		assertThat(Strings.toLower("FoO123")).isEqualTo("foo123");
	}

	@Test
	void it_should_not_substitute_null() {
		String input = null;
		String prefix = "${";
		String suffix = "}";
		Map<String, String> variables = Collections.singletonMap("name", "John Doe");
		assertThat(Strings.substitute(input, prefix, suffix, variables)).isNull();
	}

	@Test
	void it_should_not_substitute_empty_string() {
		String input = "";
		String prefix = "${";
		String suffix = "}";
		Map<String, String> variables = Collections.singletonMap("name", "John Doe");
		assertThat(Strings.substitute(input, prefix, suffix, variables)).isEmpty();
	}

	@Test
	void it_should_failed_to_substitute_with_null_prefix() {
		String input = "${name}";
		String prefix = null;
		String suffix = "}";
		Map<String, String> variables = Collections.singletonMap("name", "John Doe");
		assertThatThrownBy(() -> Strings.substitute(input, prefix, suffix, variables))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("Prefix cannot be blank");
	}

	@Test
	void it_should_failed_to_substitute_with_empty_prefix() {
		String input = "${name}";
		String prefix = "";
		String suffix = "}";
		Map<String, String> variables = Collections.singletonMap("name", "John Doe");
		assertThatThrownBy(() -> Strings.substitute(input, prefix, suffix, variables))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("Prefix cannot be blank");
	}

	@Test
	void it_should_failed_to_substitute_with_blank_prefix() {
		String input = "${name}";
		String prefix = "  ";
		String suffix = "}";
		Map<String, String> variables = Collections.singletonMap("name", "John Doe");
		assertThatThrownBy(() -> Strings.substitute(input, prefix, suffix, variables))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("Prefix cannot be blank");
	}

	@Test
	void it_should_failed_to_substitute_with_null_suffix() {
		String input = "${name}";
		String prefix = "${";
		String suffix = "";
		Map<String, String> variables = Collections.singletonMap("name", "John Doe");
		assertThatThrownBy(() -> Strings.substitute(input, prefix, suffix, variables))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("Suffix cannot be blank");
	}

	@Test
	void it_should_failed_to_substitute_with_empty_suffix() {
		String input = "${name}";
		String prefix = "${";
		String suffix = "";
		Map<String, String> variables = Collections.singletonMap("name", "John Doe");
		assertThatThrownBy(() -> Strings.substitute(input, prefix, suffix, variables))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("Suffix cannot be blank");
	}

	@Test
	void it_should_failed_to_substitute_with_blank_suffix() {
		String input = "${name}";
		String prefix = "${";
		String suffix = "  ";
		Map<String, String> variables = Collections.singletonMap("name", "John Doe");
		assertThatThrownBy(() -> Strings.substitute(input, prefix, suffix, variables))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("Suffix cannot be blank");
	}

	@Test
	void it_should_substitute_simple_input() {
		String input = "${name}";
		String prefix = "${";
		String suffix = "}";
		Map<String, String> variables = Collections.singletonMap("name", "John Doe");
		assertThat(Strings.substitute(input, prefix, suffix, variables)).isEqualTo("John Doe");
	}

	@Test
	void it_should_substitute_unknown_variable_with_empty_string() {
		String input = "${name}";
		String prefix = "${";
		String suffix = "}";
		Map<String, String> variables = Collections.emptyMap();
		assertThat(Strings.substitute(input, prefix, suffix, variables)).isEqualTo("");
	}

	@Test
	void it_should_substitute_several_variables() {
		String input = "jdbc:hsqldb:hsql://${host}:${port}/${db}";
		String prefix = "${";
		String suffix = "}";
		Map<String, String> variables = new HashMap<>();
		variables.put("host", "localhost");
		variables.put("port", "9001");
		variables.put("db", "test");
		assertThat(Strings.substitute(input, prefix, suffix, variables)).isEqualTo("jdbc:hsqldb:hsql://localhost:9001/test");
	}

	@Test
	void it_should_substitute_same_variable_several_times() {
		String input = "${name} and ${ name }";
		String prefix = "${";
		String suffix = "}";
		Map<String, String> variables = Collections.singletonMap("name", "John");
		assertThat(Strings.substitute(input, prefix, suffix, variables)).isEqualTo("John and John");
	}

	@Test
	void it_should_substitute_with_values_containing_special_characters() {
		String input = "${password}@${host}";
		String prefix = "${";
		String suffix = "}";
		Map<String, String> variables = new HashMap<>();
		variables.put("password", "p$1\\${host}");
		variables.put("host", "localhost");
		assertThat(Strings.substitute(input, prefix, suffix, variables)).isEqualTo("p$1\\${host}@localhost");
	}

	@Test
	void it_should_strip_prefix_ignoring_case() {
		assertThat(Strings.stripPrefixIgnoreCase(null, "file:")).isNull();
		assertThat(Strings.stripPrefixIgnoreCase("", "file:")).isEqualTo("");
		assertThat(Strings.stripPrefixIgnoreCase("file:", "file:")).isEqualTo("");
		assertThat(Strings.stripPrefixIgnoreCase("file:/tmp", "file:")).isEqualTo("/tmp");
		assertThat(Strings.stripPrefixIgnoreCase("FILE:/tmp", "file:")).isEqualTo("/tmp");
		assertThat(Strings.stripPrefixIgnoreCase("/tmp", "file:")).isEqualTo("/tmp");
		assertThat(Strings.stripPrefixIgnoreCase("/tmp/file:", "file:")).isEqualTo("/tmp/file:");
	}

	@Test
	void it_should_translate_string_to_snake_case() {
		assertThat(Strings.toSnakeCase(null)).isNull();
		assertThat(Strings.toSnakeCase("")).isEqualTo("");
		assertThat(Strings.toSnakeCase("firstName")).isEqualTo("first_name");
		assertThat(Strings.toSnakeCase("id")).isEqualTo("id");
	}
}
