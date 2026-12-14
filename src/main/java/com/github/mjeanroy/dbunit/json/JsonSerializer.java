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

package com.github.mjeanroy.dbunit.json;

/// Contract for JSON serializers that convert Java objects into
/// their JSON string representation.
///
/// Implementations are responsible for taking any Java object and
/// serializing it into a JSON-formatted [String].
///
/// Custom implementations can be registered using the standard Java [java.util.ServiceLoader]
/// mechanism (i.e. declared in `META-INF/services/com.github.mjeanroy.dbunit.json.JsonSerializer`): they take
/// precedence over built-in implementations (see [JsonsFactory]).
public interface JsonSerializer {

	/// Serialize the given Java object into a JSON string.
	///
	/// @param object the object to serialize (may be `null`)
	/// @return a JSON-formatted string representing the object
	/// @throws com.github.mjeanroy.dbunit.exception.JsonException If the object cannot be serialized (built-in implementations).
	String writeToString(Object object);
}

