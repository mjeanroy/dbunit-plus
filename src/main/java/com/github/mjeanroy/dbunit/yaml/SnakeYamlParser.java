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

package com.github.mjeanroy.dbunit.yaml;

import org.yaml.snakeyaml.Yaml;

import java.io.Reader;
import java.util.Map;

/// [YamlParser] implementation based on SnakeYAML.
///
/// The YAML content is parsed into a `Map<String, Object>`
/// representing the root YAML mapping.
///
/// SnakeYAML [Yaml] instances are not thread-safe, so a new [Yaml] instance is created
/// for each parse: this parser is stateless and can be used concurrently from several threads.
///
/// A singleton instance is exposed via [#getInstance()].
class SnakeYamlParser extends AbstractYamlParser implements YamlParser {

	/// Return the singleton instance of this parser.
	///
	/// @return the shared [SnakeYamlParser] instance
	static SnakeYamlParser getInstance() {
		return Holder.INSTANCE;
	}

	/// Create a new [SnakeYamlParser].
	///
	/// Constructor is private to enforce singleton usage.
	private SnakeYamlParser() {
	}

	@Override
	protected Map<String, Object> doRead(Reader reader) {
		// Yaml instances are not thread-safe: never share them between calls.
		Yaml yaml = new Yaml();
		return yaml.load(reader);
	}

	/// Lazy holder of the singleton instance (initialized on first access).
	private static final class Holder {
		/// The singleton instance.
		private static final SnakeYamlParser INSTANCE = new SnakeYamlParser();
	}
}
