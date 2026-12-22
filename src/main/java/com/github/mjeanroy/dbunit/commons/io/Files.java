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

package com.github.mjeanroy.dbunit.commons.io;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static com.github.mjeanroy.dbunit.commons.lang.Strings.isEmpty;
import static java.util.Collections.emptyList;
import static java.util.Collections.unmodifiableList;

/// Static file utilities, should only be used internally.
///
/// Note that all paths handled here are expected to use `/` as the folder separator.
public final class Files {

	/// The extension separator.
	private static final char EXTENSION_SEPARATOR = '.';

	/// Folder separator.
	private static final char FOLDER_SEPARATOR = '/';

	/// Hexadecimal digits, used to percent-encode characters.
	private static final char[] HEX_DIGITS = "0123456789ABCDEF".toCharArray();

	/// Ensure non instantiation.
	private Files() {
	}

	/// Percent-encode a path, so that it can be used in a URL (for example: `jar:file:/tmp/foo.jar!/<path>`).
	///
	/// Letters, digits, `-`, `.`, `_`, `~` and the folder separator (`/`) are kept as they are; every other
	/// character is encoded as `%XX` for each byte of its UTF-8 representation.
	///
	/// For example:
	/// - `encodePath("/dataset/foo.json")` returns `"/dataset/foo.json"`
	/// - `encodePath("/data set/100%.json")` returns `"/data%20set/100%25.json"`
	/// - `encodePath("/données.json")` returns `"/donn%C3%A9es.json"`
	///
	/// Note that [java.net.URLEncoder] cannot be used for this: it encodes HTML form data, not URL paths (the
	/// folder separator is encoded, and spaces are encoded as `+`).
	///
	/// @param path The path.
	/// @return The encoded path, `null` if `path` is `null`.
	public static String encodePath(String path) {
		if (path == null) {
			return null;
		}

		byte[] bytes = path.getBytes(StandardCharsets.UTF_8);
		StringBuilder sb = new StringBuilder(bytes.length);

		for (byte b : bytes) {
			int c = b & 0xFF;
			if (isUnreservedCharacter(c) || c == FOLDER_SEPARATOR) {
				sb.append((char) c);
			}
			else {
				sb.append('%').append(HEX_DIGITS[c >> 4]).append(HEX_DIGITS[c & 0x0F]);
			}
		}

		return sb.toString();
	}

	/// Check if given character can be used in a URL path without being encoded (RFC 3986 unreserved characters).
	///
	/// @param c The character.
	/// @return `true` if the character does not need to be encoded, `false` otherwise.
	private static boolean isUnreservedCharacter(int c) {
		return (c >= 'a' && c <= 'z') ||
			(c >= 'A' && c <= 'Z') ||
			(c >= '0' && c <= '9') ||
			c == '-' || c == '.' || c == '_' || c == '~';
	}

	/// Get the filename of a full path, i.e. the last part of the path.
	///
	/// For example:
	/// - `extractFilename("/tmp/foo.json")` returns `"foo.json"`
	/// - `extractFilename("/tmp/foo/")` returns `"foo"`
	/// - `extractFilename("/")` returns `""`
	///
	/// @param path The full path.
	/// @return The filename, `null` if `path` is `null` or empty, an empty string if `path` contains only separators.
	public static String extractFilename(String path) {
		if (isEmpty(path)) {
			return null;
		}

		List<String> parts = extractPaths(path);
		return parts.isEmpty() ? "" : parts.get(parts.size() - 1);
	}

	/// Get the file extension (without the leading dot).
	///
	/// For example:
	/// - `extractExtension("foo.json")` returns `"json"`
	/// - `extractExtension("foo")` returns `""`
	///
	/// @param fileName File name.
	/// @return The extension, an empty string if the file has no extension, or `null` if `fileName` is `null`.
	public static String extractExtension(String fileName) {
		if (fileName == null) {
			return null;
		}

		int indexOfExt = fileName.lastIndexOf(EXTENSION_SEPARATOR);
		if (indexOfExt < 0) {
			return "";
		}

		return fileName.substring(indexOfExt + 1);
	}

	/// Ensure that a `path` ends with a folder separator and return the
	/// updated path.
	///
	/// For example:
	/// - `ensureTrailingSeparator("/tmp")` returns `"/tmp/"`
	/// - `ensureTrailingSeparator("/tmp/")` returns `"/tmp/"`
	///
	/// @param path The path.
	/// @return The path, ending with a folder separator (`path` is returned unchanged if it is `null` or empty).
	public static String ensureTrailingSeparator(String path) {
		if (isEmpty(path)) {
			return path;
		}

		char lastChar = path.charAt(path.length() - 1);
		return lastChar == FOLDER_SEPARATOR ? path : path + FOLDER_SEPARATOR;
	}

	/// Ensure that a `path` starts with a folder separator and return the
	/// updated path.
	///
	/// For example:
	/// - `ensureRootSeparator("/tmp")` returns `"/tmp"`
	/// - `ensureRootSeparator("tmp")` returns `"/tmp"`
	///
	/// @param path The path.
	/// @return The path, starting with a folder separator (`path` is returned unchanged if it is `null` or empty).
	public static String ensureRootSeparator(String path) {
		if (isEmpty(path)) {
			return path;
		}

		return path.charAt(0) == FOLDER_SEPARATOR ? path : FOLDER_SEPARATOR + path;
	}

	/// Remove all leading folder separators of a `path` and return the
	/// updated path.
	///
	/// For example:
	/// - `stripRootSeparator("/tmp")` returns `"tmp"`
	/// - `stripRootSeparator("//tmp")` returns `"tmp"`
	/// - `stripRootSeparator("tmp")` returns `"tmp"`
	///
	/// @param path The path.
	/// @return The path, without any leading folder separator (`path` is returned unchanged if it is `null` or empty).
	public static String stripRootSeparator(String path) {
		if (isEmpty(path)) {
			return path;
		}

		int start = 0;
		while (start < path.length() && path.charAt(start) == FOLDER_SEPARATOR) {
			start++;
		}

		return path.substring(start);
	}

	/// Check if a `path` is exactly the root path (i.e. `"/"`).
	///
	/// @param path The path.
	/// @return `true` if `path` is the root path, `false` otherwise.
	public static boolean isRootPath(String path) {
		return path != null && path.length() == 1 && path.charAt(0) == FOLDER_SEPARATOR;
	}

	/// Extract all parts of a given path (empty parts are ignored).
	///
	/// For example:
	/// - `extractPaths("/tmp/foo")` returns a list containing `"tmp"` and `"foo"`.
	/// - `extractPaths("/tmp//foo/")` returns a list containing `"tmp"` and `"foo"`.
	/// - `extractPaths("/")` returns an empty list.
	///
	/// @param path The path.
	/// @return An unmodifiable list containing all parts.
	public static List<String> extractPaths(String path) {
		if (isEmpty(path)) {
			return emptyList();
		}

		List<String> parts = new ArrayList<>(path.length());
		StringBuilder current = new StringBuilder();

		for (char c : path.toCharArray()) {
			if (c == FOLDER_SEPARATOR) {
				// We found a path.
				if (current.length() > 0) {
					parts.add(current.toString());
				}

				current = new StringBuilder();
			}
			else {
				current.append(c);
			}
		}

		// Add last part.
		if (current.length() > 0) {
			parts.add(current.toString());
		}

		return unmodifiableList(parts);
	}
}
