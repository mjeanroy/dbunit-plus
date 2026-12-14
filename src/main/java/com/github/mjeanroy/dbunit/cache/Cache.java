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

package com.github.mjeanroy.dbunit.cache;

/// Cache of values identified by a key.
///
/// Values are lazily computed (using a [CacheLoader]) the first time a key is requested,
/// and then kept in the cache until it is cleared.
///
/// It is important to note that:
/// - Keys should be immutable (and implement `equals` / `hashCode` properly).
/// - `null` values are not allowed.
/// - Implementations must be thread-safe.
///
/// @param <K> Type of keys.
/// @param <V> Type of values.
public interface Cache<K, V> {

	/// Get the value associated with given key.
	///
	/// If the entry is not in the cache yet, the value is computed (using the
	/// cache loader) and added to the cache before being returned.
	///
	/// @param key Value identifier.
	/// @return The cached value, never `null`.
	/// @throws RuntimeException If the value cannot be computed: checked exceptions thrown by the
	///                          loader are wrapped into an unchecked exception.
	V load(K key);

	/// Clear cache: all entries are removed.
	void clear();

	/// Get the size of the cache.
	///
	/// @return Number of entries currently stored in the cache.
	long size();
}
